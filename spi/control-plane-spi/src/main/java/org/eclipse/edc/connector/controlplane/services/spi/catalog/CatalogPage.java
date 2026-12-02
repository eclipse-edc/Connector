/*
 *  Copyright (c) 2026 Think-it GmbH
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Think-it GmbH - initial API and implementation
 *
 */

package org.eclipse.edc.connector.controlplane.services.spi.catalog;

import org.jetbrains.annotations.Nullable;

/**
 * A page of a provider's catalog, as the provider returned it, with the queries of its pagination links: a catalog
 * request sent again with one of them (see
 * {@link org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest#getPaginationQuery()}) gets the page the link
 * leads to. The DSP specification does not define the content of these queries, so they are passed on as they are.
 *
 * @param catalog               the catalog, as the provider returned it.
 * @param nextPaginationQuery     the query of the provider's {@code next} link, or null if there is none.
 * @param previousPaginationQuery the query of the provider's {@code prev} (or {@code previous}) link, or null if there
 *                                is none.
 */
public record CatalogPage(byte[] catalog, @Nullable String nextPaginationQuery, @Nullable String previousPaginationQuery) {

    /**
     * The response header of the management API catalog request with the query of the provider's {@code next} link.
     */
    public static final String NEXT_PAGINATION_QUERY_HEADER = "Edc-Pagination-Next";

    /**
     * The response header of the management API catalog request with the query of the provider's {@code prev} link.
     */
    public static final String PREVIOUS_PAGINATION_QUERY_HEADER = "Edc-Pagination-Prev";
}
