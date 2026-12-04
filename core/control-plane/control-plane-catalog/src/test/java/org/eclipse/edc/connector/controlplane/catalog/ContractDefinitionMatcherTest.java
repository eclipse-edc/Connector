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
import org.eclipse.edc.connector.controlplane.contract.spi.types.offer.ContractDefinition;
import org.eclipse.edc.connector.controlplane.query.asset.AssetPropertyLookup;
import org.eclipse.edc.query.CriterionOperatorRegistryImpl;
import org.eclipse.edc.spi.query.Criterion;
import org.eclipse.edc.spi.query.CriterionOperator;
import org.eclipse.edc.spi.query.CriterionOperatorRegistry;
import org.eclipse.edc.spi.query.OperatorPredicate;
import org.eclipse.edc.spi.query.PropertyLookup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.eclipse.edc.spi.constants.CoreConstants.EDC_NAMESPACE;
import static org.mockito.Mockito.mock;

class ContractDefinitionMatcherTest {

    private final CriterionOperatorRegistry criterionOperatorRegistry = registry();

    @Test
    void matching_shouldReturnDefinitionsSelectingTheAssetById() {
        var definitions = List.of(
                definition("cd-1", new Criterion("id", "=", "asset-1")),
                definition("cd-2", new Criterion(EDC_NAMESPACE + "id", "=", "asset-2")),
                definition("cd-3", new Criterion("id", "=", "asset-1")));

        var matcher = new ContractDefinitionMatcher(definitions, criterionOperatorRegistry);

        assertThat(matcher.matching(asset("asset-1"))).extracting(ContractDefinition::getId).containsExactly("cd-1", "cd-3");
        assertThat(matcher.matching(asset("asset-2"))).extracting(ContractDefinition::getId).containsExactly("cd-2");
        assertThat(matcher.matching(asset("asset-3"))).isEmpty();
    }

    @Test
    void matching_shouldReturnDefinitionsSelectingTheAssetByIdIn() {
        var definitions = List.of(
                definition("cd-1", new Criterion("id", "in", List.of("asset-1", "asset-2"))),
                definition("cd-2", new Criterion(EDC_NAMESPACE + "id", "IN", List.of("asset-2", "asset-3"))));

        var matcher = new ContractDefinitionMatcher(definitions, criterionOperatorRegistry);

        assertThat(matcher.matching(asset("asset-1"))).extracting(ContractDefinition::getId).containsExactly("cd-1");
        assertThat(matcher.matching(asset("asset-2"))).extracting(ContractDefinition::getId).containsExactly("cd-1", "cd-2");
        assertThat(matcher.matching(asset("asset-4"))).isEmpty();
    }

    @Test
    void matching_shouldReturnDefinitionOnce_whenIdListedTwice() {
        var definitions = List.of(definition("cd", new Criterion("id", "in", List.of("asset-1", "asset-1"))));

        var matcher = new ContractDefinitionMatcher(definitions, criterionOperatorRegistry);

        assertThat(matcher.matching(asset("asset-1"))).extracting(ContractDefinition::getId).containsExactly("cd");
    }

    @Test
    void matching_shouldTestDefinitionsNotSelectingById_againstEveryAsset() {
        var definitions = List.of(
                definition("all"),
                definition("by-property", new Criterion("type", "=", "dataset")),
                definition("by-id-and-property", new Criterion("id", "=", "asset-1"), new Criterion("type", "=", "other")),
                definition("by-id-not-in", new Criterion("id", "not in", List.of("asset-1"))),
                definition("by-id-in-with-number", new Criterion("id", "in", List.of("asset-1", 3))));

        var matcher = new ContractDefinitionMatcher(definitions, criterionOperatorRegistry);

        assertThat(matcher.matching(asset("asset-1"))).extracting(ContractDefinition::getId).containsExactly("all", "by-property", "by-id-in-with-number");
        assertThat(matcher.matching(asset("asset-3"))).extracting(ContractDefinition::getId).containsExactly("all", "by-property", "by-id-not-in");
    }

    @Test
    void matching_shouldKeepTheOrderOfTheDefinitions() {
        var definitions = List.of(
                definition("all"),
                definition("by-id", new Criterion("id", "=", "asset-1")),
                definition("by-property", new Criterion("type", "=", "dataset")));

        var matcher = new ContractDefinitionMatcher(definitions, criterionOperatorRegistry);

        assertThat(matcher.matching(asset("asset-1"))).extracting(ContractDefinition::getId).containsExactly("all", "by-id", "by-property");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("registries")
    void matching_shouldBeTheSameAsTestingEveryDefinitionWithItsPredicates(String name, Supplier<CriterionOperatorRegistry> registrySupplier) {
        var registry = registrySupplier.get();
        var criteria = criteriaOfAllKinds();
        var definitions = new ArrayList<ContractDefinition>();
        definitions.add(definition("empty"));
        for (var i = 0; i < criteria.size(); i++) {
            definitions.add(definition("single-" + i, criteria.get(i)));
            for (var j = 0; j < criteria.size(); j++) {
                definitions.add(definition("pair-" + i + "-" + j, criteria.get(i), criteria.get(j)));
            }
        }

        var matcher = new ContractDefinitionMatcher(definitions, registry);

        for (var asset : assetsOfAllKinds()) {
            assertThat(outcome(() -> ids(matcher.matching(asset))))
                    .as("asset %s", asset.getId())
                    .isEqualTo(outcome(() -> testingEveryDefinition(definitions, registry, asset)));
        }
    }

    /**
     * Criteria whose property lookup or operator throws for some assets, alone and before or after criteria that
     * match or do not match: the exception has to surface for exactly the same definitions as with the predicates, so
     * the criteria of a selector must be tested in their order, stop at the first one that does not match, and resolve
     * a property only when a criterion needs it.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("registries")
    void matching_shouldThrowLikeThePredicates(String name, Supplier<CriterionOperatorRegistry> registrySupplier) {
        var registry = registrySupplier.get();
        var throwing = List.of(
                new Criterion("tags[5]", "=", "a"),
                new Criterion("type[0]", "=", "d"),
                new Criterion("size", "in", 10));
        var others = List.of(
                new Criterion("type", "=", "dataset"),
                new Criterion("missing", "=", "x"));
        var definitions = new ArrayList<ContractDefinition>();
        throwing.forEach(criterion -> definitions.add(definition("single", criterion)));
        for (var first : throwing) {
            for (var second : others) {
                definitions.add(definition("throwing-first", first, second));
                definitions.add(definition("throwing-second", second, first));
            }
        }

        for (var definition : definitions) {
            var matcher = new ContractDefinitionMatcher(List.of(definition), registry);
            for (var asset : assetsOfAllKinds()) {
                assertThat(outcome(() -> ids(matcher.matching(asset))))
                        .as("selector %s, asset %s", definition.getAssetsSelector(), asset.getId())
                        .isEqualTo(outcome(() -> testingEveryDefinition(List.of(definition), registry, asset)));
            }
        }
    }

    @Test
    void matching_shouldResolvePropertyOncePerAsset_whenManyDefinitionsSelectByIt() {
        var lookups = new AtomicInteger();
        var registry = registry();
        registry.registerPropertyLookup((key, object) -> {
            if ("type".equals(key)) {
                lookups.incrementAndGet();
            }
            return null;
        });
        var definitions = IntStream.range(0, 50).mapToObj(i -> definition("cd-" + i, new Criterion("type", "=", "T" + i))).toList();

        var matcher = new ContractDefinitionMatcher(definitions, registry);

        assertThat(matcher.matching(Asset.Builder.newInstance().id("asset").property("type", "T7").build()))
                .extracting(ContractDefinition::getId).containsExactly("cd-7");
        assertThat(lookups).hasValue(1);
    }

    @Test
    void matching_shouldResolvePropertyOncePerAsset_whenAssetDoesNotHaveIt() {
        var lookups = new AtomicInteger();
        var registry = registry();
        registry.registerPropertyLookup((key, object) -> {
            if ("type".equals(key)) {
                lookups.incrementAndGet();
            }
            return null;
        });
        var definitions = IntStream.range(0, 50).mapToObj(i -> definition("cd-" + i, new Criterion("type", "=", "T" + i))).toList();

        var matcher = new ContractDefinitionMatcher(definitions, registry);

        assertThat(matcher.matching(Asset.Builder.newInstance().id("asset").build())).isEmpty();
        assertThat(lookups).hasValue(1);
    }

    @Test
    void matching_shouldUseThePredicate_whenRegistryDoesNotReturnTheOperator() {
        var delegate = registry();
        var registry = new DelegatingRegistry(delegate) {
            @Override
            public <T> Predicate<T> toPredicate(Criterion criterion) {
                return "~".equals(criterion.getOperator()) ? t -> true : super.toPredicate(criterion);
            }

            @Override
            public Optional<PropertyLookup> propertyLookup() {
                return delegate.propertyLookup();
            }
        };

        var matcher = new ContractDefinitionMatcher(List.of(definition("cd", new Criterion("type", "~", "x"))), registry);

        assertThat(matcher.matching(asset("asset-1"))).extracting(ContractDefinition::getId).containsExactly("cd");
    }

    @Test
    void shouldFail_whenOperatorIsNotSupported() {
        var definitions = List.of(definition("cd", new Criterion("type", "~", "dataset")));

        assertThatThrownBy(() -> new ContractDefinitionMatcher(definitions, criterionOperatorRegistry))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void matching_shouldFailLikeThePredicate_whenLeftOperandIsNotString() {
        var criterion = new Criterion(42, "=", "dataset");
        var matcher = new ContractDefinitionMatcher(List.of(definition("cd", criterion)), criterionOperatorRegistry);
        var asset = asset("asset-1");

        var expected = outcome(() -> criterionOperatorRegistry.toPredicate(criterion).test(asset));
        assertThat(expected).isInstanceOf(Class.class);
        assertThat(outcome(() -> matcher.matching(asset))).isEqualTo(expected);
    }

    /**
     * The ids of the definitions that match when every definition is tested with the predicates of the registry, in
     * their order: what the matcher has to return.
     */
    private static List<String> testingEveryDefinition(List<ContractDefinition> definitions, CriterionOperatorRegistry registry, Asset asset) {
        return definitions.stream()
                .filter(definition -> definition.getAssetsSelector().stream()
                        .map(registry::<Asset>toPredicate)
                        .reduce(x -> true, Predicate::and)
                        .test(asset))
                .map(ContractDefinition::getId)
                .toList();
    }

    private static List<String> ids(List<ContractDefinition> definitions) {
        return definitions.stream().map(ContractDefinition::getId).toList();
    }

    /**
     * The value returned by the supplier, or the class of the exception it threw.
     */
    private static Object outcome(Supplier<?> supplier) {
        try {
            return supplier.get();
        } catch (Throwable throwable) {
            return throwable.getClass();
        }
    }

    private static Stream<Arguments> registries() {
        return Stream.of(
                Arguments.of("as wired at runtime", (Supplier<CriterionOperatorRegistry>) ContractDefinitionMatcherTest::registry),
                Arguments.of("with '=' re-registered", (Supplier<CriterionOperatorRegistry>) () -> {
                    var registry = registry();
                    registry.registerOperator("=", Object.class, (property, operandRight) ->
                            Objects.toString(property).equalsIgnoreCase(Objects.toString(operandRight)));
                    return registry;
                }),
                Arguments.of("with an extra property lookup", (Supplier<CriterionOperatorRegistry>) () -> {
                    var registry = registry();
                    registry.registerPropertyLookup((key, object) ->
                            "type".equals(key) && object instanceof Asset asset && "asset-2".equals(asset.getId()) ? "dataset" : null);
                    return registry;
                }),
                Arguments.of("without a property lookup", (Supplier<CriterionOperatorRegistry>) () -> new DelegatingRegistry(registry()))
        );
    }

    private static List<Criterion> criteriaOfAllKinds() {
        return List.of(
                new Criterion("type", "=", "dataset"),
                new Criterion("type", "!=", "dataset"),
                new Criterion("type", "in", List.of("dataset", "other")),
                new Criterion("type", "NOT IN", List.of("dataset")),
                new Criterion("type", "like", "data%"),
                new Criterion("type", "ilike", "DATA%"),
                new Criterion("tags", "contains", "a"),
                new Criterion("tags", "=", "a"),
                new Criterion("size", "<", 20),
                new Criterion("size", ">=", "10"),
                new Criterion("size", "=", 10),
                new Criterion("flag", "=", "true"),
                new Criterion("flag", "=", "yes"),
                new Criterion("day", "=", "MONDAY"),
                new Criterion("'dotted.key'", "=", "dotted"),
                new Criterion("nested.inner", "=", "x"),
                new Criterion("secret", "=", "s1"),
                new Criterion("id", "=", "asset-1"),
                new Criterion(EDC_NAMESPACE + "id", "in", List.of("asset-1", "asset-3")),
                new Criterion("participantContextId", "=", "participantContextId"),
                new Criterion("createdAt", ">", 0),
                new Criterion("missing", "=", "x"),
                new Criterion("missing", "!=", "x"),
                new Criterion("a.b", "=", "nested"),
                new Criterion("'a.b'", "=", "flat"),
                new Criterion("Type", "=", "upper"));
    }

    private static List<Asset> assetsOfAllKinds() {
        return List.of(
                Asset.Builder.newInstance().id("asset-1").participantContextId("participantContextId").createdAt(1)
                        .property("type", "dataset").property("size", 10).property("flag", true)
                        .property("tags", List.of("a", "b")).property("day", DayOfWeek.MONDAY)
                        .property("dotted.key", "dotted").property("nested", Map.of("inner", "x"))
                        .property("a.b", "flat").property("a", Map.of("b", "nested")).property("Type", "upper")
                        .privateProperty("secret", "s1")
                        .build(),
                Asset.Builder.newInstance().id("asset-2").participantContextId("other")
                        .property("type", "other").property("size", "10").property("flag", "true")
                        .property("tags", List.of()).property("day", "MONDAY")
                        .property("a.b", "nested").property("a", Map.of("b", "flat")).property("Type", "dataset")
                        .privateProperty("type", "private-type")
                        .build(),
                Asset.Builder.newInstance().id("asset-3").participantContextId("participantContextId")
                        .privateProperty("type", "dataset").privateProperty("tags", List.of("a"))
                        .build(),
                Asset.Builder.newInstance().id("asset-4").build(),
                // properties named like the id, selected through the index by their value if they shadowed the id
                Asset.Builder.newInstance().id("asset-5").participantContextId("participantContextId")
                        .property("id", "asset-1").privateProperty("id", "asset-3")
                        .build());
    }

    /**
     * A registry that only implements the abstract methods, so that it does not expose a property lookup.
     */
    private static class DelegatingRegistry implements CriterionOperatorRegistry {

        private final CriterionOperatorRegistry delegate;

        DelegatingRegistry(CriterionOperatorRegistry delegate) {
            this.delegate = delegate;
        }

        @Override
        public void registerOperator(String operator, Class<?> rightOperandType, OperatorPredicate predicate) {
            delegate.registerOperator(operator, rightOperandType, predicate);
        }

        @Override
        public void registerPropertyLookup(PropertyLookup propertyLookup) {
            delegate.registerPropertyLookup(propertyLookup);
        }

        @Override
        public <T> Predicate<T> toPredicate(Criterion criterion) {
            return delegate.toPredicate(criterion);
        }

        @Override
        public CriterionOperator get(String representation) {
            return delegate.get(representation);
        }
    }

    private static CriterionOperatorRegistry registry() {
        var registry = CriterionOperatorRegistryImpl.ofDefaults();
        registry.registerPropertyLookup(new AssetPropertyLookup(mock()));
        return registry;
    }

    private static ContractDefinition definition(String id, Criterion... selector) {
        return ContractDefinition.Builder.newInstance()
                .id(id)
                .participantContextId("participantContextId")
                .accessPolicyId("access")
                .contractPolicyId("contract")
                .assetsSelector(List.of(selector))
                .build();
    }

    private static Asset asset(String id) {
        return Asset.Builder.newInstance().id(id).property("type", "dataset").build();
    }
}
