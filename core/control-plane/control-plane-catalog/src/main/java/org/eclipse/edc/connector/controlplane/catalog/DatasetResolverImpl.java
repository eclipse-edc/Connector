/*
 *  Copyright (c) 2023 Bayerische Motoren Werke Aktiengesellschaft (BMW AG)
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

package org.eclipse.edc.connector.controlplane.catalog;

import org.eclipse.edc.connector.controlplane.asset.spi.domain.Asset;
import org.eclipse.edc.connector.controlplane.asset.spi.index.AssetIndex;
import org.eclipse.edc.connector.controlplane.catalog.spi.Catalog;
import org.eclipse.edc.connector.controlplane.catalog.spi.ContractDefinitionResolver;
import org.eclipse.edc.connector.controlplane.catalog.spi.DataService;
import org.eclipse.edc.connector.controlplane.catalog.spi.Dataset;
import org.eclipse.edc.connector.controlplane.catalog.spi.DatasetResolver;
import org.eclipse.edc.connector.controlplane.catalog.spi.DistributionResolver;
import org.eclipse.edc.connector.controlplane.contract.spi.ContractOfferId;
import org.eclipse.edc.connector.controlplane.contract.spi.types.offer.ContractDefinition;
import org.eclipse.edc.connector.controlplane.policy.spi.PolicyDefinition;
import org.eclipse.edc.connector.controlplane.policy.spi.store.PolicyDefinitionStore;
import org.eclipse.edc.participant.spi.ParticipantAgent;
import org.eclipse.edc.participantcontext.spi.types.ParticipantContext;
import org.eclipse.edc.policy.model.Policy;
import org.eclipse.edc.policy.model.PolicyType;
import org.eclipse.edc.spi.EdcException;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.query.Criterion;
import org.eclipse.edc.spi.query.CriterionOperatorRegistry;
import org.eclipse.edc.spi.query.QuerySpec;
import org.eclipse.edc.spi.query.SortOrder;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static java.util.stream.Collectors.toSet;
import static org.eclipse.edc.connector.controlplane.asset.spi.index.AssetIdCompatibility.ASSET_ID_FIELD;
import static org.eclipse.edc.jsonld.spi.PropertyAndTypeNames.DCAT_ENDPOINT_URL_ATTRIBUTE;
import static org.eclipse.edc.participantcontext.spi.types.ParticipantResource.filterByParticipantContextId;
import static org.eclipse.edc.spi.constants.CoreConstants.EDC_NAMESPACE;
import static org.eclipse.edc.spi.query.Criterion.criterion;

public class DatasetResolverImpl implements DatasetResolver {

    /**
     * How many assets are read with a single query.
     */
    static final int ASSET_CHUNK_SIZE = 1000;

    private final ContractDefinitionResolver contractDefinitionResolver;
    private final AssetIndex assetIndex;
    private final PolicyDefinitionStore policyDefinitionStore;
    private final DistributionResolver distributionResolver;
    private final CriterionOperatorRegistry criterionOperatorRegistry;
    private final Monitor monitor;

    public DatasetResolverImpl(ContractDefinitionResolver contractDefinitionResolver, AssetIndex assetIndex,
                               PolicyDefinitionStore policyDefinitionStore, DistributionResolver distributionResolver,
                               CriterionOperatorRegistry criterionOperatorRegistry, Monitor monitor) {
        this.contractDefinitionResolver = contractDefinitionResolver;
        this.assetIndex = assetIndex;
        this.policyDefinitionStore = policyDefinitionStore;
        this.distributionResolver = distributionResolver;
        this.criterionOperatorRegistry = criterionOperatorRegistry;
        this.monitor = monitor;
    }

    @Override
    @NotNull
    public Stream<Dataset> query(ParticipantContext participantContext, ParticipantAgent agent, QuerySpec querySpec, String protocol) {
        var resolved = contractDefinitionResolver.resolveFor(participantContext, agent);
        var contractDefinitions = resolved.contractDefinitions();
        if (contractDefinitions.isEmpty()) {
            return Stream.empty();
        }

        var matcher = new ContractDefinitionMatcher(contractDefinitions, criterionOperatorRegistry);
        var contractPolicies = new ContractPolicies(resolved.policies());
        // the datasets are only built for the requested page: the offers are enough to know which assets are part of it
        return assetsByAscendingId(participantContext.getId(), querySpec.getFilterExpression())
                .map(asset -> new AssetOffers(asset, offers(matcher.matching(asset), contractPolicies)))
                .filter(AssetOffers::hasOffers)
                .skip(querySpec.getOffset())
                .limit(querySpec.getLimit())
                .map(assetOffers -> toDataset(assetOffers, protocol));
    }

    @Override
    public Dataset getById(ParticipantContext participantContext, ParticipantAgent agent, String id, String protocol) {
        var resolved = contractDefinitionResolver.resolveFor(participantContext, agent);
        var contractDefinitions = resolved.contractDefinitions();
        if (contractDefinitions.isEmpty()) {
            return null;
        }

        var matcher = new ContractDefinitionMatcher(contractDefinitions, criterionOperatorRegistry);
        var contractPolicies = new ContractPolicies(resolved.policies());
        return Optional.of(id)
                .map(assetId -> assetIndex.findById(participantContext.getId(), assetId))
                .map(asset -> new AssetOffers(asset, offers(matcher.matching(asset), contractPolicies)))
                .filter(AssetOffers::hasOffers)
                .map(assetOffers -> toDataset(assetOffers, protocol))
                .orElse(null);
    }

    /**
     * The assets of the participant context that match the filter, by ascending id. They are read in chunks of
     * {@link #ASSET_CHUNK_SIZE}, each one starting after the last id of the previous one, so that every query has a
     * limit and the store can read them in id order from its index, and only the chunks that are consumed are read.
     */
    private Stream<Asset> assetsByAscendingId(String participantContextId, List<Criterion> filter) {
        return Stream.iterate(assetsAfter(participantContextId, filter, null),
                        chunk -> !chunk.isEmpty(),
                        chunk -> chunk.size() < ASSET_CHUNK_SIZE ? List.of() : nextChunk(participantContextId, filter, chunk))
                .flatMap(List::stream);
    }

    /**
     * The chunk after the given one. It must not contain any asset of the given one: an asset index that does not apply
     * the {@code id >} criterion or the sort by id would otherwise return the same assets again, forever.
     */
    private List<Asset> nextChunk(String participantContextId, List<Criterion> filter, List<Asset> previous) {
        var lastId = previous.get(previous.size() - 1).getId();
        var next = assetsAfter(participantContextId, filter, lastId);
        var previousIds = previous.stream().map(Asset::getId).collect(toSet());
        if (next.stream().map(Asset::getId).anyMatch(previousIds::contains)) {
            throw new EdcException(("The asset index returned assets that are not after the id '%s': it has to apply the " +
                    "'%s >' criterion and the sort by '%s' (see AssetIndex#queryAssets)").formatted(lastId, ASSET_ID_FIELD, ASSET_ID_FIELD));
        }
        return next;
    }

    private List<Asset> assetsAfter(String participantContextId, List<Criterion> filter, @Nullable String lastId) {
        var query = QuerySpec.Builder.newInstance()
                .offset(0).limit(ASSET_CHUNK_SIZE)
                .sortField(ASSET_ID_FIELD).sortOrder(SortOrder.ASC)
                .filter(filter)
                .filter(filterByParticipantContextId(participantContextId));
        if (lastId != null) {
            query.filter(criterion(ASSET_ID_FIELD, ">", lastId));
        }
        try (var assets = assetIndex.queryAssets(query.build())) {
            return assets.toList();
        }
    }

    private Dataset.Builder<?, ?> buildDataset(Asset asset) {
        if (!asset.isCatalog()) {
            return Dataset.Builder.newInstance();
        }

        var endpointUrl = asset.getPropertyAsString(DCAT_ENDPOINT_URL_ATTRIBUTE);
        if (endpointUrl == null) {
            monitor.warning("""
                    Asset %s has no 'endpointURL' property and the DataAddress baseUrl is used instead, please adapt it as the
                    DataAddress will be removed from Asset in the forthcoming versions"""
                    .formatted(asset.getId()));
            endpointUrl = asset.getDataAddress().getStringProperty(EDC_NAMESPACE + "baseUrl", null);
        }

        return Catalog.Builder.newInstance()
                .dataService(DataService.Builder.newInstance()
                        .id(Base64.getUrlEncoder().encodeToString(asset.getId().getBytes()))
                        .endpointDescription(asset.getDescription())
                        .endpointUrl(endpointUrl)
                        .build());
    }

    private List<Offer> offers(List<ContractDefinition> contractDefinitions, ContractPolicies contractPolicies) {
        var offers = new ArrayList<Offer>();
        for (var contractDefinition : contractDefinitions) {
            var policy = contractPolicies.of(contractDefinition);
            if (policy != null) {
                offers.add(new Offer(contractDefinition, policy));
            }
        }
        return offers;
    }

    /**
     * The contract policies of one request: the ones already loaded with the access policies, and the others as they are
     * looked up in the store. A policy that is not in the store is remembered as missing, so that it is looked up at most
     * once per request and not again for every asset its definitions select.
     */
    private class ContractPolicies {
        private final Map<String, Policy> policies;
        private final Set<String> missing = new HashSet<>();

        ContractPolicies(Map<String, Policy> policies) {
            this.policies = policies;
        }

        @Nullable
        Policy of(ContractDefinition contractDefinition) {
            var policyId = contractDefinition.getContractPolicyId();
            var policy = policies.get(policyId);
            if (policy != null || missing.contains(policyId)) {
                return policy;
            }

            policy = Optional.ofNullable(policyDefinitionStore.findById(contractDefinition.getParticipantContextId(), policyId))
                    .map(PolicyDefinition::getPolicy)
                    .orElse(null);
            if (policy == null) {
                missing.add(policyId);
            } else {
                policies.put(policyId, policy);
            }
            return policy;
        }
    }

    private Dataset toDataset(AssetOffers assetOffers, String protocol) {
        var asset = assetOffers.asset();
        var distributions = distributionResolver.getDistributions(protocol, asset);
        var datasetBuilder = buildDataset(asset)
                .id(asset.getId())
                .distributions(distributions)
                .properties(asset.getProperties());

        for (var offer : assetOffers.offers()) {
            var contractId = ContractOfferId.create(offer.contractDefinition().getId(), asset.getId());
            var offerPolicy = offer.policy().toBuilder().type(PolicyType.OFFER).build();
            datasetBuilder.offer(contractId.toString(), offerPolicy);
        }

        return datasetBuilder.build();
    }

    private record Offer(ContractDefinition contractDefinition, Policy policy) {
    }

    private record AssetOffers(Asset asset, List<Offer> offers) {
        boolean hasOffers() {
            return !offers.isEmpty();
        }
    }

}
