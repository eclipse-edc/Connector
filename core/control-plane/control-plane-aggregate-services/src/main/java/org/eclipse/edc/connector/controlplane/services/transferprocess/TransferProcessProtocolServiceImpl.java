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
 *       Cofinity-X - make participant id extraction dependent on dataspace profile context
 *       Schaeffler AG - GetDspRequest refactor
 *
 */

package org.eclipse.edc.connector.controlplane.services.transferprocess;

import io.opentelemetry.instrumentation.annotations.WithSpan;
import org.eclipse.edc.connector.controlplane.contract.spi.negotiation.store.ContractNegotiationStore;
import org.eclipse.edc.connector.controlplane.contract.spi.types.agreement.ContractAgreement;
import org.eclipse.edc.connector.controlplane.contract.spi.validation.ContractValidationService;
import org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolTokenValidator;
import org.eclipse.edc.connector.controlplane.services.spi.transferprocess.TransferProcessProtocolService;
import org.eclipse.edc.connector.controlplane.transfer.spi.flow.DataFlowController;
import org.eclipse.edc.connector.controlplane.transfer.spi.observe.TransferProcessObservable;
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
import org.eclipse.edc.controlplane.ProtocolRemoteMessage;
import org.eclipse.edc.participant.spi.ParticipantAgent;
import org.eclipse.edc.participantcontext.spi.identity.ParticipantIdentityResolver;
import org.eclipse.edc.participantcontext.spi.types.ParticipantContext;
import org.eclipse.edc.spi.iam.TokenRepresentation;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.query.Criterion;
import org.eclipse.edc.spi.result.ServiceFailure;
import org.eclipse.edc.spi.result.ServiceResult;
import org.eclipse.edc.spi.result.StoreFailure;
import org.eclipse.edc.spi.result.StoreResult;
import org.eclipse.edc.transaction.spi.TransactionContext;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.function.Function;

import static java.lang.String.format;
import static java.util.stream.Collectors.joining;
import static org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcess.Type.CONSUMER;
import static org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcess.Type.PROVIDER;
import static org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcessStates.REQUESTING;
import static org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcessStates.RESUMED;
import static org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcessStates.STARTING;
import static org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcessStates.STARTUP_REQUESTED;
import static org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcessStates.SUSPENDED;
import static org.eclipse.edc.participantcontext.spi.types.ParticipantResource.queryByParticipantContextId;

public class TransferProcessProtocolServiceImpl implements TransferProcessProtocolService {

    private final TransferProcessStore transferProcessStore;
    private final TransactionContext transactionContext;
    private final ContractNegotiationStore negotiationStore;
    private final ContractValidationService contractValidationService;
    private final TransferProcessObservable observable;
    private final ProtocolTokenValidator protocolTokenValidator;
    private final Monitor monitor;
    private final DataFlowController dataFlowController;
    private final DataAddressStore dataAddressStore;
    private final TransferProcessProviderFactory transferProcessProviderFactory;
    private final ParticipantIdentityResolver identityResolver;

    public TransferProcessProtocolServiceImpl(TransferProcessStore transferProcessStore,
                                              TransactionContext transactionContext,
                                              ContractNegotiationStore negotiationStore,
                                              ContractValidationService contractValidationService,
                                              ProtocolTokenValidator protocolTokenValidator,
                                              TransferProcessObservable observable,
                                              Monitor monitor,
                                              DataFlowController dataFlowController, DataAddressStore dataAddressStore,
                                              TransferProcessProviderFactory transferProcessProviderFactory,
                                              ParticipantIdentityResolver identityResolver) {
        this.transferProcessStore = transferProcessStore;
        this.transactionContext = transactionContext;
        this.negotiationStore = negotiationStore;
        this.contractValidationService = contractValidationService;
        this.protocolTokenValidator = protocolTokenValidator;
        this.observable = observable;
        this.monitor = monitor;
        this.dataFlowController = dataFlowController;
        this.dataAddressStore = dataAddressStore;
        this.transferProcessProviderFactory = transferProcessProviderFactory;
        this.identityResolver = identityResolver;
    }

    @Override
    @WithSpan
    @NotNull
    public ServiceResult<TransferProcess> notifyRequested(ParticipantContext participantContext, TransferRequestMessage message, TokenRepresentation tokenRepresentation) {
        return transactionContext.execute(() -> fetchContractAgreement(participantContext, message))
                .compose(contractAgreement -> verifyRequest(participantContext, tokenRepresentation, message, contractAgreement))
                .compose(context -> transactionContext.execute(() -> requestedAction(participantContext, message, context)));
    }

    @Override
    @WithSpan
    @NotNull
    public ServiceResult<TransferProcess> notifyStarted(ParticipantContext participantContext, TransferStartMessage message, TokenRepresentation tokenRepresentation) {
        return verifyMessageOnTransferProcess(participantContext, message, tokenRepresentation)
                .compose(context -> transactionContext.execute(() -> onMessageDo(message, transferProcess -> startedAction(message, transferProcess))));
    }

    @Override
    @WithSpan
    @NotNull
    public ServiceResult<TransferProcess> notifyCompleted(ParticipantContext participantContext, TransferCompletionMessage message, TokenRepresentation tokenRepresentation) {
        return verifyMessageOnTransferProcess(participantContext, message, tokenRepresentation)
                .compose(context -> transactionContext.execute(() -> onMessageDo(message, transferProcess -> completedAction(message, transferProcess))));
    }

    @Override
    @WithSpan
    @NotNull
    public ServiceResult<TransferProcess> notifySuspended(ParticipantContext participantContext, TransferSuspensionMessage message, TokenRepresentation tokenRepresentation) {
        return verifyMessageOnTransferProcess(participantContext, message, tokenRepresentation)
                .compose(context -> transactionContext.execute(() -> onMessageDo(message, transferProcess -> suspendedAction(message, transferProcess))));
    }

    @Override
    @WithSpan
    @NotNull
    public ServiceResult<TransferProcess> notifyTerminated(ParticipantContext participantContext, TransferTerminationMessage message, TokenRepresentation tokenRepresentation) {
        return verifyMessageOnTransferProcess(participantContext, message, tokenRepresentation)
                .compose(context -> transactionContext.execute(() -> onMessageDo(message, transferProcess -> terminatedAction(message, transferProcess))));
    }

    @Override
    @WithSpan
    @NotNull
    public ServiceResult<TransferProcess> findById(ParticipantContext participantContext, TransferProcessRequestMessage message, TokenRepresentation tokenRepresentation) {
        return transactionContext.execute(() -> fetchRequestContext(participantContext, message.getTransferProcessId()))
                .compose(context -> verifyRequest(participantContext, tokenRepresentation, message, context.agreement())
                        .map(it -> context.transferProcess()));
    }

    /**
     * Verifies the token of a message about an existing transfer process against the policy of its agreement, both
     * read in a short transaction. See {@link #verifyRequest}.
     */
    private ServiceResult<ClaimTokenContext> verifyMessageOnTransferProcess(ParticipantContext participantContext, TransferRemoteMessage message, TokenRepresentation tokenRepresentation) {
        return transactionContext.execute(() -> fetchRequestContext(participantContext, message.getProcessId()))
                .compose(context -> verifyRequest(participantContext, tokenRepresentation, message, context.agreement()));
    }

    @NotNull
    private ServiceResult<TransferProcess> requestedAction(ParticipantContext participantContext, TransferRequestMessage message, ClaimTokenContext context) {
        var transferType = message.getTransferType();
        var agreement = context.agreement();
        var supportedTransferTypes = dataFlowController.transferTypesFor(agreement.getParticipantContextId(), agreement.getAssetId());
        if (!supportedTransferTypes.contains(transferType)) {
            return ServiceResult.badRequest("TransferType %s is not supported".formatted(transferType));
        }

        var validationResult = contractValidationService.validateAgreement(context.participantAgent(), context.agreement());
        if (validationResult.failed()) {
            return ServiceResult.badRequest(format("Cannot process %s because %s", message.getClass().getSimpleName(), "agreement not found or not valid"));
        }

        var existingTransferProcess = findRequestedBy(participantContext, message.getConsumerPid(), agreement);
        if (existingTransferProcess != null) {
            return ServiceResult.success(existingTransferProcess);
        }

        return transferProcessProviderFactory.create(participantContext, message, context.agreement(), context.participantAgent())
                .compose(process -> {
                    var dataAddressStorage = message.getDataAddress() == null
                            ? StoreResult.success()
                            : dataAddressStore.store(message.getDataAddress(), process);

                    return dataAddressStorage
                            .compose(i -> {
                                process.protocolMessageReceived(message.getId());
                                return update(process);
                            })
                            .onSuccess(i -> observable.invokeForEach(l -> l.initiated(process)))
                            .flatMap(ServiceResult::from)
                            .map(ignored -> process);
                });
    }

    @NotNull
    private ServiceResult<TransferProcess> startedAction(TransferStartMessage message, TransferProcess transferProcess) {
        if (transferProcess.currentStateIsOneOf(SUSPENDED)) {
            transferProcess.protocolMessageReceived(message.getId());
            transferProcess.transitionResuming();

            StoreResult<Void> eventualDataAddressStorage = transferProcess.isDataAddressOwner()
                    ? StoreResult.success() : dataAddressStore.store(message.getDataAddress(), transferProcess);

            return eventualDataAddressStorage
                    .compose(i -> update(transferProcess))
                    .onSuccess(i -> observable.invokeForEach(l -> l.resuming(transferProcess)))
                    .flatMap(ServiceResult::from)
                    .map(it -> transferProcess);
        }

        if (transferProcess.currentStateIsOneOf(RESUMED)) {
            if (message.getDataAddress() == null) {
                return ServiceResult.badRequest("Cannot resume transfer without a DataAddress");
            }

            transferProcess.protocolMessageReceived(message.getId());
            transferProcess.transitionResuming();
            return dataAddressStore.store(message.getDataAddress(), transferProcess)
                    .compose(i -> update(transferProcess))
                    .onSuccess(i -> observable.invokeForEach(l -> l.resuming(transferProcess)))
                    .flatMap(ServiceResult::from)
                    .map(i -> transferProcess);

        }

        if (transferProcess.getType() == CONSUMER && transferProcess.canBeStartedConsumer()) {
            StoreResult<Void> dataAddressStorage = message.getDataAddress() != null
                    ? dataAddressStore.store(message.getDataAddress(), transferProcess)
                    : StoreResult.success();

            transferProcess.protocolMessageReceived(message.getId());
            transferProcess.transitionStartupRequested();
            return dataAddressStorage
                    .compose(i -> update(transferProcess))
                    .onSuccess(ignored -> observable.invokeForEach(l -> l.startupRequested(transferProcess)))
                    .flatMap(ServiceResult::from)
                    .map(i -> transferProcess);
        }

        return rejectOrRetryLater(message, transferProcess, "transfer cannot be started", isIn(transferProcess, CONSUMER, REQUESTING));
    }

    @NotNull
    private ServiceResult<TransferProcess> completedAction(TransferCompletionMessage message, TransferProcess transferProcess) {
        if (transferProcess.canBeCompleted()) {
            transferProcess.protocolMessageReceived(message.getId());
            transferProcess.transitionCompletingRequested();
            // this is not completed yet, just requested - the actual completion will happen later
            return ServiceResult.from(update(transferProcess).onSuccess(i -> observable.invokeForEach(l -> l.completingRequested(transferProcess))))
                    .map(i -> transferProcess);
        } else {
            return rejectOrRetryLater(message, transferProcess, "transfer cannot be completed", isIn(transferProcess, CONSUMER, STARTUP_REQUESTED));
        }
    }

    @NotNull
    private ServiceResult<TransferProcess> suspendedAction(TransferSuspensionMessage message, TransferProcess transferProcess) {
        if (transferProcess.canBeSuspended()) {
            var reason = message.getReason().stream().map(Object::toString).collect(joining(", "));
            transferProcess.transitionSuspendingRequested(reason);
            transferProcess.protocolMessageReceived(message.getId());
            return ServiceResult.from(update(transferProcess).onSuccess(i -> observable.invokeForEach(l -> l.suspendingRequested(transferProcess))))
                    .map(i -> transferProcess);
        } else {
            return rejectOrRetryLater(message, transferProcess, "transfer cannot be suspended",
                    isIn(transferProcess, PROVIDER, STARTING) || isIn(transferProcess, CONSUMER, STARTUP_REQUESTED));
        }
    }

    @NotNull
    private ServiceResult<TransferProcess> terminatedAction(TransferTerminationMessage message, TransferProcess transferProcess) {
        if (transferProcess.canBeTerminated()) {
            transferProcess.transitionTerminatingRequested(message.getReason());
            transferProcess.protocolMessageReceived(message.getId());
            return ServiceResult.from(update(transferProcess).onSuccess(i -> observable.invokeForEach(l -> l.terminatingRequested(transferProcess))))
                    .map(i -> transferProcess);
        } else {
            return ServiceResult.badRequest(format("Cannot process %s because %s", message.getClass().getSimpleName(), "transfer cannot be terminated"));
        }
    }

    private ServiceResult<ContractAgreement> fetchContractAgreement(ParticipantContext participantContext, TransferRequestMessage message) {
        return Optional.ofNullable(findAgreement(participantContext, message.getContractId(), message.getProtocol()))
                .filter(agreement -> participantContext.getId().equals(agreement.getParticipantContextId()))
                .map(ServiceResult::success)
                .orElseGet(() -> ServiceResult.notFound(format("Cannot process %s because %s", message.getClass().getSimpleName(), "agreement not found or not valid")));
    }

    private ServiceResult<TransferMessageContext> fetchRequestContext(ParticipantContext participantContext, String transferProcessId) {
        var transferProcess = transferProcessStore.findById(transferProcessId);
        if (transferProcess == null) {
            return notFound(transferProcessId);
        }

        if (!participantContext.getId().equals(transferProcess.getParticipantContextId())) {
            return notFound(transferProcess.getId());
        }

        var agreement = negotiationStore.findContractAgreement(participantContext.getId(), transferProcess.getContractId());
        if (agreement == null) {
            return ServiceResult.notFound(format("No transfer process with id %s found", transferProcess.getId()));
        }
        return ServiceResult.success(new TransferMessageContext(agreement, transferProcess));
    }

    /**
     * Rejects a message that is not valid in the current state of the transfer process, unless the transfer process is
     * not ready for it yet: it is still in the state in which it sends its own preceding message, and the counter-party's
     * message arrived before the acknowledgement of that message (e.g. the acknowledgement was lost or is still on its
     * way), or it is still in the state in which it finishes processing the counter-party's preceding message (e.g. the
     * consumer notifying its data plane of the start). The message can be processed once the transfer process moved on,
     * so the counter-party can retry it.
     */
    private ServiceResult<TransferProcess> rejectOrRetryLater(TransferRemoteMessage message, TransferProcess transferProcess, String reason,
                                                              boolean notReadyYet) {
        if (notReadyYet) {
            return ServiceResult.unavailable(format("Cannot process %s yet because the transfer process is %s", message.getClass().getSimpleName(), transferProcess.stateAsString()));
        }
        return ServiceResult.badRequest(format("Cannot process %s because %s", message.getClass().getSimpleName(), reason));
    }

    private boolean isIn(TransferProcess transferProcess, TransferProcess.Type type, TransferProcessStates... states) {
        return transferProcess.getType() == type && transferProcess.currentStateIsOneOf(states);
    }

    /**
     * The token is verified outside any transaction: verification makes remote calls (DID resolution, the presentation
     * request to the counter-party's credential service), and an enclosing transaction would keep a database connection
     * checked out, idle, for their whole duration. What the verification needs is read in a short transaction before,
     * the message is processed in another one after, which leases the transfer process.
     */
    private ServiceResult<ClaimTokenContext> verifyRequest(ParticipantContext participantContext, TokenRepresentation tokenRepresentation, ProtocolRemoteMessage message, ContractAgreement contractAgreement) {
        var result = protocolTokenValidator.verify(participantContext, tokenRepresentation, contractAgreement.getPolicy(), message);
        if (result.failed()) {
            if (result.reason() == ServiceFailure.Reason.UNAVAILABLE) {
                // the verification could not be completed, the counter-party can retry
                return result.mapFailure();
            }
            monitor.debug(() -> "Verification Failed: %s".formatted(result.getFailureDetail()));
            return ServiceResult.notFound("Not found");
        }

        var participantAgent = result.getContent();
        var validation = contractValidationService.validateRequest(participantAgent, contractAgreement);
        if (validation.failed()) {
            return ServiceResult.badRequest(validation.getFailureMessages());
        }

        return ServiceResult.success(new ClaimTokenContext(participantAgent, contractAgreement));
    }

    private ServiceResult<TransferProcess> onMessageDo(TransferRemoteMessage message,
                                                       Function<TransferProcess, ServiceResult<TransferProcess>> action) {

        return transferProcessStore
                .findByIdAndLease(message.getProcessId())
                .flatMap(this::leaseResult)
                .compose(transferProcess -> {
                    if (transferProcess.shouldIgnoreIncomingMessage(message.getId())) {
                        transferProcessStore.breakLease(transferProcess);
                        return ServiceResult.success(transferProcess);
                    }

                    return action.apply(transferProcess)
                            .onFailure(f -> transferProcessStore.breakLease(transferProcess));
                });
    }

    /**
     * A transfer process that is leased is being modified, e.g. by an earlier delivery of the same message: the
     * counter-party can retry, and the retry is ignored if the earlier delivery has been processed in the meantime.
     */
    private ServiceResult<TransferProcess> leaseResult(StoreResult<TransferProcess> leaseResult) {
        if (leaseResult.failed() && leaseResult.reason() == StoreFailure.Reason.ALREADY_LEASED) {
            return ServiceResult.unavailable(leaseResult.getFailureDetail());
        }
        return ServiceResult.from(leaseResult);
    }

    /**
     * The provider transfer process created by an earlier request with the given consumerPid for the same agreement.
     * The consumerPid is chosen by the consumer, so the agreement must match too: it has been validated for the
     * requesting counter-party.
     */
    private @Nullable TransferProcess findRequestedBy(ParticipantContext participantContext, String consumerPid, ContractAgreement agreement) {
        var query = queryByParticipantContextId(participantContext.getId())
                .filter(Criterion.criterion("correlationId", "=", consumerPid))
                .filter(Criterion.criterion("type", "=", PROVIDER.name()))
                .filter(Criterion.criterion("contractId", "=", agreement.getId()))
                .limit(1)
                .build();
        try (var stream = transferProcessStore.findAll(query)) {
            return stream.findFirst().orElse(null);
        }
    }

    /**
     * An agreement in which the participant context is the provider: only these agreements allow a counter-party to
     * request a transfer from the participant context.
     */
    private @Nullable ContractAgreement findAgreement(ParticipantContext participantContext, String contractId, String protocol) {
        var participantId = identityResolver.getParticipantId(participantContext.getId(), protocol);
        if (participantId == null) {
            return null;
        }
        var query = queryByParticipantContextId(participantContext.getId())
                .filter(Criterion.criterion("agreementId", "=", contractId))
                .filter(Criterion.criterion("providerId", "=", participantId))
                .limit(1)
                .build();
        try (var stream = negotiationStore.queryAgreements(query)) {
            return stream.findFirst().orElse(null);
        }
    }

    private <T> ServiceResult<T> notFound(String transferProcessId) {
        return ServiceResult.notFound(format("No transfer process with id %s found", transferProcessId));
    }

    private StoreResult<Void> update(TransferProcess transferProcess) {
        return transferProcessStore.save(transferProcess)
                .onSuccess(ignored -> {
                    monitor.debug(format("[%s] TransferProcess %s is now in state %s", transferProcess.getType(), transferProcess.getId(), TransferProcessStates.from(transferProcess.getState())));
                });
    }

    private record TransferMessageContext(ContractAgreement agreement, TransferProcess transferProcess) {
    }

    private record ClaimTokenContext(ParticipantAgent participantAgent, ContractAgreement agreement) {
    }
}
