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
import org.eclipse.edc.spi.query.Criterion;
import org.eclipse.edc.spi.query.QuerySpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ControlPlaneResourceChecksTest {

    private static final String PARTICIPANT_CONTEXT_ID = "participantContextId";

    private final AssetIndex assetIndex = mock();
    private final PolicyDefinitionStore policyDefinitionStore = mock();
    private final ContractDefinitionStore contractDefinitionStore = mock();
    private final ContractNegotiationStore contractNegotiationStore = mock();
    private final TransferProcessStore transferProcessStore = mock();
    private final PartnerStore partnerStore = mock();
    private final PartnerGroupStore partnerGroupStore = mock();
    private final DataPlaneInstanceStore dataPlaneInstanceStore = mock();

    @Test
    void checks_shouldCoverEveryKindOfData() {
        assertThat(checks().stream().map(ParticipantResourceCheck::resourceType)).containsExactly(
                "assets", "policydefinitions", "contractdefinitions", "contractnegotiations", "contractagreements",
                "transferprocesses", "partners", "partnergroups");
        assertThat(ControlPlaneResourceChecks.dataPlanesCheck(dataPlaneInstanceStore).resourceType()).isEqualTo("dataplanes");
    }

    @ParameterizedTest
    @ValueSource(strings = { "assets", "policydefinitions", "contractdefinitions", "contractnegotiations", "contractagreements",
            "transferprocesses", "partners", "partnergroups", "dataplanes" })
    void check_shouldQueryTheFirstResourceOfTheParticipantContext(String resourceType) {
        var check = check(resourceType);
        var closed = new AtomicBoolean();
        var captor = ArgumentCaptor.forClass(QuerySpec.class);
        stubQuery(resourceType, captor, () -> Stream.of(new Object()).onClose(() -> closed.set(true)));

        assertThat(check.hasResources(PARTICIPANT_CONTEXT_ID)).isTrue();

        assertThat(captor.getValue().getLimit()).isEqualTo(1);
        assertThat(captor.getValue().getFilterExpression())
                .containsExactly(new Criterion("participantContextId", "=", PARTICIPANT_CONTEXT_ID));
        if (!resourceType.startsWith("partner")) {
            assertThat(closed).describedAs("the stream of the store is closed").isTrue();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = { "assets", "policydefinitions", "contractdefinitions", "contractnegotiations", "contractagreements",
            "transferprocesses", "partners", "partnergroups", "dataplanes" })
    void check_shouldFindNoResource_whenTheStoreHasNone(String resourceType) {
        var check = check(resourceType);
        stubQuery(resourceType, ArgumentCaptor.forClass(QuerySpec.class), Stream::empty);

        assertThat(check.hasResources(PARTICIPANT_CONTEXT_ID)).isFalse();
    }

    private List<ParticipantResourceCheck> checks() {
        return ControlPlaneResourceChecks.checks(assetIndex, policyDefinitionStore, contractDefinitionStore,
                contractNegotiationStore, transferProcessStore, partnerStore, partnerGroupStore);
    }

    private ParticipantResourceCheck check(String resourceType) {
        return Stream.concat(checks().stream(), Stream.of(ControlPlaneResourceChecks.dataPlanesCheck(dataPlaneInstanceStore)))
                .filter(it -> it.resourceType().equals(resourceType))
                .findFirst()
                .orElseThrow();
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private void stubQuery(String resourceType, ArgumentCaptor<QuerySpec> captor, Supplier<Stream<Object>> result) {
        switch (resourceType) {
            case "assets" -> when(assetIndex.queryAssets(captor.capture())).thenAnswer(i -> result.get());
            case "policydefinitions" -> when(policyDefinitionStore.findAll(captor.capture())).thenAnswer(i -> result.get());
            case "contractdefinitions" -> when(contractDefinitionStore.findAll(captor.capture())).thenAnswer(i -> result.get());
            case "contractnegotiations" -> when(contractNegotiationStore.queryNegotiations(captor.capture())).thenAnswer(i -> result.get());
            case "contractagreements" -> when(contractNegotiationStore.queryAgreements(captor.capture())).thenAnswer(i -> result.get());
            case "transferprocesses" -> when(transferProcessStore.findAll(captor.capture())).thenAnswer(i -> result.get());
            case "partners" -> when(partnerStore.query(captor.capture())).thenAnswer(i -> (List) result.get().toList());
            case "partnergroups" -> when(partnerGroupStore.query(captor.capture())).thenAnswer(i -> (List) result.get().toList());
            case "dataplanes" -> when(dataPlaneInstanceStore.query(captor.capture())).thenAnswer(i -> result.get());
            default -> throw new IllegalArgumentException(resourceType);
        }
    }
}
