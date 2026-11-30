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

package org.eclipse.edc.spi.query;

import java.util.Optional;
import java.util.function.Predicate;

/**
 * Keep track of the supported {@link Criterion} operators.
 */
public interface CriterionOperatorRegistry {

    String EQUAL = "=";
    String NOT_EQUAL = "!=";
    String IN = "in";
    String NOT_IN = "not in";
    String LIKE = "like";
    String ILIKE = "ilike";
    String CONTAINS = "contains";
    String LESS_THAN = "<";
    String LESS_THAN_EQUAL = "<=";
    String GREATER_THAN = ">";
    String GREATER_THAN_EQUAL = ">=";

    /**
     * Register an operator.
     *
     * @param operator the operator, case-insensitive
     * @param rightOperandType the right operand type.
     * @param predicate the operator predicate.
     */
    void registerOperator(String operator, Class<?> rightOperandType, OperatorPredicate predicate);

    /**
     * Register a {@link PropertyLookup} instance, that will be called as first one to extract property from an object.
     *
     * @param propertyLookup the property lookup instance.
     */
    void registerPropertyLookup(PropertyLookup propertyLookup);

    /**
     * Convert a {@link Criterion} into a {@link Predicate}
     *
     * @param <T> The type of object which the store requires to perform its query.
     * @throws IllegalArgumentException if the criterion cannot be converted.
     */
    <T> Predicate<T> toPredicate(Criterion criterion);

    /**
     * Returns the operator.
     *
     * @param representation the string representation, case-insensitive.
     * @return the criterion operator, null if it does not exist.
     */
    CriterionOperator get(String representation);

    /**
     * The property lookup that the predicates of {@link #toPredicate(Criterion)} use, for callers that test many
     * criteria with the same left operand against the same object and want to resolve that property only once.
     * <p>
     * When present, a predicate built by {@link #toPredicate(Criterion)} for a criterion with a {@code String} left
     * operand is equivalent to: resolve the property with {@code propertyLookup().getProperty(operandLeft, object)},
     * return {@code false} if it is {@code null}, otherwise test it against the right operand with the predicate of
     * the operator that {@code get(operator)} returned when the predicate was built. A caller may resolve the property
     * once per object and left operand and reuse the result for all its criteria, so the registered property lookups
     * are expected to return the same value for the same key and object.
     *
     * @return the property lookup, or empty if the predicates of this registry are not built that way, in which case
     *         only {@link #toPredicate(Criterion)} can be used.
     */
    default Optional<PropertyLookup> propertyLookup() {
        return Optional.empty();
    }
}
