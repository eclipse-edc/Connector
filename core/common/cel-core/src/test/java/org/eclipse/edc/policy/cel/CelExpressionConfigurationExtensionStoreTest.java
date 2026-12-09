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
import org.eclipse.edc.policy.cel.engine.CelExpressionEngineImpl;
import org.eclipse.edc.policy.cel.function.CelFunctionRegistryImpl;
import org.eclipse.edc.policy.cel.service.CelPolicyExpressionService;
import org.eclipse.edc.policy.cel.service.CelPolicyExpressionServiceImpl;
import org.eclipse.edc.policy.cel.store.InMemoryCelExpressionStore;
import org.eclipse.edc.policy.model.Operator;
import org.eclipse.edc.query.CriterionOperatorRegistryImpl;
import org.eclipse.edc.spi.EdcException;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.system.configuration.ConfigFactory;
import org.eclipse.edc.transaction.spi.NoopTransactionContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/**
 * Loads the configured expressions into a real service, store and engine, to check what is actually stored.
 */
@ExtendWith(DependencyInjectionExtension.class)
class CelExpressionConfigurationExtensionStoreTest {

    private static final String PREFIX = "edc.policy.cel.expressions.membership.";

    private final InMemoryCelExpressionStore store = new InMemoryCelExpressionStore(CriterionOperatorRegistryImpl.ofDefaults());
    private final CelPolicyExpressionService service = new CelPolicyExpressionServiceImpl(store, new NoopTransactionContext(),
            new CelExpressionEngineImpl(new NoopTransactionContext(), store, mock(Monitor.class), new CelFunctionRegistryImpl()));
    private Clock clock = Clock.fixed(Instant.ofEpochMilli(1_000L), ZoneOffset.UTC);

    @BeforeEach
    void setup(TestExtensionContext context) {
        context.registerService(CelPolicyExpressionService.class, service);
        context.registerService(Clock.class, new DelegatingClock());
    }

    @Test
    void prepare_shouldStoreConfiguredExpression_andNotRewriteItOnRestart(TestExtensionContext context, ObjectFactory factory) {
        context.setConfig(ConfigFactory.fromMap(config("this.rightOperand == 'active'")));

        factory.constructInstance(CelExpressionConfigurationExtension.class).prepare();

        var stored = service.findById("membership-expr").getContent();
        assertThat(stored.getScopes()).containsExactlyInAnyOrder("catalog", "contract.negotiation");
        assertThat(stored.getActions()).containsExactly("https://example.org/action");
        assertThat(stored.getSupportedOperators()).containsExactlyInAnyOrder(Operator.EQ, Operator.IS_PART_OF);
        assertThat(stored.getUpdatedAt()).isEqualTo(1_000L);

        clock = Clock.fixed(Instant.ofEpochMilli(2_000L), ZoneOffset.UTC);
        factory.constructInstance(CelExpressionConfigurationExtension.class).prepare();

        assertThat(service.findById("membership-expr").getContent().getUpdatedAt()).isEqualTo(1_000L);
    }

    @Test
    void prepare_shouldUpdateStoredExpression_whenConfigurationChanges(TestExtensionContext context, ObjectFactory factory) {
        context.setConfig(ConfigFactory.fromMap(config("this.rightOperand == 'active'")));
        factory.constructInstance(CelExpressionConfigurationExtension.class).prepare();

        clock = Clock.fixed(Instant.ofEpochMilli(2_000L), ZoneOffset.UTC);
        context.setConfig(ConfigFactory.fromMap(config("this.rightOperand == 'inactive'")));
        factory.constructInstance(CelExpressionConfigurationExtension.class).prepare();

        var stored = service.findById("membership-expr").getContent();
        assertThat(stored.getExpression()).isEqualTo("this.rightOperand == 'inactive'");
        assertThat(stored.getCreatedAt()).isEqualTo(1_000L);
        assertThat(stored.getUpdatedAt()).isEqualTo(2_000L);
    }

    @Test
    void prepare_shouldFail_whenExpressionDoesNotCompile(TestExtensionContext context, ObjectFactory factory) {
        context.setConfig(ConfigFactory.fromMap(config("this.rightOperand ==")));

        var extension = factory.constructInstance(CelExpressionConfigurationExtension.class);

        assertThatThrownBy(extension::prepare).isInstanceOf(EdcException.class).hasMessageContaining("membership");
        assertThat(service.findById("membership-expr").failed()).isTrue();
    }

    private Map<String, String> config(String expression) {
        var config = new HashMap<String, String>();
        config.put(PREFIX + "id", "membership-expr");
        config.put(PREFIX + "left.operand", "https://example.org/Membership");
        config.put(PREFIX + "expression", expression);
        config.put(PREFIX + "description", "Membership check");
        config.put(PREFIX + "scopes", "catalog,contract.negotiation");
        config.put(PREFIX + "actions", "https://example.org/action");
        config.put(PREFIX + "supported.operators", "EQ,IN");
        return config;
    }

    /**
     * Reads the current {@link #clock}, so that a test can move the time between two start-ups.
     */
    private class DelegatingClock extends Clock {

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return clock.instant();
        }
    }
}
