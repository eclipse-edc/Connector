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

package org.eclipse.edc.participantcontext.config;

import org.eclipse.edc.encryption.EncryptionAlgorithmRegistry;
import org.eclipse.edc.participantcontext.config.service.ParticipantContextConfigServiceImpl;
import org.eclipse.edc.participantcontext.config.validation.ParticipantContextConfigValidatorRegistryImpl;
import org.eclipse.edc.participantcontext.spi.check.ParticipantResourceCheck;
import org.eclipse.edc.participantcontext.spi.check.ParticipantResourceCheckRegistry;
import org.eclipse.edc.participantcontext.spi.config.ParticipantContextConfig;
import org.eclipse.edc.participantcontext.spi.config.service.ParticipantContextConfigService;
import org.eclipse.edc.participantcontext.spi.config.store.ParticipantContextConfigStore;
import org.eclipse.edc.participantcontext.spi.config.validation.ParticipantContextConfigValidatorRegistry;
import org.eclipse.edc.participantcontext.spi.store.ParticipantContextStore;
import org.eclipse.edc.runtime.metamodel.annotation.Extension;
import org.eclipse.edc.runtime.metamodel.annotation.Inject;
import org.eclipse.edc.runtime.metamodel.annotation.Provider;
import org.eclipse.edc.runtime.metamodel.annotation.Setting;
import org.eclipse.edc.spi.EdcException;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.system.ServiceExtension;
import org.eclipse.edc.spi.system.ServiceExtensionContext;
import org.eclipse.edc.transaction.spi.TransactionContext;

import java.time.Clock;

import static org.eclipse.edc.participantcontext.config.ParticipantContextConfigServicesExtension.NAME;

@Extension(NAME)
public class ParticipantContextConfigServicesExtension implements ServiceExtension {

    public static final String NAME = "Participant Context Config Services Extension";
    public static final String CONFIG_RESOURCE_TYPE = "config";

    @Setting(
            description = "The encryption algorithm used for encrypting and decrypting sensitive config.",
            key = "edc.participants.config.encryption.algorithm",
            required = false
    )
    private String encryptionAlgorithm;

    @Setting(
            description = "Whether participant context configuration keys that are not registered by any extension are rejected.",
            key = "edc.participants.config.validation.strict",
            defaultValue = "false"
    )
    private boolean strictValidation;

    @Inject
    private ParticipantContextConfigStore configStore;

    @Inject
    private ParticipantContextStore participantContextStore;

    @Inject
    private TransactionContext transactionContext;

    @Inject
    private EncryptionAlgorithmRegistry encryptionRegistry;

    @Inject
    private Monitor monitor;

    @Inject
    private Clock clock;

    // optional: a runtime can use the configuration without the participant context services, e.g. an STS
    @Inject(required = false)
    private ParticipantResourceCheckRegistry participantResourceCheckRegistry;

    private ParticipantContextConfigValidatorRegistry validatorRegistry;

    @Override
    public void initialize(ServiceExtensionContext context) {
        if (participantResourceCheckRegistry != null) {
            participantResourceCheckRegistry.register(ParticipantResourceCheck.of(CONFIG_RESOURCE_TYPE,
                    participantContextId -> configStore.get(participantContextId) != null));
        }
    }

    @Provider
    public ParticipantContextConfigService participantContextConfigService() {
        return new ParticipantContextConfigServiceImpl(encryptionRegistry, encryptionAlgorithm, configStore, participantContextStore, transactionContext, clock, participantContextConfigValidatorRegistry());
    }

    @Provider
    public ParticipantContextConfigValidatorRegistry participantContextConfigValidatorRegistry() {
        if (validatorRegistry == null) {
            validatorRegistry = new ParticipantContextConfigValidatorRegistryImpl(strictValidation);
        }
        return validatorRegistry;
    }

    @Provider
    public ParticipantContextConfig participantContextConfig() {
        return new ParticipantContextConfigImpl(encryptionRegistry, encryptionAlgorithm, configStore, transactionContext);
    }

    @Override
    public void prepare() {
        if (encryptionAlgorithm != null && !encryptionRegistry.supports(encryptionAlgorithm)) {
            throw new EdcException("The configured '%s' encryption algorithm is not supported".formatted(encryptionAlgorithm));
        }
    }
}
