/*
 *  Copyright (c) 2026 Metaform Systems, Inc.
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Metaform Systems, Inc. - initial API and implementation
 *
 */

package org.eclipse.edc.signaling.oauth2.tokenexchange;

import org.eclipse.edc.iam.oauth2.spi.client.Oauth2Client;
import org.eclipse.edc.jwt.validation.jti.JtiValidationStore;
import org.eclipse.edc.keys.spi.KeyParserRegistry;
import org.eclipse.edc.runtime.metamodel.annotation.Extension;
import org.eclipse.edc.runtime.metamodel.annotation.Inject;
import org.eclipse.edc.runtime.metamodel.annotation.Setting;
import org.eclipse.edc.signaling.oauth2.tokenexchange.logic.FileWorkloadCredentialSource;
import org.eclipse.edc.signaling.oauth2.tokenexchange.logic.Oauth2TokenExchangeSignalingAuthorization;
import org.eclipse.edc.signaling.oauth2.tokenexchange.logic.TokenExchangeBroker;
import org.eclipse.edc.signaling.oauth2.tokenexchange.logic.WorkloadCredentialSource;
import org.eclipse.edc.signaling.spi.authorization.SignalingAuthorizationRegistry;
import org.eclipse.edc.spi.EdcException;
import org.eclipse.edc.spi.result.Result;
import org.eclipse.edc.spi.system.ServiceExtension;
import org.eclipse.edc.spi.system.ServiceExtensionContext;
import org.eclipse.edc.token.rules.ClaimIsPresentRule;
import org.eclipse.edc.token.rules.ExpirationIssuedAtValidationRule;
import org.eclipse.edc.token.rules.HasSubjectRule;
import org.eclipse.edc.token.rules.JtiValidationRule;
import org.eclipse.edc.token.spi.TokenValidationRulesRegistry;
import org.eclipse.edc.token.spi.TokenValidationService;

import java.time.Clock;
import java.util.stream.Stream;

import static org.eclipse.edc.signaling.oauth2.tokenexchange.DataPlaneSignalingOauth2TokenExchangeExtension.NAME;

/**
 * Registers the {@code oauth2_token_exchange} Data Plane Signaling authorization profile.
 */
@Extension(value = NAME)
public class DataPlaneSignalingOauth2TokenExchangeExtension implements ServiceExtension {

    public static final String NAME = "Data Plane Signaling OAuth2 Token Exchange";

    public static final String VALIDATION_RULES_CONTEXT = "signaling-api-oauth2-token-exchange";
    static final String DEFAULT_AUDIENCE = "edcv";


    @Setting(description = "Path to the file holding the workload credential (e.g. a projected Kubernetes ServiceAccount token) presented to the token exchange broker as the subject token",
            key = "edc.dps.oauth2.tokenexchange.subjecttokenpath", defaultValue = "/var/run/secrets/kubernetes.io/serviceaccount/token")
    private String subjectTokenPath;

    @Setting(description = "The scope requested for the exchanged token, used when the authorization profile does not carry one",
            key = "edc.dps.oauth2.tokenexchange.scope", required = false)
    private String scope;

    @Setting(description = "The audience requested for the exchanged token. Must match the token-exchange service's configured audience.",
            key = "edc.dps.oauth2.tokenexchange.audience", defaultValue = DEFAULT_AUDIENCE)
    private String audience;

    @Setting(description = "If true, the token exchange broker and the requested resource are taken from this runtime's configuration, " +
            "and data plane registrations must name the same broker. If false, they are taken from the data plane registrations: " +
            "only use this when data planes are registered by trusted parties.",
            key = "edc.dps.oauth2.tokenexchange.broker.enforce", defaultValue = "true")
    private boolean enforceBroker;

    @Setting(description = "The RFC 8693 token exchange endpoint of the broker to which the workload credential is sent",
            key = "edc.dps.oauth2.tokenexchange.endpoint", required = false)
    private String brokerEndpoint;

    @Setting(description = "The expected 'iss' claim of the tokens minted by the token exchange broker",
            key = "edc.dps.oauth2.tokenexchange.issuer", required = false)
    private String brokerIssuer;

    @Setting(description = "The JWKS endpoint of the token exchange broker",
            key = "edc.dps.oauth2.tokenexchange.jwksuri", required = false)
    private String brokerJwksUri;

    @Setting(description = "The resource requested from the token exchange broker for a data plane. Must contain the placeholder " +
            Oauth2TokenExchangeSignalingAuthorization.PARTICIPANT_CONTEXT_PLACEHOLDER + ", replaced by the participant context id of the data plane.",
            key = "edc.dps.oauth2.tokenexchange.resource", defaultValue = Oauth2TokenExchangeSignalingAuthorization.PARTICIPANT_CONTEXT_PLACEHOLDER)
    private String resourceTemplate;

    @Inject
    private SignalingAuthorizationRegistry signalingAuthorizationRegistry;
    @Inject
    private Oauth2Client oauth2Client;
    @Inject
    private TokenValidationService tokenValidationService;
    @Inject
    private TokenValidationRulesRegistry tokenValidationRulesRegistry;
    @Inject
    private KeyParserRegistry keyParserRegistry;
    @Inject
    private JtiValidationStore jtiValidationStore;
    @Inject
    private Clock clock;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public void initialize(ServiceExtensionContext context) {
        var monitor = context.getMonitor();

        tokenValidationRulesRegistry.addRule(VALIDATION_RULES_CONTEXT, new HasSubjectRule());
        tokenValidationRulesRegistry.addRule(VALIDATION_RULES_CONTEXT, new JtiValidationRule(jtiValidationStore, monitor.withPrefix(VALIDATION_RULES_CONTEXT)));
        tokenValidationRulesRegistry.addRule(VALIDATION_RULES_CONTEXT, new ExpirationIssuedAtValidationRule(clock, 0, false));
        tokenValidationRulesRegistry.addRule(VALIDATION_RULES_CONTEXT, new ClaimIsPresentRule("scope"));

        var broker = broker();
        if (enforceBroker) {
            if (!resourceTemplate.contains(Oauth2TokenExchangeSignalingAuthorization.PARTICIPANT_CONTEXT_PLACEHOLDER)) {
                throw new EdcException("The setting 'edc.dps.oauth2.tokenexchange.resource' must contain %s, so that each participant context requests its own resource"
                        .formatted(Oauth2TokenExchangeSignalingAuthorization.PARTICIPANT_CONTEXT_PLACEHOLDER));
            }
        } else {
            monitor.warning("The token exchange broker and resource are taken from data plane registrations ('edc.dps.oauth2.tokenexchange.broker.enforce' is false): " +
                    "only use this when data planes are registered by trusted parties");
        }

        signalingAuthorizationRegistry.register(new Oauth2TokenExchangeSignalingAuthorization(oauth2Client,
                tokenValidationService, tokenValidationRulesRegistry, keyParserRegistry, workloadCredentialSource(),
                monitor, audience, scope, enforceBroker, broker, resourceTemplate));
    }

    private TokenExchangeBroker broker() {
        var configured = Stream.of(brokerEndpoint, brokerIssuer, brokerJwksUri).filter(value -> value != null && !value.isBlank()).count();
        if (configured == 0) {
            return null;
        }
        if (configured < 3) {
            throw new EdcException("The token exchange broker is configured partially: 'edc.dps.oauth2.tokenexchange.endpoint', " +
                    "'edc.dps.oauth2.tokenexchange.issuer' and 'edc.dps.oauth2.tokenexchange.jwksuri' must be set together");
        }
        return new TokenExchangeBroker(brokerEndpoint, brokerIssuer, brokerJwksUri);
    }

    private WorkloadCredentialSource workloadCredentialSource() {
        if (subjectTokenPath == null) {
            return () -> Result.failure("No workload credential configured: set 'edc.dps.oauth2.tokenexchange.subjecttokenpath' to use the '%s' authorization profile for outbound signaling requests"
                    .formatted(Oauth2TokenExchangeSignalingAuthorization.TYPE));
        }
        return new FileWorkloadCredentialSource(subjectTokenPath);
    }
}
