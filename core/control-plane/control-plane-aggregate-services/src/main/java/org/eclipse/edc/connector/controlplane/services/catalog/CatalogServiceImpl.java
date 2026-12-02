/*
 *  Copyright (c) 2020 - 2022 Bayerische Motoren Werke Aktiengesellschaft
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Bayerische Motoren Werke Aktiengesellschaft - initial API and implementation
 *       ZF Friedrichshafen AG - enable asset filtering
 *
 */

package org.eclipse.edc.connector.controlplane.services.catalog;

import org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest;
import org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequestMessage;
import org.eclipse.edc.connector.controlplane.catalog.spi.DatasetRequestMessage;
import org.eclipse.edc.connector.controlplane.services.spi.catalog.CatalogPage;
import org.eclipse.edc.connector.controlplane.services.spi.catalog.CatalogService;
import org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolRemoteMessageDispatcher;
import org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolResponse;
import org.eclipse.edc.participantcontext.spi.types.ParticipantContext;
import org.eclipse.edc.spi.query.QuerySpec;
import org.eclipse.edc.spi.response.StatusResult;

import java.util.concurrent.CompletableFuture;

public class CatalogServiceImpl implements CatalogService {

    private final ProtocolRemoteMessageDispatcher dispatcher;

    public CatalogServiceImpl(ProtocolRemoteMessageDispatcher dispatcher) {
        this.dispatcher = dispatcher;
    }

    @Override
    public CompletableFuture<StatusResult<byte[]>> requestCatalog(ParticipantContext participantContext, String counterPartyId, String counterPartyAddress, String protocol, QuerySpec querySpec, String... additionalScopes) {
        var request = CatalogRequestMessage.Builder.newInstance()
                .protocol(protocol)
                .counterPartyId(counterPartyId)
                .counterPartyAddress(counterPartyAddress)
                .querySpec(querySpec)
                .additionalScopes(additionalScopes)
                .build();

        return dispatcher.dispatch(participantContext.getId(), byte[].class, request);
    }

    /**
     * Sends the request with its query spec and its pagination query, as the crawler does when it follows a link: the
     * DSP specification does not define the content of the link query, so a provider may still need the query spec.
     */
    @Override
    public CompletableFuture<StatusResult<CatalogPage>> requestCatalogPage(ParticipantContext participantContext, CatalogRequest request) {
        var message = CatalogRequestMessage.Builder.newInstance()
                .protocol(request.getProtocol())
                .counterPartyId(request.getCounterPartyId())
                .counterPartyAddress(request.getCounterPartyAddress())
                .querySpec(request.getQuerySpec())
                .paginationQuery(request.getPaginationQuery())
                .additionalScopes(request.getAdditionalScopes().toArray(new String[0]))
                .build();

        return dispatcher.dispatch(participantContext.getId(), ProtocolResponse.class, message)
                .thenApply(result -> result.map(this::toCatalogPage));
    }

    @Override
    public CompletableFuture<StatusResult<byte[]>> requestDataset(ParticipantContext participantContext, String id, String counterPartyId, String counterPartyAddress, String protocol) {
        var request = DatasetRequestMessage.Builder.newInstance()
                .datasetId(id)
                .protocol(protocol)
                .counterPartyId(counterPartyId)
                .counterPartyAddress(counterPartyAddress)
                .build();

        return dispatcher.dispatch(participantContext.getId(), byte[].class, request);
    }

    private CatalogPage toCatalogPage(ProtocolResponse<?> response) {
        return new CatalogPage((byte[]) response.body(), response.linkQuery("next"), response.linkQuery("prev", "previous"));
    }
}
