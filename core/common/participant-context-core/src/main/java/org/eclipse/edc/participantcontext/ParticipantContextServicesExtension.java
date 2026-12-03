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

package org.eclipse.edc.participantcontext;

import org.eclipse.edc.participantcontext.service.ParticipantContextServiceImpl;
import org.eclipse.edc.participantcontext.service.ParticipantResourceCheckRegistryImpl;
import org.eclipse.edc.participantcontext.spi.check.ParticipantResourceCheckRegistry;
import org.eclipse.edc.participantcontext.spi.service.ParticipantContextService;
import org.eclipse.edc.participantcontext.spi.store.ParticipantContextStore;
import org.eclipse.edc.runtime.metamodel.annotation.Extension;
import org.eclipse.edc.runtime.metamodel.annotation.Inject;
import org.eclipse.edc.runtime.metamodel.annotation.Provider;
import org.eclipse.edc.runtime.metamodel.annotation.Setting;
import org.eclipse.edc.spi.event.EventRouter;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.system.ServiceExtension;
import org.eclipse.edc.spi.system.ServiceExtensionContext;
import org.eclipse.edc.transaction.spi.TransactionContext;

@Extension(value = ParticipantContextServicesExtension.NAME)
public class ParticipantContextServicesExtension implements ServiceExtension {

    public static final String NAME = "Participant Context Default Services Extension";

    @Setting(
            description = "Whether a participant context can only be deleted when it has no data left. When false, it is deleted with its data left, e.g. for an extension that implements its own cleanup on the ParticipantContextDeleted event.",
            key = "edc.participants.deletion.checks.enabled",
            defaultValue = "true"
    )
    private boolean resourceChecksEnabled;

    @Inject
    private ParticipantContextStore participantContextStore;
    @Inject
    private TransactionContext transactionContext;
    @Inject
    private EventRouter eventRouter;
    @Inject
    private Monitor monitor;

    private ParticipantResourceCheckRegistry resourceCheckRegistry;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public void initialize(ServiceExtensionContext context) {
        if (!resourceChecksEnabled) {
            monitor.warning("The participant context deletion checks are disabled: participant contexts are deleted with their data left");
        }
    }

    @Provider
    public ParticipantContextService participantContextService() {
        return new ParticipantContextServiceImpl(participantContextStore, transactionContext, participantResourceCheckRegistry(), resourceChecksEnabled, eventRouter);
    }

    @Provider
    public ParticipantResourceCheckRegistry participantResourceCheckRegistry() {
        if (resourceCheckRegistry == null) {
            resourceCheckRegistry = new ParticipantResourceCheckRegistryImpl();
        }
        return resourceCheckRegistry;
    }
}
