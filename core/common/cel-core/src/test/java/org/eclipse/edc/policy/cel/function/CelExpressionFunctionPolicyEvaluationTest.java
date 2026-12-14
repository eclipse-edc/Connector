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

package org.eclipse.edc.policy.cel.function;

import org.eclipse.edc.policy.cel.engine.CelExpressionEngineImpl;
import org.eclipse.edc.policy.cel.function.context.CelContextMapper;
import org.eclipse.edc.policy.cel.model.CelExpression;
import org.eclipse.edc.policy.cel.store.CelExpressionStore;
import org.eclipse.edc.policy.engine.PolicyEngineImpl;
import org.eclipse.edc.policy.engine.RuleBindingRegistryImpl;
import org.eclipse.edc.policy.engine.spi.PolicyContextImpl;
import org.eclipse.edc.policy.engine.spi.PolicyEngine;
import org.eclipse.edc.policy.model.Action;
import org.eclipse.edc.policy.model.AtomicConstraint;
import org.eclipse.edc.policy.model.LiteralExpression;
import org.eclipse.edc.policy.model.Operator;
import org.eclipse.edc.policy.model.Permission;
import org.eclipse.edc.policy.model.Policy;
import org.eclipse.edc.policy.model.Prohibition;
import org.eclipse.edc.spi.result.Result;
import org.eclipse.edc.transaction.spi.NoopTransactionContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.eclipse.edc.junit.assertions.AbstractResultAssert.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Evaluates policies with CEL constraints with the policy engine.
 */
class CelExpressionFunctionPolicyEvaluationTest {

    private static final String SCOPE = "test";
    private static final String USE = "use";

    private final CelExpressionStore store = mock();
    private final PolicyEngine policyEngine = new PolicyEngineImpl(new RuleBindingRegistryImpl());

    @BeforeEach
    void setUp() {
        var celEngine = new CelExpressionEngineImpl(new NoopTransactionContext(), store, mock(), new CelFunctionRegistryImpl());
        when(store.query(any())).thenReturn(List.of(CelExpression.Builder.newInstance().id("region")
                .leftOperand("region")
                .expression("ctx.agent.claims.region != this.rightOperand")
                .description("the region of the counter-party is not the right operand")
                .build()));
        CelContextMapper<TestContext> mapper = context -> Result.success(Map.of("agent", Map.of("claims", context.claims)));
        policyEngine.registerScope(SCOPE, TestContext.class);
        policyEngine.dynamicScopeBinder(celEngine::evaluationScopes);
        policyEngine.bindScope(USE, SCOPE);
        policyEngine.registerFunction(TestContext.class, Permission.class, new CelExpressionFunction<>(celEngine, mapper));
        policyEngine.registerFunction(TestContext.class, Prohibition.class, new CelExpressionFunction<>(celEngine, mapper));
    }

    @Test
    void prohibition_shouldApply_whenTheExpressionIsSatisfied() {
        var result = policyEngine.evaluate(prohibitionOutsideEu(), new TestContext(Map.of("region", "US")));

        assertThat(result).isFailed();
    }

    @Test
    void prohibition_shouldNotApply_whenTheExpressionIsNotSatisfied() {
        var result = policyEngine.evaluate(prohibitionOutsideEu(), new TestContext(Map.of("region", "EU")));

        assertThat(result).isSucceeded();
    }

    @Test
    void prohibition_shouldApply_whenTheExpressionCannotBeEvaluated() {
        var result = policyEngine.evaluate(prohibitionOutsideEu(), new TestContext(Map.of()));

        assertThat(result).isFailed();
    }

    @Test
    void permission_shouldNotBeGranted_whenTheExpressionCannotBeEvaluated() {
        var policy = Policy.Builder.newInstance()
                .permission(Permission.Builder.newInstance().action(use()).constraint(regionConstraint()).build())
                .build();

        var result = policyEngine.evaluate(policy, new TestContext(Map.of()));

        assertThat(result).isFailed();
    }

    private Policy prohibitionOutsideEu() {
        return Policy.Builder.newInstance()
                .permission(Permission.Builder.newInstance().action(use()).build())
                .prohibition(Prohibition.Builder.newInstance().action(use()).constraint(regionConstraint()).build())
                .build();
    }

    private AtomicConstraint regionConstraint() {
        return AtomicConstraint.Builder.newInstance()
                .leftExpression(new LiteralExpression("region"))
                .operator(Operator.NEQ)
                .rightExpression(new LiteralExpression("EU"))
                .build();
    }

    private Action use() {
        return Action.Builder.newInstance().type(USE).build();
    }

    private static class TestContext extends PolicyContextImpl {

        private final Map<String, Object> claims;

        TestContext(Map<String, Object> claims) {
            this.claims = claims;
        }

        @Override
        public String scope() {
            return SCOPE;
        }
    }
}
