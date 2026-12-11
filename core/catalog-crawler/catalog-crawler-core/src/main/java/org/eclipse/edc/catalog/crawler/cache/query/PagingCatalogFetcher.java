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

package org.eclipse.edc.catalog.crawler.cache.query;

import jakarta.json.JsonObject;
import org.eclipse.edc.connector.controlplane.catalog.spi.Catalog;
import org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequestMessage;
import org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolRemoteMessageDispatcher;
import org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolResponse;
import org.eclipse.edc.jsonld.spi.JsonLd;
import org.eclipse.edc.spi.EdcException;
import org.eclipse.edc.spi.message.Range;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.query.QuerySpec;
import org.eclipse.edc.spi.response.StatusResult;
import org.eclipse.edc.spi.result.Failure;
import org.eclipse.edc.transform.spi.TypeTransformerRegistry;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;

import static java.lang.String.format;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static java.util.concurrent.CompletableFuture.failedFuture;
import static org.eclipse.edc.federatedcatalog.util.FederatedCatalogUtil.copy;
import static org.eclipse.edc.federatedcatalog.util.FederatedCatalogUtil.merge;

/**
 * Fetches all the datasets of a catalog, sending {@link CatalogRequestMessage}s page by page, to avoid overloading the
 * provider connector with the whole catalog in one response.
 * <p>
 * When a response has a {@code Link} header with {@code rel="next"}, the next request follows it: it is sent with the
 * query of the link (see {@link CatalogRequestMessage#getPaginationQuery()}), which lets the provider continue the
 * catalog where the page ended, instead of skipping the datasets before an offset. The scheme, host and path of the
 * link are not used: the request is sent to the address of the counter-party, as the first one, because the provider
 * builds the link from the URL it was called with, which may not be reachable for the consumer (e.g. behind a proxy),
 * and the request carries a token for the counter-party.
 * <p>
 * Without a next link, a full page is followed by a request for the next offset. The fetcher also goes back to offsets,
 * for the rest of the catalog, when the provider rejects a request that follows a link (e.g. a provider that does not
 * accept its own link as the consumer sends it) or returns the same next link again.
 */
public class PagingCatalogFetcher {

    private static final Pattern NEXT_RELATION = Pattern.compile("rel\\s*=\\s*\"?[^\";,]*\\bnext\\b", Pattern.CASE_INSENSITIVE);

    private final ProtocolRemoteMessageDispatcher messageDispatcher;
    private final Monitor monitor;
    private final ObjectMapper objectMapper;
    private final TypeTransformerRegistry transformerRegistry;
    private final JsonLd jsonLdService;
    private final int maxPages;

    /**
     * Creates the fetcher.
     *
     * @param maxPages the maximum number of pages fetched for one catalog, the next ones are not fetched, which is logged.
     */
    public PagingCatalogFetcher(ProtocolRemoteMessageDispatcher messageDispatcher,
                                Monitor monitor, ObjectMapper objectMapper, TypeTransformerRegistry transformerRegistry, JsonLd jsonLdService,
                                int maxPages) {
        this.messageDispatcher = messageDispatcher;
        this.monitor = monitor;
        this.objectMapper = objectMapper;
        this.transformerRegistry = transformerRegistry;
        this.jsonLdService = jsonLdService;
        this.maxPages = maxPages;
    }

    /**
     * Gets all the datasets of the catalog, page by page, until the provider returns no next link and a page that is
     * not full, or the maximum number of pages is reached.
     *
     * @param participantContextId The local participant context on whose behalf the request is dispatched.
     * @param catalogRequest       The catalog request. This will be copied for every request.
     * @param from                 The (zero-based) index of the first item
     * @param batchSize            The size of one batch
     * @return the catalog, with the datasets of all the pages.
     */
    public @NotNull CompletableFuture<Catalog> fetch(String participantContextId, CatalogRequestMessage catalogRequest, int from, int batchSize) {
        return fetch(participantContextId, catalogRequest, from, batchSize, () -> false);
    }

    /**
     * Gets the datasets of the catalog as {@link #fetch(String, CatalogRequestMessage, int, int)}, until the crawl is
     * stopped: the next pages are not requested once it is.
     *
     * @param stopped whether the crawl is stopped, e.g. because it took too long.
     */
    public @NotNull CompletableFuture<Catalog> fetch(String participantContextId, CatalogRequestMessage catalogRequest, int from, int batchSize,
                                                     BooleanSupplier stopped) {
        if (participantContextId == null) {
            return failedFuture(new EdcException("No participant context id provided to dispatch the catalog request"));
        }

        return fetch(participantContextId, catalogRequest, new Page(1, from, null, true), batchSize, stopped);
    }

    private CompletableFuture<Catalog> fetch(String participantContextId, CatalogRequestMessage catalogRequest, Page page, int batchSize,
                                             BooleanSupplier stopped) {
        var request = request(catalogRequest, page, batchSize);

        return messageDispatcher.dispatch(participantContextId, ProtocolResponse.class, request)
                .thenCompose(result -> {
                    if (result.failed() && page.linkQuery() != null && result.fatalError()) {
                        monitor.warning(format("The catalog request that follows the next link of %s was rejected, fetching the next pages by offset from %s: %s",
                                catalogRequest.getCounterPartyAddress(), page.offset(), result.getFailureDetail()));
                        return fetch(participantContextId, catalogRequest, new Page(page.number(), page.offset(), null, false), batchSize, stopped);
                    }
                    return readCatalogFrom(result)
                            .thenApply(catalog -> copy(catalog).build())
                            .thenCompose(catalog -> fetchNextPages(participantContextId, catalogRequest, page, batchSize, catalog,
                                    nextLinkQuery(catalogRequest, result.getContent()), stopped));
                });
    }

    private CompletableFuture<Catalog> fetchNextPages(String participantContextId, CatalogRequestMessage catalogRequest, Page page, int batchSize,
                                                      Catalog catalog, @Nullable String nextLinkQuery, BooleanSupplier stopped) {
        var datasets = catalog.getDatasets().size();
        var nextOffset = page.offset() + datasets;
        Page next = null;

        if (datasets > 0 && page.followLinks() && nextLinkQuery != null) {
            if (nextLinkQuery.equals(page.linkQuery())) {
                monitor.warning(format("The catalog of %s returned the next link that was just followed, fetching the next pages by offset from %s",
                        catalogRequest.getCounterPartyAddress(), nextOffset));
                next = datasets >= batchSize ? new Page(page.number() + 1, nextOffset, null, false) : null;
            } else {
                next = new Page(page.number() + 1, nextOffset, nextLinkQuery, true);
            }
        } else if (datasets >= batchSize) {
            next = new Page(page.number() + 1, nextOffset, null, page.followLinks());
        }

        if (next == null || stopped.getAsBoolean()) {
            return completedFuture(catalog);
        }
        if (next.number() > maxPages) {
            monitor.warning(format("The catalog of %s has more than %s pages, the next pages are not fetched (%s datasets fetched)",
                    catalogRequest.getCounterPartyAddress(), maxPages, nextOffset));
            return completedFuture(catalog);
        }
        monitor.debug(format("Fetching the next catalog page of %s from %s%s", catalogRequest.getCounterPartyAddress(), next.offset(),
                next.linkQuery() == null ? "" : " through the next link"));
        return fetch(participantContextId, catalogRequest, next, batchSize, stopped)
                .thenApply(nextPages -> merge(catalog, nextPages));
    }

    /**
     * The request for the page: the range of its offset, and the query of the link when the page follows one. A provider
     * that continues the catalog from the link ignores the range.
     */
    private CatalogRequestMessage request(CatalogRequestMessage catalogRequest, Page page, int batchSize) {
        return CatalogRequestMessage.Builder.newInstance()
                .counterPartyAddress(catalogRequest.getCounterPartyAddress())
                .counterPartyId(catalogRequest.getCounterPartyId())
                .protocol(catalogRequest.getProtocol())
                .querySpec(QuerySpec.Builder.newInstance().range(new Range(page.offset(), page.offset() + batchSize)).build())
                .paginationQuery(page.linkQuery())
                .build();
    }

    /**
     * The query of the {@code rel="next"} link of the response, as it is in the link, or null if there is none, or it
     * has no query that can be followed (e.g. the link is not a valid URI), which is logged.
     */
    private @Nullable String nextLinkQuery(CatalogRequestMessage catalogRequest, @Nullable ProtocolResponse<?> response) {
        if (response == null) {
            return null;
        }
        var query = response.linkQuery("next");
        if (query == null) {
            response.headers("Link").stream()
                    .filter(header -> NEXT_RELATION.matcher(header).find())
                    .findFirst()
                    .ifPresent(header -> monitor.warning(format("Ignoring the next link of the catalog of %s, it has no query that can be followed: %s",
                            catalogRequest.getCounterPartyAddress(), header)));
        }
        return query;
    }

    private CompletableFuture<Catalog> readCatalogFrom(StatusResult<ProtocolResponse> result) {
        if (result.failed()) {
            return failedFuture(new EdcException(result.getFailureDetail()));
        }
        try {
            var json = new String((byte[]) result.getContent().body());
            var catalogJsonObject = objectMapper.readValue(json, JsonObject.class);
            return jsonLdService.expand(catalogJsonObject)
                    .compose(expandedJson -> transformerRegistry.transform(expandedJson, Catalog.class))
                    .map(CompletableFuture::completedFuture)
                    .orElse((Failure f) -> failedFuture(new EdcException(f.getFailureDetail())));
        } catch (JacksonException e) {
            monitor.severe(() -> "Error parsing Catalog from byes", e);
            return failedFuture(e);
        }
    }

    /**
     * The position of a page in the catalog.
     *
     * @param number      the number of the page, starting from 1.
     * @param offset      the number of datasets before the page.
     * @param linkQuery   the query of the next link that leads to the page, or null to request it by offset.
     * @param followLinks whether the next links of the provider are followed.
     */
    private record Page(int number, int offset, @Nullable String linkQuery, boolean followLinks) {
    }
}
