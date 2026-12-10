/*
 *  Copyright (c) 2022 Microsoft Corporation
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Microsoft Corporation - initial API and implementation
 *       Fraunhofer-Gesellschaft zur Förderung der angewandten Forschung e.V. - initiate provider process
 *       Schaeffler AG - GetDspRequest refactor
 *
 */

package org.eclipse.edc.connector.controlplane.services.transferprocess;

import org.eclipse.edc.connector.controlplane.contract.spi.negotiation.store.ContractNegotiationStore;
import org.eclipse.edc.connector.controlplane.contract.spi.types.agreement.ContractAgreement;
import org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiation;
import org.eclipse.edc.connector.controlplane.contract.spi.validation.ContractValidationService;
import org.eclipse.edc.connector.controlplane.defaults.storage.contractnegotiation.InMemoryContractNegotiationStore;
import org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolTokenValidator;
import org.eclipse.edc.connector.controlplane.services.spi.transferprocess.TransferProcessProtocolService;
import org.eclipse.edc.connector.controlplane.transfer.observe.TransferProcessObservableImpl;
import org.eclipse.edc.connector.controlplane.transfer.spi.flow.DataFlowController;
import org.eclipse.edc.connector.controlplane.transfer.spi.observe.TransferProcessListener;
import org.eclipse.edc.connector.controlplane.transfer.spi.store.TransferProcessStore;
import org.eclipse.edc.connector.controlplane.transfer.spi.types.DataAddressStore;
import org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcess;
import org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcessStates;
import org.eclipse.edc.connector.controlplane.transfer.spi.types.protocol.TransferCompletionMessage;
import org.eclipse.edc.connector.controlplane.transfer.spi.types.protocol.TransferProcessRequestMessage;
import org.eclipse.edc.connector.controlplane.transfer.spi.types.protocol.TransferRemoteMessage;
import org.eclipse.edc.connector.controlplane.transfer.spi.types.protocol.TransferRequestMessage;
import org.eclipse.edc.connector.controlplane.transfer.spi.types.protocol.TransferStartMessage;
import org.eclipse.edc.connector.controlplane.transfer.spi.types.protocol.TransferSuspensionMessage;
import org.eclipse.edc.connector.controlplane.transfer.spi.types.protocol.TransferTerminationMessage;
import org.eclipse.edc.controlplane.DataAddress;
import org.eclipse.edc.controlplane.ProcessRemoteMessage;
import org.eclipse.edc.controlplane.ProtocolRemoteMessage;
import org.eclipse.edc.participant.spi.ParticipantAgent;
import org.eclipse.edc.participantcontext.spi.identity.ParticipantIdentityResolver;
import org.eclipse.edc.participantcontext.spi.types.ParticipantContext;
import org.eclipse.edc.policy.model.Policy;
import org.eclipse.edc.query.CriterionOperatorRegistryImpl;
import org.eclipse.edc.spi.iam.TokenRepresentation;
import org.eclipse.edc.spi.query.QuerySpec;
import org.eclipse.edc.spi.result.Result;
import org.eclipse.edc.spi.result.ServiceFailure;
import org.eclipse.edc.spi.result.ServiceResult;
import org.eclipse.edc.spi.result.StoreResult;
import org.eclipse.edc.store.ReflectionBasedQueryResolver;
import org.eclipse.edc.transaction.spi.NoopTransactionContext;
import org.eclipse.edc.transaction.spi.TransactionContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.ArgumentsProvider;
import org.junit.jupiter.params.provider.ArgumentsSource;
import org.junit.jupiter.params.support.ParameterDeclarations;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

import static java.util.Collections.emptyMap;
import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcess.Type.CONSUMER;
import static org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcess.Type.PROVIDER;
import static org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcessStates.COMPLETED;
import static org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcessStates.COMPLETING_REQUESTED;
import static org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcessStates.INITIAL;
import static org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcessStates.REQUESTED;
import static org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcessStates.REQUESTING;
import static org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcessStates.RESUMED;
import static org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcessStates.RESUMING;
import static org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcessStates.STARTED;
import static org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcessStates.STARTING;
import static org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcessStates.STARTUP_REQUESTED;
import static org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcessStates.SUSPENDED;
import static org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcessStates.SUSPENDING_REQUESTED;
import static org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcessStates.TERMINATED;
import static org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcessStates.TERMINATING;
import static org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcessStates.TERMINATING_REQUESTED;
import static org.eclipse.edc.junit.assertions.AbstractResultAssert.assertThat;
import static org.eclipse.edc.participantcontext.spi.types.ParticipantResource.filterByParticipantContextId;
import static org.eclipse.edc.spi.query.Criterion.criterion;
import static org.eclipse.edc.spi.result.ServiceFailure.Reason.BAD_REQUEST;
import static org.eclipse.edc.spi.result.ServiceFailure.Reason.NOT_FOUND;
import static org.eclipse.edc.spi.result.ServiceFailure.Reason.UNAVAILABLE;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class TransferProcessProtocolServiceImplTest {

    private final TransferProcessStore store = mock();
    private final TransactionContext transactionContext = spy(new NoopTransactionContext());
    private final ContractNegotiationStore negotiationStore = mock();
    private final ContractValidationService validationService = mock();
    private final TransferProcessListener listener = mock();
    private final ProtocolTokenValidator protocolTokenValidator = mock();
    private final DataAddressStore dataAddressStore = mock();
    private final DataFlowController dataFlowController = mock();
    private final TransferProcessProviderFactory transferProcessProviderFactory = mock();
    private final ParticipantIdentityResolver identityResolver = mock();
    private final ParticipantContext participantContext = ParticipantContext.Builder.newInstance()
            .id("participantContextId")
            .identity("participantId")
            .build();
    private TransferProcessProtocolService service;

    @BeforeEach
    void setUp() {
        var observable = new TransferProcessObservableImpl();
        observable.registerListener(listener);
        service = new TransferProcessProtocolServiceImpl(store, transactionContext, negotiationStore, validationService,
                protocolTokenValidator, observable, mock(), dataFlowController,
                dataAddressStore, transferProcessProviderFactory, identityResolver);
        when(store.save(any())).thenReturn(StoreResult.success());
        when(identityResolver.getParticipantId(any(), any())).thenReturn("participantId");
    }

    @Test
    void notifyStarted_shouldReturnNotFound_whenAgreementBelongsToAnotherParticipantContext() {
        var processId = "transferProcessId";
        var transferProcess = transferProcessBuilder().id(processId).state(REQUESTED.code()).participantContextId("participantContextId").build();
        var message = TransferStartMessage.Builder.newInstance().protocol("protocol").counterPartyAddress("http://any").processId(processId).build();
        when(store.findById(processId)).thenReturn(transferProcess);
        when(negotiationStore.findContractAgreement(any())).thenReturn(contractAgreement());
        when(negotiationStore.findContractAgreement("participantContextId", transferProcess.getContractId())).thenReturn(null);

        var result = service.notifyStarted(participantContext, message, tokenRepresentation());

        assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(NOT_FOUND);
        verify(negotiationStore).findContractAgreement("participantContextId", transferProcess.getContractId());
        verify(store, never()).findByIdAndLease(any());
        verifyNoInteractions(protocolTokenValidator);
    }

    @Test
    void findById_shouldReturnTransferProcess_whenValidCounterParty() {
        var participantAgent = participantAgent();
        var tokenRepresentation = tokenRepresentation();
        var processId = "transferProcessId";
        var transferProcess = transferProcess(INITIAL, processId);
        var agreement = contractAgreement();

        when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), any())).thenReturn(ServiceResult.success(participantAgent));
        when(store.findById(processId)).thenReturn(transferProcess);
        when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(agreement);
        when(validationService.validateRequest(participantAgent, agreement)).thenReturn(Result.success());

        var message = TransferProcessRequestMessage.Builder.newInstance().transferProcessId(processId).protocol("protocol").build();

        var result = service.findById(participantContext, message, tokenRepresentation);

        assertThat(result)
                .isSucceeded()
                .isEqualTo(transferProcess);
    }

    @Test
    void findById_shouldReturnNotFound_whenNegotiationNotFound() {
        var participantAgent = participantAgent();
        var tokenRepresentation = tokenRepresentation();

        when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), any())).thenReturn(ServiceResult.success(participantAgent));
        when(store.findById(any())).thenReturn(null);

        var message = TransferProcessRequestMessage.Builder.newInstance().transferProcessId("invalidId").protocol("protocol").build();

        var result = service.findById(participantContext, message, tokenRepresentation);

        assertThat(result)
                .isFailed()
                .extracting(ServiceFailure::getReason)
                .isEqualTo(NOT_FOUND);
    }

    @Test
    void findById_shouldReturnBadRequest_whenCounterPartyUnauthorized() {
        var processId = "transferProcessId";
        var transferProcess = transferProcess(INITIAL, processId);
        var participantAgent = participantAgent();
        var tokenRepresentation = tokenRepresentation();
        var agreement = contractAgreement();

        when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), any())).thenReturn(ServiceResult.success(participantAgent));
        when(store.findById(processId)).thenReturn(transferProcess);
        when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(agreement);
        when(validationService.validateRequest(participantAgent, agreement)).thenReturn(Result.failure("error"));

        var message = TransferProcessRequestMessage.Builder.newInstance().transferProcessId(processId).protocol("protocol").build();

        var result = service.findById(participantContext, message, tokenRepresentation);

        assertThat(result)
                .isFailed()
                .extracting(ServiceFailure::getReason)
                .isEqualTo(BAD_REQUEST);
    }

    @ParameterizedTest
    @ArgumentsSource(NotifyArguments.class)
    <M extends ProtocolRemoteMessage> void notify_shouldFail_whenTransferProcessNotFound(MethodCall<M> methodCall, M message) {
        var participantAgent = participantAgent();
        var tokenRepresentation = tokenRepresentation();

        when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), eq(message))).thenReturn(ServiceResult.success(participantAgent));
        when(store.findByIdAndLease(any())).thenReturn(StoreResult.notFound("not found"));

        var result = methodCall.call(service, participantContext, message, tokenRepresentation);

        assertThat(result).matches(ServiceResult::failed);
        verify(store, never()).save(any());
        verify(transactionContext, atLeastOnce()).execute(any(TransactionContext.ResultTransactionBlock.class));
    }

    @ParameterizedTest
    @ArgumentsSource(NotifyArguments.class)
    <M extends ProtocolRemoteMessage> void notify_shouldFail_whenTokenValidationFails(MethodCall<M> methodCall, M message) {
        var tokenRepresentation = tokenRepresentation();

        when(store.findById(any())).thenReturn(transferProcessBuilder().build());
        when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(transferProcessBuilder().build()));
        when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(contractAgreement());
        when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.unauthorized("unauthorized"));

        var result = methodCall.call(service, participantContext, message, tokenRepresentation);

        assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(NOT_FOUND);
        verify(store, never()).findByIdAndLease(any());
        verify(store, never()).save(any());
        verifyNoInteractions(listener);
    }

    @ParameterizedTest
    @ArgumentsSource(NotifyArguments.class)
    <M extends ProtocolRemoteMessage> void notify_shouldReturnUnavailable_whenTokenValidationIsUnavailable(MethodCall<M> methodCall, M message) {
        var tokenRepresentation = tokenRepresentation();

        when(store.findById(any())).thenReturn(transferProcessBuilder().build());
        when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(contractAgreement());
        when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.unavailable("unavailable"));

        var result = methodCall.call(service, participantContext, message, tokenRepresentation);

        assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(UNAVAILABLE);
        verify(store, never()).findByIdAndLease(any());
        verifyNoInteractions(listener);
    }

    @ParameterizedTest
    @ArgumentsSource(NotifyArguments.class)
    <M extends ProtocolRemoteMessage> void notify_shouldReturnUnavailable_whenTransferProcessIsLeased(MethodCall<M> methodCall, M message) {
        var tokenRepresentation = tokenRepresentation();

        when(store.findById(any())).thenReturn(transferProcessBuilder().build());
        when(store.findByIdAndLease(any())).thenReturn(StoreResult.alreadyLeased("leased"));
        when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(contractAgreement());
        when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent()));
        when(validationService.validateRequest(any(ParticipantAgent.class), any(ContractAgreement.class))).thenReturn(Result.success());

        var result = methodCall.call(service, participantContext, message, tokenRepresentation);

        assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(UNAVAILABLE);
        verify(store, never()).save(any());
        verify(store, never()).breakLease(any());
        verifyNoInteractions(listener);
    }

    @ParameterizedTest
    @ArgumentsSource(NotifyArguments.class)
    <M extends ProtocolRemoteMessage> void notify_shouldVerifyTokenOutsideTransaction(MethodCall<M> methodCall, M message) {
        var tokenRepresentation = tokenRepresentation();
        var inTransaction = trackTransaction();
        var verifiedInTransaction = new ArrayList<Boolean>();
        when(store.findById(any())).thenReturn(transferProcessBuilder().build());
        when(store.findByIdAndLease(any())).thenReturn(StoreResult.alreadyLeased("leased"));
        when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(contractAgreement());
        when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenAnswer(i -> {
            verifiedInTransaction.add(inTransaction.get());
            return ServiceResult.success(participantAgent());
        });
        when(validationService.validateRequest(any(ParticipantAgent.class), any(ContractAgreement.class))).thenReturn(Result.success());

        methodCall.call(service, participantContext, message, tokenRepresentation);

        assertThat(verifiedInTransaction).containsExactly(false);
        verify(store).findByIdAndLease(any());
    }

    /**
     * Makes the transaction context track whether a transaction block is running.
     */
    private AtomicBoolean trackTransaction() {
        var inTransaction = new AtomicBoolean();
        doAnswer(invocation -> {
            inTransaction.set(true);
            try {
                return invocation.getArgument(0, TransactionContext.ResultTransactionBlock.class).execute();
            } finally {
                inTransaction.set(false);
            }
        }).when(transactionContext).execute(any(TransactionContext.ResultTransactionBlock.class));
        return inTransaction;
    }

    private TransferProcess transferProcess(TransferProcessStates state, String id) {
        return transferProcessBuilder()
                .id(id)
                .state(state.code())
                .build();
    }

    private TransferProcess.Builder transferProcessBuilder() {
        return TransferProcess.Builder.newInstance()
                .contractId("contractId")
                .participantContextId(participantContext.getId());
    }

    private ParticipantAgent participantAgent() {
        return new ParticipantAgent("identity", emptyMap(), emptyMap());
    }

    private TokenRepresentation tokenRepresentation() {
        return TokenRepresentation.Builder.newInstance()
                .token(UUID.randomUUID().toString())
                .build();
    }

    private ContractAgreement contractAgreement() {
        return contractAgreementBuilder().build();
    }

    private ContractAgreement.Builder contractAgreementBuilder() {
        return ContractAgreement.Builder.newInstance()
                .id("agreementId")
                .providerId("provider")
                .consumerId("consumer")
                .assetId("assetId")
                .policy(Policy.Builder.newInstance().build())
                .participantContextId(participantContext.getId());
    }

    @FunctionalInterface
    private interface MethodCall<M extends ProtocolRemoteMessage> {
        ServiceResult<?> call(TransferProcessProtocolService service, ParticipantContext participantContext, M message, TokenRepresentation token);
    }

    private static class NotifyArguments implements ArgumentsProvider {

        @Override
        public Stream<? extends Arguments> provideArguments(ParameterDeclarations parameters, ExtensionContext context) {
            MethodCall<TransferStartMessage> started = TransferProcessProtocolService::notifyStarted;
            MethodCall<TransferCompletionMessage> completed = TransferProcessProtocolService::notifyCompleted;
            MethodCall<TransferSuspensionMessage> suspended = TransferProcessProtocolService::notifySuspended;
            MethodCall<TransferTerminationMessage> terminated = TransferProcessProtocolService::notifyTerminated;
            var dataAddress = DataAddress.Builder.newInstance().type("any").build();
            return Stream.of(
                    arguments(started,
                            build(TransferStartMessage.Builder.newInstance()),
                            CONSUMER, REQUESTED
                    ),
                    arguments(started,
                            build(TransferStartMessage.Builder.newInstance()),
                            CONSUMER, SUSPENDED
                    ),
                    arguments(started,
                            build(TransferStartMessage.Builder.newInstance()),
                            PROVIDER, SUSPENDED
                    ),
                    arguments(started,
                            build(TransferStartMessage.Builder.newInstance().dataAddress(dataAddress)),
                            CONSUMER, RESUMED
                    ),
                    arguments(started,
                            build(TransferStartMessage.Builder.newInstance().dataAddress(dataAddress)),
                            PROVIDER, RESUMED
                    ),
                    arguments(completed,
                            build(TransferCompletionMessage.Builder.newInstance()),
                            CONSUMER, STARTED
                    ),
                    arguments(suspended,
                            build(TransferSuspensionMessage.Builder.newInstance().code("TestCode").reason("TestReason")),
                            PROVIDER, STARTED
                    ),
                    arguments(terminated,
                            build(TransferTerminationMessage.Builder.newInstance().code("TestCode").reason("TestReason")),
                            PROVIDER, STARTED
                    )
            );
        }

        private <M extends TransferRemoteMessage> M build(TransferRemoteMessage.Builder<M, ?> builder) {
            return builder.protocol("protocol").counterPartyAddress("http://any").processId("correlationId").build();
        }
    }

    @Nested
    class NotifyRequested {

        @Test
        void shouldLookUpOnlyAgreementsInWhichParticipantIsProvider() {
            var tokenRepresentation = tokenRepresentation();
            var message = transferRequestMessage();
            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent()));
            when(negotiationStore.queryAgreements(any())).thenReturn(Stream.empty());

            var result = service.notifyRequested(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(NOT_FOUND);
            verify(identityResolver).getParticipantId("participantContextId", "protocol");
            var query = ArgumentCaptor.forClass(QuerySpec.class);
            verify(negotiationStore).queryAgreements(query.capture());
            assertThat(query.getValue().getFilterExpression()).contains(
                    criterion("participantContextId", "=", "participantContextId"),
                    criterion("agreementId", "=", "agreementId"),
                    criterion("providerId", "=", "participantId"));
            verifyNoInteractions(transferProcessProviderFactory);
        }

        @Test
        void shouldReturnNotFound_whenParticipantIdCannotBeResolved() {
            var tokenRepresentation = tokenRepresentation();
            var message = transferRequestMessage();
            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent()));
            when(identityResolver.getParticipantId(any(), any())).thenReturn(null);

            var result = service.notifyRequested(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(NOT_FOUND);
            verify(negotiationStore, never()).queryAgreements(any());
            verifyNoInteractions(transferProcessProviderFactory);
        }

        @Test
        void shouldReturnNotFound_whenParticipantIsNotTheProviderOfTheAgreement() {
            var negotiations = new InMemoryContractNegotiationStore(Clock.systemUTC(), CriterionOperatorRegistryImpl.ofDefaults());
            negotiations.save(negotiationWith(contractAgreementBuilder().agreementId("agreementId").providerId("counterPartyId")
                    .consumerId("participantId").participantContextId("participantContextId").build()));
            var serviceWithStore = new TransferProcessProtocolServiceImpl(store, transactionContext, negotiations, validationService,
                    protocolTokenValidator, new TransferProcessObservableImpl(), mock(), dataFlowController,
                    dataAddressStore, transferProcessProviderFactory, identityResolver);
            var tokenRepresentation = tokenRepresentation();
            var message = transferRequestMessage();
            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent()));

            var result = serviceWithStore.notifyRequested(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(NOT_FOUND);
            verifyNoInteractions(transferProcessProviderFactory);
        }

        @Test
        void shouldInitiateTransfer_whenParticipantIsTheProviderOfTheAgreement() {
            var negotiations = new InMemoryContractNegotiationStore(Clock.systemUTC(), CriterionOperatorRegistryImpl.ofDefaults());
            negotiations.save(negotiationWith(contractAgreementBuilder().agreementId("agreementId").providerId("participantId")
                    .consumerId("counterPartyId").participantContextId("participantContextId").build()));
            var serviceWithStore = new TransferProcessProtocolServiceImpl(store, transactionContext, negotiations, validationService,
                    protocolTokenValidator, new TransferProcessObservableImpl(), mock(), dataFlowController,
                    dataAddressStore, transferProcessProviderFactory, identityResolver);
            var tokenRepresentation = tokenRepresentation();
            var message = transferRequestMessage();
            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent()));
            when(validationService.validateRequest(any(), isA(ContractAgreement.class))).thenReturn(Result.success());
            when(validationService.validateAgreement(any(ParticipantAgent.class), any())).thenReturn(Result.success(null));
            when(dataFlowController.transferTypesFor(anyString(), anyString())).thenReturn(Set.of("transferType"));
            when(store.findAll(any())).thenReturn(Stream.empty());
            var transferProcess = transferProcess(INITIAL, "transferProcessId");
            when(transferProcessProviderFactory.create(any(), any(), any(), any())).thenReturn(ServiceResult.success(transferProcess));

            var result = serviceWithStore.notifyRequested(participantContext, message, tokenRepresentation);

            assertThat(result).isSucceeded().isSameAs(transferProcess);
            verify(transferProcessProviderFactory).create(eq(participantContext), eq(message), argThat(a -> "agreementId".equals(a.getAgreementId())), any());
        }

        private ContractNegotiation negotiationWith(ContractAgreement agreement) {
            return ContractNegotiation.Builder.newInstance()
                    .counterPartyId("counterPartyId")
                    .counterPartyAddress("http://any")
                    .protocol("protocol")
                    .participantContextId("participantContextId")
                    .contractAgreement(agreement)
                    .build();
        }

        private TransferRequestMessage transferRequestMessage() {
            return TransferRequestMessage.Builder.newInstance()
                    .consumerPid("consumerPid")
                    .processId("consumerPid")
                    .contractId("agreementId")
                    .protocol("protocol")
                    .callbackAddress("http://any")
                    .transferType("transferType")
                    .build();
        }

        @Test
        void validAgreement_shouldInitiateTransfer() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var dataAddress = DataAddress.Builder.newInstance().type("any").build();
            var message = TransferRequestMessage.Builder.newInstance()
                    .consumerPid("consumerPid")
                    .processId("consumerPid")
                    .contractId("agreementId")
                    .protocol("protocol")
                    .callbackAddress("http://any")
                    .transferType("transferType")
                    .dataAddress(dataAddress)
                    .build();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(validationService.validateRequest(any(), isA(ContractAgreement.class))).thenReturn(Result.success());
            when(negotiationStore.queryAgreements(any())).thenReturn(Stream.of(contractAgreement()));
            when(validationService.validateAgreement(any(ParticipantAgent.class), any())).thenReturn(Result.success(null));
            when(dataFlowController.transferTypesFor(anyString(), anyString())).thenReturn(Set.of("transferType"));
            when(dataAddressStore.store(any(), any())).thenReturn(StoreResult.success());
            var transferProcess = transferProcess(INITIAL, "transferProcessId");
            when(transferProcessProviderFactory.create(any(), any(), any(), any())).thenReturn(ServiceResult.success(transferProcess));

            var result = service.notifyRequested(participantContext, message, tokenRepresentation);

            assertThat(result).isSucceeded().isSameAs(transferProcess);
            verify(store).save(argThat(t -> t.getState() == INITIAL.code()));
            verify(dataAddressStore).store(dataAddress, result.getContent());
            verify(listener).initiated(any());
            verify(transactionContext, atLeastOnce()).execute(any(TransactionContext.ResultTransactionBlock.class));
        }

        @Test
        void shouldVerifyTokenOutsideTransaction() {
            var tokenRepresentation = tokenRepresentation();
            var message = transferRequestMessage();
            var inTransaction = trackTransaction();
            var verifiedInTransaction = new ArrayList<Boolean>();
            when(negotiationStore.queryAgreements(any())).thenReturn(Stream.of(contractAgreement()));
            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenAnswer(i -> {
                verifiedInTransaction.add(inTransaction.get());
                return ServiceResult.success(participantAgent());
            });
            when(validationService.validateRequest(any(), isA(ContractAgreement.class))).thenReturn(Result.success());
            when(dataFlowController.transferTypesFor(anyString(), anyString())).thenReturn(Set.of());

            service.notifyRequested(participantContext, message, tokenRepresentation);

            assertThat(verifiedInTransaction).containsExactly(false);
            verify(dataFlowController).transferTypesFor(anyString(), anyString());
        }

        @Test
        void shouldFail_whenInvalidRequest() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var dataAddress = DataAddress.Builder.newInstance().type("any").build();
            var message = TransferRequestMessage.Builder.newInstance()
                    .consumerPid("consumerPid")
                    .processId("consumerPid")
                    .contractId("agreementId")
                    .protocol("protocol")
                    .callbackAddress("http://any")
                    .transferType("transferType")
                    .dataAddress(dataAddress)
                    .build();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(validationService.validateRequest(any(), isA(ContractAgreement.class))).thenReturn(Result.failure("invalid credentials"));
            when(negotiationStore.queryAgreements(any())).thenReturn(Stream.of(contractAgreement()));
            when(validationService.validateAgreement(any(ParticipantAgent.class), any())).thenReturn(Result.success(null));
            var transferProcess = transferProcess(INITIAL, "transferProcessId");
            when(transferProcessProviderFactory.create(any(), any(), any(), any())).thenReturn(ServiceResult.success(transferProcess));

            var result = service.notifyRequested(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(BAD_REQUEST);
            verify(store, never()).save(any());
            verifyNoInteractions(dataAddressStore, listener);
        }

        @Test
        void shouldFail_whenDataAddressStorageFails() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var dataAddress = DataAddress.Builder.newInstance().type("any").build();
            var message = TransferRequestMessage.Builder.newInstance()
                    .consumerPid("consumerPid")
                    .processId("consumerPid")
                    .contractId("agreementId")
                    .protocol("protocol")
                    .callbackAddress("http://any")
                    .transferType("transferType")
                    .dataAddress(dataAddress)
                    .build();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(validationService.validateRequest(any(), isA(ContractAgreement.class))).thenReturn(Result.success());
            when(negotiationStore.queryAgreements(any())).thenReturn(Stream.of(contractAgreement()));
            when(validationService.validateAgreement(any(ParticipantAgent.class), any())).thenReturn(Result.success(null));
            when(dataFlowController.transferTypesFor(anyString(), anyString())).thenReturn(Set.of("transferType"));
            when(dataAddressStore.store(any(), any())).thenReturn(StoreResult.generalError("error"));
            when(transferProcessProviderFactory.create(any(), any(), any(), any())).thenReturn(ServiceResult.success(transferProcess(INITIAL, "transferProcessId")));

            var result = service.notifyRequested(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().messages().contains("error");
        }

        @Test
        void shouldFail_whenTransferProcessCreationFails() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var dataAddress = DataAddress.Builder.newInstance().type("any").build();
            var message = TransferRequestMessage.Builder.newInstance()
                    .consumerPid("consumerPid")
                    .processId("consumerPid")
                    .contractId("agreementId")
                    .protocol("protocol")
                    .callbackAddress("http://any")
                    .transferType("transferType")
                    .dataAddress(dataAddress)
                    .build();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(validationService.validateRequest(any(), isA(ContractAgreement.class))).thenReturn(Result.success());
            when(negotiationStore.queryAgreements(any())).thenReturn(Stream.of(contractAgreement()));
            when(validationService.validateAgreement(any(ParticipantAgent.class), any())).thenReturn(Result.success(null));
            when(dataFlowController.transferTypesFor(anyString(), anyString())).thenReturn(Set.of("transferType"));
            when(transferProcessProviderFactory.create(any(), any(), any(), any())).thenReturn(ServiceResult.badRequest("cannot create transfer process"));

            var result = service.notifyRequested(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(BAD_REQUEST);
            verifyNoInteractions(dataAddressStore, listener);
            verify(store, never()).save(any());
            verify(listener, never()).initiated(any());
            verify(transactionContext, atLeastOnce()).execute(any(TransactionContext.ResultTransactionBlock.class));
        }

        @Test
        void doNothingIfProcessAlreadyExist() {
            var message = TransferRequestMessage.Builder.newInstance()
                    .processId("correlationId")
                    .consumerPid("consumerPid")
                    .contractId("agreementId")
                    .protocol("protocol")
                    .callbackAddress("http://any")
                    .dataAddress(DataAddress.Builder.newInstance().type("any").build())
                    .transferType("transferType")
                    .build();
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(validationService.validateRequest(any(), isA(ContractAgreement.class))).thenReturn(Result.success());
            when(negotiationStore.queryAgreements(any())).thenReturn(Stream.of(agreementOfTheRequest()));
            when(validationService.validateAgreement(any(ParticipantAgent.class), any())).thenReturn(Result.success(null));
            storeContains(List.of(transferProcessBuilder().id("transferProcessId").type(PROVIDER).state(REQUESTED.code())
                    .correlationId("consumerPid").contractId("agreementRowId").build()));
            when(dataFlowController.transferTypesFor(anyString(), anyString())).thenReturn(Set.of("transferType"));

            var result = service.notifyRequested(participantContext, message, tokenRepresentation);

            assertThat(result).isSucceeded().extracting(TransferProcess::getId).isEqualTo("transferProcessId");
            verify(store, never()).save(any());
            verifyNoInteractions(listener);
            verify(store).findAll(argThat(query -> query.getFilterExpression().containsAll(List.of(
                    filterByParticipantContextId("participantContextId"),
                    criterion("correlationId", "=", "consumerPid"),
                    criterion("type", "=", PROVIDER.name()),
                    criterion("contractId", "=", "agreementRowId")))));
        }

        @Test
        void shouldInitiateTransfer_whenExistingTransferProcessHasTheConsumerPidForAnotherAgreement() {
            var existing = transferProcessBuilder().id("transferProcessId").type(PROVIDER).state(REQUESTED.code())
                    .correlationId("consumerPid").contractId("anotherAgreementRowId").build();

            var result = requestTransferWithStored(List.of(existing));

            assertThat(result).isSucceeded().extracting(TransferProcess::getId).isEqualTo("newTransferProcessId");
            verify(store).save(argThat(it -> it.getId().equals("newTransferProcessId")));
        }

        @Test
        void shouldInitiateTransfer_whenExistingTransferProcessWithTheConsumerPidIsConsumerSide() {
            var existing = transferProcessBuilder().id("transferProcessId").type(CONSUMER).state(REQUESTED.code())
                    .correlationId("consumerPid").contractId("agreementRowId").build();

            var result = requestTransferWithStored(List.of(existing));

            assertThat(result).isSucceeded().extracting(TransferProcess::getId).isEqualTo("newTransferProcessId");
            verify(store).save(argThat(it -> it.getId().equals("newTransferProcessId")));
        }

        @Test
        void shouldNotReturnTransferProcessOfAnotherParticipantContext_whenCorrelationIdCollides() {
            var message = TransferRequestMessage.Builder.newInstance()
                    .consumerPid("consumerPid")
                    .protocol("protocol")
                    .callbackAddress("http://any")
                    .contractId("agreementId")
                    .dataAddress(DataAddress.Builder.newInstance().type("any").build())
                    .transferType("transferType")
                    .build();
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var foreignTransferProcess = transferProcessBuilder().id("foreignTransferProcessId").correlationId("consumerPid")
                    .participantContextId("anotherParticipantContextId").build();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(validationService.validateRequest(any(), isA(ContractAgreement.class))).thenReturn(Result.success());
            when(negotiationStore.queryAgreements(any())).thenReturn(Stream.of(contractAgreement()));
            when(validationService.validateAgreement(any(ParticipantAgent.class), any())).thenReturn(Result.success(null));
            when(store.findForCorrelationId("consumerPid")).thenReturn(foreignTransferProcess);
            when(store.findAll(argThat(query -> query.getFilterExpression().contains(filterByParticipantContextId("participantContextId"))))).thenAnswer(i -> Stream.empty());
            when(dataFlowController.transferTypesFor(anyString(), anyString())).thenReturn(Set.of("transferType"));
            when(transferProcessProviderFactory.create(any(), any(), any(), any())).thenAnswer(i -> ServiceResult.success(transferProcessBuilder().id("newTransferProcessId").build()));
            when(dataAddressStore.store(any(), any())).thenReturn(StoreResult.success());

            var result = service.notifyRequested(participantContext, message, tokenRepresentation);

            assertThat(result).isSucceeded().extracting(TransferProcess::getId).isEqualTo("newTransferProcessId");
            verify(store, never()).findForCorrelationId(any());
            verify(store).save(argThat(it -> it.getId().equals("newTransferProcessId")));
        }

        @Test
        void invalidAgreement_shouldNotInitiateTransfer() {
            var message = TransferRequestMessage.Builder.newInstance()
                    .consumerPid("consumerPid")
                    .protocol("protocol")
                    .callbackAddress("http://any")
                    .contractId("agreementId")
                    .dataAddress(DataAddress.Builder.newInstance().type("any").build())
                    .transferType("transferType")
                    .build();
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(validationService.validateRequest(any(), isA(ContractAgreement.class))).thenReturn(Result.success());
            when(negotiationStore.queryAgreements(any())).thenReturn(Stream.of(contractAgreement()));
            when(validationService.validateAgreement(any(ParticipantAgent.class), any())).thenReturn(Result.failure("error"));
            when(dataFlowController.transferTypesFor(anyString(), anyString())).thenReturn(Set.of("transferType"));

            var result = service.notifyRequested(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(BAD_REQUEST);
            verify(store, never()).save(any());
            verifyNoInteractions(listener);
        }

        @Test
        void invalidDestination_shouldNotInitiateTransfer() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var message = TransferRequestMessage.Builder.newInstance()
                    .consumerPid("consumerPid")
                    .protocol("protocol")
                    .contractId("agreementId")
                    .callbackAddress("http://any")
                    .dataAddress(DataAddress.Builder.newInstance().type("any").build())
                    .build();

            when(negotiationStore.queryAgreements(any())).thenReturn(Stream.of(contractAgreement()));
            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(validationService.validateRequest(any(), isA(ContractAgreement.class))).thenReturn(Result.success());

            var result = service.notifyRequested(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(BAD_REQUEST);
            verify(store, never()).save(any());
            verifyNoInteractions(listener);
        }

        @Test
        void shouldReturnBadRequest_whenTransferTypeNotSupported() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var message = TransferRequestMessage.Builder.newInstance()
                    .consumerPid("consumerPid")
                    .processId("consumerPid")
                    .contractId("agreementId")
                    .protocol("protocol")
                    .callbackAddress("http://any")
                    .transferType("not-supported")
                    .build();
            var contractAgreement = contractAgreementBuilder().assetId("assetId").build();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(validationService.validateRequest(any(), isA(ContractAgreement.class))).thenReturn(Result.success());
            when(negotiationStore.queryAgreements(any())).thenReturn(Stream.of(contractAgreement));
            when(validationService.validateAgreement(any(ParticipantAgent.class), any())).thenReturn(Result.success(contractAgreement));
            when(dataFlowController.transferTypesFor(anyString(), anyString())).thenReturn(Set.of("supported-transfer-type"));

            var result = service.notifyRequested(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(BAD_REQUEST);
            verifyNoInteractions(listener, store);
        }

        private ServiceResult<TransferProcess> requestTransferWithStored(List<TransferProcess> stored) {
            var message = TransferRequestMessage.Builder.newInstance()
                    .consumerPid("consumerPid")
                    .protocol("protocol")
                    .callbackAddress("http://any")
                    .contractId("agreementId")
                    .transferType("transferType")
                    .build();
            var tokenRepresentation = tokenRepresentation();
            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent()));
            when(validationService.validateRequest(any(), isA(ContractAgreement.class))).thenReturn(Result.success());
            when(negotiationStore.queryAgreements(any())).thenReturn(Stream.of(agreementOfTheRequest()));
            when(validationService.validateAgreement(any(ParticipantAgent.class), any())).thenReturn(Result.success(null));
            storeContains(stored);
            when(dataFlowController.transferTypesFor(anyString(), anyString())).thenReturn(Set.of("transferType"));
            when(transferProcessProviderFactory.create(any(), any(), any(), any())).thenAnswer(i -> ServiceResult.success(transferProcessBuilder().id("newTransferProcessId").build()));

            return service.notifyRequested(participantContext, message, tokenRepresentation);
        }

        /**
         * The store answers the queries over the given transfer processes, in their order, applying the filter and the
         * limit of the query, as the in-memory store does.
         */
        private void storeContains(List<TransferProcess> transferProcesses) {
            var resolver = new ReflectionBasedQueryResolver<>(TransferProcess.class, CriterionOperatorRegistryImpl.ofDefaults());
            when(store.findAll(any())).thenAnswer(i -> resolver.query(transferProcesses.stream(), i.getArgument(0)));
        }

        /**
         * The agreement of the request: its internal id, stored as contractId by the provider transfer processes,
         * differs from the agreement id that the message carries, as in a real negotiation.
         */
        private ContractAgreement agreementOfTheRequest() {
            return contractAgreementBuilder().id("agreementRowId").agreementId("agreementId").build();
        }
    }

    @Nested
    class NotifyCompleted {
        @Test
        void shouldTransitionToCompletingRequested() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var message = TransferCompletionMessage.Builder.newInstance()
                    .protocol("protocol")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .counterPartyAddress("http://any")
                    .processId("correlationId")
                    .build();
            var agreement = contractAgreement();
            var transferProcess = transferProcess(STARTED, "transferProcessId");

            when(store.findById("correlationId")).thenReturn(transferProcess);
            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findByIdAndLease("correlationId")).thenReturn(StoreResult.success(transferProcess));
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(agreement);
            when(validationService.validateRequest(participantAgent, agreement)).thenReturn(Result.success());

            var result = service.notifyCompleted(participantContext, message, tokenRepresentation);

            assertThat(result).isSucceeded();
            verify(store).save(argThat(t -> t.getState() == COMPLETING_REQUESTED.code()));
            verify(listener).completingRequested(any());
            verify(transactionContext, atLeastOnce()).execute(any(TransactionContext.ResultTransactionBlock.class));
        }

        @Test
        void shouldReturnBadRequest_whenStatusIsNotValid() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var transferProcess = transferProcess(REQUESTED, UUID.randomUUID().toString());
            var message = TransferCompletionMessage.Builder.newInstance()
                    .protocol("protocol")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .counterPartyAddress("http://any")
                    .processId("correlationId")
                    .build();
            var agreement = contractAgreement();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById("correlationId")).thenReturn(transferProcess);
            when(store.findByIdAndLease("correlationId")).thenReturn(StoreResult.success(transferProcess));
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(agreement);
            when(validationService.validateRequest(participantAgent, agreement)).thenReturn(Result.success());

            var result = service.notifyCompleted(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(BAD_REQUEST);
            verify(store).breakLease(transferProcess);
            verifyNoInteractions(listener);
        }

        @Test
        void shouldReturnUnavailable_whenConsumerIsStillStartingUp() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            // the consumer accepted the start, but has not notified its data plane yet
            var transferProcess = transferProcessBuilder().id(UUID.randomUUID().toString()).state(STARTUP_REQUESTED.code()).type(CONSUMER).build();
            var message = TransferCompletionMessage.Builder.newInstance()
                    .protocol("protocol")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .counterPartyAddress("http://any")
                    .processId("correlationId")
                    .build();
            var agreement = contractAgreement();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById("correlationId")).thenReturn(transferProcess);
            when(store.findByIdAndLease("correlationId")).thenReturn(StoreResult.success(transferProcess));
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(agreement);
            when(validationService.validateRequest(participantAgent, agreement)).thenReturn(Result.success());

            var result = service.notifyCompleted(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(UNAVAILABLE);
            assertThat(transferProcess.getState()).isEqualTo(STARTUP_REQUESTED.code());
            verify(store, never()).save(any());
            verify(store).breakLease(transferProcess);
            verifyNoInteractions(listener);
        }

        @Test
        void shouldReturnBadRequest_whenCounterPartyUnauthorized() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var message = TransferCompletionMessage.Builder.newInstance()
                    .protocol("protocol")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .counterPartyAddress("http://any")
                    .processId("correlationId")
                    .build();

            var agreement = contractAgreement();

            var transferProcess = transferProcess(STARTED, "transferProcessId");
            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById("correlationId")).thenReturn(transferProcess);
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(agreement);
            when(validationService.validateRequest(participantAgent, agreement)).thenReturn(Result.failure("error"));

            var result = service.notifyCompleted(participantContext, message, tokenRepresentation);

            assertThat(result)
                    .isFailed()
                    .extracting(ServiceFailure::getReason)
                    .isEqualTo(BAD_REQUEST);

            verify(store, never()).findByIdAndLease(anyString());
        }
    }

    @Nested
    class NotifyTerminated {
        @Test
        void shouldTransitionToTerminatingRequested() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var message = TransferTerminationMessage.Builder.newInstance()
                    .protocol("protocol")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .counterPartyAddress("http://any")
                    .processId("correlationId")
                    .code("TestCode")
                    .reason("TestReason")
                    .build();
            var agreement = contractAgreement();
            var transferProcess = transferProcess(STARTED, "transferProcessId");

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById("correlationId")).thenReturn(transferProcess);
            when(store.findByIdAndLease("correlationId")).thenReturn(StoreResult.success(transferProcess));
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(agreement);
            when(validationService.validateRequest(participantAgent, agreement)).thenReturn(Result.success());
            var result = service.notifyTerminated(participantContext, message, tokenRepresentation);

            assertThat(result).isSucceeded();
            verify(store).save(argThat(t -> t.getState() == TERMINATING_REQUESTED.code() && t.getErrorDetail().equals("TestReason")));
            verify(transactionContext, atLeastOnce()).execute(any(TransactionContext.ResultTransactionBlock.class));
        }

        @Test
        void shouldReturnBadRequest_whenTransferProcessCannotBeTerminated() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var transferProcess = transferProcess(COMPLETED, UUID.randomUUID().toString());
            var agreement = contractAgreement();
            var message = TransferTerminationMessage.Builder.newInstance()
                    .protocol("protocol")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .counterPartyAddress("http://any")
                    .processId("correlationId")
                    .code("TestCode")
                    .reason("TestReason")
                    .build();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById("correlationId")).thenReturn(transferProcess);
            when(store.findByIdAndLease("correlationId")).thenReturn(StoreResult.success(transferProcess));
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(agreement);
            when(validationService.validateRequest(participantAgent, agreement)).thenReturn(Result.success());

            var result = service.notifyTerminated(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(BAD_REQUEST);
            // state didn't change
            verify(store).breakLease(transferProcess);
            verifyNoInteractions(listener);
        }

        @Test
        void shouldReturnBadRequest_whenCounterPartyUnauthorized() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var agreement = contractAgreement();
            var transferProcess = transferProcess(TERMINATED, UUID.randomUUID().toString());
            var message = TransferTerminationMessage.Builder.newInstance()
                    .protocol("protocol")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .counterPartyAddress("http://any")
                    .processId("correlationId")
                    .code("TestCode")
                    .reason("TestReason")
                    .build();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById("correlationId")).thenReturn(transferProcess);
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(agreement);
            when(validationService.validateRequest(participantAgent, agreement)).thenReturn(Result.failure("error"));

            var result = service.notifyTerminated(participantContext, message, tokenRepresentation);

            assertThat(result)
                    .isFailed()
                    .extracting(ServiceFailure::getReason)
                    .isEqualTo(BAD_REQUEST);

            verify(store, never()).findByIdAndLease(anyString());

        }
    }

    @Nested
    class NotifyStarted {
        @Test
        void shouldTransitionToStarted() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var dataAddress = DataAddress.Builder.newInstance().type("test").build();
            var message = TransferStartMessage.Builder.newInstance()
                    .protocol("protocol")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .counterPartyAddress("http://any")
                    .processId("correlationId")
                    .dataAddress(dataAddress)
                    .build();
            var agreement = contractAgreement();
            var transferProcess = transferProcess(REQUESTED, "transferProcessId");

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById("correlationId")).thenReturn(transferProcess);
            when(store.findByIdAndLease("correlationId")).thenReturn(StoreResult.success(transferProcess));
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(agreement);
            when(validationService.validateRequest(participantAgent, agreement)).thenReturn(Result.success());
            when(dataAddressStore.store(any(), any())).thenReturn(StoreResult.success());

            var result = service.notifyStarted(participantContext, message, tokenRepresentation);

            assertThat(result).isSucceeded();
            verify(store).save(argThat(t -> t.getState() == STARTUP_REQUESTED.code()));
            verify(dataAddressStore).store(dataAddress, result.getContent());
            verify(listener).startupRequested(any());
            verify(transactionContext, atLeastOnce()).execute(any(TransactionContext.ResultTransactionBlock.class));
        }

        @Test
        void shouldFail_whenDataAddressStorageFails() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var message = TransferStartMessage.Builder.newInstance()
                    .protocol("protocol")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .counterPartyAddress("http://any")
                    .processId("correlationId")
                    .dataAddress(DataAddress.Builder.newInstance().type("test").build())
                    .build();
            var agreement = contractAgreement();
            var transferProcess = transferProcess(REQUESTED, "transferProcessId");

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById("correlationId")).thenReturn(transferProcess);
            when(store.findByIdAndLease("correlationId")).thenReturn(StoreResult.success(transferProcess));
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(agreement);
            when(validationService.validateRequest(participantAgent, agreement)).thenReturn(Result.success());
            when(dataAddressStore.store(any(), any())).thenReturn(StoreResult.generalError("store error"));

            var result = service.notifyStarted(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().messages().contains("store error");
            verifyNoInteractions(listener);
        }

        @Test
        void shouldReturnBadRequest_whenTransferCannotBeStarted() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var transferProcess = transferProcess(TERMINATING, UUID.randomUUID().toString());
            var message = TransferStartMessage.Builder.newInstance()
                    .protocol("protocol")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .counterPartyAddress("http://any")
                    .processId("correlationId")
                    .build();
            var agreement = contractAgreement();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById("correlationId")).thenReturn(transferProcess);
            when(store.findByIdAndLease("correlationId")).thenReturn(StoreResult.success(transferProcess));
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(agreement);
            when(validationService.validateRequest(participantAgent, agreement)).thenReturn(Result.success());

            var result = service.notifyStarted(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(BAD_REQUEST);
            verify(store).breakLease(transferProcess);
            verifyNoInteractions(listener);
        }

        @Test
        void shouldReturnUnavailable_whenConsumerIsStillRequesting() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            // the acknowledgement of the transfer request has not been received yet
            var transferProcess = transferProcessBuilder().id(UUID.randomUUID().toString()).state(REQUESTING.code()).type(CONSUMER).build();
            var message = TransferStartMessage.Builder.newInstance()
                    .protocol("protocol")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .counterPartyAddress("http://any")
                    .processId("correlationId")
                    .build();
            var agreement = contractAgreement();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById("correlationId")).thenReturn(transferProcess);
            when(store.findByIdAndLease("correlationId")).thenReturn(StoreResult.success(transferProcess));
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(agreement);
            when(validationService.validateRequest(participantAgent, agreement)).thenReturn(Result.success());

            var result = service.notifyStarted(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(UNAVAILABLE);
            assertThat(transferProcess.getState()).isEqualTo(REQUESTING.code());
            verify(store, never()).save(any());
            verify(store).breakLease(transferProcess);
            verifyNoInteractions(listener);
        }

        @Test
        void shouldReturnBadRequest_whenCounterPartyUnauthorized() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var message = TransferStartMessage.Builder.newInstance()
                    .protocol("protocol")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .counterPartyAddress("http://any")
                    .processId("correlationId")
                    .dataAddress(DataAddress.Builder.newInstance().type("test").build())
                    .build();
            var agreement = contractAgreement();

            var transferProcess = transferProcess(REQUESTED, "transferProcessId");
            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById("correlationId")).thenReturn(transferProcess);
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(agreement);
            when(validationService.validateRequest(participantAgent, agreement)).thenReturn(Result.failure("error"));

            var result = service.notifyStarted(participantContext, message, tokenRepresentation);

            assertThat(result)
                    .isFailed()
                    .extracting(ServiceFailure::getReason)
                    .isEqualTo(BAD_REQUEST);
            verify(store, never()).findByIdAndLease(anyString());
        }
    }

    @Nested
    class NotifyStartedResuming {

        @Test
        void shouldTransitionToResuming_whenSuspended() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var dataAddress = DataAddress.Builder.newInstance().type("test").build();
            var message = TransferStartMessage.Builder.newInstance()
                    .protocol("protocol")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .counterPartyAddress("http://any")
                    .processId("correlationId")
                    .dataAddress(dataAddress)
                    .build();
            var agreement = contractAgreement();
            var transferProcess = transferProcessBuilder().id("transferProcessId")
                    .state(SUSPENDED.code()).type(PROVIDER).build();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById("correlationId")).thenReturn(transferProcess);
            when(store.findByIdAndLease("correlationId")).thenReturn(StoreResult.success(transferProcess));
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(agreement);
            when(validationService.validateRequest(participantAgent, agreement)).thenReturn(Result.success());
            when(dataAddressStore.store(any(), any())).thenReturn(StoreResult.success());

            var result = service.notifyStarted(participantContext, message, tokenRepresentation);

            assertThat(result).isSucceeded();
            verify(store).save(argThat(t -> t.getState() == RESUMING.code()));
            verify(dataAddressStore).store(dataAddress, result.getContent());
            verify(listener).resuming(any());
            verify(transactionContext, atLeastOnce()).execute(any(TransactionContext.ResultTransactionBlock.class));
        }

        @Test
        void shouldTransitionToResuming_whenSuspended_andDataAddressOwner() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var message = TransferStartMessage.Builder.newInstance()
                    .protocol("protocol")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .counterPartyAddress("http://any")
                    .processId("correlationId")
                    .build();
            var agreement = contractAgreement();
            var transferProcess = transferProcessBuilder().id("transferProcessId")
                    .state(SUSPENDED.code()).type(PROVIDER).dataAddressOwner(true).build();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById("correlationId")).thenReturn(transferProcess);
            when(store.findByIdAndLease("correlationId")).thenReturn(StoreResult.success(transferProcess));
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(agreement);
            when(validationService.validateRequest(participantAgent, agreement)).thenReturn(Result.success());

            var result = service.notifyStarted(participantContext, message, tokenRepresentation);

            assertThat(result).isSucceeded();
            verify(store).save(argThat(t -> t.getState() == RESUMING.code()));
            verifyNoInteractions(dataAddressStore);
            verify(listener).resuming(any());
            verify(transactionContext, atLeastOnce()).execute(any(TransactionContext.ResultTransactionBlock.class));
        }

        @Test
        void shouldTransitionToResuming_whenResumed() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var dataAddress = DataAddress.Builder.newInstance().type("test").build();
            var message = TransferStartMessage.Builder.newInstance()
                    .protocol("protocol")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .counterPartyAddress("http://any")
                    .processId("correlationId")
                    .dataAddress(dataAddress)
                    .build();
            var agreement = contractAgreement();
            var transferProcess = transferProcessBuilder().id("transferProcessId")
                    .state(RESUMED.code()).type(CONSUMER).build();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById("correlationId")).thenReturn(transferProcess);
            when(store.findByIdAndLease("correlationId")).thenReturn(StoreResult.success(transferProcess));
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(agreement);
            when(validationService.validateRequest(participantAgent, agreement)).thenReturn(Result.success());
            when(dataAddressStore.store(any(), any())).thenReturn(StoreResult.success());

            var result = service.notifyStarted(participantContext, message, tokenRepresentation);

            assertThat(result).isSucceeded();
            verify(store).save(argThat(t -> t.getState() == RESUMING.code()));
            verify(dataAddressStore).store(dataAddress, result.getContent());
            verify(listener).resuming(any());
            verify(transactionContext, atLeastOnce()).execute(any(TransactionContext.ResultTransactionBlock.class));
        }

        @Test
        void shouldReturnBadRequest_whenResumedAndNoDataAddress() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var message = TransferStartMessage.Builder.newInstance()
                    .protocol("protocol")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .counterPartyAddress("http://any")
                    .processId("correlationId")
                    .build();
            var agreement = contractAgreement();
            var transferProcess = transferProcessBuilder().id("transferProcessId")
                    .state(RESUMED.code()).type(CONSUMER).build();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById("correlationId")).thenReturn(transferProcess);
            when(store.findByIdAndLease("correlationId")).thenReturn(StoreResult.success(transferProcess));
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(agreement);
            when(validationService.validateRequest(participantAgent, agreement)).thenReturn(Result.success());

            var result = service.notifyStarted(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(BAD_REQUEST);
            verifyNoInteractions(listener);
        }

        @Test
        void shouldReturnBadRequest_whenStatusIsNotSuspendedNorResumed() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var message = TransferStartMessage.Builder.newInstance()
                    .protocol("protocol")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .counterPartyAddress("http://any")
                    .processId("correlationId")
                    .dataAddress(DataAddress.Builder.newInstance().type("test").build())
                    .build();
            var agreement = contractAgreement();
            var transferProcess = transferProcessBuilder().id("transferProcessId")
                    .state(REQUESTED.code()).type(PROVIDER).build();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById("correlationId")).thenReturn(transferProcess);
            when(store.findByIdAndLease("correlationId")).thenReturn(StoreResult.success(transferProcess));
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(agreement);
            when(validationService.validateRequest(participantAgent, agreement)).thenReturn(Result.success());

            var result = service.notifyStarted(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(BAD_REQUEST);
            verify(store).breakLease(transferProcess);
        }
    }

    @Nested
    class NotifySuspended {

        @Test
        void shouldTransitionToSuspendingRequested() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var message = TransferSuspensionMessage.Builder.newInstance()
                    .protocol("protocol")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .counterPartyAddress("http://any")
                    .processId("correlationId")
                    .code("TestCode")
                    .reason("TestReason")
                    .build();
            var agreement = contractAgreement();
            var transferProcess = transferProcessBuilder().state(STARTED.code()).build();
            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById(any())).thenReturn(transferProcess);
            when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(transferProcess));
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(agreement);
            when(validationService.validateRequest(participantAgent, agreement)).thenReturn(Result.success());

            var result = service.notifySuspended(participantContext, message, tokenRepresentation);

            assertThat(result).isSucceeded();
            verify(store).save(argThat(t -> t.getState() == SUSPENDING_REQUESTED.code()));
            verify(transactionContext, atLeastOnce()).execute(any(TransactionContext.ResultTransactionBlock.class));
        }

        @Test
        void shouldReturnBadRequest_whenDataFlowCannotBeSuspended() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var message = TransferSuspensionMessage.Builder.newInstance()
                    .protocol("protocol")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .counterPartyAddress("http://any")
                    .processId("correlationId")
                    .code("TestCode")
                    .reason("TestReason")
                    .build();
            var agreement = contractAgreement();
            var transferProcess = transferProcessBuilder().state(REQUESTED.code()).type(PROVIDER).build();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById(any())).thenReturn(transferProcess);
            when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(transferProcess));
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(agreement);
            when(validationService.validateRequest(participantAgent, agreement)).thenReturn(Result.success());

            var result = service.notifySuspended(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(BAD_REQUEST);
            verify(store).breakLease(transferProcess);
            verifyNoInteractions(listener);
        }

        @Test
        void shouldReturnBadRequest_whenTransferProcessCannotBeSuspended() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var transferProcess = transferProcess(TERMINATING, UUID.randomUUID().toString());
            var agreement = contractAgreement();
            var message = TransferSuspensionMessage.Builder.newInstance()
                    .protocol("protocol")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .counterPartyAddress("http://any")
                    .processId("correlationId")
                    .code("TestCode")
                    .reason("TestReason")
                    .build();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById(any())).thenReturn(transferProcess);
            when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(transferProcess));
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(agreement);
            when(validationService.validateRequest(participantAgent, agreement)).thenReturn(Result.success());

            var result = service.notifySuspended(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(BAD_REQUEST);
            verify(store).breakLease(transferProcess);
            verifyNoInteractions(listener);
        }

        @Test
        void shouldReturnUnavailable_whenProviderIsStillStarting() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            // the acknowledgement of the transfer start has not been received yet
            var transferProcess = transferProcessBuilder().id(UUID.randomUUID().toString()).state(STARTING.code()).type(PROVIDER).build();
            var agreement = contractAgreement();
            var message = TransferSuspensionMessage.Builder.newInstance()
                    .protocol("protocol")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .counterPartyAddress("http://any")
                    .processId("correlationId")
                    .code("TestCode")
                    .reason("TestReason")
                    .build();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById(any())).thenReturn(transferProcess);
            when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(transferProcess));
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(agreement);
            when(validationService.validateRequest(participantAgent, agreement)).thenReturn(Result.success());

            var result = service.notifySuspended(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(UNAVAILABLE);
            assertThat(transferProcess.getState()).isEqualTo(STARTING.code());
            verify(store, never()).save(any());
            verify(store).breakLease(transferProcess);
            verifyNoInteractions(listener);
        }

        @Test
        void shouldReturnUnavailable_whenConsumerIsStillStartingUp() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            // the consumer accepted the start, but has not notified its data plane yet
            var transferProcess = transferProcessBuilder().id(UUID.randomUUID().toString()).state(STARTUP_REQUESTED.code()).type(CONSUMER).build();
            var agreement = contractAgreement();
            var message = TransferSuspensionMessage.Builder.newInstance()
                    .protocol("protocol")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .counterPartyAddress("http://any")
                    .processId("correlationId")
                    .code("TestCode")
                    .reason("TestReason")
                    .build();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById(any())).thenReturn(transferProcess);
            when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(transferProcess));
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(agreement);
            when(validationService.validateRequest(participantAgent, agreement)).thenReturn(Result.success());

            var result = service.notifySuspended(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(UNAVAILABLE);
            assertThat(transferProcess.getState()).isEqualTo(STARTUP_REQUESTED.code());
            verify(store, never()).save(any());
            verify(store).breakLease(transferProcess);
            verifyNoInteractions(listener);
        }

        @Test
        void shouldReturnBadRequest_whenCounterPartyUnauthorized() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var agreement = contractAgreement();
            var transferProcess = transferProcess(TERMINATED, UUID.randomUUID().toString());
            var message = TransferSuspensionMessage.Builder.newInstance()
                    .protocol("protocol")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .counterPartyAddress("http://any")
                    .processId("correlationId")
                    .code("TestCode")
                    .reason("TestReason")
                    .build();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById(any())).thenReturn(transferProcess);
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(agreement);
            when(validationService.validateRequest(participantAgent, agreement)).thenReturn(Result.failure("error"));

            var result = service.notifySuspended(participantContext, message, tokenRepresentation);

            assertThat(result)
                    .isFailed()
                    .extracting(ServiceFailure::getReason)
                    .isEqualTo(BAD_REQUEST);

            verify(store, never()).findByIdAndLease(anyString());

        }
    }

    @Nested
    class IdempotencyProcessStateReplication {

        @ParameterizedTest
        @ArgumentsSource(NotifyArguments.class)
        <M extends ProcessRemoteMessage> void notify_shouldStoreReceivedMessageId(MethodCall<M> methodCall, M message,
                                                                                  TransferProcess.Type type,
                                                                                  TransferProcessStates currentState) {
            var transferProcess = transferProcessBuilder().state(currentState.code()).type(type).build();
            when(protocolTokenValidator.verify(any(), any(), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent()));
            when(store.findById(any())).thenReturn(transferProcess);
            when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(transferProcess));
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(contractAgreement());
            when(validationService.validateAgreement(any(ParticipantAgent.class), any())).thenAnswer(i -> Result.success(i.getArgument(1)));
            when(validationService.validateRequest(any(ParticipantAgent.class), isA(ContractAgreement.class))).thenReturn(Result.success());
            when(dataAddressStore.store(any(), any())).thenReturn(StoreResult.success());

            var result = methodCall.call(service, participantContext, message, tokenRepresentation());

            assertThat(result).isSucceeded();
            var captor = ArgumentCaptor.forClass(TransferProcess.class);
            verify(store).save(captor.capture());
            var storedTransferProcess = captor.getValue();
            assertThat(storedTransferProcess.getProtocolMessages().isAlreadyReceived(message.getId())).isTrue();
        }

        @ParameterizedTest
        @ArgumentsSource(NotifyArguments.class)
        <M extends ProcessRemoteMessage> void notify_shouldIgnoreMessage_whenAlreadyReceived(MethodCall<M> methodCall, M message,
                                                                                             TransferProcess.Type type,
                                                                                             TransferProcessStates currentState) {
            var transferProcess = transferProcessBuilder().state(currentState.code()).type(type).build();
            transferProcess.protocolMessageReceived(message.getId());
            when(protocolTokenValidator.verify(any(), any(), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent()));
            when(store.findById(any())).thenReturn(transferProcess);
            when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(transferProcess));
            when(store.breakLease(any())).thenReturn(StoreResult.success());
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(contractAgreement());
            when(validationService.validateAgreement(any(ParticipantAgent.class), any())).thenAnswer(i -> Result.success(i.getArgument(1)));
            when(validationService.validateRequest(any(ParticipantAgent.class), isA(ContractAgreement.class))).thenReturn(Result.success());

            var result = methodCall.call(service, participantContext, message, tokenRepresentation());

            assertThat(result).isSucceeded();
            verify(store, never()).save(any());
            verify(store).breakLease(transferProcess);
            verifyNoInteractions(listener);
        }

        @ParameterizedTest
        @ArgumentsSource(NotifyArguments.class)
        <M extends ProcessRemoteMessage> void notify_shouldReturnBadRequest_whenFinalState(MethodCall<M> methodCall, M message,
                                                                                         TransferProcess.Type type) {
            var transferProcess = transferProcessBuilder().state(COMPLETED.code()).type(type).build();
            when(protocolTokenValidator.verify(any(), any(), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent()));
            when(store.findById(any())).thenReturn(transferProcess);
            when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(transferProcess));
            when(store.breakLease(any())).thenReturn(StoreResult.success());
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(contractAgreement());
            when(validationService.validateAgreement(any(ParticipantAgent.class), any())).thenAnswer(i -> Result.success(i.getArgument(1)));
            when(validationService.validateRequest(any(ParticipantAgent.class), isA(ContractAgreement.class))).thenReturn(Result.success());

            var result = methodCall.call(service, participantContext, message, tokenRepresentation());

            assertThat(result).isFailed().satisfies(failure -> {
                assertThat(failure.getReason()).isEqualTo(BAD_REQUEST);
            });
            verifyNoInteractions(listener);
        }

        @ParameterizedTest
        @ArgumentsSource(NotifyArguments.class)
        <M extends ProcessRemoteMessage> void notify_shouldReturnNotFound_whenParticipantContextNotMatch(MethodCall<M> methodCall, M message,
                                                                                                         TransferProcess.Type type) {
            var transferProcess = transferProcessBuilder().state(COMPLETED.code()).type(type).build();


            var wrongParticipantContext = ParticipantContext.Builder.newInstance()
                    .id("wrongParticipantContext")
                    .identity("wrongParticipantId")
                    .build();

            when(protocolTokenValidator.verify(any(), any(), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent()));
            when(store.findById(any())).thenReturn(transferProcess);
            when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(transferProcess));
            when(negotiationStore.findContractAgreement(eq("participantContextId"), any())).thenReturn(contractAgreement());
            when(validationService.validateAgreement(any(ParticipantAgent.class), any())).thenAnswer(i -> Result.success(i.getArgument(1)));
            when(validationService.validateRequest(any(ParticipantAgent.class), isA(ContractAgreement.class))).thenReturn(Result.success());

            var result = methodCall.call(service, wrongParticipantContext, message, tokenRepresentation());

            assertThat(result).isFailed().satisfies(failure -> {
                assertThat(failure.getReason()).isEqualTo(NOT_FOUND);
            });
            verifyNoInteractions(listener);
        }
    }

}
