/*
 *  Copyright (c) 2024 Bayerische Motoren Werke Aktiengesellschaft (BMW AG)
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Bayerische Motoren Werke Aktiengesellschaft (BMW AG) - initial API and implementation
 *
 */

package org.eclipse.edc.iam.verifiablecredentials;

import org.eclipse.edc.iam.verifiablecredentials.rules.HasValidIssuer;
import org.eclipse.edc.iam.verifiablecredentials.rules.HasValidSubjectIds;
import org.eclipse.edc.iam.verifiablecredentials.spi.VerifiableCredentialValidationService;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.VerifiableCredential;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.VerifiablePresentationContainer;
import org.eclipse.edc.iam.verifiablecredentials.spi.validation.CredentialValidationRule;
import org.eclipse.edc.iam.verifiablecredentials.spi.validation.PresentationVerifier;
import org.eclipse.edc.protocol.spi.DataspaceProfileContext;
import org.eclipse.edc.spi.result.Result;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static org.eclipse.edc.iam.verifiablecredentials.spi.VcConstants.VC_PREFIX;
import static org.eclipse.edc.iam.verifiablecredentials.spi.VcConstants.VERIFIABLE_CREDENTIAL_TYPE;
import static org.eclipse.edc.iam.verifiablecredentials.spi.VcConstants.VERIFIABLE_PRESENTATION_TYPE;
import static org.eclipse.edc.spi.result.Result.failure;
import static org.eclipse.edc.spi.result.Result.success;

public class VerifiableCredentialValidationServiceImpl implements VerifiableCredentialValidationService {
    private final PresentationVerifier presentationVerifier;
    private final List<CredentialValidationRule> baseRules;
    private final boolean matchAnyIssuerType;

    public VerifiableCredentialValidationServiceImpl(PresentationVerifier presentationVerifier, List<CredentialValidationRule> rules) {
        this(presentationVerifier, rules, false);
    }

    /**
     * Constructor for {@link VerifiableCredentialValidationServiceImpl}.
     *
     * @param presentationVerifier the verifier of presentations and the credentials they contain.
     * @param rules                the rules applied to every credential after verification.
     * @param matchAnyIssuerType   if true, a credential is accepted when any of its types is supported by its trusted issuer,
     *                             otherwise the issuer must support every type of the credential (see {@link HasValidIssuer}).
     */
    public VerifiableCredentialValidationServiceImpl(PresentationVerifier presentationVerifier, List<CredentialValidationRule> rules, boolean matchAnyIssuerType) {
        this.presentationVerifier = presentationVerifier;
        this.baseRules = rules;
        this.matchAnyIssuerType = matchAnyIssuerType;
    }

    @Override
    public Result<Void> validate(List<VerifiablePresentationContainer> presentations, String audience, DataspaceProfileContext dataspaceProfileContext) {
        if (presentations.isEmpty()) {
            return failure("No presentations to validate");
        }
        return presentations.stream()
                .map(verifiablePresentation -> validatePresentation(audience, verifiablePresentation, dataspaceProfileContext))
                .reduce(success(), Result::merge);
    }

    private Result<Void> validatePresentation(String audience, VerifiablePresentationContainer verifiablePresentation, DataspaceProfileContext dataspaceProfileContext) {
        var presentation = verifiablePresentation.presentation();
        var credentials = presentation.getCredentials();
        var presentationHolder = presentation.getHolder();
        var trustRule = trustRule(presentationHolder, dataspaceProfileContext);
        var baseRule = combine(baseRules);

        // the base types, issuer trust and subject binding are checked first, on the parsed presentation and credentials:
        // verifying the presentation resolves the keys of every credential issuer, and the base rules may fetch remote
        // resources referenced by the credential (e.g. status lists, schemas), which is not needed for credentials that are
        // not accepted anyway
        return hasBaseType("presentation", presentation.getTypes(), VERIFIABLE_PRESENTATION_TYPE)
                .compose(u -> validateVerifiableCredentials(credentials, trustRule))
                .compose(u -> presentationVerifier.verifyPresentation(verifiablePresentation, audience))
                .compose(u -> validateVerifiableCredentials(credentials, baseRule));
    }

    private CredentialValidationRule trustRule(@Nullable String presentationHolder, DataspaceProfileContext dataspaceProfileContext) {
        var trustRules = new ArrayList<CredentialValidationRule>();
        trustRules.add(credential -> hasBaseType("credential", credential.getType(), VERIFIABLE_CREDENTIAL_TYPE));
        trustRules.add(new HasValidIssuer(dataspaceProfileContext, matchAnyIssuerType));

        if (presentationHolder != null) {
            trustRules.add(new HasValidSubjectIds(presentationHolder));
        }
        return combine(trustRules);
    }

    /**
     * Checks that the types contain the base type, either in compact form (JWT) or as expanded JSON-LD IRI.
     */
    private Result<Void> hasBaseType(String kind, List<String> types, String baseType) {
        if (types.contains(baseType) || types.contains(VC_PREFIX + baseType)) {
            return success();
        }
        return failure("The %s does not have the type '%s', its types are %s".formatted(kind, baseType, types));
    }

    @NotNull
    private Result<Void> validateVerifiableCredentials(List<VerifiableCredential> credentials, CredentialValidationRule rule) {
        return credentials
                .stream()
                .map(rule::apply)
                .reduce(Result::merge)
                .orElseGet(Result::success);
    }

    private CredentialValidationRule combine(List<CredentialValidationRule> rules) {
        return rules.stream().reduce(t -> success(), CredentialValidationRule::and);
    }

}
