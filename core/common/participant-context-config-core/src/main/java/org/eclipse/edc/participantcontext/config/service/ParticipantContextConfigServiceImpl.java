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

package org.eclipse.edc.participantcontext.config.service;

import org.eclipse.edc.encryption.EncryptionAlgorithmRegistry;
import org.eclipse.edc.participantcontext.spi.config.model.ParticipantContextConfigValidation;
import org.eclipse.edc.participantcontext.spi.config.model.ParticipantContextConfiguration;
import org.eclipse.edc.participantcontext.spi.config.service.ParticipantContextConfigService;
import org.eclipse.edc.participantcontext.spi.config.store.ParticipantContextConfigStore;
import org.eclipse.edc.participantcontext.spi.config.validation.ParticipantConfigView;
import org.eclipse.edc.participantcontext.spi.config.validation.ParticipantContextConfigValidatorRegistry;
import org.eclipse.edc.participantcontext.spi.store.ParticipantContextStore;
import org.eclipse.edc.spi.result.Result;
import org.eclipse.edc.spi.result.ServiceResult;
import org.eclipse.edc.transaction.spi.TransactionContext;
import org.eclipse.edc.validator.spi.ValidationFailure;

import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class ParticipantContextConfigServiceImpl implements ParticipantContextConfigService {

    private final EncryptionAlgorithmRegistry encryptionRegistry;
    private final String encryptionAlgorithm;
    private final ParticipantContextConfigStore configStore;
    private final ParticipantContextStore participantContextStore;
    private final TransactionContext transactionContext;
    private final Clock clock;
    private final ParticipantContextConfigValidatorRegistry validatorRegistry;

    public ParticipantContextConfigServiceImpl(EncryptionAlgorithmRegistry encryptionRegistry, String encryptionAlgorithm, ParticipantContextConfigStore configStore,
                                               ParticipantContextStore participantContextStore, TransactionContext transactionContext, Clock clock, ParticipantContextConfigValidatorRegistry validatorRegistry) {
        this.encryptionRegistry = encryptionRegistry;
        this.encryptionAlgorithm = encryptionAlgorithm;
        this.configStore = configStore;
        this.participantContextStore = participantContextStore;
        this.transactionContext = transactionContext;
        this.clock = clock;
        this.validatorRegistry = validatorRegistry;
    }

    @Override
    public ServiceResult<Void> save(ParticipantContextConfiguration config) {
        return transactionContext.execute(() -> {
            if (hasNullValue(config.getEntries()) || hasNullValue(config.getPrivateEntries())) {
                return ServiceResult.badRequest("Null values are not allowed when setting a configuration");
            }
            var validation = validatorRegistry.validateWrite(config, ParticipantConfigView.of(config));
            if (validation.failed()) {
                return ServiceResult.badRequest(validation.getFailureMessages());
            }
            var participantContext = lockParticipantContext(config.getParticipantContextId());
            if (participantContext.failed()) {
                return participantContext;
            }
            return encryptEntries(config)
                    .onSuccess(configStore::save)
                    .flatMap(ServiceResult::from)
                    .mapEmpty();
        });
    }

    @Override
    public ServiceResult<Void> merge(ParticipantContextConfiguration config) {
        return transactionContext.execute(() -> {
            // required keys are not checked: several writers complete the configuration with patches in any order,
            // a missing key is reported by validate()
            var validation = validatorRegistry.validatePatch(config);
            if (validation.failed()) {
                return ServiceResult.badRequest(validation.getFailureMessages());
            }
            // a configuration is only written for an existing participant context: otherwise a late writer would create
            // an orphaned configuration, e.g. for a participant context deleted after a failed provisioning
            var participantContext = lockParticipantContext(config.getParticipantContextId());
            if (participantContext.failed()) {
                return participantContext;
            }
            var now = clock.millis();
            // the patch is handed to the store as-is: applying it has to happen atomically inside the store, otherwise
            // concurrent merges would read the same base and clobber each other's entries
            return ServiceResult.from(encryptEntries(config))
                    .map(encryptedPatch -> encryptedPatch.toBuilder()
                            .createdAt(now) // only takes effect if no configuration exists yet
                            .lastModified(now)
                            .build())
                    .onSuccess(configStore::merge)
                    .mapEmpty();
        });
    }

    /**
     * Loads the participant context with a row lock, so that it cannot be deleted while its configuration is written.
     */
    private ServiceResult<Void> lockParticipantContext(String participantContextId) {
        return ServiceResult.from(participantContextStore.findByIdForUpdate(participantContextId)).mapEmpty();
    }

    private static boolean hasNullValue(Map<String, String> map) {
        return map.values().stream().anyMatch(value -> value == null);
    }

    private Result<ParticipantContextConfiguration> encryptEntries(ParticipantContextConfiguration config) {
        var encryptedPrivateEntries = new HashMap<String, String>();
        for (var entry : config.getPrivateEntries().entrySet()) {
            if (entry.getValue() == null) {
                // a null value is a removal signal (RFC 7396), keep it as-is instead of encrypting
                encryptedPrivateEntries.put(entry.getKey(), null);
                continue;
            }
            var result = encryptionRegistry.encrypt(encryptionAlgorithm, entry.getValue());
            if (result.failed()) {
                return Result.failure("Failed to encrypt entries: " + result.getFailureDetail());
            }
            encryptedPrivateEntries.put(entry.getKey(), result.getContent());
        }
        return Result.success(config.toBuilder().privateEntries(encryptedPrivateEntries).build());
    }

    @Override
    public ServiceResult<ParticipantContextConfiguration> get(String participantContextId) {
        return transactionContext.execute(() -> {
            var config = configStore.get(participantContextId);
            if (config == null) {
                return ServiceResult.notFound("No configuration found for participant context with id " + participantContextId);
            }
            return ServiceResult.success(config);
        });
    }

    @Override
    public ServiceResult<Void> delete(String participantContextId) {
        // the participant context is not looked up: the configuration of a deleted participant context can be removed too
        return transactionContext.execute(() -> ServiceResult.from(configStore.delete(participantContextId)));
    }

    @Override
    public ServiceResult<ParticipantContextConfigValidation> validate(String participantContextId) {
        return get(participantContextId)
                .map(config -> Optional.ofNullable(validatorRegistry.validate(ParticipantConfigView.of(config)).getFailure())
                        .map(ValidationFailure::getViolations)
                        .orElse(List.of()))
                .map(violations -> new ParticipantContextConfigValidation(participantContextId, violations));
    }
}
