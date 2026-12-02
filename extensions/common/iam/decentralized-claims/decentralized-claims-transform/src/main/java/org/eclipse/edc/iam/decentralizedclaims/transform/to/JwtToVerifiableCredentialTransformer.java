/*
 *  Copyright (c) 2023 Bayerische Motoren Werke Aktiengesellschaft (BMW AG)
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Bayerische Motoren Werke Aktiengesellschaft (BMW AG) - initial API and implementation
 *       Cofinity-X - updates for VCDM 2.0
 *
 */

package org.eclipse.edc.iam.decentralizedclaims.transform.to;

import com.nimbusds.jwt.SignedJWT;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.CredentialSchema;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.CredentialStatus;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.CredentialSubject;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.DataModelVersion;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.Issuer;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.VerifiableCredential;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.transform.spi.TransformerContext;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.text.ParseException;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static java.util.Optional.ofNullable;
import static java.util.function.Function.identity;
import static org.eclipse.edc.iam.verifiablecredentials.spi.model.DataModelVersion.V_1_1;
import static org.eclipse.edc.iam.verifiablecredentials.spi.model.DataModelVersion.V_2_0;

/**
 * Transforms a JWT credential into a {@link VerifiableCredential}: either a VCDM 1.1 credential, which is the {@code vc}
 * claim of the token, or a VCDM 2.0 credential, which is the payload of the token. A credential that cannot be transformed
 * is reported as a problem.
 */
public class JwtToVerifiableCredentialTransformer extends AbstractJwtTransformer<VerifiableCredential> {

    private static final String ID_PROPERTY = "id";
    private static final String VC_CLAIM = "vc";
    private static final String CREDENTIAL_SUBJECT_PROPERTY = "credentialSubject";
    private static final String CREDENTIAL_SCHEMA_PROPERTY = "credentialSchema";
    private static final String CREDENTIAL_STATUS_PROPERTY = "credentialStatus";
    private static final String EXPIRATION_DATE_PROPERTY = "expirationDate";
    private static final String ISSUANCE_DATE_PROPERTY = "issuanceDate";
    private static final String VALID_FROM_PROPERTY = "validFrom";
    private static final String VALID_UNTIL_PROPERTY = "validUntil";
    private static final String NAME_PROPERTY = "name";
    private static final String DESCRIPTION_PROPERTY = "description";

    private final Monitor monitor;


    public JwtToVerifiableCredentialTransformer(Monitor monitor) {
        super(VerifiableCredential.class);
        this.monitor = monitor;
    }

    @Override
    public @Nullable VerifiableCredential transform(@NotNull String serializedJwt, @NotNull TransformerContext context) {
        try {
            var jwt = SignedJWT.parse(serializedJwt);
            var claims = jwt.getJWTClaimsSet();

            //in VCDM2.0 the credential is directly stored in the payload
            var dataModelVersion = isVcDataModel2_0(claims) ? V_2_0 : V_1_1;
            var vcObject = dataModelVersion == V_2_0 ? claims.getClaims() : claims.getClaim(VC_CLAIM);
            var builder = VerifiableCredential.Builder.newInstance().dataModelVersion(dataModelVersion);

            if (vcObject instanceof Map<?, ?> vc) {
                var problems = new ArrayList<String>();

                ofNullable(claims.getJWTID())
                        .or(() -> ofNullable(vc.get("id")).map(Object::toString))
                        .ifPresent(builder::id);

                // @context
                listOrReturn(vc.get(CONTEXT_PROPERTY), identity()).forEach(builder::context);
                // types
                listOrReturn(vc.get(TYPE_PROPERTY), Object::toString).forEach(builder::type);

                // credential subjects
                listOrReturn(vc.get(CREDENTIAL_SUBJECT_PROPERTY), o -> extractSubject(o, claims.getSubject(), problems)).forEach(builder::credentialSubject);

                // credential status
                listOrReturn(vc.get(CREDENTIAL_STATUS_PROPERTY), o -> extractStatus(o, dataModelVersion, problems)).forEach(builder::credentialStatus);

                //credential schema
                listOrReturn(vc.get(CREDENTIAL_SCHEMA_PROPERTY), o -> extractSchema(o, problems)).forEach(builder::credentialSchema);

                // expiration date
                extractDate(vc, EXPIRATION_DATE_PROPERTY, claims.getExpirationTime(), problems).or(() -> extractDate(vc, VALID_UNTIL_PROPERTY, claims.getExpirationTime(), problems)).ifPresent(builder::expirationDate);

                // issuance date
                extractDate(vc, ISSUANCE_DATE_PROPERTY, claims.getNotBeforeTime(), problems).or(() -> extractDate(vc, VALID_FROM_PROPERTY, claims.getNotBeforeTime(), problems)).ifPresent(builder::issuanceDate);

                // extract name
                var name = ofNullable(vc.get(NAME_PROPERTY)).map(Object::toString).orElse(null);
                var description = ofNullable(vc.get(DESCRIPTION_PROPERTY)).map(Object::toString).orElse(null);
                builder.name(name)
                        .description(description);

                // take issuer from JWT claim of from VC object
                var issuer = ofNullable(claims.getIssuer()).or(() -> ofNullable(vc.get("issuer")).map(Object::toString)).orElse(null);
                builder.issuer(new Issuer(issuer, Map.of()));

                if (!problems.isEmpty()) {
                    problems.forEach(context::reportProblem);
                    return null;
                }
                return build(builder, context);
            }
            context.reportProblem("JWT is not a credential of either VCDM 1.1 (with a '%s' claim that is an object) or VCDM 2.0 (with the VCDM 2.0 '@context')".formatted(VC_CLAIM));
        } catch (ParseException e) {
            monitor.warning("Error parsing JWT", e);
            context.reportProblem("Error parsing JWT: %s".formatted(e.getMessage()));
        }
        return null;
    }

    private @Nullable VerifiableCredential build(VerifiableCredential.Builder<?, ?> builder, TransformerContext context) {
        try {
            return builder.build();
        } catch (IllegalArgumentException | NullPointerException e) {
            context.reportProblem("Invalid credential: %s".formatted(e.getMessage()));
            return null;
        }
    }

    private Optional<Instant> extractDate(Map<?, ?> vc, String property, @Nullable Date fallback, List<String> problems) {
        return ofNullable(vc.get(property))
                .flatMap(date -> parseDate(property, date, problems))
                .or(() -> ofNullable(fallback).map(Date::toInstant));
    }

    private Optional<Instant> parseDate(String property, Object date, List<String> problems) {
        try {
            return Optional.of(Instant.parse(date.toString()));
        } catch (DateTimeParseException e) {
            problems.add("The '%s' property is not a valid date-time: %s".formatted(property, date));
            return Optional.empty();
        }
    }

    /**
     * The {@code type} of a credential status is mandatory. Its {@code id} is mandatory in VCDM 1.1 and optional in VCDM 2.0,
     * c.f. https://www.w3.org/TR/vc-data-model-2.0/#status
     */
    private @Nullable CredentialStatus extractStatus(Object statusObject, DataModelVersion dataModelVersion, List<String> problems) {
        var status = toProperties(statusObject, CREDENTIAL_STATUS_PROPERTY, problems);
        if (status == null || status.isEmpty()) {
            return null;
        }
        var id = status.remove(ID_PROPERTY);
        var type = status.remove(TYPE_PROPERTY);

        if (type == null) {
            problems.add("A '%s' object must have a '%s' property".formatted(CREDENTIAL_STATUS_PROPERTY, TYPE_PROPERTY));
            return null;
        }
        if (id == null && dataModelVersion == V_1_1) {
            problems.add("A '%s' object of a VCDM 1.1 credential must have an '%s' property".formatted(CREDENTIAL_STATUS_PROPERTY, ID_PROPERTY));
            return null;
        }

        return new CredentialStatus(id != null ? id.toString() : null, type.toString(), status);
    }

    private @Nullable CredentialSchema extractSchema(Object schemaObject, List<String> problems) {
        var schema = toProperties(schemaObject, CREDENTIAL_SCHEMA_PROPERTY, problems);
        if (schema == null || schema.isEmpty()) {
            return null;
        }
        var id = schema.get(ID_PROPERTY);
        var type = schema.get(TYPE_PROPERTY);

        if (id == null || type == null) {
            problems.add("A '%s' object must have an '%s' and a '%s' property".formatted(CREDENTIAL_SCHEMA_PROPERTY, ID_PROPERTY, TYPE_PROPERTY));
            return null;
        }

        return new CredentialSchema(id.toString(), type.toString());
    }

    private @Nullable CredentialSubject extractSubject(Object subjectObject, String fallback, List<String> problems) {
        var subject = toProperties(subjectObject, CREDENTIAL_SUBJECT_PROPERTY, problems);
        if (subject == null) {
            return null;
        }
        var builder = CredentialSubject.Builder.newInstance();
        // the id is optional, c.f. https://www.w3.org/TR/vc-data-model-2.0/#identifiers
        ofNullable(subject.remove(ID_PROPERTY))
                .map(Object::toString)
                .or(() -> ofNullable(fallback))
                .ifPresent(builder::id);
        if (subject.isEmpty()) {
            problems.add("A '%s' object must contain claims".formatted(CREDENTIAL_SUBJECT_PROPERTY));
            return null;
        }
        subject.forEach(builder::claim);
        return builder.build();
    }

    /**
     * Returns a copy of the properties of a JSON object, or adds a problem if the value is not a JSON object.
     */
    private @Nullable Map<String, Object> toProperties(Object object, String property, List<String> problems) {
        if (!(object instanceof Map<?, ?> map)) {
            problems.add("The '%s' property must be an object, or an array of objects".formatted(property));
            return null;
        }
        var properties = new LinkedHashMap<String, Object>();
        map.forEach((key, value) -> properties.put(key.toString(), value));
        return properties;
    }
}
