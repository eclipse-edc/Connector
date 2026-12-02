/*
 *  Copyright (c) 2025 Cofinity-X
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Cofinity-X - initial API and implementation
 *
 */

package org.eclipse.edc.iam.decentralizedclaims.core.validation;

import org.eclipse.edc.iam.decentralizedclaims.spi.validation.TokenValidationAction;
import org.eclipse.edc.iam.did.spi.resolution.DidPublicKeyResolver;
import org.eclipse.edc.spi.iam.ClaimToken;
import org.eclipse.edc.spi.iam.TokenRepresentation;
import org.eclipse.edc.spi.result.Result;
import org.eclipse.edc.token.rules.AudienceValidationRule;
import org.eclipse.edc.token.spi.TokenValidationRulesRegistry;
import org.eclipse.edc.token.spi.TokenValidationService;
import org.eclipse.edc.verifiablecredentials.jwt.rules.IssuerKeyIdValidationRule;

import java.util.ArrayList;
import java.util.function.Function;

import static org.eclipse.edc.iam.decentralizedclaims.core.DcpCoreExtension.DCP_SELF_ISSUED_TOKEN_CONTEXT;
import static org.eclipse.edc.iam.did.spi.document.VerificationRelationship.CAPABILITY_INVOCATION;

/**
 * Validates a Self-Issued ID token. The token must be signed with a key that is listed in the {@code capabilityInvocation}
 * section of the issuer's DID document, as required by DCP (Validating Self-Issued ID Tokens, step 3).
 */
public class SelfIssueIdTokenValidationAction implements TokenValidationAction {

    private final TokenValidationService tokenValidationService;
    private final TokenValidationRulesRegistry rulesRegistry;
    private final DidPublicKeyResolver didPublicKeyResolver;
    private final Function<String, String> didConfigProvider;

    public SelfIssueIdTokenValidationAction(TokenValidationService tokenValidationService, TokenValidationRulesRegistry rulesRegistry,
                                            DidPublicKeyResolver didPublicKeyResolver, Function<String, String> didConfigProvider) {
        this.tokenValidationService = tokenValidationService;
        this.rulesRegistry = rulesRegistry;
        this.didPublicKeyResolver = didPublicKeyResolver;
        this.didConfigProvider = didConfigProvider;
    }

    @Override
    public Result<ClaimToken> validate(String participantContextId, TokenRepresentation tokenRepresentation) {
        var rules = new ArrayList<>(rulesRegistry.getRules(DCP_SELF_ISSUED_TOKEN_CONTEXT));
        rules.add(new IssuerKeyIdValidationRule());
        rules.add(new AudienceValidationRule(didConfigProvider.apply(participantContextId)));
        return tokenValidationService.validate(tokenRepresentation, keyId -> didPublicKeyResolver.resolveKey(keyId, CAPABILITY_INVOCATION), rules);
    }
}
