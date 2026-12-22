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

import org.eclipse.edc.connector.controlplane.catalog.spi.Catalog;
import org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequestMessage;
import org.eclipse.edc.connector.controlplane.catalog.spi.DataService;
import org.eclipse.edc.connector.controlplane.catalog.spi.Dataset;
import org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolRemoteMessageDispatcher;
import org.eclipse.edc.jsonld.spi.JsonLd;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.transform.spi.TypeTransformerRegistry;
import org.jetbrains.annotations.Nullable;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

import static java.lang.String.format;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static java.util.concurrent.CompletableFuture.failedFuture;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.eclipse.edc.catalog.crawler.cache.query.CatalogCrawlLimits.MAX_CATALOGS_SETTING;
import static org.eclipse.edc.catalog.crawler.cache.query.CatalogCrawlLimits.MAX_DEPTH_SETTING;
import static org.eclipse.edc.catalog.crawler.cache.query.CatalogCrawlLimits.TIMEOUT_SETTING;
import static org.eclipse.edc.federatedcatalog.util.FederatedCatalogUtil.copy;

/**
 * Fetches the catalog of a remote DSP node. Sub-catalogs are fetched recursively so that the returned {@link Catalog}
 * preserves the remote hierarchy, within the {@link CatalogCrawlLimits}: the sub-catalogs beyond them are not part of the
 * returned catalog. A sub-catalog served at the address of one of the catalogs that contain it is not fetched again.
 * <p>
 * The crawl of a node covers the catalogs of the node's participant, the counter-party of all its requests, as registered
 * in the target node directory. The sub-catalogs that declare another participant are not fetched: that participant can
 * be crawled as a node of its own.
 * <p>
 * A sub-catalog that cannot be fetched, e.g. because its endpoint is unreachable or is not a DSP catalog endpoint, is
 * not part of the returned catalog, which is logged: the crawl of the node goes on with its other datasets and
 * sub-catalogs. The crawl fails only when the node's catalog cannot be fetched, or when it times out.
 * <p>
 * A crawl that takes longer than {@link CatalogCrawlLimits#timeoutSeconds()} fails with a
 * {@link CatalogCrawlTimeoutException}, and no further catalog or page is requested for it.
 * <p>
 * Nothing blocks while waiting for a response: the responses are processed on the threads of the HTTP client, which
 * would otherwise keep them, e.g. while a sub-catalog is fetched from the same host.
 */
public class DspCatalogFetcher {
    private static final int INITIAL_OFFSET = 0;
    private static final int BATCH_SIZE = 100;
    private final PagingCatalogFetcher fetcher;
    private final Monitor monitor;
    private final CatalogCrawlLimits limits;

    public DspCatalogFetcher(ProtocolRemoteMessageDispatcher messageDispatcher,
                             Monitor monitor, ObjectMapper objectMapper, TypeTransformerRegistry transformerRegistry, JsonLd jsonLdService,
                             CatalogCrawlLimits limits) {
        this.fetcher = new PagingCatalogFetcher(messageDispatcher, monitor, objectMapper, transformerRegistry, jsonLdService, limits.maxPages());
        this.monitor = monitor;
        this.limits = limits;
    }

    /**
     * Fetches the (possibly paged) catalog from the given node and expands any nested sub-catalogs.
     *
     * @param participantContextId the local participant context on whose behalf the crawl is performed
     * @param nodeId               the id of the participant of the remote node, the counter-party of all the requests
     * @param nodeUrl              the DSP endpoint of the remote node
     * @param protocol             the protocol to use
     */
    public CompletableFuture<Catalog> fetch(String participantContextId, String nodeId, String nodeUrl, String protocol) {
        var crawl = new Crawl(nodeId, nodeUrl);
        return fetch(participantContextId, nodeId, nodeUrl, protocol, List.of(nodeUrl), crawl)
                .orTimeout(limits.timeoutSeconds(), SECONDS)
                .whenComplete((catalog, throwable) -> {
                    crawl.stopped = true;
                    crawl.logSkipped();
                })
                .exceptionallyCompose(throwable -> failedFuture(isTimeout(throwable)
                        ? new CatalogCrawlTimeoutException(format("The crawl of %s did not complete within %s seconds (%s)", nodeUrl, limits.timeoutSeconds(), TIMEOUT_SETTING))
                        : throwable));
    }

    private CompletableFuture<Catalog> fetch(String participantContextId, String nodeId, String nodeUrl, String protocol, List<String> path, Crawl crawl) {
        var catalogRequest = CatalogRequestMessage.Builder.newInstance()
                .protocol(protocol)
                .counterPartyAddress(nodeUrl)
                .counterPartyId(nodeId)
                .build();

        return fetcher.fetch(participantContextId, catalogRequest, INITIAL_OFFSET, BATCH_SIZE, () -> crawl.stopped)
                .thenCompose(catalog -> expandCatalog(participantContextId, catalog, protocol, path, crawl));
    }

    /**
     * This will go through the catalog, and for every {@link Dataset}, that is in fact a {@link Catalog}, it will recurse down
     * and fetch that {@link Catalog} as well, one after the other.
     * Note that this method will preserve hierarchy, so there could be catalogs within catalogs withing catalogs...
     *
     * @param participantContextId the local participant context on whose behalf the sub-catalogs are fetched
     * @param catalog              the catalog, e.g. of a catalog server
     * @param protocol             the protocol
     * @param path                 the addresses of the catalog and of the catalogs that contain it, starting from the node's
     * @param crawl                the crawl of the node
     * @return a {@link Catalog} that contains expanded subcatalogs
     */
    private CompletableFuture<Catalog> expandCatalog(String participantContextId, Catalog catalog, String protocol, List<String> path, Crawl crawl) {
        if (path.size() == 1) {
            crawl.nodeCatalogParticipantId = catalog.getParticipantId();
        }

        var subCatalogs = catalog.getDatasets().stream()
                .filter(dataset -> dataset.getClass().equals(Catalog.class))
                .map(Catalog.class::cast)
                .toList();

        if (subCatalogs.isEmpty()) {
            return completedFuture(catalog);
        }

        var datasets = new ArrayList<>(catalog.getDatasets().stream()
                .filter(dataset -> dataset.getClass().equals(Dataset.class))
                .toList());

        var expansion = completedFuture((Void) null);
        for (var subCatalog : subCatalogs) {
            expansion = expansion.thenCompose(v -> fetchSubCatalog(participantContextId, subCatalog, protocol, path, crawl)
                    .thenAccept(expanded -> expanded.ifPresent(datasets::add)));
        }

        return expansion.thenApply(v -> copy(catalog, datasets).build());
    }

    private CompletableFuture<Optional<Catalog>> fetchSubCatalog(String participantContextId, Catalog subCatalog,
                                                                 String protocol, List<String> path, Crawl crawl) {
        var url = subCatalog.getDataServices().stream()
                .map(DataService::getEndpointUrl)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);

        if (url == null || crawl.stopped) {
            return completedFuture(Optional.empty());
        }

        if (!crawl.isNodeParticipant(subCatalog.getParticipantId())) {
            crawl.otherParticipants.incrementAndGet();
            return completedFuture(Optional.empty());
        }

        if (path.contains(url)) {
            monitor.debug(format("The sub-catalog %s of the catalog of %s contains itself, it is not fetched again", url, crawl.nodeUrl));
            return completedFuture(Optional.empty());
        }

        if (path.size() > limits.maxDepth()) {
            crawl.tooDeep.incrementAndGet();
            return completedFuture(Optional.empty());
        }

        if (crawl.catalogs.incrementAndGet() > limits.maxCatalogs()) {
            crawl.tooMany.incrementAndGet();
            return completedFuture(Optional.empty());
        }

        var subPath = new ArrayList<>(path);
        subPath.add(url);
        return fetch(participantContextId, crawl.nodeId, url, protocol, subPath, crawl) //recurse into the sub-catalog
                .thenApply(Optional::of)
                .exceptionally(throwable -> {
                    if (!crawl.stopped) {
                        crawl.failed.add(format("%s (%s)", url, causeOf(throwable).getMessage()));
                    }
                    return Optional.empty();
                });
    }

    private static boolean isTimeout(Throwable throwable) {
        return causeOf(throwable) instanceof TimeoutException;
    }

    private static Throwable causeOf(Throwable throwable) {
        return throwable instanceof CompletionException && throwable.getCause() != null ? throwable.getCause() : throwable;
    }

    /**
     * The state of the crawl of a node.
     */
    private class Crawl {
        private final String nodeId;
        private final String nodeUrl;
        private final AtomicInteger catalogs = new AtomicInteger(1);
        private final AtomicInteger tooDeep = new AtomicInteger();
        private final AtomicInteger tooMany = new AtomicInteger();
        private final AtomicInteger otherParticipants = new AtomicInteger();
        private final Queue<String> failed = new ConcurrentLinkedQueue<>();
        private volatile String nodeCatalogParticipantId;
        private volatile boolean stopped;

        Crawl(String nodeId, String nodeUrl) {
            this.nodeId = nodeId;
            this.nodeUrl = nodeUrl;
        }

        /**
         * Whether the participant declared by a sub-catalog is the node's participant: none, the node's id, or the
         * participant of the node's catalog.
         */
        boolean isNodeParticipant(@Nullable String participantId) {
            return participantId == null || participantId.equals(nodeId) || participantId.equals(nodeCatalogParticipantId);
        }

        void logSkipped() {
            var skipped = new ArrayList<String>();
            if (otherParticipants.get() > 0) {
                skipped.add(format("%s of other participants than %s, which can be crawled as nodes of their own", otherParticipants.get(), nodeId));
            }
            if (tooDeep.get() > 0) {
                skipped.add(format("%s deeper than %s levels (%s)", tooDeep.get(), limits.maxDepth(), MAX_DEPTH_SETTING));
            }
            if (tooMany.get() > 0) {
                skipped.add(format("%s beyond the maximum of %s catalogs (%s)", tooMany.get(), limits.maxCatalogs(), MAX_CATALOGS_SETTING));
            }
            if (!failed.isEmpty()) {
                skipped.add(format("%s that could not be fetched: %s", failed.size(), String.join(", ", failed)));
            }
            if (!skipped.isEmpty()) {
                monitor.warning(format("Not all the sub-catalogs of the catalog of %s were fetched: %s", nodeUrl, String.join(", ", skipped)));
            }
        }
    }

}
