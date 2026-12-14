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

package org.eclipse.edc.connector.api.management.authn;

import org.eclipse.edc.boot.system.injection.ObjectFactory;
import org.eclipse.edc.junit.extensions.DependencyInjectionExtension;
import org.eclipse.edc.junit.extensions.TestExtensionContext;
import org.eclipse.edc.spi.iam.ClaimToken;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.system.configuration.ConfigFactory;
import org.eclipse.edc.token.spi.TokenValidationRule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.edc.connector.api.management.authn.ManagementApiOauth2AuthenticationExtension.AUDIENCE_SETTING;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(DependencyInjectionExtension.class)
class ManagementApiOauth2AuthenticationExtensionTest {

    private static final Instant NOW = Instant.parse("2026-12-14T10:00:00Z");
    private static final String ISSUER = "https://issuer.example.com";

    private final Monitor monitor = mock();

    @BeforeEach
    void setUp(TestExtensionContext context) {
        context.registerService(Monitor.class, monitor);
        context.registerService(Clock.class, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void getRules_shouldValidateTheAudience_whenConfigured(TestExtensionContext context, ObjectFactory factory) {
        var rules = rules(context, factory, Map.of(AUDIENCE_SETTING, "management-api"));

        assertThat(isValid(rules, token(List.of("management-api")))).isTrue();
        assertThat(isValid(rules, token(List.of("other-service", "management-api")))).isTrue();
        assertThat(isValid(rules, token(List.of("other-service")))).isFalse();
        assertThat(isValid(rules, token(List.of()))).isFalse();
        verify(monitor, never()).warning(contains(AUDIENCE_SETTING));
    }

    @Test
    void getRules_shouldNotValidateTheAudience_whenNotConfigured(TestExtensionContext context, ObjectFactory factory) {
        var rules = rules(context, factory, Map.of());

        assertThat(isValid(rules, token(List.of("other-service")))).isTrue();
        assertThat(isValid(rules, token(List.of()))).isTrue();
        verify(monitor).warning(contains(AUDIENCE_SETTING));
    }

    private List<TokenValidationRule> rules(TestExtensionContext context, ObjectFactory factory, Map<String, String> settings) {
        var config = new HashMap<>(settings);
        config.put("edc.iam.oauth2.jwks.url", "https://issuer.example.com/jwks");
        config.put("edc.iam.oauth2.issuer", ISSUER);
        context.setConfig(ConfigFactory.fromMap(config));
        return factory.constructInstance(ManagementApiOauth2AuthenticationExtension.class).getRules();
    }

    private boolean isValid(List<TokenValidationRule> rules, ClaimToken token) {
        return rules.stream().allMatch(rule -> rule.checkRule(token, null).succeeded());
    }

    private ClaimToken token(List<String> audience) {
        var builder = ClaimToken.Builder.newInstance()
                .claim("iss", ISSUER)
                .claim("exp", NOW.plusSeconds(300).getEpochSecond());
        if (!audience.isEmpty()) {
            builder.claim("aud", audience);
        }
        return builder.build();
    }
}
