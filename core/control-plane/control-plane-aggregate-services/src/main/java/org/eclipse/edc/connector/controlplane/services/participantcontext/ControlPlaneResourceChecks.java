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

package org.eclipse.edc.connector.controlplane.services.participantcontext;

import org.eclipse.edc.connector.controlplane.asset.spi.index.AssetIndex;
import org.eclipse.edc.connector.controlplane.contract.spi.negotiation.store.ContractNegotiationStore;
import org.eclipse.edc.connector.controlplane.contract.spi.offer.store.ContractDefinitionStore;
import org.eclipse.edc.connector.controlplane.dataplane.spi.store.DataPlaneInstanceStore;
import org.eclipse.edc.connector.controlplane.partner.spi.store.PartnerGroupStore;
import org.eclipse.edc.connector.controlplane.partner.spi.store.PartnerStore;
import org.eclipse.edc.connector.controlplane.policy.spi.store.PolicyDefinitionStore;
import org.eclipse.edc.connector.controlplane.transfer.spi.store.TransferProcessStore;
import org.eclipse.edc.participantcontext.spi.check.ParticipantResourceCheck;
import org.eclipse.edc.participantcontext.spi.types.ParticipantResource;
import org.eclipse.edc.spi.query.QuerySpec;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * The {@link ParticipantResourceCheck}s of the data that the control plane stores per participant context. The
 * resource types are named after the paths of the Management API.
 */
public final class ControlPlaneResourceChecks {

    public static final String ASSETS = "assets";
    public static final String POLICY_DEFINITIONS = "policydefinitions";
    public static final String CONTRACT_DEFINITIONS = "contractdefinitions";
    public static final String CONTRACT_NEGOTIATIONS = "contractnegotiations";
    public static final String CONTRACT_AGREEMENTS = "contractagreements";
    public static final String TRANSFER_PROCESSES = "transferprocesses";
    public static final String PARTNERS = "partners";
    public static final String PARTNER_GROUPS = "partnergroups";
    public static final String DATA_PLANES = "dataplanes";

    private ControlPlaneResourceChecks() {
    }

    public static List<ParticipantResourceCheck> checks(AssetIndex assetIndex, PolicyDefinitionStore policyDefinitionStore,
                                                        ContractDefinitionStore contractDefinitionStore,
                                                        ContractNegotiationStore contractNegotiationStore,
                                                        TransferProcessStore transferProcessStore, PartnerStore partnerStore,
                                                        PartnerGroupStore partnerGroupStore) {
        return List.of(
                streamCheck(ASSETS, assetIndex::queryAssets),
                streamCheck(POLICY_DEFINITIONS, policyDefinitionStore::findAll),
                streamCheck(CONTRACT_DEFINITIONS, contractDefinitionStore::findAll),
                streamCheck(CONTRACT_NEGOTIATIONS, contractNegotiationStore::queryNegotiations),
                // agreements have their own participant context id, and outlive the deletion of their negotiation
                streamCheck(CONTRACT_AGREEMENTS, contractNegotiationStore::queryAgreements),
                streamCheck(TRANSFER_PROCESSES, transferProcessStore::findAll),
                listCheck(PARTNERS, partnerStore::query),
                listCheck(PARTNER_GROUPS, partnerGroupStore::query)
        );
    }

    public static ParticipantResourceCheck dataPlanesCheck(DataPlaneInstanceStore dataPlaneInstanceStore) {
        return streamCheck(DATA_PLANES, dataPlaneInstanceStore::query);
    }

    private static ParticipantResourceCheck streamCheck(String resourceType, Function<QuerySpec, Stream<?>> query) {
        return ParticipantResourceCheck.of(resourceType, participantContextId -> {
            // SQL stores keep the connection open until the stream is closed
            try (var resources = query.apply(firstOf(participantContextId))) {
                return resources.findAny().isPresent();
            }
        });
    }

    private static ParticipantResourceCheck listCheck(String resourceType, Function<QuerySpec, List<?>> query) {
        return ParticipantResourceCheck.of(resourceType, participantContextId -> !query.apply(firstOf(participantContextId)).isEmpty());
    }

    private static QuerySpec firstOf(String participantContextId) {
        return ParticipantResource.queryByParticipantContextId(participantContextId).limit(1).build();
    }
}
