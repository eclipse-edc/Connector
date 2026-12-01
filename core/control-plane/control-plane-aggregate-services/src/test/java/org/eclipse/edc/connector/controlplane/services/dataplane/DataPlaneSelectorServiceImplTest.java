/*
 *  Copyright (c) 2026 Think-it GmbH
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Think-it GmbH - initial API and implementation
 *
 */

package org.eclipse.edc.connector.controlplane.services.dataplane;

import org.eclipse.edc.connector.controlplane.asset.spi.domain.DataplaneMetadata;
import org.eclipse.edc.connector.controlplane.dataplane.spi.DataPlaneSelectorService;
import org.eclipse.edc.connector.controlplane.dataplane.spi.instance.AuthorizationProfile;
import org.eclipse.edc.connector.controlplane.dataplane.spi.instance.DataPlaneInstance;
import org.eclipse.edc.connector.controlplane.dataplane.spi.store.DataPlaneInstanceStore;
import org.eclipse.edc.connector.controlplane.dataplane.spi.strategy.SelectionStrategy;
import org.eclipse.edc.connector.controlplane.dataplane.spi.strategy.SelectionStrategyRegistry;
import org.eclipse.edc.connector.controlplane.defaults.storage.dataplane.InMemoryDataPlaneInstanceStore;
import org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcess;
import org.eclipse.edc.query.CriterionOperatorRegistryImpl;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.result.ServiceFailure;
import org.eclipse.edc.spi.result.StoreResult;
import org.eclipse.edc.transaction.spi.NoopTransactionContext;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.eclipse.edc.connector.controlplane.dataplane.spi.instance.DataPlaneInstanceStates.REGISTERED;
import static org.eclipse.edc.connector.controlplane.dataplane.spi.instance.DataPlaneInstanceStates.UNREGISTERED;
import static org.eclipse.edc.junit.assertions.AbstractResultAssert.assertThat;
import static org.eclipse.edc.spi.result.ServiceFailure.Reason.BAD_REQUEST;
import static org.eclipse.edc.spi.result.ServiceFailure.Reason.NOT_FOUND;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class DataPlaneSelectorServiceImplTest {

    private final DataPlaneInstanceStore store = mock();
    private final SelectionStrategyRegistry selectionStrategyRegistry = mock();
    private final String configuredSelectionStrategy = "strategy";
    private final Monitor monitor = mock();
    private final DataPlaneSelectorService service = new DataPlaneSelectorServiceImpl(store, selectionStrategyRegistry, new NoopTransactionContext(), configuredSelectionStrategy, monitor);

    private DataPlaneInstance.Builder createInstanceBuilder(String id) {
        return DataPlaneInstance.Builder.newInstance()
                .id(id)
                .url("http://any");
    }

    @Nested
    class SelectFor {

        @Test
        void shouldUseConfiguredSelector() {
            var transferProcess = transferProcessBuilder().transferType("chosenTransferType").build();
            var instances = List.of(
                    createInstanceBuilder("ignoredInstance").allowedTransferType("anotherTransferType").state(REGISTERED.code()).build(),
                    createInstanceBuilder("expectedInstance").allowedTransferType("chosenTransferType").state(REGISTERED.code()).build()
            );
            when(store.query(any())).thenAnswer(i -> instances.stream());
            var strategy = testRandomSelectionStrategy();
            when(selectionStrategyRegistry.find(any())).thenReturn(strategy);

            var result = service.selectFor(transferProcess);

            assertThat(result).isSucceeded().extracting(DataPlaneInstance::getId).isEqualTo("expectedInstance");
            verify(selectionStrategyRegistry).find(configuredSelectionStrategy);
        }

        @Test
        void shouldFilterOutUnregisteredInstances() {
            var transferProcess = transferProcessBuilder().transferType("chosenTransferType").build();
            var registeredInstance = createInstanceBuilder("registered").state(REGISTERED.code())
                    .allowedSourceType("srcTestType").allowedTransferType("chosenTransferType").build();
            var unregisteredInstance = createInstanceBuilder("unregistered").state(UNREGISTERED.code())
                    .allowedSourceType("srcTestType").allowedTransferType("chosenTransferType").build();
            when(store.query(any())).thenReturn(Stream.of(unregisteredInstance, registeredInstance));
            var strategy = testRandomSelectionStrategy();
            when(selectionStrategyRegistry.find(any())).thenReturn(strategy);

            var result = service.selectFor(transferProcess);

            assertThat(result).isSucceeded().extracting(DataPlaneInstance::getId).isEqualTo("registered");
            verify(strategy).apply(List.of(registeredInstance));
        }

        @Test
        void shouldFilterInstancesWithLabels_whenLabelsAreDefined() {
            var transferProcess = transferProcessBuilder().transferType("chosenTransferType")
                    .dataplaneMetadata(DataplaneMetadata.Builder.newInstance().label("gold").label("blue").build())
                    .build();
            var ignoredInstance = createInstanceBuilder("ignoredInstance").state(REGISTERED.code()).allowedTransferType("chosenTransferType")
                    .label("blue").label("other-labels")
                    .build();
            var expectedInstance = createInstanceBuilder("expectedInstance").state(REGISTERED.code()).allowedTransferType("chosenTransferType")
                    .label("gold").label("blue").build();
            when(store.query(any())).thenReturn(Stream.of(ignoredInstance, expectedInstance));
            var strategy = testRandomSelectionStrategy();
            when(selectionStrategyRegistry.find(any())).thenReturn(strategy);

            var result = service.selectFor(transferProcess);

            assertThat(result).isSucceeded().extracting(DataPlaneInstance::getId).isEqualTo("expectedInstance");
            verify(strategy).apply(List.of(expectedInstance));
        }

        @Test
        void shouldConsiderAllInstancesOfTheParticipantContext_whenMoreThanTheDefaultQueryLimit() {
            var store = new InMemoryDataPlaneInstanceStore(CriterionOperatorRegistryImpl.ofDefaults());
            IntStream.range(0, 60).forEach(i -> store.save(createInstanceBuilder("instance-" + i).participantContextId("participantContextId")
                    .allowedTransferType("chosenTransferType").state(REGISTERED.code()).build()));
            var strategy = testRandomSelectionStrategy();
            when(selectionStrategyRegistry.find(any())).thenReturn(strategy);
            var service = new DataPlaneSelectorServiceImpl(store, selectionStrategyRegistry, new NoopTransactionContext(), configuredSelectionStrategy, monitor);
            var transferProcess = transferProcessBuilder().participantContextId("participantContextId").transferType("chosenTransferType").build();

            var result = service.selectFor(transferProcess);

            assertThat(result).isSucceeded();
            verify(strategy).apply(argThat(instances -> instances.size() == 60));
        }

        @Test
        void shouldReturnBadRequest_whenStrategyNotFound() {
            when(store.query(any())).thenReturn(Stream.empty());
            when(selectionStrategyRegistry.find(any())).thenReturn(null);

            var result = service.selectFor(transferProcessBuilder().build());

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(BAD_REQUEST);
        }

        @Test
        void shouldReturnNotFound_whenInstanceNotFound() {
            when(store.query(any())).thenReturn(Stream.empty());
            var strategy = testRandomSelectionStrategy();
            when(selectionStrategyRegistry.find(any())).thenReturn(strategy);

            var result = service.selectFor(transferProcessBuilder().build());

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(NOT_FOUND);
        }

        @Test
        void shouldReturnNotFound_whenStrategyReturnsNull() {
            var transferProcess = transferProcessBuilder().transferType("chosenTransferType").build();
            when(store.query(any())).thenReturn(Stream.empty());
            SelectionStrategy strategy = mock();
            when(strategy.apply(any())).thenReturn(null);
            when(selectionStrategyRegistry.find(any())).thenReturn(strategy);
            when(store.query(any())).thenReturn(Stream.of(createInstanceBuilder("expectedInstance").allowedTransferType("chosenTransferType").state(REGISTERED.code()).build()));

            var result = service.selectFor(transferProcess);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(NOT_FOUND);
        }

        private @NonNull SelectionStrategy testRandomSelectionStrategy() {
            SelectionStrategy selectionStrategy = mock();
            when(selectionStrategy.apply(any())).thenAnswer(it -> {
                List<DataPlaneInstance> filteredInstances = it.getArgument(0);
                return filteredInstances.stream().findAny().orElse(null);
            });
            return selectionStrategy;
        }

        private TransferProcess.Builder transferProcessBuilder() {
            return TransferProcess.Builder.newInstance().id(UUID.randomUUID().toString());
        }
    }

    @Nested
    class Delete {

        @Test
        void shouldDelete() {
            var instanceId = UUID.randomUUID().toString();
            var instance = createInstanceBuilder(instanceId).build();
            when(store.deleteById(any(), any())).thenReturn(StoreResult.success(instance));

            var result = service.delete("participantContextId", instanceId);

            assertThat(result).isSucceeded().isNull();
        }

        @Test
        void shouldReturnNotFound_whenInstanceIsNotFound() {
            var instanceId = UUID.randomUUID().toString();
            when(store.deleteById(any(), any())).thenReturn(StoreResult.notFound("not found"));

            var result = service.delete("participantContextId", instanceId);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(NOT_FOUND);
        }

    }

    @Nested
    class FindById {

        @Test
        void shouldReturnInstance() {
            var instance = createInstanceBuilder("instanceId").build();
            when(store.findById(any(), any())).thenReturn(instance);

            var result = service.findById("participantContextId", "instanceId");

            assertThat(result).isSucceeded().isSameAs(instance);
            verify(store).findById("participantContextId", "instanceId");
        }

        @Test
        void shouldFail_whenInstanceDoesNotExist() {
            when(store.findById(any(), any())).thenReturn(null);

            var result = service.findById("participantContextId", "any");

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(NOT_FOUND);
        }
    }

    @Nested
    class Register {
        @Test
        void shouldSaveRegisteredInstance() {
            when(store.save(any())).thenReturn(StoreResult.success());
            var instance = DataPlaneInstance.Builder.newInstance().url("http://any").build();

            var result = service.register(instance);

            assertThat(result).isSucceeded();
            verify(store).save(argThat(it -> it.getState() == REGISTERED.code()));
        }

        @Test
        void shouldFail_whenStoreFails() {
            when(store.save(any())).thenReturn(StoreResult.generalError("error"));
            var instance = DataPlaneInstance.Builder.newInstance().url("http://any").build();

            var result = service.register(instance);

            assertThat(result).isFailed();
        }

        @Test
        void shouldWarn_whenNoAuthorizationProfile() {
            when(store.save(any())).thenReturn(StoreResult.success());
            var instance = DataPlaneInstance.Builder.newInstance().url("http://any").build();

            service.register(instance);

            verify(monitor).warning(anyString());
        }

        @Test
        void shouldNotWarn_whenAuthorizationProfile() {
            when(store.save(any())).thenReturn(StoreResult.success());
            var instance = DataPlaneInstance.Builder.newInstance().url("http://any")
                    .authorizationProfile(new AuthorizationProfile("type", Map.of()))
                    .build();

            service.register(instance);

            verify(monitor, never()).warning(anyString());
        }
    }

    @Nested
    class Unregister {
        @Test
        void shouldUnregisterInstance() {
            var instance = DataPlaneInstance.Builder.newInstance().url("http://any").build();
            when(store.findById(any(), any())).thenReturn(instance);
            when(store.save(any())).thenReturn(StoreResult.success());

            var result = service.unregister("participantContextId", UUID.randomUUID().toString());

            assertThat(result).isSucceeded();
            verify(store).save(argThat(it -> it.getState() == UNREGISTERED.code()));
        }

        @Test
        void shouldFail_whenNotFound() {
            when(store.findById(any(), any())).thenReturn(null);

            var result = service.unregister("participantContextId", UUID.randomUUID().toString());

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(NOT_FOUND);
            verify(store, never()).save(any());
        }
    }
}
