/*
 *  Copyright (c) 2022 Bayerische Motoren Werke Aktiengesellschaft (BMW AG)
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Bayerische Motoren Werke Aktiengesellschaft (BMW AG) - initial API and implementation
 *       Schaeffler AG - GetDspRequest refactor
 *
 */

package org.eclipse.edc.connector.controlplane.services.contractnegotiation;

import org.eclipse.edc.connector.controlplane.contract.observe.ContractNegotiationObservableImpl;
import org.eclipse.edc.connector.controlplane.contract.spi.ContractOfferId;
import org.eclipse.edc.connector.controlplane.contract.spi.negotiation.observe.ContractNegotiationListener;
import org.eclipse.edc.connector.controlplane.contract.spi.negotiation.store.ContractNegotiationStore;
import org.eclipse.edc.connector.controlplane.contract.spi.offer.ConsumerOfferResolver;
import org.eclipse.edc.connector.controlplane.contract.spi.types.agreement.ContractAgreement;
import org.eclipse.edc.connector.controlplane.contract.spi.types.agreement.ContractAgreementMessage;
import org.eclipse.edc.connector.controlplane.contract.spi.types.agreement.ContractAgreementVerificationMessage;
import org.eclipse.edc.connector.controlplane.contract.spi.types.agreement.ContractNegotiationEventMessage;
import org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiation;
import org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiationRequestMessage;
import org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiationStates;
import org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiationTerminationMessage;
import org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractOfferMessage;
import org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractRequestMessage;
import org.eclipse.edc.connector.controlplane.contract.spi.types.offer.ContractDefinition;
import org.eclipse.edc.connector.controlplane.contract.spi.types.offer.ContractOffer;
import org.eclipse.edc.connector.controlplane.contract.spi.validation.ContractValidationService;
import org.eclipse.edc.connector.controlplane.contract.spi.validation.ValidatableConsumerOffer;
import org.eclipse.edc.connector.controlplane.services.spi.contractnegotiation.ContractNegotiationProtocolService;
import org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolTokenValidator;
import org.eclipse.edc.controlplane.ProcessRemoteMessage;
import org.eclipse.edc.controlplane.ProtocolRemoteMessage;
import org.eclipse.edc.participant.spi.ParticipantAgent;
import org.eclipse.edc.participantcontext.spi.identity.ParticipantIdentityResolver;
import org.eclipse.edc.participantcontext.spi.types.ParticipantContext;
import org.eclipse.edc.policy.model.Policy;
import org.eclipse.edc.policy.model.PolicyType;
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
import org.jspecify.annotations.NonNull;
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

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static java.util.Collections.emptyMap;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiation.Type.CONSUMER;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiation.Type.PROVIDER;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiationStates.ACCEPTED;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiationStates.ACCEPTING;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiationStates.AGREED;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiationStates.AGREEING;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiationStates.FINALIZED;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiationStates.INITIAL;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiationStates.OFFERED;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiationStates.OFFERING;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiationStates.REQUESTED;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiationStates.REQUESTING;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiationStates.TERMINATED;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiationStates.VERIFIED;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiationStates.VERIFYING;
import static org.eclipse.edc.connector.controlplane.services.contractnegotiation.ContractNegotiationProtocolServiceImplTest.TestFunctions.contractOffer;
import static org.eclipse.edc.connector.controlplane.services.contractnegotiation.ContractNegotiationProtocolServiceImplTest.TestFunctions.createContractDefinition;
import static org.eclipse.edc.connector.controlplane.services.contractnegotiation.ContractNegotiationProtocolServiceImplTest.TestFunctions.createPolicy;
import static org.eclipse.edc.junit.assertions.AbstractResultAssert.assertThat;
import static org.eclipse.edc.spi.query.Criterion.criterion;
import static org.eclipse.edc.spi.result.ServiceFailure.Reason.BAD_REQUEST;
import static org.eclipse.edc.spi.result.ServiceFailure.Reason.NOT_FOUND;
import static org.eclipse.edc.spi.result.ServiceFailure.Reason.UNAUTHORIZED;
import static org.eclipse.edc.spi.result.ServiceFailure.Reason.UNAVAILABLE;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ContractNegotiationProtocolServiceImplTest {

    private final ParticipantContext participantContext = ParticipantContext.Builder.newInstance()
            .id("participantContextId")
            .identity("participantId")
            .build();
    private final ContractNegotiationStore store = mock();
    private final TransactionContext transactionContext = spy(new NoopTransactionContext());
    private final ContractValidationService validationService = mock();
    private final ConsumerOfferResolver consumerOfferResolver = mock();
    private final ContractNegotiationListener listener = mock();
    private final ProtocolTokenValidator protocolTokenValidator = mock();
    private final ParticipantIdentityResolver identityResolver = mock();
    private ContractNegotiationProtocolService service;

    @BeforeEach
    void setUp() {
        when(store.save(any())).thenReturn(StoreResult.success());
        when(identityResolver.getParticipantId(any(), any())).thenReturn("consumerId");
        var observable = new ContractNegotiationObservableImpl();
        observable.registerListener(listener);
        service = new ContractNegotiationProtocolServiceImpl(store, transactionContext, validationService,
                consumerOfferResolver, protocolTokenValidator, observable, identityResolver, mock(), mock());
    }

    @Nested
    class NotifyRequested {
        @Test
        void shouldInitiateNegotiation_whenNegotiationDoesNotExist() {
            var participantAgent = new ParticipantAgent("counterPartyId", Map.of("claim", "value"), emptyMap());
            var tokenRepresentation = tokenRepresentation();
            var contractOffer = contractOffer();
            var message = ContractRequestMessage.Builder.newInstance()
                    .callbackAddress("callbackAddress")
                    .protocol("protocol")
                    .contractOffer(contractOffer)
                    .consumerPid("consumerPid")
                    .build();

            var offerId = ContractOfferId.create("any", "any");
            var contractPolicy = createPolicy();
            var validatableOffer = ValidatableConsumerOffer.Builder.newInstance().offerId(offerId)
                    .accessPolicy(createPolicy()).contractPolicy(contractPolicy).contractDefinition(createContractDefinition()).build();
            when(consumerOfferResolver.resolveOffer(participantContext.getId(), contractOffer.getId())).thenReturn(ServiceResult.success(validatableOffer));
            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findByIdAndLease(any())).thenReturn(StoreResult.notFound("not found"));
            when(validationService.validateInitialOffer(participantAgent, validatableOffer)).thenReturn(Result.success());

            var result = service.notifyRequested(participantContext, message, tokenRepresentation);

            assertThat(result).isSucceeded();
            var calls = ArgumentCaptor.forClass(ContractNegotiation.class);
            verify(store, never()).findByIdAndLease(any());
            verify(store).save(calls.capture());
            assertThat(calls.getAllValues()).anySatisfy(n -> {
                assertThat(n.getState()).isEqualTo(REQUESTED.code());
                assertThat(n.getCounterPartyAddress()).isEqualTo(message.getCallbackAddress());
                assertThat(n.getProtocol()).isEqualTo(message.getProtocol());
                assertThat(n.getCorrelationId()).isEqualTo(message.getConsumerPid());
                assertThat(n.getContractOffers()).hasSize(1);
                assertThat(n.getClaims()).isEqualTo(Map.of("claim", "value"));
                assertThat(n.getLastContractOffer()).usingRecursiveComparison().isEqualTo(ContractOffer.Builder.newInstance()
                        .id(offerId.toString())
                        .policy(contractPolicy.toBuilder().type(PolicyType.OFFER).target(offerId.assetIdPart()).build())
                        .assetId(offerId.assetIdPart())
                        .build());
            });
            verify(listener).requested(any());
            verify(validationService).validateInitialOffer(participantAgent, validatableOffer);
            verify(transactionContext, atLeastOnce()).execute(any(TransactionContext.ResultTransactionBlock.class));
        }

        @Test
        void shouldReturnExistingNegotiation_whenInitialRequestIsRepeated() {
            var existing = contractNegotiationBuilder().id("providerPid").type(PROVIDER).state(REQUESTED.code())
                    .correlationId("consumerPid").counterPartyId("counterPartyId").build();
            when(store.queryNegotiations(any())).thenAnswer(i -> Stream.of(existing));

            var result = notifyInitialRequest("counterPartyId");

            assertThat(result).isSucceeded().isSameAs(existing);
            verify(store, never()).save(any());
            verifyNoInteractions(listener);
            var query = ArgumentCaptor.forClass(QuerySpec.class);
            verify(store).queryNegotiations(query.capture());
            assertThat(query.getValue().getFilterExpression()).contains(
                    criterion("participantContextId", "=", participantContext.getId()),
                    criterion("correlationId", "=", "consumerPid"),
                    criterion("type", "=", PROVIDER.name()),
                    criterion("counterPartyId", "=", "counterPartyId"));
        }

        @Test
        void shouldInitiateNegotiation_whenExistingNegotiationBelongsToAnotherCounterParty() {
            var existing = contractNegotiationBuilder().id("providerPid").type(PROVIDER).state(REQUESTED.code())
                    .correlationId("consumerPid").counterPartyId("anotherCounterPartyId").build();
            storeContains(List.of(existing));

            var result = notifyInitialRequest("counterPartyId");

            assertThat(result).isSucceeded().isNotSameAs(existing);
            verify(store).save(argThat(negotiation -> !negotiation.getId().equals("providerPid")));
        }

        @Test
        void shouldInitiateNegotiation_whenExistingNegotiationIsConsumerSide() {
            var existing = contractNegotiationBuilder().id("consumerSideId").type(CONSUMER).state(REQUESTED.code())
                    .correlationId("consumerPid").counterPartyId("counterPartyId").build();
            storeContains(List.of(existing));

            var result = notifyInitialRequest("counterPartyId");

            assertThat(result).isSucceeded().isNotSameAs(existing);
            verify(store).save(argThat(negotiation -> negotiation.getType() == PROVIDER));
        }

        @Test
        void shouldReturnExistingNegotiation_whenMoreThanTheDefaultQueryLimitShareTheConsumerPid() {
            var negotiations = new ArrayList<ContractNegotiation>();
            IntStream.range(0, 30).forEach(i -> negotiations.add(contractNegotiationBuilder().id("other-" + i).type(PROVIDER)
                    .state(REQUESTED.code()).correlationId("consumerPid").counterPartyId("anotherCounterPartyId").build()));
            IntStream.range(0, 30).forEach(i -> negotiations.add(contractNegotiationBuilder().id("consumer-" + i).type(CONSUMER)
                    .state(REQUESTED.code()).correlationId("consumerPid").counterPartyId("counterPartyId").build()));
            var existing = contractNegotiationBuilder().id("providerPid").type(PROVIDER).state(REQUESTED.code())
                    .correlationId("consumerPid").counterPartyId("counterPartyId").build();
            negotiations.add(existing);
            storeContains(negotiations);

            var result = notifyInitialRequest("counterPartyId");

            assertThat(result).isSucceeded().isSameAs(existing);
            verify(store, never()).save(any());
        }

        /**
         * The store answers the queries over the given negotiations, in their order, applying the filter and the limit
         * of the query, as the in-memory store does.
         */
        private void storeContains(List<ContractNegotiation> negotiations) {
            var resolver = new ReflectionBasedQueryResolver<>(ContractNegotiation.class, CriterionOperatorRegistryImpl.ofDefaults());
            when(store.queryNegotiations(any())).thenAnswer(i -> resolver.query(negotiations.stream(), i.getArgument(0)));
        }

        private ServiceResult<ContractNegotiation> notifyInitialRequest(String counterPartyIdentity) {
            var participantAgent = new ParticipantAgent(counterPartyIdentity, Map.of(), emptyMap());
            var tokenRepresentation = tokenRepresentation();
            var contractOffer = contractOffer();
            var message = ContractRequestMessage.Builder.newInstance()
                    .callbackAddress("callbackAddress")
                    .protocol("protocol")
                    .contractOffer(contractOffer)
                    .consumerPid("consumerPid")
                    .build();
            var validatableOffer = ValidatableConsumerOffer.Builder.newInstance().offerId(ContractOfferId.create("any", "any"))
                    .accessPolicy(createPolicy()).contractPolicy(createPolicy()).contractDefinition(createContractDefinition()).build();
            when(consumerOfferResolver.resolveOffer(participantContext.getId(), contractOffer.getId())).thenReturn(ServiceResult.success(validatableOffer));
            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(validationService.validateInitialOffer(participantAgent, validatableOffer)).thenReturn(Result.success());

            return service.notifyRequested(participantContext, message, tokenRepresentation);
        }

        @Test
        void shouldTransitionToRequested_whenNegotiationFound() {
            var participantAgent = new ParticipantAgent("counterPartyId", Map.of("claim", "value"), emptyMap());
            var tokenRepresentation = tokenRepresentation();
            var contractOffer = contractOffer();
            var negotiation = contractNegotiationBuilder().state(OFFERED.code()).type(PROVIDER).contractOffer(contractOffer()).build();
            var message = ContractRequestMessage.Builder.newInstance()
                    .callbackAddress("callbackAddress")
                    .protocol("protocol")
                    .processId("consumerPid")
                    .contractOffer(contractOffer)
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .build();

            var offerId = ContractOfferId.create("any", "any");
            var contractPolicy = createPolicy();
            var validatableOffer = ValidatableConsumerOffer.Builder.newInstance().offerId(offerId)
                    .accessPolicy(createPolicy()).contractPolicy(contractPolicy).contractDefinition(createContractDefinition()).build();
            when(consumerOfferResolver.resolveOffer(participantContext.getId(), contractOffer.getId())).thenReturn(ServiceResult.success(validatableOffer));
            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById(any())).thenReturn(negotiation);
            when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(negotiation));
            when(validationService.validateInitialOffer(participantAgent, validatableOffer)).thenReturn(Result.success());
            when(validationService.validateRequest(any(), isA(ContractNegotiation.class))).thenReturn(Result.success());

            var result = service.notifyRequested(participantContext, message, tokenRepresentation);

            assertThat(result).isSucceeded();
            verify(store).findByIdAndLease("consumerPid");
            var calls = ArgumentCaptor.forClass(ContractNegotiation.class);
            verify(store).save(calls.capture());
            assertThat(calls.getAllValues()).anySatisfy(n -> {
                assertThat(n.getState()).isEqualTo(REQUESTED.code());
                assertThat(n.getProtocol()).isEqualTo(message.getProtocol());
                assertThat(n.getContractOffers()).hasSize(2);
                assertThat(n.getClaims()).isEqualTo(Map.of("claim", "value"));
                assertThat(n.getLastContractOffer()).usingRecursiveComparison().isEqualTo(ContractOffer.Builder.newInstance()
                        .id(offerId.toString())
                        .policy(contractPolicy.toBuilder().type(PolicyType.OFFER).target(offerId.assetIdPart()).build())
                        .assetId(offerId.assetIdPart())
                        .build());
            });
            verify(listener).requested(any());
            verify(validationService).validateInitialOffer(participantAgent, validatableOffer);
            verify(transactionContext, atLeastOnce()).execute(any(TransactionContext.ResultTransactionBlock.class));
        }

        @Test
        void shouldReturnNotFound_whenNegotiationBelongsToAnotherParticipantContext() {
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var contractOffer = contractOffer();
            var negotiation = contractNegotiationBuilder().participantContextId("otherParticipantContextId")
                    .state(OFFERED.code()).type(PROVIDER).contractOffer(contractOffer()).build();
            var message = ContractRequestMessage.Builder.newInstance()
                    .callbackAddress("callbackAddress")
                    .protocol("protocol")
                    .processId("providerPid")
                    .contractOffer(contractOffer)
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .build();

            var validatableOffer = ValidatableConsumerOffer.Builder.newInstance().offerId(ContractOfferId.create("any", "any"))
                    .accessPolicy(createPolicy()).contractPolicy(createPolicy()).contractDefinition(createContractDefinition()).build();
            when(consumerOfferResolver.resolveOffer(participantContext.getId(), contractOffer.getId())).thenReturn(ServiceResult.success(validatableOffer));
            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(validationService.validateInitialOffer(participantAgent, validatableOffer)).thenReturn(Result.success());
            when(store.findById("providerPid")).thenReturn(negotiation);

            var result = service.notifyRequested(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(NOT_FOUND);
            verify(store, never()).findByIdAndLease(any());
            verify(store, never()).save(any());
            verifyNoInteractions(listener);
        }

        @Test
        void shouldReturnNotFound_whenOfferNotFound() {
            var tokenRepresentation = tokenRepresentation();
            var contractOffer = contractOffer();
            var message = ContractRequestMessage.Builder.newInstance()
                    .callbackAddress("callbackAddress")
                    .protocol("protocol")
                    .contractOffer(contractOffer)
                    .consumerPid("consumerPid")
                    .build();
            var validatableOffer = mock(ValidatableConsumerOffer.class);

            when(validatableOffer.getContractPolicy()).thenReturn(createPolicy());
            when(consumerOfferResolver.resolveOffer(participantContext.getId(), contractOffer.getId())).thenReturn(ServiceResult.notFound(""));

            var result = service.notifyRequested(participantContext, message, tokenRepresentation);

            assertThat(result)
                    .isFailed()
                    .extracting(ServiceFailure::getReason)
                    .isEqualTo(NOT_FOUND);
        }

        @Test
        void shouldReturnBadRequest_whenInitialOfferIsNotValid() {
            var message = ContractRequestMessage.Builder.newInstance()
                    .callbackAddress("callbackAddress")
                    .protocol("protocol")
                    .contractOffer(contractOffer())
                    .consumerPid("consumerPid")
                    .build();

            var validatableOffer = createValidatableConsumerOffer();
            when(consumerOfferResolver.resolveOffer(any(), any())).thenReturn(ServiceResult.success(validatableOffer));
            when(protocolTokenValidator.verify(eq(participantContext), any(), any(), eq(message)))
                    .thenReturn(ServiceResult.success(participantAgent()));
            when(validationService.validateInitialOffer(any(), any())).thenReturn(Result.failure("inital offer not valid"));

            var result = service.notifyRequested(participantContext, message, tokenRepresentation());

            assertThat(result).isFailed();
            verify(store, never()).findByIdAndLease(any());
            verify(store, never()).save(any());
            verifyNoInteractions(listener);
        }
    }

    @Nested
    class NotifyOffered {

        @Test
        void shouldInitiateNegotiation_whenNegotiationDoesNotExist() {
            var tokenRepresentation = tokenRepresentation();
            var contractOffer = contractOffer();
            var message = ContractOfferMessage.Builder.newInstance()
                    .callbackAddress("callbackAddress")
                    .protocol("protocol")
                    .contractOffer(contractOffer)
                    .providerPid("providerPid")
                    .build();
            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message)))
                    .thenReturn(ServiceResult.success(participantAgent()));

            var result = service.notifyOffered(participantContext, message, tokenRepresentation);

            assertThat(result).isSucceeded();
            var calls = ArgumentCaptor.forClass(ContractNegotiation.class);
            verify(store, never()).findByIdAndLease(any());
            verify(store).save(calls.capture());
            assertThat(calls.getAllValues()).anySatisfy(n -> {
                assertThat(n.getState()).isEqualTo(OFFERED.code());
                assertThat(n.getType()).isEqualTo(CONSUMER);
                assertThat(n.getCounterPartyId()).isEqualTo("counterPartyId");
                assertThat(n.getCounterPartyAddress()).isEqualTo(message.getCallbackAddress());
                assertThat(n.getProtocol()).isEqualTo(message.getProtocol());
                assertThat(n.getCorrelationId()).isEqualTo(message.getConsumerPid());
                assertThat(n.getContractOffers()).hasSize(1);
                assertThat(n.getLastContractOffer()).isEqualTo(contractOffer);
            });
            verify(listener).offered(any());
            verifyNoInteractions(validationService, consumerOfferResolver);
            verify(transactionContext, atLeastOnce()).execute(any(TransactionContext.ResultTransactionBlock.class));
        }

        @Test
        void shouldTransitionToOffered_whenNegotiationAlreadyExist() {
            var processId = "providerPid";
            var participantAgent = participantAgent();
            var tokenRepresentation = tokenRepresentation();
            var contractOffer = contractOffer();
            var message = ContractOfferMessage.Builder.newInstance()
                    .callbackAddress("callbackAddress")
                    .protocol("protocol")
                    .contractOffer(contractOffer)
                    .processId("providerPid")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .build();
            var negotiation = contractNegotiationBuilder().type(CONSUMER).state(REQUESTED.code()).contractOffer(contractOffer()).build();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message)))
                    .thenReturn(ServiceResult.success(participantAgent));
            when(store.findById(processId)).thenReturn(negotiation);
            when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(negotiation));
            when(validationService.validateRequest(participantAgent, negotiation)).thenReturn(Result.success());

            var result = service.notifyOffered(participantContext, message, tokenRepresentation);

            assertThat(result).isSucceeded();
            var updatedNegotiation = result.getContent();
            assertThat(updatedNegotiation.getContractOffers()).hasSize(2);
            assertThat(updatedNegotiation.getLastContractOffer()).isEqualTo(contractOffer);
            verify(store).findByIdAndLease("providerPid");
            verify(listener).offered(any());
            verify(transactionContext, atLeastOnce()).execute(any(TransactionContext.ResultTransactionBlock.class));
        }

        @Test
        void shouldReturnNotFound_whenOfferNotFound() {
            var tokenRepresentation = tokenRepresentation();
            var contractOffer = contractOffer();
            var message = ContractOfferMessage.Builder.newInstance()
                    .callbackAddress("callbackAddress")
                    .protocol("protocol")
                    .contractOffer(contractOffer)
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .build();
            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message)))
                    .thenReturn(ServiceResult.success(participantAgent()));
            when(store.findByIdAndLease(any())).thenReturn(StoreResult.notFound("not found"));

            var result = service.notifyOffered(participantContext, message, tokenRepresentation);

            assertThat(result)
                    .isFailed()
                    .extracting(ServiceFailure::getReason)
                    .isEqualTo(NOT_FOUND);
        }
    }

    @Test
    void notifyAccepted_shouldTransitionToAccepted() {
        var contractNegotiation = createContractNegotiationOffered();
        var participantAgent = participantAgent();
        var tokenRepresentation = tokenRepresentation();
        var message = ContractNegotiationEventMessage.Builder.newInstance()
                .protocol("protocol")
                .counterPartyAddress("http://any")
                .processId("processId")
                .consumerPid("consumerPid")
                .providerPid("providerPid")
                .type(ContractNegotiationEventMessage.Type.ACCEPTED)
                .policy(Policy.Builder.newInstance().build())
                .build();
        when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message)))
                .thenReturn(ServiceResult.success(participantAgent));
        when(store.findById(any())).thenReturn(contractNegotiation);
        when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(contractNegotiation));
        when(validationService.validateRequest(eq(participantAgent), any(ContractNegotiation.class))).thenReturn(Result.success());

        var result = service.notifyAccepted(participantContext, message, tokenRepresentation);

        assertThat(result).isSucceeded();
        verify(store).findById("processId");
        verify(store).findByIdAndLease("processId");
        verify(store).save(argThat(negotiation -> negotiation.getState() == ACCEPTED.code()));
        verify(validationService).validateRequest(participantAgent, contractNegotiation);
        verify(listener).accepted(any());
        verify(transactionContext, atLeastOnce()).execute(any(TransactionContext.ResultTransactionBlock.class));
    }

    @Nested
    class NotifyAgreed {

        @Test
        void shouldReturnBadRequest_whenConsumerIsNotTheParticipant() {
            var negotiation = contractNegotiationBuilder().type(CONSUMER).state(REQUESTED.code())
                    .contractOffer(contractOffer()).build();
            var participantAgent = new ParticipantAgent("providerId", emptyMap(), emptyMap());
            var tokenRepresentation = tokenRepresentation();
            var message = ContractAgreementMessage.Builder.newInstance()
                    .protocol("protocol")
                    .counterPartyAddress("http://any")
                    .processId("processId")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .contractAgreement(createContractAgreementBuilder().consumerId("another-participant").build())
                    .build();
            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById(any())).thenReturn(negotiation);
            when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(negotiation));
            when(validationService.validateRequest(eq(participantAgent), any(ContractNegotiation.class))).thenReturn(Result.success());
            when(validationService.validateConfirmed(any(), any(), any())).thenReturn(Result.success());

            var result = service.notifyAgreed(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(BAD_REQUEST);
            verify(identityResolver).getParticipantId(negotiation.getParticipantContextId(), negotiation.getProtocol());
            verify(store, never()).save(any());
            verifyNoInteractions(listener);
        }

        @Test
        void shouldTransitionToAgreed() {
            var negotiationConsumerRequested = contractNegotiationBuilder().type(CONSUMER).state(REQUESTED.code())
                    .contractOffer(contractOffer()).build();
            var participantAgent = new ParticipantAgent("counterPartyId", Map.of("claim", "value"), emptyMap());
            var tokenRepresentation = tokenRepresentation();

            var contractAgreement = createContractAgreementBuilder()
                    .build();
            var message = ContractAgreementMessage.Builder.newInstance()
                    .protocol("protocol")
                    .counterPartyAddress("http://any")
                    .processId("processId")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .contractAgreement(contractAgreement)
                    .build();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById(any())).thenReturn(negotiationConsumerRequested);
            when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(negotiationConsumerRequested));
            when(validationService.validateRequest(eq(participantAgent), any(ContractNegotiation.class))).thenReturn(Result.success());
            when(validationService.validateConfirmed(eq(participantAgent), eq(contractAgreement), any(ContractOffer.class))).thenReturn(Result.success());

            var result = service.notifyAgreed(participantContext, message, tokenRepresentation);

            assertThat(result).isSucceeded();
            verify(store).findById("processId");
            verify(store).findByIdAndLease("processId");
            var negotiationCaptor = ArgumentCaptor.forClass(ContractNegotiation.class);
            verify(store).save(negotiationCaptor.capture());
            var storedNegotiation = negotiationCaptor.getValue();
            assertThat(storedNegotiation.stateAsString()).isEqualTo(AGREED.name());
            assertThat(storedNegotiation.getContractAgreement()).satisfies(storedAgreement -> {
                assertThat(storedAgreement.getProviderId()).isEqualTo("providerId");
                assertThat(storedAgreement.getConsumerId()).isEqualTo("consumerId");
                assertThat(storedAgreement.getClaims()).hasSize(1).containsExactly(entry("claim", "value"));
            });
            verify(validationService).validateConfirmed(eq(participantAgent), eq(contractAgreement), any(ContractOffer.class));
            verify(listener).agreed(any());
            verify(transactionContext, atLeastOnce()).execute(any(TransactionContext.ResultTransactionBlock.class));
        }

    }

    @Nested
    class NotifyVerified {

        @Test
        void shouldTransitionToVerifiedAndStoreClaimsInAgreement() {
            Map<String, Object> claims = Map.of("claim", "value");
            var participantAgent = new ParticipantAgent("counterPartyId", claims, emptyMap());
            var tokenRepresentation = tokenRepresentation();
            var negotiation = contractNegotiationBuilder().id("negotiationId").type(PROVIDER).state(AGREED.code())
                    .contractOffer(contractOffer()).contractAgreement(createContractAgreementBuilder().claims(null).build())
                    .build();
            when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(negotiation));
            when(validationService.validateRequest(any(ParticipantAgent.class), any(ContractNegotiation.class))).thenReturn(Result.success());
            var message = ContractAgreementVerificationMessage.Builder.newInstance()
                    .protocol("protocol")
                    .counterPartyAddress("http://any")
                    .processId("processId")
                    .consumerPid("consumerPid")
                    .providerPid("providerPid")
                    .build();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(store.findById(any())).thenReturn(negotiation);
            when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(negotiation));
            when(validationService.validateRequest(any(ParticipantAgent.class), any(ContractNegotiation.class))).thenReturn(Result.success());

            var result = service.notifyVerified(participantContext, message, tokenRepresentation);

            assertThat(result).isSucceeded();
            verify(store).findById("processId");
            verify(store).findByIdAndLease("processId");
            var captor = ArgumentCaptor.forClass(ContractNegotiation.class);
            verify(store).save(captor.capture());
            var storedNegotiation = captor.getValue();
            assertThat(storedNegotiation.stateAsString()).isEqualTo(VERIFIED.name());
            assertThat(storedNegotiation.getContractAgreement().getClaims()).isEqualTo(claims);
            verify(listener).verified(negotiation);
            verify(validationService).validateRequest(same(participantAgent), any(ContractNegotiation.class));
            verify(transactionContext, atLeastOnce()).execute(any(TransactionContext.ResultTransactionBlock.class));
        }
    }

    @Test
    void notifyFinalized_shouldTransitionToFinalized() {
        var contractOffer = contractOffer();
        var negotiation = contractNegotiationBuilder().id("negotiationId").type(CONSUMER).contractOffer(contractOffer).state(VERIFIED.code()).build();

        var message = ContractNegotiationEventMessage.Builder.newInstance()
                .type(ContractNegotiationEventMessage.Type.FINALIZED)
                .protocol("protocol")
                .counterPartyAddress("http://any")
                .processId("processId")
                .consumerPid("consumerPid")
                .providerPid("providerPid")
                .build();
        var tokenRepresentation = tokenRepresentation();

        when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message)))
                .thenReturn(ServiceResult.success(participantAgent()));
        when(store.findById(any())).thenReturn(negotiation);
        when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(negotiation));
        when(validationService.validateRequest(any(ParticipantAgent.class), any(ContractNegotiation.class))).thenReturn(Result.success());

        var result = service.notifyFinalized(participantContext, message, tokenRepresentation);

        assertThat(result).isSucceeded();
        verify(store).findById("processId");
        verify(store).findByIdAndLease("processId");
        verify(store).save(argThat(n -> n.getState() == FINALIZED.code()));
        verify(listener).finalized(negotiation);
        verify(validationService).validateRequest(any(ParticipantAgent.class), any(ContractNegotiation.class));
        verify(transactionContext, atLeastOnce()).execute(any(TransactionContext.ResultTransactionBlock.class));
    }

    @Test
    void notifyTerminated_shouldTransitionToTerminated() {
        var contractOffer = contractOffer();
        var negotiation = contractNegotiationBuilder().id("negotiationId").type(PROVIDER).state(VERIFIED.code()).contractOffer(contractOffer).build();
        var message = ContractNegotiationTerminationMessage.Builder.newInstance()
                .protocol("protocol")
                .processId("processId")
                .consumerPid("consumerPid")
                .providerPid("providerPid")
                .counterPartyAddress("http://any")
                .rejectionReason("any")
                .build();
        var tokenRepresentation = tokenRepresentation();

        when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message)))
                .thenReturn(ServiceResult.success(participantAgent()));
        when(store.findById(any())).thenReturn(negotiation);
        when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(negotiation));
        when(validationService.validateRequest(any(ParticipantAgent.class), any(ContractNegotiation.class))).thenReturn(Result.success());

        var result = service.notifyTerminated(participantContext, message, tokenRepresentation);

        assertThat(result).isSucceeded();
        verify(store).findById("processId");
        verify(store).findByIdAndLease("processId");
        verify(store).save(argThat(n -> n.getState() == TERMINATED.code()));
        verify(listener).terminated(negotiation);
        verify(validationService).validateRequest(any(ParticipantAgent.class), any(ContractNegotiation.class));
        verify(transactionContext, atLeastOnce()).execute(any(TransactionContext.ResultTransactionBlock.class));
    }

    @Test
    void findById_shouldReturnNegotiation_whenValidCounterParty() {
        var id = "negotiationId";
        var participantAgent = participantAgent();
        var tokenRepresentation = tokenRepresentation();
        var contractOffer = contractOffer();
        var negotiation = contractNegotiationBuilder().id(id).type(PROVIDER).contractOffer(contractOffer).state(VERIFIED.code()).build();

        when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), any()))
                .thenReturn(ServiceResult.success(participantAgent));
        when(store.findById(id)).thenReturn(negotiation);
        when(validationService.validateRequest(participantAgent, negotiation)).thenReturn(Result.success());

        var message = ContractNegotiationRequestMessage.Builder.newInstance().negotiationId(id).protocol("protocol").build();
        var result = service.findById(participantContext, message, tokenRepresentation);

        assertThat(result)
                .isSucceeded()
                .isEqualTo(negotiation);
    }

    @Test
    void findById_shouldReturnNotFound_whenNegotiationNotFound() {
        var tokenRepresentation = tokenRepresentation();
        when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), any()))
                .thenReturn(ServiceResult.success(participantAgent()));
        when(store.findById(any())).thenReturn(null);

        var message = ContractNegotiationRequestMessage.Builder.newInstance().negotiationId("invalidId").protocol("protocol").build();
        var result = service.findById(participantContext, message, tokenRepresentation);

        assertThat(result)
                .isFailed()
                .extracting(ServiceFailure::getReason)
                .isEqualTo(NOT_FOUND);
    }

    @Test
    void findById_shouldReturnBadRequest_whenCounterPartyUnauthorized() {
        var id = "negotiationId";
        var participantAgent = participantAgent();
        var tokenRepresentation = tokenRepresentation();
        var contractOffer = contractOffer();

        when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), any())).thenReturn(ServiceResult.success(participantAgent));

        var negotiation = contractNegotiationBuilder().id(id).type(PROVIDER).contractOffer(contractOffer).state(VERIFIED.code()).build();

        when(store.findById(id)).thenReturn(negotiation);
        when(validationService.validateRequest(participantAgent, negotiation)).thenReturn(Result.failure("validation error"));

        var message = ContractNegotiationRequestMessage.Builder.newInstance().negotiationId(id).protocol("protocol").build();

        var result = service.findById(participantContext, message, tokenRepresentation);

        assertThat(result)
                .isFailed()
                .extracting(ServiceFailure::getReason)
                .isEqualTo(BAD_REQUEST);
    }

    @ParameterizedTest
    @ArgumentsSource(NotifyArguments.class)
    <M extends ProtocolRemoteMessage> void notify_shouldReturnNotFound_whenNotFound(MethodCall<M> methodCall, M message) {
        var tokenRepresentation = tokenRepresentation();
        when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message)))
                .thenReturn(ServiceResult.success(participantAgent()));
        when(store.findByIdAndLease(any())).thenReturn(StoreResult.notFound("not found"));

        // currently ContractRequestMessage cannot happen on an already existing negotiation
        if (!(message instanceof ContractRequestMessage)) {
            var result = methodCall.call(service, participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(NOT_FOUND);
            verify(store, never()).save(any());
            verifyNoInteractions(listener);
        }
    }

    @ParameterizedTest
    @ArgumentsSource(NotifyArguments.class)
    <M extends ProtocolRemoteMessage> void notify_shouldReturnUnavailable_whenNegotiationIsLeased(MethodCall<M> methodCall, M message) {
        var tokenRepresentation = tokenRepresentation();
        var validatableOffer = createValidatableConsumerOffer();
        when(consumerOfferResolver.resolveOffer(any(), any())).thenReturn(ServiceResult.success(validatableOffer));
        when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message)))
                .thenReturn(ServiceResult.success(participantAgent()));
        when(store.findById(any())).thenReturn(createContractNegotiationOffered());
        when(store.findByIdAndLease(any())).thenReturn(StoreResult.alreadyLeased("leased"));
        when(validationService.validateInitialOffer(any(ParticipantAgent.class), isA(ValidatableConsumerOffer.class)))
                .thenReturn(Result.success());
        when(validationService.validateRequest(any(ParticipantAgent.class), any(ContractNegotiation.class))).thenReturn(Result.success());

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
        when(consumerOfferResolver.resolveOffer(any(), any())).thenReturn(ServiceResult.success(createValidatableConsumerOffer()));
        when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenAnswer(i -> {
            verifiedInTransaction.add(inTransaction.get());
            return ServiceResult.success(participantAgent());
        });
        when(store.findById(any())).thenReturn(createContractNegotiationOffered());
        when(store.findByIdAndLease(any())).thenReturn(StoreResult.alreadyLeased("leased"));
        when(validationService.validateInitialOffer(any(ParticipantAgent.class), isA(ValidatableConsumerOffer.class)))
                .thenReturn(Result.success());
        when(validationService.validateRequest(any(ParticipantAgent.class), any(ContractNegotiation.class))).thenReturn(Result.success());

        methodCall.call(service, participantContext, message, tokenRepresentation);

        assertThat(verifiedInTransaction).containsExactly(false);
        verify(store).findByIdAndLease(any());
    }

    @ParameterizedTest
    @ArgumentsSource(NotifyArguments.class)
    <M extends ProtocolRemoteMessage> void notify_shouldReturnBadRequestWithoutLeasing_whenRequestValidationFails(MethodCall<M> methodCall, M message) {
        var tokenRepresentation = tokenRepresentation();
        var validatableOffer = createValidatableConsumerOffer();
        when(consumerOfferResolver.resolveOffer(any(), any())).thenReturn(ServiceResult.success(validatableOffer));
        when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message)))
                .thenReturn(ServiceResult.success(participantAgent()));
        when(store.findById(any())).thenReturn(createContractNegotiationOffered());
        when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(createContractNegotiationOffered()));
        when(validationService.validateRequest(any(ParticipantAgent.class), any(ContractNegotiation.class)))
                .thenReturn(Result.failure("validation error"));
        when(validationService.validateInitialOffer(any(ParticipantAgent.class), isA(ValidatableConsumerOffer.class)))
                .thenReturn(Result.success());

        var result = methodCall.call(service, participantContext, message, tokenRepresentation);

        assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(BAD_REQUEST);
        verify(store, never()).findByIdAndLease(any());
        verify(store, never()).breakLease(any());
        verifyNoInteractions(listener);
    }

    @ParameterizedTest
    @ArgumentsSource(NotifyArguments.class)
    <M extends ProtocolRemoteMessage> void notify_shouldReturnUnauthorized_whenTokenValidationFails(MethodCall<M> methodCall, M message) {
        var tokenRepresentation = tokenRepresentation();
        var validatableOffer = mock(ValidatableConsumerOffer.class);

        when(validatableOffer.getContractPolicy()).thenReturn(createPolicy());
        when(validatableOffer.getContractDefinition()).thenReturn(createContractDefinition());
        when(consumerOfferResolver.resolveOffer(any(), any())).thenReturn(ServiceResult.success(validatableOffer));
        when(store.findById(any())).thenReturn(createContractNegotiationOffered());
        when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any(), eq(message))).thenReturn(ServiceResult.unauthorized("unauthorized"));

        var result = methodCall.call(service, participantContext, message, tokenRepresentation);

        assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(UNAUTHORIZED);
        verify(store, never()).findByIdAndLease(any());
        verify(store, never()).save(any());
        verifyNoInteractions(listener);
    }

    @ParameterizedTest
    @ArgumentsSource(NotifyArguments.class)
    <M extends ProtocolRemoteMessage> void notify_shouldReturnNotFound_whenParticipantContextNotMatch(MethodCall<M> methodCall, M message) {
        var tokenRepresentation = tokenRepresentation();

        var cn = createContractNegotiationOffered();
        when(store.findById(any())).thenReturn(cn);
        when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(cn));
        var wrongParticipantContext = ParticipantContext.Builder.newInstance()
                .id("wrongParticipantContext")
                .identity("wrongParticipantId")
                .build();
        when(protocolTokenValidator.verify(eq(wrongParticipantContext), eq(tokenRepresentation), any(), eq(message)))
                .thenReturn(ServiceResult.success(participantAgent()));
        if (!(message instanceof ContractRequestMessage)) {
            var result = methodCall.call(service, wrongParticipantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(NOT_FOUND);
            verify(store, never()).findByIdAndLease(any());
            verify(store, never()).save(any());
            verifyNoInteractions(listener);
        }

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

    private ParticipantAgent participantAgent() {
        return new ParticipantAgent("counterPartyId", emptyMap(), emptyMap());
    }

    private ContractNegotiation createContractNegotiationOffered() {
        var lastOffer = contractOffer();

        return contractNegotiationBuilder()
                .state(OFFERED.code())
                .type(CONSUMER)
                .contractOffer(lastOffer).build();
    }

    private ContractNegotiation.Builder contractNegotiationBuilder() {
        return ContractNegotiation.Builder.newInstance()
                .id(UUID.randomUUID().toString())
                .correlationId("processId")
                .counterPartyId("connectorId")
                .counterPartyAddress("counterPartyAddress")
                .protocol("protocol")
                .participantContextId(participantContext.getId())
                .stateTimestamp(Instant.now().toEpochMilli());
    }

    private TokenRepresentation tokenRepresentation() {
        return TokenRepresentation.Builder.newInstance()
                .token(UUID.randomUUID().toString())
                .build();
    }


    interface TestFunctions {
        static ContractOffer contractOffer() {
            return ContractOffer.Builder.newInstance()
                    .id(ContractOfferId.create("1", "test-asset-id").toString())
                    .policy(createPolicy())
                    .assetId("assetId")
                    .build();
        }

        static Policy createPolicy() {
            return Policy.Builder.newInstance().build();
        }

        static ContractDefinition createContractDefinition() {
            return ContractDefinition.Builder.newInstance()
                    .accessPolicyId("accessPolicyID")
                    .contractPolicyId("contractPolicyId")
                    .participantContextId("participantContextId")
                    .build();
        }
    }

    private static class NotifyArguments implements ArgumentsProvider {

        @Override
        public @NonNull Stream<? extends Arguments> provideArguments(@NonNull ParameterDeclarations parameters, @NonNull ExtensionContext context) {
            MethodCall<ContractRequestMessage> requested = ContractNegotiationProtocolService::notifyRequested;
            MethodCall<ContractOfferMessage> offered = ContractNegotiationProtocolService::notifyOffered;
            MethodCall<ContractAgreementMessage> agreed = ContractNegotiationProtocolService::notifyAgreed;
            MethodCall<ContractNegotiationEventMessage> accepted = ContractNegotiationProtocolService::notifyAccepted;
            MethodCall<ContractAgreementVerificationMessage> verified = ContractNegotiationProtocolService::notifyVerified;
            MethodCall<ContractNegotiationEventMessage> finalized = ContractNegotiationProtocolService::notifyFinalized;
            MethodCall<ContractNegotiationTerminationMessage> terminated = ContractNegotiationProtocolService::notifyTerminated;
            return Stream.of(
                    Arguments.of(requested, ContractRequestMessage.Builder.newInstance()
                            .callbackAddress("callbackAddress")
                            .counterPartyAddress("counterPartyAddress")
                            .protocol("protocol")
                            .contractOffer(contractOffer())
                            .consumerPid("consumerPid")
                            .providerPid("providerPid")
                            .build(), PROVIDER, INITIAL),
                    Arguments.of(offered, ContractOfferMessage.Builder.newInstance()
                            .callbackAddress("callbackAddress")
                            .protocol("protocol")
                            .contractOffer(contractOffer())
                            .consumerPid("consumerPid")
                            .providerPid("providerPid")
                            .build(), CONSUMER, REQUESTED),
                    Arguments.of(agreed, ContractAgreementMessage.Builder.newInstance()
                            .protocol("protocol")
                            .counterPartyAddress("http://any")
                            .consumerPid("consumerPid")
                            .providerPid("providerPid")
                            .contractAgreement(ContractAgreement.Builder.newInstance()
                                    .assetId("assetId")
                                    .consumerId("consumerId")
                                    .providerId("providerId")
                                    .policy(Policy.Builder.newInstance().build())
                                    .build())
                            .build(), CONSUMER, ACCEPTED),
                    Arguments.of(accepted, ContractNegotiationEventMessage.Builder.newInstance()
                            .type(ContractNegotiationEventMessage.Type.ACCEPTED)
                            .protocol("protocol")
                            .counterPartyAddress("http://any")
                            .consumerPid("consumerPid")
                            .providerPid("providerPid")
                            .policy(Policy.Builder.newInstance().build())
                            .build(), PROVIDER, OFFERED),
                    Arguments.of(verified, ContractAgreementVerificationMessage.Builder.newInstance()
                            .protocol("protocol")
                            .counterPartyAddress("http://any")
                            .consumerPid("consumerPid")
                            .providerPid("providerPid")
                            .build(), PROVIDER, AGREED),
                    Arguments.of(finalized, ContractNegotiationEventMessage.Builder.newInstance()
                            .type(ContractNegotiationEventMessage.Type.FINALIZED)
                            .protocol("protocol")
                            .counterPartyAddress("http://any")
                            .consumerPid("consumerPid")
                            .providerPid("providerPid")
                            .build(), CONSUMER, VERIFIED),
                    Arguments.of(terminated, ContractNegotiationTerminationMessage.Builder.newInstance()
                            .protocol("protocol")
                            .consumerPid("consumerPid")
                            .providerPid("providerPid")
                            .counterPartyAddress("http://any")
                            .rejectionReason("any")
                            .build(), PROVIDER, INITIAL)
            );
        }

    }

    @Nested
    class IdempotencyProcessStateReplication {

        @ParameterizedTest
        @ArgumentsSource(NotifyArguments.class)
        <M extends ProcessRemoteMessage> void notify_shouldStoreReceivedMessageId(MethodCall<M> methodCall, M message,
                                                                                  ContractNegotiation.Type type,
                                                                                  ContractNegotiationStates currentState) {
            var offer = contractOffer();
            var negotiation = contractNegotiationBuilder().state(currentState.code()).type(type).contractOffer(offer)
                    .contractAgreement(createContractAgreementBuilder().build()).build();
            var validatableOffer = createValidatableConsumerOffer();
            when(consumerOfferResolver.resolveOffer(any(), any())).thenReturn(ServiceResult.success(validatableOffer));
            when(protocolTokenValidator.verify(any(), any(), any(), eq(message)))
                    .thenReturn(ServiceResult.success(participantAgent()));
            when(store.findById(any())).thenReturn(negotiation);
            when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(negotiation));
            when(validationService.validateRequest(any(ParticipantAgent.class), any(ContractNegotiation.class))).thenReturn(Result.success());
            when(validationService.validateInitialOffer(any(ParticipantAgent.class), isA(ValidatableConsumerOffer.class)))
                    .thenAnswer(i -> Result.success());
            when(validationService.validateConfirmed(any(ParticipantAgent.class), any(), any())).thenAnswer(i -> Result.success(negotiation));

            var result = methodCall.call(service, participantContext, message, tokenRepresentation());

            assertThat(result).isSucceeded();
            var captor = ArgumentCaptor.forClass(ContractNegotiation.class);
            verify(store).save(captor.capture());
            var storedNegotiation = captor.getValue();
            assertThat(storedNegotiation.getProtocolMessages().isAlreadyReceived(message.getId())).isTrue();
        }

        @ParameterizedTest
        @ArgumentsSource(NotifyArguments.class)
        <M extends ProcessRemoteMessage> void notify_shouldIgnoreMessage_whenAlreadyReceived(MethodCall<M> methodCall, M message,
                                                                                             ContractNegotiation.Type type,
                                                                                             ContractNegotiationStates currentState) {
            var offer = contractOffer();
            var negotiation = contractNegotiationBuilder().state(currentState.code()).type(type).contractOffer(offer).build();
            negotiation.protocolMessageReceived(message.getId());
            var validatableOffer = createValidatableConsumerOffer();
            when(consumerOfferResolver.resolveOffer(any(), any())).thenReturn(ServiceResult.success(validatableOffer));
            when(protocolTokenValidator.verify(any(), any(), any(), eq(message)))
                    .thenReturn(ServiceResult.success(participantAgent()));
            when(store.findById(any())).thenReturn(negotiation);
            when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(negotiation));
            when(store.breakLease(any())).thenReturn(StoreResult.success());
            when(validationService.validateRequest(any(ParticipantAgent.class), any(ContractNegotiation.class))).thenReturn(Result.success());
            when(validationService.validateInitialOffer(any(ParticipantAgent.class), any(ValidatableConsumerOffer.class)))
                    .thenAnswer(i -> Result.success());
            when(validationService.validateConfirmed(any(ParticipantAgent.class), any(), any())).thenAnswer(i -> Result.success(negotiation));

            var result = methodCall.call(service, participantContext, message, tokenRepresentation());

            assertThat(result).isSucceeded();
            verify(store).breakLease(negotiation);
            verifyNoInteractions(listener);
        }

        @ParameterizedTest
        @ArgumentsSource(NotifyArguments.class)
        <M extends ProcessRemoteMessage> void notify_shouldReturnBadRequest_whenFinalizedState(MethodCall<M> methodCall, M message,
                                                                                             ContractNegotiation.Type type) {
            var offer = contractOffer();
            var negotiation = contractNegotiationBuilder().state(FINALIZED.code()).type(type).contractOffer(offer).build();
            var validatableOffer = createValidatableConsumerOffer();
            when(consumerOfferResolver.resolveOffer(any(), any())).thenReturn(ServiceResult.success(validatableOffer));
            when(protocolTokenValidator.verify(any(), any(), any(), eq(message)))
                    .thenReturn(ServiceResult.success(participantAgent()));
            when(store.findById(any())).thenReturn(negotiation);
            when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(negotiation));
            when(validationService.validateRequest(any(ParticipantAgent.class), any(ContractNegotiation.class))).thenReturn(Result.success());
            when(validationService.validateInitialOffer(any(ParticipantAgent.class), any(ValidatableConsumerOffer.class)))
                    .thenAnswer(i -> Result.success());
            when(validationService.validateConfirmed(any(ParticipantAgent.class), any(), any())).thenAnswer(i -> Result.success(negotiation));

            var result = methodCall.call(service, participantContext, message, tokenRepresentation());

            assertThat(result).isFailed().satisfies(failure -> {
                assertThat(failure.getReason()).isEqualTo(BAD_REQUEST);
            });
            verifyNoInteractions(listener);
        }

        @ParameterizedTest
        @ArgumentsSource(NotReadyYetArguments.class)
        <M extends ProcessRemoteMessage> void notify_shouldReturnUnavailable_whenNegotiationIsStillSendingItsOwnMessage(
                MethodCall<M> methodCall, M message, ContractNegotiation.Type type, ContractNegotiationStates sendingState) {
            var offer = contractOffer();
            var negotiation = contractNegotiationBuilder().state(sendingState.code()).type(type).contractOffer(offer).build();
            var validatableOffer = createValidatableConsumerOffer();
            when(consumerOfferResolver.resolveOffer(any(), any())).thenReturn(ServiceResult.success(validatableOffer));
            when(protocolTokenValidator.verify(any(), any(), any(), eq(message)))
                    .thenReturn(ServiceResult.success(participantAgent()));
            when(store.findById(any())).thenReturn(negotiation);
            when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(negotiation));
            when(validationService.validateRequest(any(ParticipantAgent.class), any(ContractNegotiation.class))).thenReturn(Result.success());
            when(validationService.validateInitialOffer(any(ParticipantAgent.class), any(ValidatableConsumerOffer.class)))
                    .thenAnswer(i -> Result.success());
            when(validationService.validateConfirmed(any(ParticipantAgent.class), any(), any())).thenAnswer(i -> Result.success(negotiation));

            var result = methodCall.call(service, participantContext, message, tokenRepresentation());

            // the message arrived before the acknowledgement of the negotiation's own message: the counter-party retries it
            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(UNAVAILABLE);
            assertThat(negotiation.getState()).isEqualTo(sendingState.code());
            verify(store, never()).save(any());
            verify(store).breakLease(negotiation);
            verifyNoInteractions(listener);
        }

        @ParameterizedTest
        @ArgumentsSource(NotifyArguments.class)
        <M extends ProcessRemoteMessage> void notify_shouldReturnBadRequest_whenTerminatedState(MethodCall<M> methodCall, M message,
                                                                                              ContractNegotiation.Type type) {
            var offer = contractOffer();
            var negotiation = contractNegotiationBuilder().state(TERMINATED.code()).type(type).contractOffer(offer).build();
            var validatableOffer = createValidatableConsumerOffer();
            when(consumerOfferResolver.resolveOffer(any(), any())).thenReturn(ServiceResult.success(validatableOffer));
            when(protocolTokenValidator.verify(any(), any(), any(), eq(message)))
                    .thenReturn(ServiceResult.success(participantAgent()));
            when(store.findById(any())).thenReturn(negotiation);
            when(store.findByIdAndLease(any())).thenReturn(StoreResult.success(negotiation));
            when(validationService.validateRequest(any(ParticipantAgent.class), any(ContractNegotiation.class))).thenReturn(Result.success());
            when(validationService.validateInitialOffer(any(ParticipantAgent.class), any(ValidatableConsumerOffer.class)))
                    .thenAnswer(i -> Result.success());
            when(validationService.validateConfirmed(any(ParticipantAgent.class), any(), any())).thenAnswer(i -> Result.success(negotiation));

            var result = methodCall.call(service, participantContext, message, tokenRepresentation());

            assertThat(result).isFailed().satisfies(failure -> {
                assertThat(failure.getReason()).isEqualTo(BAD_REQUEST);
            });
            verifyNoInteractions(listener);
        }
    }

    /**
     * The messages of {@link NotifyArguments}, each with the sending states in which it arrives before the
     * acknowledgement of the receiver's own preceding message.
     */
    private static class NotReadyYetArguments implements ArgumentsProvider {

        @Override
        public @NonNull Stream<? extends Arguments> provideArguments(@NonNull ParameterDeclarations parameters, @NonNull ExtensionContext context) {
            return new NotifyArguments().provideArguments(parameters, context)
                    .flatMap(arguments -> {
                        var values = arguments.get();
                        return sendingStates(values[1]).stream()
                                .map(state -> Arguments.of(values[0], values[1], values[2], state));
                    });
        }

        private static List<ContractNegotiationStates> sendingStates(Object message) {
            if (message instanceof ContractRequestMessage) {
                return List.of(OFFERING);
            }
            if (message instanceof ContractOfferMessage) {
                return List.of(REQUESTING);
            }
            if (message instanceof ContractAgreementMessage) {
                return List.of(REQUESTING, ACCEPTING);
            }
            if (message instanceof ContractAgreementVerificationMessage) {
                return List.of(AGREEING);
            }
            if (message instanceof ContractNegotiationEventMessage event) {
                return event.getType() == ContractNegotiationEventMessage.Type.ACCEPTED ? List.of(OFFERING) : List.of(VERIFYING);
            }
            return List.of();
        }
    }

    private ValidatableConsumerOffer createValidatableConsumerOffer() {
        return ValidatableConsumerOffer.Builder.newInstance()
                .offerId(ContractOfferId.create(UUID.randomUUID().toString(), UUID.randomUUID().toString()))
                .accessPolicy(createPolicy()).contractPolicy(createPolicy())
                .contractDefinition(createContractDefinition())
                .build();
    }

    private ContractAgreement.Builder createContractAgreementBuilder() {
        return ContractAgreement.Builder.newInstance()
                .providerId("providerId")
                .consumerId("consumerId")
                .assetId("assetId")
                .policy(Policy.Builder.newInstance().build())
                .participantContextId("participantContextId");
    }

    @FunctionalInterface
    private interface MethodCall<M extends ProtocolRemoteMessage> {
        ServiceResult<?> call(ContractNegotiationProtocolService service, ParticipantContext participantContext, M message, TokenRepresentation token);
    }
}
