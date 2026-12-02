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
 *
 */

package org.eclipse.edc.connector.controlplane.services.spi.catalog;

import org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest;
import org.eclipse.edc.participantcontext.spi.types.ParticipantContext;
import org.eclipse.edc.spi.query.QuerySpec;
import org.eclipse.edc.spi.response.StatusResult;

import java.util.concurrent.CompletableFuture;

import static org.eclipse.edc.spi.response.ResponseStatus.FATAL_ERROR;

public interface CatalogService {

    /**
     * Return the catalog of the passed provider url.
     *
     * @param counterPartyAddress the url of the provider.
     * @param protocol            the protocol id string.
     * @param querySpec           the {@link QuerySpec} object.
     * @param additionalScopes    optional list of additional scope values that are intended for use with the IAM subsystem
     * @return the provider's catalog
     */
    CompletableFuture<StatusResult<byte[]>> requestCatalog(ParticipantContext participantContext, String counterPartyId, String counterPartyAddress, String protocol, QuerySpec querySpec, String... additionalScopes);

    /**
     * Return a page of the catalog of a provider, with the queries of its pagination links. The request is sent with
     * its query spec and, when it has one, its pagination query (the query of a pagination link of a previous page).
     * The default implementation does not support pagination queries: it fails for a request with one, and returns
     * no pagination links.
     *
     * @param participantContext the participant context that requests the catalog.
     * @param request            the catalog request.
     * @return the page of the provider's catalog.
     */
    default CompletableFuture<StatusResult<CatalogPage>> requestCatalogPage(ParticipantContext participantContext, CatalogRequest request) {
        if (request.getPaginationQuery() != null) {
            return CompletableFuture.completedFuture(StatusResult.failure(FATAL_ERROR, "This catalog service does not support pagination queries"));
        }
        return requestCatalog(participantContext, request.getCounterPartyId(), request.getCounterPartyAddress(), request.getProtocol(),
                request.getQuerySpec(), request.getAdditionalScopes().toArray(new String[0]))
                .thenApply(result -> result.map(catalog -> new CatalogPage(catalog, null, null)));
    }

    /**
     * Return the dataset
     *
     * @param id                  the dataset id.
     * @param counterPartyAddress the url of the provider.
     * @param protocol            the protocol.
     * @return the provider dataset.
     */
    CompletableFuture<StatusResult<byte[]>> requestDataset(ParticipantContext participantContext, String id, String counterPartyId, String counterPartyAddress, String protocol);
}
