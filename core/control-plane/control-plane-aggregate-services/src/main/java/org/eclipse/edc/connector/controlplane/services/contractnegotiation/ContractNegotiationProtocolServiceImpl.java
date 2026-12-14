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
 *       Fraunhofer-Gesellschaft zur Förderung der angewandten Forschung e.V. - implementation for provider offer
 *       Cofinity-X - make participant id extraction dependent on dataspace profile context
 *       Schaeffler AG - GetDspRequest refactor
 *
 */

package org.eclipse.edc.connector.controlplane.services.contractnegotiation;

import io.opentelemetry.instrumentation.annotations.WithSpan;
import org.eclipse.edc.connector.controlplane.contract.spi.negotiation.observe.ContractNegotiationObservable;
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
import org.eclipse.edc.connector.controlplane.contract.spi.types.offer.ContractOffer;
import org.eclipse.edc.connector.controlplane.contract.spi.types.protocol.ContractRemoteMessage;
import org.eclipse.edc.connector.controlplane.contract.spi.validation.ContractValidationService;
import org.eclipse.edc.connector.controlplane.contract.spi.validation.ValidatableConsumerOffer;
import org.eclipse.edc.connector.controlplane.services.spi.contractnegotiation.ContractNegotiationProtocolService;
import org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolTokenValidator;
import org.eclipse.edc.controlplane.ProtocolRemoteMessage;
import org.eclipse.edc.participant.spi.ParticipantAgent;
import org.eclipse.edc.participantcontext.spi.identity.ParticipantIdentityResolver;
import org.eclipse.edc.participantcontext.spi.types.ParticipantContext;
import org.eclipse.edc.policy.model.Policy;
import org.eclipse.edc.policy.model.PolicyType;
import org.eclipse.edc.spi.iam.TokenRepresentation;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.result.Result;
import org.eclipse.edc.spi.result.ServiceResult;
import org.eclipse.edc.spi.result.StoreFailure;
import org.eclipse.edc.spi.result.StoreResult;
import org.eclipse.edc.spi.telemetry.Telemetry;
import org.eclipse.edc.transaction.spi.TransactionContext;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import static java.lang.String.format;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiation.Type.CONSUMER;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiation.Type.PROVIDER;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiationStates.ACCEPTING;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiationStates.AGREEING;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiationStates.OFFERING;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiationStates.REQUESTING;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiationStates.VERIFYING;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiationStates.isFinal;
import static org.eclipse.edc.participantcontext.spi.types.ParticipantResource.queryByParticipantContextId;
import static org.eclipse.edc.spi.query.Criterion.criterion;

public class ContractNegotiationProtocolServiceImpl implements ContractNegotiationProtocolService {

    private final ContractNegotiationStore store;
    private final TransactionContext transactionContext;
    private final ContractValidationService validationService;
    private final ConsumerOfferResolver consumerOfferResolver;
    private final ProtocolTokenValidator protocolTokenValidator;
    private final ParticipantIdentityResolver identityResolver;
    private final ContractNegotiationObservable observable;
    private final Monitor monitor;
    private final Telemetry telemetry;

    public ContractNegotiationProtocolServiceImpl(ContractNegotiationStore store,
                                                  TransactionContext transactionContext,
                                                  ContractValidationService validationService,
                                                  ConsumerOfferResolver consumerOfferResolver,
                                                  ProtocolTokenValidator protocolTokenValidator,
                                                  ContractNegotiationObservable observable,
                                                  ParticipantIdentityResolver identityResolver,
                                                  Monitor monitor, Telemetry telemetry) {
        this.store = store;
        this.transactionContext = transactionContext;
        this.validationService = validationService;
        this.consumerOfferResolver = consumerOfferResolver;
        this.protocolTokenValidator = protocolTokenValidator;
        this.observable = observable;
        this.identityResolver = identityResolver;
        this.monitor = monitor;
        this.telemetry = telemetry;
    }

    @Override
    @WithSpan
    @NotNull
    public ServiceResult<ContractNegotiation> notifyRequested(ParticipantContext participantContext, ContractRequestMessage message, TokenRepresentation tokenRepresentation) {
        return transactionContext.execute(() -> fetchValidatableOffer(participantContext, message))
                .compose(validatableOffer -> verifyRequest(participantContext, tokenRepresentation, validatableOffer.getContractPolicy(), message)
                        .compose(agent -> transactionContext.execute(() -> requested(participantContext, message, validatableOffer, agent))));
    }

    @Override
    @WithSpan
    @NotNull
    public ServiceResult<ContractNegotiation> notifyOffered(ParticipantContext participantContext, ContractOfferMessage message, TokenRepresentation tokenRepresentation) {
        return verifyRequest(participantContext, tokenRepresentation, message.getContractOffer().getPolicy(), message)
                .compose(agent -> transactionContext.execute(() -> {
                    if (message.getConsumerPid() == null) {
                        var negotiation = createNegotiation(participantContext, message, agent.getIdentity(), CONSUMER, message.getCallbackAddress());
                        return offeredAction(message, negotiation);
                    }

                    // the ownership and the counter-party are checked before leasing, so that a negotiation is only
                    // leased for its counter-party
                    return getNegotiation(participantContext, message.getProcessId())
                            .compose(owned -> validateCounterParty(agent, owned))
                            .compose(owned -> onMessageDo(participantContext, message, agent,
                                    negotiation -> offeredAction(message, negotiation)));
                }));
    }

    @Override
    @WithSpan
    @NotNull
    public ServiceResult<ContractNegotiation> notifyAccepted(ParticipantContext participantContext, ContractNegotiationEventMessage message, TokenRepresentation tokenRepresentation) {
        return verifyMessageOnNegotiation(participantContext, message, tokenRepresentation)
                .compose(agent -> transactionContext.execute(() -> onMessageDo(participantContext, message, agent, negotiation -> acceptedAction(message, negotiation))));
    }

    @Override
    @WithSpan
    @NotNull
    public ServiceResult<ContractNegotiation> notifyAgreed(ParticipantContext participantContext, ContractAgreementMessage message, TokenRepresentation tokenRepresentation) {
        return verifyMessageOnNegotiation(participantContext, message, tokenRepresentation)
                .compose(agent -> transactionContext.execute(() -> onMessageDo(participantContext, message, agent, negotiation -> agreedAction(message, negotiation, agent))));
    }

    @Override
    @WithSpan
    @NotNull
    public ServiceResult<ContractNegotiation> notifyVerified(ParticipantContext participantContext, ContractAgreementVerificationMessage message, TokenRepresentation tokenRepresentation) {
        return verifyMessageOnNegotiation(participantContext, message, tokenRepresentation)
                .compose(agent -> transactionContext.execute(() -> onMessageDo(participantContext, message, agent, negotiation -> verifiedAction(message, negotiation, agent))));
    }

    @Override
    @WithSpan
    @NotNull
    public ServiceResult<ContractNegotiation> notifyFinalized(ParticipantContext participantContext, ContractNegotiationEventMessage message, TokenRepresentation tokenRepresentation) {
        return verifyMessageOnNegotiation(participantContext, message, tokenRepresentation)
                .compose(agent -> transactionContext.execute(() -> onMessageDo(participantContext, message, agent, negotiation -> finalizedAction(message, negotiation))));
    }

    @Override
    @WithSpan
    @NotNull
    public ServiceResult<ContractNegotiation> notifyTerminated(ParticipantContext participantContext, ContractNegotiationTerminationMessage message, TokenRepresentation tokenRepresentation) {
        return verifyMessageOnNegotiation(participantContext, message, tokenRepresentation)
                .compose(agent -> transactionContext.execute(() -> onMessageDo(participantContext, message, agent, negotiation -> terminatedAction(message, negotiation))));
    }

    @Override
    @WithSpan
    @NotNull
    public ServiceResult<ContractNegotiation> findById(ParticipantContext participantContext, ContractNegotiationRequestMessage message, TokenRepresentation tokenRepresentation) {
        return transactionContext.execute(() -> getNegotiation(participantContext, message.getNegotiationId()))
                .compose(contractNegotiation -> verifyRequest(participantContext, tokenRepresentation, contractNegotiation.getLastContractOffer().getPolicy(), message)
                        .compose(agent -> {
                            var result = validationService.validateRequest(agent, contractNegotiation);
                            if (result.failed()) {
                                return ServiceResult.badRequest("Invalid client credentials: " + result.getFailureDetail());
                            }

                            return ServiceResult.success(contractNegotiation);
                        }));
    }

    @NotNull
    private ServiceResult<ContractNegotiation> requested(ParticipantContext participantContext, ContractRequestMessage message,
                                                         ValidatableConsumerOffer validatableOffer, ParticipantAgent agent) {
        var result = validationService.validateInitialOffer(agent, validatableOffer);
        if (result.failed()) {
            monitor.debug("[Provider] Contract offer rejected as invalid: " + result.getFailureDetail());
            return ServiceResult.badRequest("Contract offer is not valid: " + result.getFailureDetail());
        }

        var offerId = validatableOffer.getOfferId();
        var contractOffer = ContractOffer.Builder.newInstance()
                .id(offerId.toString())
                .policy(validatableOffer.getTargetedContractPolicy().toBuilder().type(PolicyType.OFFER).build())
                .assetId(offerId.assetIdPart())
                .build();

        if (message.getProviderPid() == null) {
            var existing = findRequestedBy(participantContext, message.getConsumerPid(), agent.getIdentity());
            if (existing != null) {
                // the consumer sent its initial request again, e.g. because the acknowledgement got
                // lost: it gets the negotiation the first request created, instead of a second one
                return ServiceResult.success(existing);
            }
            var negotiation = createNegotiation(participantContext, message, agent.getIdentity(), PROVIDER, message.getCallbackAddress());
            return requestedAction(message, negotiation, contractOffer, agent);
        }

        // the ownership and the counter-party are checked before leasing, so that a negotiation is only leased for its
        // counter-party
        return getNegotiation(participantContext, message.getProcessId())
                .compose(owned -> validateCounterParty(agent, owned))
                .compose(owned -> onMessageDo(participantContext, message, agent,
                        negotiation -> requestedAction(message, negotiation, contractOffer, agent)));
    }

    /**
     * Verifies the token of a message about an existing negotiation against the policy of its last offer, read in a
     * short transaction, and that the caller is the counter-party of the negotiation, before the negotiation is
     * leased. See {@link #verifyRequest}.
     */
    private ServiceResult<ParticipantAgent> verifyMessageOnNegotiation(ParticipantContext participantContext, ContractRemoteMessage message, TokenRepresentation tokenRepresentation) {
        return transactionContext.execute(() -> getNegotiation(participantContext, message.getProcessId()))
                .compose(negotiation -> verifyRequest(participantContext, tokenRepresentation, negotiation.getLastContractOffer().getPolicy(), message)
                        .compose(agent -> validateCounterParty(agent, negotiation).map(validated -> agent)));
    }

    private ServiceResult<ContractNegotiation> validateCounterParty(ParticipantAgent agent, ContractNegotiation negotiation) {
        var result = validationService.validateRequest(agent, negotiation);
        if (result.failed()) {
            return ServiceResult.badRequest("Invalid client credentials: " + result.getFailureDetail());
        }
        return ServiceResult.success(negotiation);
    }

    @NotNull
    private ServiceResult<ContractNegotiation> onMessageDo(ParticipantContext participantContext, ContractRemoteMessage message,
                                                           ParticipantAgent agent, Function<ContractNegotiation, ServiceResult<ContractNegotiation>> action) {
        var leaseNegotiation = store.findByIdAndLease(message.getProcessId());
        if (leaseNegotiation.failed()) {
            return leaseFailure(leaseNegotiation);
        }

        var negotiation = leaseNegotiation.getContent();
        if (!negotiation.getParticipantContextId().equals(participantContext.getId())) {
            store.breakLease(negotiation);
            return ServiceResult.notFound("No negotiation with id %s found".formatted(negotiation.getId()));
        }

        if (negotiation.shouldIgnoreIncomingMessage(message.getId())) {
            store.breakLease(negotiation);
            return ServiceResult.success(negotiation);
        }

        return action.apply(negotiation)
                .onFailure(f -> store.breakLease(negotiation));
    }

    @NotNull
    private ContractNegotiation createNegotiation(ParticipantContext participantContext, ContractRemoteMessage message, String counterPartyIdentity, ContractNegotiation.Type type, String callbackAddress) {
        return ContractNegotiation.Builder.newInstance()
                .id(UUID.randomUUID().toString())
                .correlationId(message.getConsumerPid())
                .counterPartyId(counterPartyIdentity)
                .counterPartyAddress(callbackAddress)
                .protocol(message.getProtocol())
                .traceContext(telemetry.getCurrentTraceContext())
                .type(type)
                .participantContextId(participantContext.getId())
                .build();
    }

    @NotNull
    private ServiceResult<ValidatableConsumerOffer> fetchValidatableOffer(ParticipantContext participantContext, ContractRequestMessage message) {
        var offerId = message.getContractOffer().getId();

        var result = consumerOfferResolver.resolveOffer(participantContext.getId(), offerId);

        if (result.succeeded() && participantContext.getId().equals(result.getContent().getContractDefinition().getParticipantContextId())) {
            return result;
        }

        if (result.failed()) {
            monitor.debug(() -> "Failed to resolve offer: %s".formatted(result.getFailureDetail()));
        } else {
            monitor.debug(() -> "Offer %s does not belong to participantContext %s".formatted(offerId, participantContext.getId()));
        }

        return ServiceResult.notFound("Not found");
    }

    private ServiceResult<ContractNegotiation> requestedAction(ContractRequestMessage message, ContractNegotiation negotiation, ContractOffer contractOffer, ParticipantAgent agent) {
        if (negotiation.getType().equals(PROVIDER) && negotiation.canBeRequestedProvider()) {
            negotiation.protocolMessageReceived(message.getId());
            negotiation.addContractOffer(contractOffer);
            // the claims of the latest verified request are used, e.g. by the approval of the negotiation
            negotiation.setClaims(agent.getClaims());
            negotiation.transitionRequested();
            return update(negotiation)
                    .onSuccess(i -> observable.invokeForEach(l -> l.requested(negotiation)))
                    .map(i -> negotiation);
        }

        return rejectOrRetryLater(message, negotiation, "negotiation cannot be requested", PROVIDER, OFFERING);
    }

    private ServiceResult<ContractNegotiation> offeredAction(ContractOfferMessage message, ContractNegotiation negotiation) {
        if (negotiation.getType().equals(CONSUMER) && negotiation.canBeOfferedConsumer()) {
            negotiation.protocolMessageReceived(message.getId());
            negotiation.addContractOffer(message.getContractOffer());
            negotiation.transitionOffered();
            return update(negotiation)
                    .onSuccess(i -> observable.invokeForEach(l -> l.offered(negotiation)))
                    .map(i -> negotiation);
        }

        return rejectOrRetryLater(message, negotiation, "negotiation cannot be offered", CONSUMER, REQUESTING);
    }

    @NotNull
    private ServiceResult<ContractNegotiation> acceptedAction(ContractNegotiationEventMessage message, ContractNegotiation negotiation) {
        if (negotiation.canBeAccepted()) {
            negotiation.protocolMessageReceived(message.getId());
            negotiation.transitionAccepted();
            return update(negotiation).onSuccess(i -> observable.invokeForEach(l -> l.accepted(negotiation)))
                    .map(i -> negotiation);
        } else {
            return rejectOrRetryLater(message, negotiation, "negotiation cannot be accepted", PROVIDER, OFFERING);
        }
    }

    /**
     * The agreement received by the consumer must name the consumer's own participant id, as the provider resolves it
     * from the consumer's token.
     */
    private Result<Void> validateConsumer(ContractNegotiation negotiation, ContractAgreement agreement) {
        var participantId = identityResolver.getParticipantId(negotiation.getParticipantContextId(), negotiation.getProtocol());
        if (participantId == null || !participantId.equals(agreement.getConsumerId())) {
            return Result.failure("Consumer in the contract agreement is not the participant");
        }
        return Result.success();
    }

    @NotNull
    private ServiceResult<ContractNegotiation> agreedAction(ContractAgreementMessage message, ContractNegotiation negotiation, ParticipantAgent agent) {
        var agreement = message.getContractAgreement();
        var result = validationService.validateConfirmed(agent, agreement, negotiation.getLastContractOffer());
        if (result.succeeded()) {
            result = validateConsumer(negotiation, agreement);
        }
        if (result.failed()) {
            var msg = "Contract agreement received. Validation failed: " + result.getFailureDetail();
            monitor.debug("[Consumer] " + msg);
            return ServiceResult.badRequest(msg);
        }

        if (negotiation.getType().equals(CONSUMER) && negotiation.canBeAgreedConsumer()) {

            var agreementWithClaims = message.getContractAgreement().toBuilder()
                    .participantContextId(negotiation.getParticipantContextId())
                    .claims(agent.getClaims())
                    .build();

            negotiation.protocolMessageReceived(message.getId());
            negotiation.setContractAgreement(agreementWithClaims);
            negotiation.transitionAgreed();
            return update(negotiation).onSuccess(i -> observable.invokeForEach(l -> l.agreed(negotiation)))
                    .map(i -> negotiation);
        } else {
            return rejectOrRetryLater(message, negotiation, "negotiation cannot be agreed", CONSUMER, REQUESTING, ACCEPTING);
        }
    }

    @NotNull
    private ServiceResult<ContractNegotiation> verifiedAction(ContractAgreementVerificationMessage message, ContractNegotiation negotiation, ParticipantAgent agent) {
        if (negotiation.getType().equals(PROVIDER) && negotiation.canBeVerifiedProvider()) {
            negotiation.protocolMessageReceived(message.getId());
            negotiation.transitionVerified();
            var agreementWithClaims = negotiation.getContractAgreement().toBuilder().claims(agent.getClaims()).build();
            negotiation.setContractAgreement(agreementWithClaims);
            return update(negotiation).onSuccess(i -> observable.invokeForEach(l -> l.verified(negotiation)))
                    .map(i -> negotiation);
        } else {
            return rejectOrRetryLater(message, negotiation, "negotiation cannot be verified", PROVIDER, AGREEING);
        }
    }

    @NotNull
    private ServiceResult<ContractNegotiation> finalizedAction(ContractNegotiationEventMessage message, ContractNegotiation negotiation) {
        if (negotiation.getType().equals(CONSUMER) && negotiation.canBeFinalized() && !isFinal(negotiation.getState())) {
            negotiation.protocolMessageReceived(message.getId());
            negotiation.transitionFinalized();
            return update(negotiation).onSuccess(i -> observable.invokeForEach(l -> l.finalized(negotiation)))
                    .map(i -> negotiation);
        } else {
            return rejectOrRetryLater(message, negotiation, "negotiation cannot be finalized", CONSUMER, VERIFYING);
        }

    }

    @NotNull
    private ServiceResult<ContractNegotiation> terminatedAction(ContractNegotiationTerminationMessage message, ContractNegotiation negotiation) {
        if (negotiation.canBeTerminated() && !isFinal(negotiation.getState())) {
            negotiation.protocolMessageReceived(message.getId());
            negotiation.transitionTerminated();
            return update(negotiation).onSuccess(i -> observable.invokeForEach(l -> l.terminated(negotiation)))
                    .map(i -> negotiation);
        } else {
            return ServiceResult.badRequest(format("Cannot process %s because %s", message.getClass().getSimpleName(), "negotiation cannot be terminated"));
        }
    }

    /**
     * A negotiation that is leased is being modified, e.g. by an earlier delivery of the same message: the
     * counter-party can retry, and the retry is ignored if the earlier delivery has been processed in the meantime.
     */
    private ServiceResult<ContractNegotiation> leaseFailure(StoreResult<ContractNegotiation> leaseResult) {
        if (leaseResult.reason() == StoreFailure.Reason.ALREADY_LEASED) {
            return ServiceResult.unavailable(leaseResult.getFailureDetail());
        }
        return ServiceResult.from(leaseResult.mapFailure());
    }

    /**
     * Rejects a message that is not valid in the current state of the negotiation, unless the negotiation is still in
     * the state in which it sends its own preceding message: the counter-party's message then arrived before the
     * acknowledgement of that message (e.g. the acknowledgement was lost or is still on its way), and it can be
     * processed once the negotiation moved on, so the counter-party can retry it.
     */
    private ServiceResult<ContractNegotiation> rejectOrRetryLater(ProtocolRemoteMessage message, ContractNegotiation negotiation, String reason,
                                                                  ContractNegotiation.Type type, ContractNegotiationStates... sendingStates) {
        if (negotiation.getType() == type && negotiation.currentStateIsOneOf(sendingStates)) {
            return ServiceResult.unavailable(format("Cannot process %s yet because the negotiation is %s", message.getClass().getSimpleName(), negotiation.stateAsString()));
        }
        return ServiceResult.badRequest(format("Cannot process %s because %s", message.getClass().getSimpleName(), reason));
    }

    /**
     * The provider negotiation created by an initial request of the given consumer, identified by its consumerPid. The
     * consumerPid is chosen by the consumer, so the counter-party must match too.
     */
    private @Nullable ContractNegotiation findRequestedBy(ParticipantContext participantContext, String consumerPid, String counterPartyIdentity) {
        var query = queryByParticipantContextId(participantContext.getId())
                .filter(criterion("correlationId", "=", consumerPid))
                .filter(criterion("type", "=", PROVIDER.name()))
                .filter(criterion("counterPartyId", "=", counterPartyIdentity))
                .limit(1)
                .build();
        try (var negotiations = store.queryNegotiations(query)) {
            return negotiations.findFirst().orElse(null);
        }
    }

    /**
     * The token is verified outside any transaction: verification makes remote calls (DID resolution, the presentation
     * request to the counter-party's credential service), and an enclosing transaction would keep a database connection
     * checked out, idle, for their whole duration. What the verification needs is read in a short transaction before,
     * the message is processed in another one after, which leases the negotiation.
     */
    private ServiceResult<ParticipantAgent> verifyRequest(ParticipantContext participantContext, TokenRepresentation tokenRepresentation, Policy policy, ProtocolRemoteMessage message) {
        return protocolTokenValidator.verify(participantContext, tokenRepresentation, policy, message);
    }

    private ServiceResult<ContractNegotiation> getNegotiation(ParticipantContext participantContext, String negotiationId) {
        return Optional.ofNullable(store.findById(negotiationId))
                .filter(cn -> participantContext.getId().equals(cn.getParticipantContextId()))
                .map(ServiceResult::success)
                .orElseGet(() -> ServiceResult.notFound("No negotiation with id %s found".formatted(negotiationId)));
    }

    private ServiceResult<Void> update(ContractNegotiation negotiation) {
        return store.save(negotiation)
                .onSuccess(i -> monitor.debug(() -> "[%s] ContractNegotiation %s is now in state %s."
                        .formatted(negotiation.getType(), negotiation.getId(), negotiation.stateAsString())))
                .flatMap(ServiceResult::from);

    }

}
