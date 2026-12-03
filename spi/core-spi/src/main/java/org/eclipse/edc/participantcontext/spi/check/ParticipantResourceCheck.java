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

import java.util.Objects;
import java.util.function.Predicate;

/**
 * Tells whether a participant context still has data of one kind, e.g. assets. A participant context can only be
 * deleted when no registered check finds data, see
 * {@link org.eclipse.edc.participantcontext.spi.service.ParticipantContextService#deleteParticipantContext(String)}.
 * <p>
 * Modules register a check for every kind of data they store per participant context in the
 * {@link ParticipantResourceCheckRegistry}. A check only reads, usually with a query limited to one result.
 */
public interface ParticipantResourceCheck {

    /**
     * Creates a check from a resource type and a predicate.
     *
     * @param resourceType the kind of data the check looks for.
     * @param hasResources tells whether the participant context, given by its id, still has data of this kind.
     * @return the check.
     */
    static ParticipantResourceCheck of(String resourceType, Predicate<String> hasResources) {
        Objects.requireNonNull(resourceType, "resourceType");
        Objects.requireNonNull(hasResources, "hasResources");
        return new ParticipantResourceCheck() {
            @Override
            public String resourceType() {
                return resourceType;
            }

            @Override
            public boolean hasResources(String participantContextId) {
                return hasResources.test(participantContextId);
            }
        };
    }

    /**
     * The kind of data this check looks for, e.g. "assets", reported when the deletion is rejected.
     *
     * @return the resource type.
     */
    String resourceType();

    /**
     * Tells whether the participant context still has data of this kind.
     *
     * @param participantContextId the participant context id.
     * @return true if the participant context still has data of this kind.
     */
    boolean hasResources(String participantContextId);
}
