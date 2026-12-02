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

package org.eclipse.edc.protocol.dsp.catalog.http.dispatcher;

import org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequestMessage;
import org.eclipse.edc.connector.controlplane.services.spi.protocol.RequestPathProvider;

import static org.eclipse.edc.protocol.dsp.catalog.http.dispatcher.CatalogApiPaths.BASE_PATH;
import static org.eclipse.edc.protocol.dsp.catalog.http.dispatcher.CatalogApiPaths.CATALOG_REQUEST;

/**
 * The path of a catalog request, with the {@link CatalogRequestMessage#getPaginationQuery() pagination query} as query
 * when the request follows a pagination link of the counter-party.
 */
public class CatalogRequestPathProvider implements RequestPathProvider<CatalogRequestMessage> {

    @Override
    public String providePath(CatalogRequestMessage message) {
        var query = message.getPaginationQuery();
        if (query == null || query.isBlank()) {
            return BASE_PATH + CATALOG_REQUEST;
        }
        return BASE_PATH + CATALOG_REQUEST + "?" + query;
    }
}
