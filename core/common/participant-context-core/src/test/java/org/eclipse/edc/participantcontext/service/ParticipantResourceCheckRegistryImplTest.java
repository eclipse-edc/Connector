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

package org.eclipse.edc.participantcontext.service;

import org.eclipse.edc.participantcontext.spi.check.ParticipantResourceCheck;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ParticipantResourceCheckRegistryImplTest {

    private final ParticipantResourceCheckRegistryImpl registry = new ParticipantResourceCheckRegistryImpl();

    @Test
    void findResourceTypes_shouldBeEmpty_whenNoCheckIsRegistered() {
        assertThat(registry.findResourceTypes("pc")).isEmpty();
    }

    @Test
    void findResourceTypes_shouldReturnTheTypesWithData_inRegistrationOrder() {
        registry.register(ParticipantResourceCheck.of("config", "pc"::equals));
        registry.register(ParticipantResourceCheck.of("assets", id -> false));
        registry.register(ParticipantResourceCheck.of("agreements", "pc"::equals));

        assertThat(registry.findResourceTypes("pc")).containsExactly("config", "agreements");
        assertThat(registry.findResourceTypes("other")).isEmpty();
    }
}
