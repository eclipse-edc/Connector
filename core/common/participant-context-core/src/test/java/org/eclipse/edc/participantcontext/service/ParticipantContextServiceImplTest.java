/*
 *  Copyright (c) 2025 Metaform Systems, Inc.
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

package org.eclipse.edc.participantcontext.service;

import org.assertj.core.api.Assertions;
import org.eclipse.edc.participantcontext.spi.check.ParticipantResourceCheck;
import org.eclipse.edc.participantcontext.spi.check.ParticipantResourceCheckRegistry;
import org.eclipse.edc.participantcontext.spi.event.ParticipantContextDeleted;
import org.eclipse.edc.participantcontext.spi.store.ParticipantContextStore;
import org.eclipse.edc.participantcontext.spi.types.ParticipantContext;
import org.eclipse.edc.participantcontext.spi.types.ParticipantContextState;
import org.eclipse.edc.spi.event.EventRouter;
import org.eclipse.edc.spi.query.QuerySpec;
import org.eclipse.edc.spi.result.ServiceFailure;
import org.eclipse.edc.spi.result.StoreResult;
import org.eclipse.edc.transaction.spi.NoopTransactionContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;

import static org.eclipse.edc.junit.assertions.AbstractResultAssert.assertThat;
import static org.eclipse.edc.participantcontext.spi.types.ParticipantContextState.ACTIVATED;
import static org.eclipse.edc.participantcontext.spi.types.ParticipantContextState.DEACTIVATED;
import static org.eclipse.edc.spi.result.ServiceFailure.Reason.CONFLICT;
import static org.eclipse.edc.spi.result.ServiceFailure.Reason.NOT_FOUND;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ParticipantContextServiceImplTest {

    private final ParticipantContextStore participantContextStore = mock();
    private final ParticipantResourceCheckRegistry resourceCheckRegistry = new ParticipantResourceCheckRegistryImpl();
    private final EventRouter eventRouter = mock();
    private ParticipantContextServiceImpl participantContextService;

    @BeforeEach
    void setUp() {
        participantContextService = new ParticipantContextServiceImpl(participantContextStore, new NoopTransactionContext(),
                resourceCheckRegistry, true, eventRouter);
    }

    @Test
    void createParticipantContextParticipantContext_storageFails() {
        when(participantContextStore.create(any())).thenReturn(StoreResult.duplicateKeys("foobar"));

        var ctx = createParticipantContextContext();
        assertThat(participantContextService.createParticipantContext(ctx))
                .isFailed();

        verify(participantContextStore).create(any());
    }

    @Test
    void createParticipantContextParticipantContext_whenExists() {
        when(participantContextStore.create(any())).thenReturn(StoreResult.alreadyExists("test-failure"));

        var ctx = createParticipantContextContext();
        assertThat(participantContextService.createParticipantContext(ctx))
                .isFailed()
                .satisfies(f -> Assertions.assertThat(f.getReason()).isEqualTo(ServiceFailure.Reason.CONFLICT));
        verify(participantContextStore).create(any());

    }

    @Test
    void getParticipantContext() {
        var ctx = createParticipantContextContext();
        when(participantContextStore.findById(any())).thenReturn(StoreResult.success(ctx));

        assertThat(participantContextService.getParticipantContext("test-id"))
                .isSucceeded()
                .usingRecursiveComparison()
                .isEqualTo(ctx);

        verify(participantContextStore).findById(anyString());
    }

    @Test
    void getParticipantContext_whenNotExists() {
        when(participantContextStore.findById(anyString())).thenReturn(StoreResult.notFound("foo"));
        assertThat(participantContextService.getParticipantContext("test-id"))
                .isFailed()
                .satisfies(f -> {
                    Assertions.assertThat(f.getReason()).isEqualTo(ServiceFailure.Reason.NOT_FOUND);
                    Assertions.assertThat(f.getFailureDetail()).isEqualTo("foo");
                });

        verify(participantContextStore).findById(anyString());
    }

    @Test
    void getParticipantContext_whenStorageFails() {
        when(participantContextStore.findById(anyString())).thenReturn(StoreResult.notFound("foo bar"));
        assertThat(participantContextService.getParticipantContext("test-id"))
                .isFailed()
                .satisfies(f -> {
                    Assertions.assertThat(f.getReason()).isEqualTo(ServiceFailure.Reason.NOT_FOUND);
                    Assertions.assertThat(f.getFailureDetail()).isEqualTo("foo bar");
                });

        verify(participantContextStore).findById(anyString());
    }

    @Nested
    class Delete {

        @ParameterizedTest
        @EnumSource(ParticipantContextState.class)
        void shouldDelete_whenNoDataIsLeft(ParticipantContextState state) {
            var stored = createParticipantContextContext().toBuilder().state(state).build();
            when(participantContextStore.findByIdForUpdate(stored.getId())).thenReturn(StoreResult.success(stored));
            when(participantContextStore.deleteById(stored.getId())).thenReturn(StoreResult.success());
            resourceCheckRegistry.register(ParticipantResourceCheck.of("assets", id -> false));

            assertThat(participantContextService.deleteParticipantContext(stored.getId())).isSucceeded();

            verify(participantContextStore).deleteById(stored.getId());
            verify(eventRouter).publish(argThat((ParticipantContextDeleted event) -> stored.getId().equals(event.getParticipantContextId())));
        }

        @Test
        void shouldFail_whenNotExists() {
            when(participantContextStore.findByIdForUpdate(anyString())).thenReturn(StoreResult.notFound("foo bar"));

            assertThat(participantContextService.deleteParticipantContext("test-id"))
                    .isFailed()
                    .satisfies(f -> {
                        Assertions.assertThat(f.getReason()).isEqualTo(NOT_FOUND);
                        Assertions.assertThat(f.getFailureDetail()).isEqualTo("foo bar");
                    });

            verify(participantContextStore, never()).deleteById(any());
            verifyNoInteractions(eventRouter);
        }

        @Test
        void shouldFail_whenDataIsLeft() {
            var stored = createParticipantContextContext().toBuilder().state(ACTIVATED).build();
            when(participantContextStore.findByIdForUpdate(stored.getId())).thenReturn(StoreResult.success(stored));
            resourceCheckRegistry.register(ParticipantResourceCheck.of("config", stored.getId()::equals));
            resourceCheckRegistry.register(ParticipantResourceCheck.of("assets", id -> false));
            resourceCheckRegistry.register(ParticipantResourceCheck.of("contractagreements", stored.getId()::equals));

            assertThat(participantContextService.deleteParticipantContext(stored.getId()))
                    .isFailed()
                    .satisfies(f -> {
                        Assertions.assertThat(f.getReason()).isEqualTo(CONFLICT);
                        Assertions.assertThat(f.getFailureDetail()).endsWith(": config, contractagreements");
                    });

            verify(participantContextStore, never()).deleteById(any());
            verifyNoInteractions(eventRouter);
        }

        @Test
        void shouldDeleteWithDataLeft_whenChecksAreDisabled() {
            var service = new ParticipantContextServiceImpl(participantContextStore, new NoopTransactionContext(),
                    resourceCheckRegistry, false, eventRouter);
            var stored = createParticipantContextContext().toBuilder().state(ACTIVATED).build();
            when(participantContextStore.findByIdForUpdate(stored.getId())).thenReturn(StoreResult.success(stored));
            when(participantContextStore.deleteById(stored.getId())).thenReturn(StoreResult.success());
            resourceCheckRegistry.register(ParticipantResourceCheck.of("assets", id -> true));

            assertThat(service.deleteParticipantContext(stored.getId())).isSucceeded();

            verify(participantContextStore).deleteById(stored.getId());
            verify(eventRouter).publish(any(ParticipantContextDeleted.class));
        }

        @Test
        void shouldNotPublishTheEvent_whenTheStoreFails() {
            var stored = createParticipantContextContext().toBuilder().state(DEACTIVATED).build();
            when(participantContextStore.findByIdForUpdate(stored.getId())).thenReturn(StoreResult.success(stored));
            when(participantContextStore.deleteById(stored.getId())).thenReturn(StoreResult.notFound("foo bar"));

            assertThat(participantContextService.deleteParticipantContext(stored.getId())).isFailed()
                    .satisfies(f -> Assertions.assertThat(f.getReason()).isEqualTo(NOT_FOUND));

            verifyNoInteractions(eventRouter);
        }
    }

    @Test
    void update() {
        var context = createParticipantContextContext();
        when(participantContextStore.findById(context.getId())).thenReturn(StoreResult.success(context));
        when(participantContextStore.update(any())).thenReturn(StoreResult.success());
        assertThat(participantContextService.updateParticipantContext(context)).isSucceeded();

        verify(participantContextStore).update(any());
    }

    @Test
    void update_shouldKeepStoredState() {
        var stored = createParticipantContextContext().toBuilder().state(DEACTIVATED).build();
        when(participantContextStore.findById(stored.getId())).thenReturn(StoreResult.success(stored));
        when(participantContextStore.update(any())).thenReturn(StoreResult.success());

        var result = participantContextService.updateParticipantContext(createParticipantContextContext().toBuilder().property("key", "value").build());

        assertThat(result).isSucceeded();
        verify(participantContextStore).update(argThat(it -> it.getStateAsEnum() == DEACTIVATED && "value".equals(it.getProperties().get("key"))));
    }

    @Test
    void update_whenNotExists() {
        var context = createParticipantContextContext();
        when(participantContextStore.findById(context.getId())).thenReturn(StoreResult.notFound("not found"));

        assertThat(participantContextService.updateParticipantContext(context)).isFailed()
                .satisfies(f -> Assertions.assertThat(f.getReason()).isEqualTo(NOT_FOUND));

        verify(participantContextStore, never()).update(any());
    }

    @Test
    void update_whenStoreUpdateFails() {
        var context = createParticipantContextContext();
        when(participantContextStore.findById(context.getId())).thenReturn(StoreResult.success(context));
        when(participantContextStore.update(any())).thenReturn(StoreResult.alreadyExists("test-msg"));

        assertThat(participantContextService.updateParticipantContext(context)).isFailed()
                .detail().isEqualTo("test-msg");

        verify(participantContextStore).update(any());
    }

    @Test
    void activate() {
        var stored = createParticipantContextContext();
        when(participantContextStore.findById(stored.getId())).thenReturn(StoreResult.success(stored));
        when(participantContextStore.update(any())).thenReturn(StoreResult.success());

        assertThat(participantContextService.activateParticipantContext(stored.getId())).isSucceeded();

        verify(participantContextStore).update(argThat(it -> it.getStateAsEnum() == ACTIVATED && it.getIdentity().equals(stored.getIdentity())));
    }

    @Test
    void deactivate() {
        var stored = createParticipantContextContext();
        when(participantContextStore.findById(stored.getId())).thenReturn(StoreResult.success(stored));
        when(participantContextStore.update(any())).thenReturn(StoreResult.success());

        assertThat(participantContextService.deactivateParticipantContext(stored.getId())).isSucceeded();

        verify(participantContextStore).update(argThat(it -> it.getStateAsEnum() == DEACTIVATED));
    }

    @Test
    void deactivate_whenNotExists() {
        when(participantContextStore.findById(any())).thenReturn(StoreResult.notFound("not found"));

        assertThat(participantContextService.deactivateParticipantContext("unknown")).isFailed()
                .satisfies(f -> Assertions.assertThat(f.getReason()).isEqualTo(NOT_FOUND));

        verify(participantContextStore, never()).update(any());
    }

    @Test
    void query() {
        when(participantContextStore.query(any())).thenReturn(StoreResult.success(List.of(
                createParticipantContextContext(),
                createParticipantContextContext(),
                createParticipantContextContext())));

        assertThat(participantContextService.search(QuerySpec.none()))
                .isSucceeded()
                .satisfies(res -> Assertions.assertThat(res).hasSize(3));

        verify(participantContextStore).query(any());
    }

    private ParticipantContext createParticipantContextContext() {
        return ParticipantContext.Builder.newInstance().id("test-id").identity("test-id").build();
    }

}
