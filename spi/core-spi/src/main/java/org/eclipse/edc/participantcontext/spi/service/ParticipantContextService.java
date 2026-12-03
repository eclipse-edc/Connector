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

package org.eclipse.edc.participantcontext.spi.service;

import org.eclipse.edc.participantcontext.spi.types.ParticipantContext;
import org.eclipse.edc.spi.query.QuerySpec;
import org.eclipse.edc.spi.result.ServiceResult;

import java.util.Collection;


public interface ParticipantContextService {

    /**
     * Creates a new ParticipantContext.
     *
     * @param participantContext The ParticipantContext to create.
     * @return The created ParticipantContext or a failure if one with the same ID already exists.
     */
    ServiceResult<ParticipantContext> createParticipantContext(ParticipantContext participantContext);


    /**
     * Updates an existing ParticipantContext. The state of the stored ParticipantContext is kept: it is changed with
     * {@link #activateParticipantContext(String)} and {@link #deactivateParticipantContext(String)}.
     *
     * @param participantContext The ParticipantContext to update.
     * @return The updated ParticipantContext or a failure if not found.
     */
    ServiceResult<Void> updateParticipantContext(ParticipantContext participantContext);

    /**
     * Activates a ParticipantContext.
     *
     * @param participantContextId The ID of the ParticipantContext to activate.
     * @return success, or a failure if not found.
     */
    ServiceResult<Void> activateParticipantContext(String participantContextId);

    /**
     * Deactivates a ParticipantContext. A deactivated ParticipantContext is answered like one that does not exist on
     * the management API, for non-admin callers, and on the protocol API.
     *
     * @param participantContextId The ID of the ParticipantContext to deactivate.
     * @return success, or a failure if not found.
     */
    ServiceResult<Void> deactivateParticipantContext(String participantContextId);

    /**
     * Finds a ParticipantContext by its ID.
     *
     * @param participantContextId The ID of the ParticipantContext to find.
     * @return The found ParticipantContext or a failure if not found.
     */
    ServiceResult<ParticipantContext> getParticipantContext(String participantContextId);

    /**
     * Deletes a ParticipantContext by its ID, whatever its state. The data of the ParticipantContext is not deleted:
     * the deletion is rejected with a conflict when one of the registered
     * {@link org.eclipse.edc.participantcontext.spi.check.ParticipantResourceCheck}s finds data left, unless the checks
     * are disabled. A {@link org.eclipse.edc.participantcontext.spi.event.ParticipantContextDeleted} event is published
     * once it is deleted.
     *
     * @param participantContextId The ID of the ParticipantContext to delete.
     * @return success, a not found failure, or a conflict failure listing the kinds of data that are left.
     */
    ServiceResult<Void> deleteParticipantContext(String participantContextId);

    /**
     * Searches for ParticipantContexts based on the provided QuerySpec.
     *
     * @param query The QuerySpec defining the search criteria.
     * @return A list of ParticipantContexts matching the query or a failure if the query is invalid.
     */
    ServiceResult<Collection<ParticipantContext>> search(QuerySpec query);

}
