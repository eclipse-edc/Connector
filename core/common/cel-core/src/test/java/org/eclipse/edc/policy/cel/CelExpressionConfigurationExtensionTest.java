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

package org.eclipse.edc.policy.cel;

import org.eclipse.edc.boot.system.injection.ObjectFactory;
import org.eclipse.edc.junit.extensions.DependencyInjectionExtension;
import org.eclipse.edc.junit.extensions.TestExtensionContext;
import org.eclipse.edc.policy.cel.model.CelExpression;
import org.eclipse.edc.policy.cel.service.CelPolicyExpressionService;
import org.eclipse.edc.policy.model.Operator;
import org.eclipse.edc.spi.EdcException;
import org.eclipse.edc.spi.result.ServiceResult;
import org.eclipse.edc.spi.system.configuration.ConfigFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.eclipse.edc.policy.cel.model.CelExpression.MATCH_ALL_SCOPE;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(DependencyInjectionExtension.class)
class CelExpressionConfigurationExtensionTest {

    private static final String PREFIX = "edc.policy.cel.expressions.membership.";
    private static final long NOW = 1_000_000L;

    private final CelPolicyExpressionService service = mock();

    @BeforeEach
    void setup(TestExtensionContext context) {
        context.registerService(CelPolicyExpressionService.class, service);
        context.registerService(Clock.class, Clock.fixed(Instant.ofEpochMilli(NOW), ZoneOffset.UTC));
    }

    @Test
    void prepare_shouldCreate_whenExpressionDoesNotExist(TestExtensionContext context, ObjectFactory factory) {
        context.setConfig(ConfigFactory.fromMap(config(Map.of(
                PREFIX + "scopes", "catalog, contract.negotiation",
                PREFIX + "actions", "use",
                PREFIX + "supported.operators", "EQ, IN"))));
        when(service.findById("membership-expr")).thenReturn(ServiceResult.notFound("not found"));
        when(service.create(any())).thenReturn(ServiceResult.success());

        factory.constructInstance(CelExpressionConfigurationExtension.class).prepare();

        var captor = ArgumentCaptor.forClass(CelExpression.class);
        verify(service).create(captor.capture());
        assertThat(captor.getValue()).satisfies(expression -> {
            assertThat(expression.getId()).isEqualTo("membership-expr");
            assertThat(expression.getLeftOperand()).isEqualTo("https://example.org/Membership");
            assertThat(expression.getExpression()).isEqualTo("this.rightOperand == 'active'");
            assertThat(expression.getDescription()).isEqualTo("Membership check");
            assertThat(expression.getScopes()).containsExactlyInAnyOrder("catalog", "contract.negotiation");
            assertThat(expression.getActions()).containsExactly("use");
            assertThat(expression.getSupportedOperators()).containsExactlyInAnyOrder(Operator.EQ, Operator.IS_PART_OF);
        });
        verify(service, never()).update(any());
    }

    @Test
    void prepare_shouldApplyDefaults_whenOptionalSettingsAreMissing(TestExtensionContext context, ObjectFactory factory) {
        context.setConfig(ConfigFactory.fromMap(config(Map.of())));
        when(service.findById("membership-expr")).thenReturn(ServiceResult.notFound("not found"));
        when(service.create(any())).thenReturn(ServiceResult.success());

        factory.constructInstance(CelExpressionConfigurationExtension.class).prepare();

        var captor = ArgumentCaptor.forClass(CelExpression.class);
        verify(service).create(captor.capture());
        assertThat(captor.getValue()).satisfies(expression -> {
            assertThat(expression.getScopes()).containsExactly(MATCH_ALL_SCOPE);
            assertThat(expression.getActions()).isEmpty();
            assertThat(expression.getSupportedOperators()).isEmpty();
        });
    }

    @Test
    void prepare_shouldUpdate_whenStoredDefinitionDiffers(TestExtensionContext context, ObjectFactory factory) {
        context.setConfig(ConfigFactory.fromMap(config(Map.of())));
        var stored = expression("this.rightOperand == 'inactive'", 42L);
        when(service.findById("membership-expr")).thenReturn(ServiceResult.success(stored));
        when(service.update(any())).thenReturn(ServiceResult.success());

        factory.constructInstance(CelExpressionConfigurationExtension.class).prepare();

        var captor = ArgumentCaptor.forClass(CelExpression.class);
        verify(service).update(captor.capture());
        assertThat(captor.getValue()).satisfies(expression -> {
            assertThat(expression.getId()).isEqualTo("membership-expr");
            assertThat(expression.getExpression()).isEqualTo("this.rightOperand == 'active'");
            assertThat(expression.getCreatedAt()).isEqualTo(42L);
            assertThat(expression.getUpdatedAt()).isEqualTo(NOW);
        });
        verify(service, never()).create(any());
    }

    @Test
    void prepare_shouldNotWrite_whenStoredDefinitionIsTheSame(TestExtensionContext context, ObjectFactory factory) {
        context.setConfig(ConfigFactory.fromMap(config(Map.of())));
        when(service.findById("membership-expr")).thenReturn(ServiceResult.success(expression("this.rightOperand == 'active'", 42L)));

        factory.constructInstance(CelExpressionConfigurationExtension.class).prepare();

        verify(service, never()).create(any());
        verify(service, never()).update(any());
    }

    @Test
    void prepare_shouldUpdate_whenCreatedConcurrently(TestExtensionContext context, ObjectFactory factory) {
        context.setConfig(ConfigFactory.fromMap(config(Map.of())));
        when(service.findById("membership-expr"))
                .thenReturn(ServiceResult.notFound("not found"))
                .thenReturn(ServiceResult.success(expression("this.rightOperand == 'inactive'", 42L)));
        when(service.create(any())).thenReturn(ServiceResult.conflict("already exists"));
        when(service.update(any())).thenReturn(ServiceResult.success());

        factory.constructInstance(CelExpressionConfigurationExtension.class).prepare();

        verify(service).update(any());
    }

    @Test
    void prepare_shouldFail_whenExpressionCannotBeStored(TestExtensionContext context, ObjectFactory factory) {
        context.setConfig(ConfigFactory.fromMap(config(Map.of())));
        when(service.findById("membership-expr")).thenReturn(ServiceResult.notFound("not found"));
        when(service.create(any())).thenReturn(ServiceResult.badRequest("does not compile"));

        var extension = factory.constructInstance(CelExpressionConfigurationExtension.class);

        assertThatThrownBy(extension::prepare)
                .isInstanceOf(EdcException.class)
                .hasMessageContaining("membership")
                .hasMessageContaining("does not compile");
    }

    @Test
    void prepare_shouldFail_whenOperatorIsUnknown(TestExtensionContext context, ObjectFactory factory) {
        context.setConfig(ConfigFactory.fromMap(config(Map.of(PREFIX + "supported.operators", "EQ,NOT_AN_OPERATOR"))));

        var extension = factory.constructInstance(CelExpressionConfigurationExtension.class);

        assertThatThrownBy(extension::prepare)
                .isInstanceOf(EdcException.class)
                .hasMessageContaining("NOT_AN_OPERATOR");
        verifyNoInteractions(service);
    }

    @Test
    void prepare_shouldDoNothing_whenNoExpressionIsConfigured(TestExtensionContext context, ObjectFactory factory) {
        context.setConfig(ConfigFactory.fromMap(Map.of("edc.policy.cel.cache.ttl.ms", "1000")));

        factory.constructInstance(CelExpressionConfigurationExtension.class).prepare();

        verifyNoInteractions(service);
    }

    @Test
    void constructInstance_shouldFail_whenFormerCacheTtlKeyIsSet(TestExtensionContext context, ObjectFactory factory) {
        // the cache TTL was configured under the expressions prefix before it was moved to edc.policy.cel.cache.ttl.ms
        context.setConfig(ConfigFactory.fromMap(Map.of("edc.policy.cel.expressions.cache.ttl.ms", "1000")));

        // "cache" is read as the alias of an expression without the required settings
        assertThatThrownBy(() -> factory.constructInstance(CelExpressionConfigurationExtension.class))
                .isInstanceOf(EdcException.class);
    }

    private Map<String, String> config(Map<String, String> additional) {
        var config = new HashMap<>(Map.of(
                PREFIX + "id", "membership-expr",
                PREFIX + "left.operand", "https://example.org/Membership",
                PREFIX + "expression", "this.rightOperand == 'active'",
                PREFIX + "description", "Membership check"));
        config.putAll(additional);
        return config;
    }

    private CelExpression expression(String expression, long createdAt) {
        return CelExpression.Builder.newInstance()
                .id("membership-expr")
                .leftOperand("https://example.org/Membership")
                .expression(expression)
                .description("Membership check")
                .scopes(new HashSet<>(Set.of()))
                .createdAt(createdAt)
                .build();
    }
}
