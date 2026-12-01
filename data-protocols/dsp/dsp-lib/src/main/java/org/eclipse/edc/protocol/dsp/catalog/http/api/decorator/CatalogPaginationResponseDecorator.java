/*
 *  Copyright (c) 2024 Bayerische Motoren Werke Aktiengesellschaft (BMW AG)
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Bayerische Motoren Werke Aktiengesellschaft (BMW AG) - initial API and implementation
 *
 */

package org.eclipse.edc.protocol.dsp.catalog.http.api.decorator;

import jakarta.ws.rs.core.Response;
import org.eclipse.edc.connector.controlplane.catalog.spi.Catalog;
import org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequestMessage;
import org.eclipse.edc.protocol.dsp.http.spi.message.ContinuationTokenSerDes;
import org.eclipse.edc.protocol.dsp.http.spi.message.ResponseDecorator;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.query.Criterion;
import org.eclipse.edc.spi.query.QuerySpec;

import java.net.URI;

/**
 * Adds the pagination links to a catalog response. The datasets are returned by ascending id (see
 * {@link org.eclipse.edc.connector.controlplane.catalog.spi.DatasetResolver}), so the {@code next} link continues after
 * the last dataset of the page with an {@code id > <last id>} criterion and offset 0: the provider does not have to go
 * through the previous pages again. The {@code prev} link is offset based, so it is only added to pages requested with
 * an offset.
 */
public class CatalogPaginationResponseDecorator implements ResponseDecorator<CatalogRequestMessage, Catalog> {

    private static final String NEXT = "next";
    private static final String PREV = "prev";
    private static final String ID = "id";
    private static final String GREATER_THAN = ">";

    private final String requestUrl;
    private final ContinuationTokenSerDes continuationTokenSerDes;
    private final Monitor monitor;

    public CatalogPaginationResponseDecorator(String requestUrl, ContinuationTokenSerDes continuationTokenSerDes, Monitor monitor) {
        this.requestUrl = requestUrl;
        this.continuationTokenSerDes = continuationTokenSerDes;
        this.monitor = monitor;
    }

    @Override
    public Response.ResponseBuilder decorate(Response.ResponseBuilder responseBuilder, CatalogRequestMessage requestBody, Catalog responseBody) {
        var currentQuerySpec = requestBody.getQuerySpec();
        var datasets = responseBody.getDatasets();
        if (datasets.size() == currentQuerySpec.getLimit()) {
            var lastId = datasets.get(datasets.size() - 1).getId();
            var filter = currentQuerySpec.getFilterExpression().stream().filter(criterion -> !isAfterId(criterion)).toList();
            var next = QuerySpec.Builder.newInstance()
                    .offset(0)
                    .limit(currentQuerySpec.getLimit())
                    .sortField(currentQuerySpec.getSortField())
                    .sortOrder(currentQuerySpec.getSortOrder())
                    .filter(filter)
                    .filter(new Criterion(ID, GREATER_THAN, lastId))
                    .build();
            addLink(NEXT, responseBuilder, next);
        }

        if (currentQuerySpec.getOffset() >= currentQuerySpec.getLimit()) {
            addLink(PREV, responseBuilder, currentQuerySpec.toBuilder().offset(currentQuerySpec.getOffset() - currentQuerySpec.getLimit()).build());
        }

        return responseBuilder;
    }

    /**
     * A criterion that only selects the datasets after a given id. The {@code next} link replaces it: the last dataset
     * of the page satisfies it, so the new one selects a subset of what it selected.
     */
    private boolean isAfterId(Criterion criterion) {
        return ID.equals(criterion.getOperandLeft()) && GREATER_THAN.equals(criterion.getOperator());
    }

    private void addLink(String rel, Response.ResponseBuilder responseBuilder, QuerySpec querySpec) {
        continuationTokenSerDes.serialize(querySpec)
                .onSuccess(token -> responseBuilder.link(URI.create(requestUrl + "?continuationToken=" + token), rel))
                .onFailure(failure -> monitor.warning("Cannot serialize continuationToken for catalog pagination: " + failure.getFailureDetail()));
    }
}
