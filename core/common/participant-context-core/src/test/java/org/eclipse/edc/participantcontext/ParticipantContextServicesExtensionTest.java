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

import org.eclipse.edc.boot.system.injection.ObjectFactory;
import org.eclipse.edc.junit.extensions.DependencyInjectionExtension;
import org.eclipse.edc.junit.extensions.TestExtensionContext;
import org.eclipse.edc.participantcontext.service.ParticipantContextServiceImpl;
import org.eclipse.edc.spi.system.ServiceExtensionContext;
import org.eclipse.edc.spi.system.configuration.ConfigFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(DependencyInjectionExtension.class)
public class ParticipantContextServicesExtensionTest {

    @Test
    void verifyProviders(ParticipantContextServicesExtension extension) {
        assertThat(extension.participantContextService()).isInstanceOf(ParticipantContextServiceImpl.class);
        assertThat(extension.participantResourceCheckRegistry()).isSameAs(extension.participantResourceCheckRegistry());
    }

    @Test
    void shouldUseTheRegistry_andEnableTheChecksByDefault(ParticipantContextServicesExtension extension, ServiceExtensionContext context) {
        extension.initialize(context);

        var service = (ParticipantContextServiceImpl) extension.participantContextService();

        assertThat(service.resourceCheckRegistry()).isSameAs(extension.participantResourceCheckRegistry());
        assertThat(service.resourceChecksEnabled()).isTrue();
    }

    @Test
    void shouldDisableTheChecks(TestExtensionContext context, ObjectFactory factory) {
        context.setConfig(ConfigFactory.fromMap(Map.of("edc.participants.deletion.checks.enabled", "false")));
        var extension = factory.constructInstance(ParticipantContextServicesExtension.class);

        extension.initialize(context);

        assertThat(((ParticipantContextServiceImpl) extension.participantContextService()).resourceChecksEnabled()).isFalse();
    }
}
