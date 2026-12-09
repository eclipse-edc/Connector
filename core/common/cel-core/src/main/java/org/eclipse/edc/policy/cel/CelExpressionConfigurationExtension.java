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

import org.eclipse.edc.policy.cel.model.CelExpression;
import org.eclipse.edc.policy.cel.service.CelPolicyExpressionService;
import org.eclipse.edc.policy.model.Operator;
import org.eclipse.edc.runtime.metamodel.annotation.Configuration;
import org.eclipse.edc.runtime.metamodel.annotation.Extension;
import org.eclipse.edc.runtime.metamodel.annotation.Inject;
import org.eclipse.edc.runtime.metamodel.annotation.Setting;
import org.eclipse.edc.runtime.metamodel.annotation.Settings;
import org.eclipse.edc.spi.EdcException;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.result.ServiceResult;
import org.eclipse.edc.spi.system.ServiceExtension;
import org.jetbrains.annotations.Nullable;

import java.time.Clock;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.eclipse.edc.policy.cel.CelExpressionConfigurationExtension.NAME;
import static org.eclipse.edc.spi.result.ServiceFailure.Reason.CONFLICT;
import static org.eclipse.edc.spi.result.ServiceFailure.Reason.NOT_FOUND;

/**
 * Loads the CEL expressions declared in the configuration under {@code edc.policy.cel.expressions.<alias>.*} into the
 * {@link CelPolicyExpressionService} at start-up. CEL expressions are global to the runtime, so a dataspace profile can
 * ship its policy expressions together with the rest of its configuration.
 * <p>
 * The configuration is the source of truth for the ids it declares: an expression is created when it does not exist,
 * and updated when its stored definition differs from the configured one. Expressions with other ids, e.g. the ones
 * created through the Management API, are left untouched, and an expression removed from the configuration is not
 * deleted. An expression that cannot be loaded, e.g. because it does not compile, makes the start-up fail.
 */
@Extension(NAME)
public class CelExpressionConfigurationExtension implements ServiceExtension {

    public static final String NAME = "CEL Expression Configuration Extension";

    public static final String CONFIG_PREFIX = "edc.policy.cel.expressions";

    @Configuration(context = CONFIG_PREFIX)
    private Map<String, CelExpressionConfig> expressionConfigs;

    @Inject
    private CelPolicyExpressionService expressionService;

    @Inject
    private Clock clock;

    @Inject
    private Monitor monitor;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public void prepare() {
        // expressions are validated by the engine, which seals the CEL function registry: this must happen after all
        // the extensions have registered their functions, in initialize()
        expressionConfigs.forEach(this::load);
        if (!expressionConfigs.isEmpty()) {
            monitor.debug(() -> "Loaded %d CEL expressions from configuration".formatted(expressionConfigs.size()));
        }
    }

    private void load(String alias, CelExpressionConfig config) {
        var expression = toExpression(alias, config);

        var existing = expressionService.findById(expression.getId());
        ServiceResult<Void> result;
        if (existing.succeeded()) {
            result = update(existing.getContent(), expression);
        } else if (existing.reason() == NOT_FOUND) {
            result = expressionService.create(expression);
            if (result.failed() && result.reason() == CONFLICT) {
                // created in the meantime, e.g. by another replica starting at the same time
                result = expressionService.findById(expression.getId())
                        .compose(stored -> update(stored, expression));
            }
        } else {
            result = existing.mapEmpty();
        }

        if (result.failed()) {
            throw new EdcException("Failed to load the CEL expression '%s' (id '%s') from configuration: %s"
                    .formatted(alias, expression.getId(), result.getFailureDetail()));
        }
    }

    private ServiceResult<Void> update(CelExpression stored, CelExpression configured) {
        if (sameDefinition(stored, configured)) {
            return ServiceResult.success();
        }
        var updated = CelExpression.Builder.newInstance()
                .id(configured.getId())
                .leftOperand(configured.getLeftOperand())
                .expression(configured.getExpression())
                .description(configured.getDescription())
                .scopes(new HashSet<>(configured.getScopes()))
                .actions(new HashSet<>(configured.getActions()))
                .supportedOperators(new HashSet<>(configured.getSupportedOperators()))
                .createdAt(stored.getCreatedAt())
                .updatedAt(clock.millis())
                .build();
        return expressionService.update(updated);
    }

    private boolean sameDefinition(CelExpression stored, CelExpression configured) {
        return Objects.equals(stored.getLeftOperand(), configured.getLeftOperand()) &&
                Objects.equals(stored.getExpression(), configured.getExpression()) &&
                Objects.equals(stored.getDescription(), configured.getDescription()) &&
                Objects.equals(stored.getScopes(), configured.getScopes()) &&
                Objects.equals(stored.getActions(), configured.getActions()) &&
                Objects.equals(stored.getSupportedOperators(), configured.getSupportedOperators());
    }

    private CelExpression toExpression(String alias, CelExpressionConfig config) {
        Set<Operator> operators;
        try {
            operators = split(config.supportedOperators(), Operator::fromString);
        } catch (IllegalArgumentException e) {
            throw new EdcException("Invalid supported operators '%s' for the CEL expression '%s': %s"
                    .formatted(config.supportedOperators(), alias, e.getMessage()));
        }

        return CelExpression.Builder.newInstance()
                .id(config.id())
                .leftOperand(config.leftOperand())
                .expression(config.expression())
                .description(config.description())
                .scopes(split(config.scopes(), Function.identity()))
                .actions(split(config.actions(), Function.identity()))
                .supportedOperators(operators)
                .createdAt(clock.millis())
                .build();
    }

    private <T> Set<T> split(@Nullable String value, Function<String, T> mapper) {
        if (value == null) {
            return new HashSet<>();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(mapper)
                .collect(Collectors.toCollection(HashSet::new));
    }

    @Settings
    private record CelExpressionConfig(
            @Setting(key = "id", description = "ID of the CEL expression. Expressions with this ID are created or updated at start-up.")
            String id,
            @Setting(key = "left.operand", description = "The left operand of the policy constraints the expression evaluates.")
            String leftOperand,
            @Setting(key = "expression", description = "The CEL expression.")
            String expression,
            @Setting(key = "description", description = "Description of the CEL expression.")
            String description,
            @Setting(key = "scopes", description = "Comma-separated list of the policy scopes the expression applies to. All scopes if not set.", required = false)
            String scopes,
            @Setting(key = "actions", description = "Comma-separated list of actions: the expression is also bound to the constraints of these actions.", required = false)
            String actions,
            @Setting(key = "supported.operators", description = "Comma-separated list of the operators the expression supports, e.g. EQ,IS_ANY_OF. All operators if not set.", required = false)
            String supportedOperators
    ) {
    }

}
