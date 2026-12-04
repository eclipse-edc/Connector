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

package org.eclipse.edc.connector.controlplane.catalog;

import org.eclipse.edc.connector.controlplane.asset.spi.domain.Asset;
import org.eclipse.edc.connector.controlplane.asset.spi.index.AssetIdCompatibility;
import org.eclipse.edc.connector.controlplane.contract.spi.types.offer.ContractDefinition;
import org.eclipse.edc.spi.query.Criterion;
import org.eclipse.edc.spi.query.CriterionOperatorRegistry;
import org.eclipse.edc.spi.query.PropertyLookup;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import static org.eclipse.edc.connector.controlplane.asset.spi.index.AssetIdCompatibility.ASSET_ID_FIELD;
import static org.eclipse.edc.spi.query.CriterionOperatorRegistry.EQUAL;
import static org.eclipse.edc.spi.query.CriterionOperatorRegistry.IN;

/**
 * Finds the contract definitions whose assets selector matches an asset, for one catalog request.
 * <p>
 * The selector criteria are compiled once. Definitions that select assets by their ids ({@code id = <asset id>} or
 * {@code id in [<asset ids>]}), the common case, are indexed by those ids, so an asset is only tested against the
 * definitions indexed under its id and the ones that are not indexed, instead of against all of them. The candidates
 * are still tested with their criteria, so the result is the same as testing every definition.
 * <p>
 * The index assumes that the {@code id} property of an asset is its {@link Asset#getId() id}, as resolved by the
 * default asset property lookup and by the SQL asset index, and that {@code =} and {@code in} compare it exactly. A
 * runtime that registers its own {@code =} or {@code in} operator, or a property lookup that answers {@code id} with
 * another value, can find fewer definitions than testing every definition would: the index never adds a definition,
 * since the candidates are tested with their criteria.
 * <p>
 * When the registry exposes its {@link CriterionOperatorRegistry#propertyLookup() property lookup}, the property a
 * criterion refers to is resolved at most once per asset and left operand, and every criterion on that property is
 * tested against the resolved value with the predicate of its operator. Many definitions that select by the same
 * property (e.g. one per {@code dct:type}) then cost one lookup per asset instead of one per definition. Otherwise, the
 * criteria are tested with the predicates of {@link CriterionOperatorRegistry#toPredicate}.
 */
class ContractDefinitionMatcher {

    private static final Object UNRESOLVED = new Object();

    private final List<ContractDefinition> definitions;
    private final List<List<CompiledCriterion>> selectors;
    private final PropertyLookup propertyLookup;
    private final List<String> propertyKeys = new ArrayList<>();
    private final Map<String, List<Integer>> indexedByAssetId = new HashMap<>();
    private final List<Integer> notIndexed = new ArrayList<>();

    ContractDefinitionMatcher(List<ContractDefinition> definitions, CriterionOperatorRegistry criterionOperatorRegistry) {
        this.definitions = definitions;
        this.propertyLookup = criterionOperatorRegistry.propertyLookup().orElse(null);
        var keyIndexes = new HashMap<String, Integer>();
        this.selectors = definitions.stream()
                .map(definition -> definition.getAssetsSelector().stream()
                        .map(criterion -> compile(criterion, criterionOperatorRegistry, keyIndexes))
                        .toList())
                .toList();

        for (var i = 0; i < definitions.size(); i++) {
            var assetIds = selectedAssetIds(definitions.get(i));
            if (assetIds == null) {
                notIndexed.add(i);
            } else {
                for (var assetId : assetIds) {
                    indexedByAssetId.computeIfAbsent(assetId, k -> new ArrayList<>()).add(i);
                }
            }
        }
    }

    /**
     * The definitions whose assets selector matches the asset, in the order they were given.
     */
    List<ContractDefinition> matching(Asset asset) {
        var indexed = indexedByAssetId.get(asset.getId());
        if (indexed == null) {
            return matching(asset, notIndexed);
        }
        var candidates = new ArrayList<Integer>(indexed.size() + notIndexed.size());
        candidates.addAll(indexed);
        candidates.addAll(notIndexed);
        candidates.sort(null);
        return matching(asset, candidates);
    }

    private List<ContractDefinition> matching(Asset asset, List<Integer> candidates) {
        var result = new ArrayList<ContractDefinition>();
        var properties = new AssetProperties(asset);
        for (var i : candidates) {
            if (matches(selectors.get(i), properties)) {
                result.add(definitions.get(i));
            }
        }
        return result;
    }

    /**
     * Whether every criterion matches, tested in their order and stopping at the first that does not, like the
     * conjunction of their predicates.
     */
    private static boolean matches(List<CompiledCriterion> selector, AssetProperties properties) {
        for (var criterion : selector) {
            if (!criterion.test(properties)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Compiles a criterion. {@link CriterionOperatorRegistry#toPredicate} is always called, so that an unsupported
     * operator fails here as before. Its predicate is used when the property cannot be resolved through the registry's
     * property lookup: when the registry does not expose one, or the left operand is not a {@code String}.
     */
    private CompiledCriterion compile(Criterion criterion, CriterionOperatorRegistry registry, Map<String, Integer> keyIndexes) {
        Predicate<Asset> predicate = registry.toPredicate(criterion);
        var operator = registry.get(criterion.getOperator());
        if (propertyLookup == null || operator == null || !(criterion.getOperandLeft() instanceof String key)) {
            return properties -> predicate.test(properties.asset);
        }
        var keyIndex = keyIndexes.computeIfAbsent(key, k -> {
            propertyKeys.add(k);
            return propertyKeys.size() - 1;
        });
        var operatorPredicate = operator.predicate();
        var operandRight = criterion.getOperandRight();
        return properties -> {
            var property = properties.get(keyIndex);
            return property != null && operatorPredicate.test(property, operandRight);
        };
    }

    @FunctionalInterface
    private interface CompiledCriterion {
        boolean test(AssetProperties properties);
    }

    /**
     * The properties of one asset, resolved on first use and then reused by every criterion with the same left operand.
     */
    private final class AssetProperties {
        private final Asset asset;
        private Object[] values;

        private AssetProperties(Asset asset) {
            this.asset = asset;
        }

        private Object get(int keyIndex) {
            if (values == null) {
                values = new Object[propertyKeys.size()];
                Arrays.fill(values, UNRESOLVED);
            }
            var value = values[keyIndex];
            if (value == UNRESOLVED) {
                value = propertyLookup.getProperty(propertyKeys.get(keyIndex), asset);
                values[keyIndex] = value;
            }
            return value;
        }
    }

    /**
     * The ids of the assets selected by the definition, if its selector is exactly one {@code id = <asset id>} or
     * {@code id in [<asset ids>]} criterion with string ids, otherwise {@code null}.
     */
    private static Set<String> selectedAssetIds(ContractDefinition definition) {
        var selector = definition.getAssetsSelector();
        if (selector.size() != 1 || !isIdOperand(selector.get(0))) {
            return null;
        }
        var criterion = selector.get(0);
        var operator = criterion.getOperator().toLowerCase();
        if (EQUAL.equals(operator) && criterion.getOperandRight() instanceof String assetId) {
            return Set.of(assetId);
        }
        if (IN.equals(operator) && criterion.getOperandRight() instanceof Iterable<?> values) {
            // a set, so that an id listed twice does not make the definition a candidate twice
            var assetIds = new LinkedHashSet<String>();
            for (var value : values) {
                if (!(value instanceof String assetId)) {
                    return null;
                }
                assetIds.add(assetId);
            }
            return assetIds;
        }
        return null;
    }

    private static boolean isIdOperand(Criterion criterion) {
        return ASSET_ID_FIELD.equals(criterion.getOperandLeft()) || AssetIdCompatibility.isLegacyIdOperand(criterion.getOperandLeft());
    }
}
