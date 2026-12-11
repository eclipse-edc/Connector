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
 *       Dawex Systems - Add audience validation
 *
 */

package org.eclipse.edc.api.auth.delegated;

import org.eclipse.edc.boot.system.injection.ObjectFactory;
import org.eclipse.edc.junit.extensions.DependencyInjectionExtension;
import org.eclipse.edc.junit.extensions.TestExtensionContext;
import org.eclipse.edc.spi.iam.ClaimToken;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.system.configuration.Config;
import org.eclipse.edc.spi.system.configuration.ConfigFactory;
import org.eclipse.edc.token.rules.AudienceValidationRule;
import org.eclipse.edc.token.rules.ExpirationIssuedAtValidationRule;
import org.eclipse.edc.token.rules.NotBeforeValidationRule;
import org.eclipse.edc.token.spi.TokenValidationRule;
import org.eclipse.edc.token.spi.TokenValidationRulesRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import static com.nimbusds.jose.jwk.source.JWKSourceBuilder.DEFAULT_CACHE_TIME_TO_LIVE;
import static com.nimbusds.jwt.JWTClaimNames.EXPIRATION_TIME;
import static com.nimbusds.jwt.JWTClaimNames.ISSUED_AT;
import static com.nimbusds.jwt.JWTClaimNames.NOT_BEFORE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.edc.api.auth.delegated.DelegatedAuthenticationExtension.AUTH_CACHE_VALIDITY_MS;
import static org.eclipse.edc.api.auth.delegated.DelegatedAuthenticationExtension.AUTH_KEY_URL;
import static org.eclipse.edc.api.auth.delegated.DelegatedAuthenticationService.MANAGEMENT_API_CONTEXT;
import static org.eclipse.edc.junit.assertions.AbstractResultAssert.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(DependencyInjectionExtension.class)
class DelegatedAuthenticationExtensionTest {

    private final Monitor monitor = mock();
    private final TokenValidationRulesRegistry tokenValidationRulesRegistry = mock();

    @BeforeEach
    void setUp(TestExtensionContext context) {
        when(monitor.withPrefix(anyString())).thenReturn(monitor);
        when(context.getMonitor()).thenReturn(monitor);
        context.registerService(TokenValidationRulesRegistry.class, tokenValidationRulesRegistry);
    }

    @Test
    public void delegatedProvider(DelegatedAuthenticationExtension extension) {

        var config = mock(Config.class);

        when(config.getString(AUTH_KEY_URL)).thenReturn("http://url");

        assertThat(extension.delegatedProvider(monitor, config))
                .isSucceeded().isInstanceOf(DelegatedAuthenticationService.class);


        verify(config).getString(AUTH_KEY_URL);
        verify(config).getLong(AUTH_CACHE_VALIDITY_MS, DEFAULT_CACHE_TIME_TO_LIVE);

    }

    @Test
    void initializeWithAudience(TestExtensionContext context, ObjectFactory factory) {
        var audience = "http://consumer";
        context.setConfig(ConfigFactory.fromMap(Map.of(
                "web.http.management.auth.dac.audience", audience)));
        var extension = factory.constructInstance(DelegatedAuthenticationExtension.class);

        extension.initialize(context);

        verify(monitor, never()).warning("No audience configured for delegated authentication, defaulting to the participantId");
        verify(tokenValidationRulesRegistry).addRule(eq(MANAGEMENT_API_CONTEXT), any(AudienceValidationRule.class));
    }

    @ParameterizedTest
    @CsvSource({"3, true", "10, false"})
    void initialize_shouldApplyTheValidationToleranceInMilliseconds(long secondsInTheFuture, boolean valid,
                                                                    TestExtensionContext context, ObjectFactory factory) {
        var now = Instant.parse("2026-12-11T10:00:00Z");
        context.registerService(Clock.class, Clock.fixed(now, ZoneOffset.UTC));
        context.setConfig(ConfigFactory.fromMap(Map.of("edc.api.auth.dac.validation.tolerance", "5000")));
        var extension = factory.constructInstance(DelegatedAuthenticationExtension.class);

        extension.initialize(context);

        var rules = ArgumentCaptor.forClass(TokenValidationRule.class);
        verify(tokenValidationRulesRegistry, atLeastOnce()).addRule(eq(MANAGEMENT_API_CONTEXT), rules.capture());
        var notBefore = ClaimToken.Builder.newInstance().claim(NOT_BEFORE, now.plusSeconds(secondsInTheFuture).getEpochSecond()).build();
        var issuedAt = ClaimToken.Builder.newInstance()
                .claim(ISSUED_AT, now.plusSeconds(secondsInTheFuture).getEpochSecond())
                .claim(EXPIRATION_TIME, now.plusSeconds(600).getEpochSecond())
                .build();
        assertThat(rules.getAllValues()).filteredOn(NotBeforeValidationRule.class::isInstance).singleElement()
                .satisfies(rule -> assertThat(rule.checkRule(notBefore, null).succeeded()).isEqualTo(valid));
        assertThat(rules.getAllValues()).filteredOn(ExpirationIssuedAtValidationRule.class::isInstance).singleElement()
                .satisfies(rule -> assertThat(rule.checkRule(issuedAt, null).succeeded()).isEqualTo(valid));
    }

    @Test
    public void initializeWithNoAudience(DelegatedAuthenticationExtension extension, TestExtensionContext context) {
        extension.initialize(context);
        verify(monitor).warning("No audience configured for delegated authentication, defaulting to the participantId");
        verify(tokenValidationRulesRegistry).addRule(eq(MANAGEMENT_API_CONTEXT), any(AudienceValidationRule.class));
    }
}
