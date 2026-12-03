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

package org.eclipse.edc.participantcontext.spi.check;

import org.eclipse.edc.runtime.metamodel.annotation.ExtensionPoint;

import java.util.List;

/**
 * Collects the {@link ParticipantResourceCheck}s of the runtime. Modules register a check for every kind of data they
 * store per participant context.
 */
@ExtensionPoint
public interface ParticipantResourceCheckRegistry {

    /**
     * Registers a check.
     *
     * @param check the check.
     */
    void register(ParticipantResourceCheck check);

    /**
     * Runs the registered checks for a participant context.
     *
     * @param participantContextId the participant context id.
     * @return the resource types of the checks that found data, in the order of registration. Empty if the
     *         participant context has no data left.
     */
    List<String> findResourceTypes(String participantContextId);
}
