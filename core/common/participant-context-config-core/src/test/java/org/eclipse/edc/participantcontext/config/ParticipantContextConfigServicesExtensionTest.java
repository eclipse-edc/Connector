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

package org.eclipse.edc.participantcontext.config;

import org.eclipse.edc.boot.system.injection.ObjectFactory;
import org.eclipse.edc.junit.extensions.DependencyInjectionExtension;
import org.eclipse.edc.junit.extensions.TestExtensionContext;
import org.eclipse.edc.participantcontext.spi.check.ParticipantResourceCheck;
import org.eclipse.edc.participantcontext.spi.check.ParticipantResourceCheckRegistry;
import org.eclipse.edc.participantcontext.spi.config.model.ParticipantContextConfiguration;
import org.eclipse.edc.participantcontext.spi.config.store.ParticipantContextConfigStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(DependencyInjectionExtension.class)
class ParticipantContextConfigServicesExtensionTest {

    private final ParticipantResourceCheckRegistry registry = mock();
    private final ParticipantContextConfigStore configStore = mock();

    @Test
    void initialize_shouldRegisterTheConfigCheck(TestExtensionContext context, ObjectFactory factory) {
        context.registerService(ParticipantResourceCheckRegistry.class, registry);
        context.registerService(ParticipantContextConfigStore.class, configStore);
        when(configStore.get("with-config")).thenReturn(ParticipantContextConfiguration.Builder.newInstance()
                .participantContextId("with-config").build());
        var extension = factory.constructInstance(ParticipantContextConfigServicesExtension.class);

        extension.initialize(context);

        var captor = ArgumentCaptor.forClass(ParticipantResourceCheck.class);
        verify(registry).register(captor.capture());
        var check = captor.getValue();
        assertThat(check.resourceType()).isEqualTo("config");
        assertThat(check.hasResources("with-config")).isTrue();
        assertThat(check.hasResources("without-config")).isFalse();
    }
}
