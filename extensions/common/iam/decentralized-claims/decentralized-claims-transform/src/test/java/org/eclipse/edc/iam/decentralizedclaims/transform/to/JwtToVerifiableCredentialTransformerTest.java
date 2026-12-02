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

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.eclipse.edc.iam.decentralizedclaims.transform.TestData;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.transform.spi.TransformerContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.edc.iam.decentralizedclaims.transform.TestData.EXAMPLE_JWT_VC;
import static org.eclipse.edc.iam.decentralizedclaims.transform.TestData.EXAMPLE_JWT_VC_NO_DATES;
import static org.eclipse.edc.iam.decentralizedclaims.transform.TestData.EXAMPLE_JWT_VC_NO_NBF;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class JwtToVerifiableCredentialTransformerTest {
    private final Monitor monitor = mock();
    private final JwtToVerifiableCredentialTransformer transformer = new JwtToVerifiableCredentialTransformer(monitor);
    private final TransformerContext context = mock();

    @Test
    void transform_success() {
        var vc = transformer.transform(EXAMPLE_JWT_VC, context);

        assertThat(vc).isNotNull();
        assertThat(vc.getType()).doesNotContainNull().isNotEmpty();
        assertThat(vc.getCredentialStatus()).isNotNull();
        assertThat(vc.getCredentialSubject()).doesNotContainNull().isNotEmpty();
        assertThat(vc.getCredentialSubject().stream().findFirst().orElseThrow().getId()).isNotNull();
        assertThat(vc.getIssuanceDate()).isNotNull();
        assertThat(vc.getContext()).contains("https://www.w3.org/2018/credentials/v1", "https://www.w3.org/2018/credentials/examples/v1");
        assertThat(vc.getCredentialSchema()).isNotNull()
                .hasSize(2)
                .anyMatch(schema -> schema.type().equals("JsonSchema") &&
                        schema.id().equals("https://example.org/examples/degree.json"))
                .anyMatch(schema -> schema.type().equals("JsonSchema") &&
                        schema.id().equals("https://example.org/examples/alumni.json"));

        verifyNoInteractions(context);
    }

    @Test
    @DisplayName("VC claims do not contain dates, but JWT 'nbf' and 'exp' are used as fallbacks")
    void transform_credentialHasNoDates() {
        var vc = transformer.transform(EXAMPLE_JWT_VC_NO_DATES, context);

        assertThat(vc).isNotNull();
        assertThat(vc.getIssuanceDate()).isNotNull();
        assertThat(vc.getExpirationDate()).isNotNull();
        assertThat(vc.getIssuanceDate()).isBefore(vc.getExpirationDate());

        verifyNoInteractions(context);
    }

    @Test
    @DisplayName("VCDM 1.1 credential without issuanceDate and without JWT 'nbf' claim")
    void transform_jwtHasNoNbf_expectProblem() {
        var vc = transformer.transform(EXAMPLE_JWT_VC_NO_NBF, context);

        assertThat(vc).isNull();
        verify(context).reportProblem(contains("Credential must contain `issuanceDate`/`validFrom` property."));
    }

    @Test
    void transform_vcdm20_success() {
        var vc = transformer.transform(TestData.EXAMPLE_JWT_VC_2_0, context);

        assertThat(vc).isNotNull();
        assertThat(vc.getContext()).contains("https://www.w3.org/ns/credentials/v2", "https://www.w3.org/ns/credentials/examples/v2");
        assertThat(vc.getType()).containsExactlyInAnyOrder("VerifiableCredential", "ExampleDegreeCredential", "ExamplePersonCredential");
        assertThat(vc.getIssuer().id()).isEqualTo("https://university.example/issuers/14");
        assertThat(vc.getValidFrom().toString()).isEqualTo("2010-01-01T19:23:24Z");
    }

    @Test
    @DisplayName("VC has name and description in payload, both should be used")
    void transform_withNameAndDescription_usesVcValues() {
        var jwt = createJwt(Map.of("name", "My Credential Name", "description", "My Credential Description"));

        var vc = transformer.transform(jwt, context);

        assertThat(vc).isNotNull();
        assertThat(vc.getName()).isEqualTo("My Credential Name");
        assertThat(vc.getDescription()).isEqualTo("My Credential Description");
        verifyNoInteractions(context);
    }

    @Test
    @DisplayName("VC has no name property, should be null")
    void transform_withoutNameInVc_fallsBackToJwtSubject() {
        var vc = transformer.transform(EXAMPLE_JWT_VC, context);

        assertThat(vc).isNotNull();
        assertThat(vc.getName()).isNull();
        verifyNoInteractions(context);
    }

    @Test
    @DisplayName("VC has no description property, description should be null")
    void transform_withoutDescriptionInVc_descriptionIsNull() {
        var vc = transformer.transform(EXAMPLE_JWT_VC, context);

        assertThat(vc).isNotNull();
        assertThat(vc.getDescription()).isNull();
        verifyNoInteractions(context);
    }

    @Test
    @DisplayName("VCDM 2.0 credential without credentialSubject.id and without JWT 'sub' claim")
    void transform_vcdm20_subjectWithoutIdAndNoFallback() {
        var jwt = createVcdm20Jwt(credential -> { });

        var vc = transformer.transform(jwt, context);

        assertThat(vc).isNotNull();
        assertThat(vc.getCredentialSubject()).hasSize(1).first().satisfies(subject -> {
            assertThat(subject.getId()).isNull();
            assertThat(subject.getClaims()).containsEntry("foo", "bar");
        });
        verifyNoInteractions(context);
    }

    @Test
    @DisplayName("Credential without credentialSubject.id falls back to the JWT 'sub' claim")
    void transform_subjectWithoutId_fallsBackToJwtSubject() {
        var jwt = createVcdm20Jwt(credential -> credential.put("sub", "did:example:fallback"));

        var vc = transformer.transform(jwt, context);

        assertThat(vc).isNotNull();
        assertThat(vc.getCredentialSubject()).hasSize(1).first().satisfies(subject -> {
            assertThat(subject.getId()).isEqualTo("did:example:fallback");
            assertThat(subject.getClaims()).containsEntry("foo", "bar");
        });
        verifyNoInteractions(context);
    }

    @Test
    @DisplayName("VCDM 2.0 credential without validFrom and without JWT 'nbf' claim")
    void transform_vcdm20_noValidFrom() {
        var jwt = createVcdm20Jwt(credential -> credential.remove("validFrom"));

        var vc = transformer.transform(jwt, context);

        assertThat(vc).isNotNull();
        assertThat(vc.getIssuanceDate()).isNull();
        assertThat(vc.getValidFrom()).isNull();
        verifyNoInteractions(context);
    }

    @Test
    void transform_vcdm20_noValidFrom_fallsBackToNbf() {
        var jwt = createVcdm20Jwt(credential -> {
            credential.remove("validFrom");
            credential.put("nbf", 1262373804L);
        });

        var vc = transformer.transform(jwt, context);

        assertThat(vc).isNotNull();
        assertThat(vc.getValidFrom()).isEqualTo(Instant.ofEpochSecond(1262373804L));
        verifyNoInteractions(context);
    }

    @ParameterizedTest
    @ValueSource(strings = { "2026-01-01T00:00:00", "2026-01-01", "yesterday" })
    void transform_vcdm20_invalidValidFrom_expectProblem(String validFrom) {
        var jwt = createVcdm20Jwt(credential -> credential.put("validFrom", validFrom));

        var vc = transformer.transform(jwt, context);

        assertThat(vc).isNull();
        verify(context).reportProblem(contains("The 'validFrom' property is not a valid date-time"));
    }

    @Test
    void transform_invalidExpirationDate_expectProblem() {
        var jwt = createJwt(Map.of("expirationDate", "2026-01-01T00:00:00"));

        var vc = transformer.transform(jwt, context);

        assertThat(vc).isNull();
        verify(context).reportProblem(contains("The 'expirationDate' property is not a valid date-time"));
    }

    @Test
    @DisplayName("VCDM 2.0 credential with a credentialStatus that has no id")
    void transform_vcdm20_statusWithoutId() {
        var jwt = createVcdm20Jwt(credential -> credential.put("credentialStatus", Map.of(
                "type", "BitstringStatusListEntry",
                "statusPurpose", "revocation",
                "statusListIndex", "94567",
                "statusListCredential", "https://example.com/credentials/status/3")));

        var vc = transformer.transform(jwt, context);

        assertThat(vc).isNotNull();
        assertThat(vc.getCredentialStatus()).singleElement().satisfies(status -> {
            assertThat(status.id()).isNull();
            assertThat(status.type()).isEqualTo("BitstringStatusListEntry");
            assertThat(status.additionalProperties()).containsOnlyKeys("statusPurpose", "statusListIndex", "statusListCredential");
        });
        verifyNoInteractions(context);
    }

    @Test
    @DisplayName("VCDM 1.1 credential with a credentialStatus that has no id")
    void transform_statusWithoutId_expectProblem() {
        var jwt = createJwt(Map.of("credentialStatus", Map.of("type", "StatusList2021Entry", "statusListIndex", "94567")));

        var vc = transformer.transform(jwt, context);

        assertThat(vc).isNull();
        verify(context).reportProblem(contains("A 'credentialStatus' object of a VCDM 1.1 credential must have an 'id' property"));
    }

    @Test
    void transform_statusWithoutType_expectProblem() {
        var jwt = createVcdm20Jwt(credential -> credential.put("credentialStatus", List.of(Map.of("id", "https://example.com/credentials/status/3#94567"))));

        var vc = transformer.transform(jwt, context);

        assertThat(vc).isNull();
        verify(context).reportProblem(contains("A 'credentialStatus' object must have a 'type' property"));
    }

    @Test
    void transform_emptyStatus_isLeftOut() {
        var jwt = createVcdm20Jwt(credential -> credential.put("credentialStatus", Map.of()));

        var vc = transformer.transform(jwt, context);

        assertThat(vc).isNotNull();
        assertThat(vc.getCredentialStatus()).isEmpty();
        verifyNoInteractions(context);
    }

    @ParameterizedTest
    @ValueSource(strings = { "credentialStatus", "credentialSchema", "credentialSubject" })
    void transform_propertyIsNotAnObject_expectProblem(String property) {
        var jwt = createVcdm20Jwt(credential -> credential.put(property, "https://example.com/not-an-object"));

        var vc = transformer.transform(jwt, context);

        assertThat(vc).isNull();
        verify(context).reportProblem(contains("The '%s' property must be an object, or an array of objects".formatted(property)));
    }

    @ParameterizedTest
    @ValueSource(strings = { "id", "type" })
    void transform_schemaWithoutIdOrType_expectProblem(String missingProperty) {
        var schema = new HashMap<>(Map.of("id", "https://example.org/examples/degree.json", "type", "JsonSchema"));
        schema.remove(missingProperty);
        var jwt = createVcdm20Jwt(credential -> credential.put("credentialSchema", schema));

        var vc = transformer.transform(jwt, context);

        assertThat(vc).isNull();
        verify(context).reportProblem(contains("A 'credentialSchema' object must have an 'id' and a 'type' property"));
    }

    @Test
    void transform_subjectWithoutClaims_expectProblem() {
        var jwt = createVcdm20Jwt(credential -> credential.put("credentialSubject", Map.of("id", "did:example:subject")));

        var vc = transformer.transform(jwt, context);

        assertThat(vc).isNull();
        verify(context).reportProblem(contains("A 'credentialSubject' object must contain claims"));
    }

    @ParameterizedTest
    @ValueSource(strings = { "type", "credentialSubject" })
    void transform_mandatoryPropertyMissing_expectProblem(String property) {
        var jwt = createVcdm20Jwt(credential -> credential.remove(property));

        var vc = transformer.transform(jwt, context);

        assertThat(vc).isNull();
        verify(context).reportProblem(contains("Invalid credential"));
    }

    @Test
    void transform_vcClaimIsNotAnObject_expectProblem() throws Exception {
        var claimsSet = new JWTClaimsSet.Builder().issuer("https://example.edu/issuers/14").claim("vc", "not-an-object").build();
        var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claimsSet);
        jwt.sign(new MACSigner("test-secret-test-secret-test-secret-12345".getBytes()));

        var vc = transformer.transform(jwt.serialize(), context);

        assertThat(vc).isNull();
        verify(context).reportProblem(contains("JWT is not a credential"));
    }

    @Test
    void transform_notJwt_expectProblem() {
        var vc = transformer.transform("not-a-jwt", context);

        assertThat(vc).isNull();
        verify(context).reportProblem(contains("Error parsing JWT"));
    }

    private String createVcdm20Jwt(Consumer<Map<String, Object>> customizer) {
        try {
            var credential = new HashMap<String, Object>();
            credential.put("iss", "https://university.example/issuers/14");
            credential.put("@context", List.of("https://www.w3.org/ns/credentials/v2"));
            credential.put("type", List.of("VerifiableCredential"));
            credential.put("validFrom", "2010-01-01T19:23:24Z");
            credential.put("credentialSubject", Map.of("foo", "bar"));
            customizer.accept(credential);

            var claimsSet = JWTClaimsSet.parse(credential);

            var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claimsSet);
            jwt.sign(new MACSigner("test-secret-test-secret-test-secret-12345".getBytes()));
            return jwt.serialize();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private String createJwt(Map<String, Object> additionalVcProps) {
        try {
            var vcClaims = new HashMap<String, Object>();
            vcClaims.put("@context", List.of("https://www.w3.org/2018/credentials/v1"));
            vcClaims.put("type", List.of("VerifiableCredential"));
            vcClaims.put("issuanceDate", "2010-01-01T19:23:24Z");
            vcClaims.put("credentialSubject", Map.of("id", "did:example:test123", "foo", "bar"));
            vcClaims.putAll(additionalVcProps);

            var claimsSet = new JWTClaimsSet.Builder()
                    .issuer("https://example.edu/issuers/14")
                    .subject("did:example:test123")
                    .claim("nbf", 1262373804L)
                    .claim("vc", vcClaims)
                    .build();

            var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claimsSet);
            jwt.sign(new MACSigner("test-secret-test-secret-test-secret-12345".getBytes()));
            return jwt.serialize();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}