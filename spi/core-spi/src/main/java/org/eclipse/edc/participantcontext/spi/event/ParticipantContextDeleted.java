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

package org.eclipse.edc.participantcontext.spi.event;

import com.fasterxml.jackson.annotation.JsonCreator;
import org.eclipse.edc.participantcontext.spi.types.ParticipantEvent;
import org.eclipse.edc.spi.event.Event;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonPOJOBuilder;

import java.util.Objects;

/**
 * Published when a participant context has been deleted. It is published in the transaction of the deletion, so a
 * synchronous subscriber runs in it, and the deletion is rolled back if the subscriber fails.
 * <p>
 * EDC does not delete the data of a participant context by itself. An extension that implements its own cleanup can
 * subscribe to this event, typically with the checks of the deletion disabled.
 */
@JsonDeserialize(builder = ParticipantContextDeleted.Builder.class)
public class ParticipantContextDeleted extends Event implements ParticipantEvent {

    private String participantContextId;

    private ParticipantContextDeleted() {
    }

    @Override
    public String name() {
        return "participant.context.deleted";
    }

    @Override
    public String getParticipantContextId() {
        return participantContextId;
    }

    @JsonPOJOBuilder(withPrefix = "")
    public static class Builder {

        private final ParticipantContextDeleted event;

        private Builder() {
            event = new ParticipantContextDeleted();
        }

        @JsonCreator
        public static Builder newInstance() {
            return new Builder();
        }

        public Builder participantContextId(String participantContextId) {
            event.participantContextId = participantContextId;
            return this;
        }

        public ParticipantContextDeleted build() {
            Objects.requireNonNull(event.participantContextId, "participantContextId");
            return event;
        }
    }
}
