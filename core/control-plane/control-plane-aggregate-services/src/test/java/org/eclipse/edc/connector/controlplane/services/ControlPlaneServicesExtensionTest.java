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

package org.eclipse.edc.connector.controlplane.services;

import org.eclipse.edc.boot.system.injection.ObjectFactory;
import org.eclipse.edc.junit.extensions.DependencyInjectionExtension;
import org.eclipse.edc.junit.extensions.TestExtensionContext;
import org.eclipse.edc.participantcontext.spi.check.ParticipantResourceCheck;
import org.eclipse.edc.participantcontext.spi.check.ParticipantResourceCheckRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

@ExtendWith(DependencyInjectionExtension.class)
class ControlPlaneServicesExtensionTest {

    private final ParticipantResourceCheckRegistry registry = mock();

    @Test
    void initialize_shouldRegisterTheParticipantResourceChecks(TestExtensionContext context, ObjectFactory factory) {
        context.registerService(ParticipantResourceCheckRegistry.class, registry);
        var extension = factory.constructInstance(ControlPlaneServicesExtension.class);

        extension.initialize(context);

        var captor = ArgumentCaptor.forClass(ParticipantResourceCheck.class);
        verify(registry, atLeastOnce()).register(captor.capture());
        assertThat(captor.getAllValues()).extracting(ParticipantResourceCheck::resourceType).containsExactly(
                "assets", "policydefinitions", "contractdefinitions", "contractnegotiations", "contractagreements",
                "transferprocesses", "partners", "partnergroups");
    }

    @Test
    void dataPlaneServices_shouldRegisterTheDataPlanesCheck(TestExtensionContext context, ObjectFactory factory) {
        context.registerService(ParticipantResourceCheckRegistry.class, registry);
        var extension = factory.constructInstance(ControlPlaneDataPlaneServicesExtension.class);

        extension.initialize(context);

        var captor = ArgumentCaptor.forClass(ParticipantResourceCheck.class);
        verify(registry).register(captor.capture());
        assertThat(captor.getValue().resourceType()).isEqualTo("dataplanes");
    }
}
