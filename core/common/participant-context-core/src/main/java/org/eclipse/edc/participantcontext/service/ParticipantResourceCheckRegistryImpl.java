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
import org.eclipse.edc.participantcontext.spi.check.ParticipantResourceCheckRegistry;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class ParticipantResourceCheckRegistryImpl implements ParticipantResourceCheckRegistry {

    private final List<ParticipantResourceCheck> checks = new CopyOnWriteArrayList<>();

    @Override
    public void register(ParticipantResourceCheck check) {
        checks.add(check);
    }

    @Override
    public List<String> findResourceTypes(String participantContextId) {
        return checks.stream()
                .filter(check -> check.hasResources(participantContextId))
                .map(ParticipantResourceCheck::resourceType)
                .toList();
    }
}
