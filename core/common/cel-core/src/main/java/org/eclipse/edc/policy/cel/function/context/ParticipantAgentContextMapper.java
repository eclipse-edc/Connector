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

package org.eclipse.edc.policy.cel.function.context;


import org.eclipse.edc.participant.spi.ParticipantAgent;
import org.eclipse.edc.participant.spi.ParticipantAgentPolicyContext;
import org.eclipse.edc.spi.result.Result;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Supplies participant agent-related context data for CEL expression evaluation.
 * <p>
 * Mapping the agent's claims can be costly, e.g. turning verifiable credentials into maps, and a policy evaluation
 * evaluates every CEL constraint with the same agent: a catalog request evaluates the access policies of all the
 * contract definitions with it. Each thread therefore keeps the context of the last agent it mapped and returns it
 * while it is given the same agent instance. {@link ParticipantAgent} is immutable, and the agent is held weakly, so
 * the context is not kept beyond the agent's lifetime.
 *
 * @param <C> the type of ParticipantAgentPolicyContext
 */
public class ParticipantAgentContextMapper<C extends ParticipantAgentPolicyContext> implements CelContextMapper<C> {

    private final CelParticipantAgentClaimMapperRegistry claimMapperRegistry;
    private final ThreadLocal<MappedAgent> lastMapped = new ThreadLocal<>();

    public ParticipantAgentContextMapper(CelParticipantAgentClaimMapperRegistry claimMapperRegistry) {
        this.claimMapperRegistry = claimMapperRegistry;
    }

    @Override
    public Result<Map<String, Object>> mapContext(C context) {
        var agent = context.participantAgent();
        if (agent == null) {
            return Result.failure("Participant agent is null");
        }
        var mapped = lastMapped.get();
        if (mapped == null || mapped.agent().get() != agent) {
            mapped = new MappedAgent(new WeakReference<>(agent), toContext(agent));
            lastMapped.set(mapped);
        }
        return Result.success(mapped.context());
    }

    private Map<String, Object> toContext(ParticipantAgent agent) {
        return Map.of("agent", Map.ofEntries(
                Map.entry("id", agent.getIdentity()),
                Map.entry("attributes", agent.getAttributes()),
                Map.entry("claims", toClaimsMap(agent))
        ));
    }

    private Map<String, Object> toClaimsMap(ParticipantAgent agent) {
        var mappedClaims = new HashMap<>(agent.getClaims());

        claimMapperRegistry.mapClaim(agent)
                .stream()
                .filter(claim -> claim.value() != null)
                .forEach(claim -> mappedClaims.put(claim.name(), claim.value()));

        return Collections.unmodifiableMap(mappedClaims);
    }

    private record MappedAgent(WeakReference<ParticipantAgent> agent, Map<String, Object> context) {
    }
}
