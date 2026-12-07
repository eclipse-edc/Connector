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

import org.eclipse.edc.boot.system.injection.ObjectFactory;
import org.eclipse.edc.connector.controlplane.dataplane.spi.instance.AuthorizationProfile;
import org.eclipse.edc.junit.extensions.DependencyInjectionExtension;
import org.eclipse.edc.signaling.spi.authorization.SignalingAuthorization;
import org.eclipse.edc.signaling.spi.authorization.SignalingAuthorizationRegistry;
import org.eclipse.edc.spi.EdcException;
import org.eclipse.edc.spi.system.ServiceExtensionContext;
import org.eclipse.edc.spi.system.configuration.ConfigFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(DependencyInjectionExtension.class)
class DataPlaneSignalingOauth2TokenExchangeExtensionTest {

    private static final String ENDPOINT = "https://broker.example.com/token";
    private static final String ISSUER = "https://broker.example.com";
    private static final String JWKS_URI = "https://broker.example.com/.well-known/jwks.json";

    private final SignalingAuthorizationRegistry registry = mock();

    @BeforeEach
    void setUp(ServiceExtensionContext context) {
        context.registerService(SignalingAuthorizationRegistry.class, registry);
    }

    @Test
    void shouldEnforceConfiguredBroker(ServiceExtensionContext context, ObjectFactory objectFactory) {
        config(context, Map.of(
                "edc.dps.oauth2.tokenexchange.endpoint", ENDPOINT,
                "edc.dps.oauth2.tokenexchange.issuer", ISSUER,
                "edc.dps.oauth2.tokenexchange.jwksuri", JWKS_URI));

        objectFactory.constructInstance(DataPlaneSignalingOauth2TokenExchangeExtension.class).initialize(context);

        var authorization = registeredAuthorization();
        assertThat(authorization.validate("pc-id", "dp-id", profile(ENDPOINT, "pc-id")).succeeded()).isTrue();
        assertThat(authorization.validate("pc-id", "dp-id", profile("https://other.example.com/token", "pc-id")).failed()).isTrue();
        assertThat(authorization.validate("pc-id", "dp-id", profile(ENDPOINT, "other-pc")).failed()).isTrue();
    }

    @Test
    void shouldRejectProfiles_whenNoBrokerIsConfigured(ServiceExtensionContext context, ObjectFactory objectFactory) {
        objectFactory.constructInstance(DataPlaneSignalingOauth2TokenExchangeExtension.class).initialize(context);

        var result = registeredAuthorization().validate("pc-id", "dp-id", profile(ENDPOINT, "pc-id"));

        assertThat(result.failed()).isTrue();
        assertThat(result.getFailureDetail()).contains("requires the token exchange broker to be configured");
    }

    @Test
    void shouldFail_whenBrokerIsConfiguredPartially(ServiceExtensionContext context, ObjectFactory objectFactory) {
        config(context, Map.of("edc.dps.oauth2.tokenexchange.endpoint", ENDPOINT));
        var extension = objectFactory.constructInstance(DataPlaneSignalingOauth2TokenExchangeExtension.class);

        assertThatThrownBy(() -> extension.initialize(context)).isInstanceOf(EdcException.class).hasMessageContaining("partially");
    }

    @Test
    void shouldFail_whenResourceTemplateHasNoParticipantContextPlaceholder(ServiceExtensionContext context, ObjectFactory objectFactory) {
        config(context, Map.of("edc.dps.oauth2.tokenexchange.resource", "urn:principal:shared"));
        var extension = objectFactory.constructInstance(DataPlaneSignalingOauth2TokenExchangeExtension.class);

        assertThatThrownBy(() -> extension.initialize(context)).isInstanceOf(EdcException.class).hasMessageContaining("{participantContextId}");
    }

    @Test
    void shouldTakeBrokerFromProfile_whenNotEnforced(ServiceExtensionContext context, ObjectFactory objectFactory) {
        config(context, Map.of("edc.dps.oauth2.tokenexchange.broker.enforce", "false"));

        objectFactory.constructInstance(DataPlaneSignalingOauth2TokenExchangeExtension.class).initialize(context);

        var result = registeredAuthorization().validate("pc-id", "dp-id", profile("https://any-broker.example.com/token", "any-resource"));
        assertThat(result.succeeded()).isTrue();
    }

    private void config(ServiceExtensionContext context, Map<String, String> settings) {
        var entries = new HashMap<>(context.getConfig().getEntries());
        entries.putAll(settings);
        when(context.getConfig()).thenReturn(ConfigFactory.fromMap(entries));
    }

    private SignalingAuthorization registeredAuthorization() {
        var captor = ArgumentCaptor.forClass(SignalingAuthorization.class);
        verify(registry).register(captor.capture());
        return captor.getValue();
    }

    private AuthorizationProfile profile(String endpoint, String resource) {
        return new AuthorizationProfile("oauth2_token_exchange", Map.of(
                "type", "oauth2_token_exchange",
                "tokenExchangeEndpoint", endpoint,
                "issuer", ISSUER,
                "jwksUri", JWKS_URI,
                "resource", resource));
    }
}
