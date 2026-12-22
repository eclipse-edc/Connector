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
import org.eclipse.edc.connector.controlplane.catalog.spi.DataService;
import org.eclipse.edc.connector.controlplane.catalog.spi.Dataset;
import org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolRemoteMessageDispatcher;
import org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolResponse;
import org.eclipse.edc.json.JsonMapperFactory;
import org.eclipse.edc.jsonld.TitaniumJsonLd;
import org.eclipse.edc.spi.EdcException;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.response.StatusResult;
import org.eclipse.edc.transform.TypeTransformerRegistryImpl;
import org.eclipse.edc.transform.spi.TypeTransformerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.edc.catalog.crawler.TestUtil.buildCatalog;
import static org.eclipse.edc.catalog.crawler.TestUtil.createCatalog;
import static org.eclipse.edc.catalog.crawler.TestUtil.registerTransformers;
import static org.eclipse.edc.jsonld.test.TestJsonLd.expand;
import static org.eclipse.edc.protocol.dsp.spi.type.Dsp2025Constants.DATASPACE_PROTOCOL_HTTP_V_2025_1;
import static org.eclipse.edc.spi.response.ResponseStatus.FATAL_ERROR;
import static org.mockito.AdditionalMatchers.and;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DspCatalogFetcherTest {

    private static final String PARTICIPANT_CONTEXT_ID = "participant-context-id";
    private static final String NODE_ID = "test-node-id";
    private static final String NODE_URL = "https://example.com/test-node-id";
    private final ProtocolRemoteMessageDispatcher messageDispatcher = mock();
    private final TypeTransformerRegistry typeTransformerRegistry = new TypeTransformerRegistryImpl(mock());
    private final ObjectMapper objectMapper = JsonMapperFactory.defaultJsonMapper();
    private final Monitor monitor = mock();
    private final DspCatalogFetcher fetcher = fetcher(new CatalogCrawlLimits(2, 100, 1000, 600));

    @BeforeEach
    void setup() {
        registerTransformers(typeTransformerRegistry);
    }

    @Test
    void fetch_withFlatCatalog() {
        var catalog = toBytes(createCatalog("test-catalog-id"));
        when(messageDispatcher.dispatch(eq(PARTICIPANT_CONTEXT_ID), eq(ProtocolResponse.class), any(CatalogRequestMessage.class)))
                .thenReturn(completedFuture(catalog));

        assertThat(fetcher.fetch(PARTICIPANT_CONTEXT_ID, NODE_ID, NODE_URL, DATASPACE_PROTOCOL_HTTP_V_2025_1))
                .isCompletedWithValueMatching(result -> result != null && result.getId().equals("test-catalog-id"));
    }

    @Test
    void fetch_withOnlyNestedCatalog() {
        var rootCatalog = createCatalog("root-catalog-id");
        rootCatalog.getDatasets().clear();
        var nestedCatalog = createCatalog("nested-catalog-id");
        rootCatalog.getDatasets().add(nestedCatalog);

        when(messageDispatcher.dispatch(any(), eq(ProtocolResponse.class), any(CatalogRequestMessage.class)))
                .thenReturn(completedFuture(toBytes(rootCatalog)))
                .thenReturn(completedFuture(toBytes(nestedCatalog)));

        assertThat(fetcher.fetch(PARTICIPANT_CONTEXT_ID, NODE_ID, NODE_URL, DATASPACE_PROTOCOL_HTTP_V_2025_1))
                .isCompletedWithValueMatching(result -> result != null &&
                        result.getId().equals("root-catalog-id") &&
                        result.getDatasets().stream().allMatch(dataset -> dataset.getId().equals("nested-catalog-id")),
                        "Contains nested catalog datasets");
    }

    @Test
    void fetch_withRootDatasets_andNestedCatalog() {
        var rootCatalog = createCatalog("root-catalog-id");
        var nestedCatalog = createCatalog("nested-catalog-id");
        rootCatalog.getDatasets().add(nestedCatalog);

        when(messageDispatcher.dispatch(any(), eq(ProtocolResponse.class), any(CatalogRequestMessage.class)))
                .thenReturn(completedFuture(toBytes(rootCatalog)))
                .thenReturn(completedFuture(toBytes(nestedCatalog)));

        assertThat(fetcher.fetch(PARTICIPANT_CONTEXT_ID, NODE_ID, NODE_URL, DATASPACE_PROTOCOL_HTTP_V_2025_1))
                .isCompletedWithValueMatching(result -> result != null &&
                        result.getId().equals("root-catalog-id") &&
                        result.getDatasets().stream()
                                .allMatch(dataset -> dataset.getId().equals("nested-catalog-id") ||
                                        dataset.getId().equals("root-catalog-id-dataset")),
                        "Contains root catalog datasets plus nested catalog datasets");
    }

    @Test
    void fetch_shouldExpandSubCatalogs_whenResponsesCompleteOnTheSameThread() {
        // e.g. all the requests the HTTP client sends concurrently to a host are in use, the sub-catalog request waits for one
        var responder = Executors.newSingleThreadExecutor();
        try {
            var subCatalog = catalogAt("sub-catalog", "https://example.com/sub");
            serve(Map.of(NODE_URL, catalogAt("root-catalog", NODE_URL, subCatalog), "https://example.com/sub", subCatalog), responder);

            assertThat(fetcher.fetch(PARTICIPANT_CONTEXT_ID, NODE_ID, NODE_URL, DATASPACE_PROTOCOL_HTTP_V_2025_1))
                    .succeedsWithin(Duration.ofSeconds(5))
                    .satisfies(catalog -> assertThat(catalog.getDatasets()).extracting(Dataset::getId).containsExactly("sub-catalog"));
        } finally {
            responder.shutdownNow();
        }
    }

    @Test
    void fetch_shouldKeepTheOrderOfTheDatasets() {
        var first = catalogAt("first", "https://example.com/first");
        var second = catalogAt("second", "https://example.com/second");
        var root = buildCatalog("root-catalog")
                .dataServices(List.of(DataService.Builder.newInstance().endpointUrl(NODE_URL).build()))
                .datasets(new ArrayList<>(List.of(first, Dataset.Builder.newInstance().id("dataset").build(), second)))
                .build();
        serve(Map.of(NODE_URL, root, "https://example.com/first", first, "https://example.com/second", second), Runnable::run);

        assertThat(fetcher.fetch(PARTICIPANT_CONTEXT_ID, NODE_ID, NODE_URL, DATASPACE_PROTOCOL_HTTP_V_2025_1))
                .succeedsWithin(Duration.ofSeconds(5))
                .satisfies(catalog -> assertThat(catalog.getDatasets()).extracting(Dataset::getId).containsExactly("dataset", "first", "second"));
    }

    @Test
    void fetch_shouldNotFetchSubCatalogs_deeperThanTheMaximumDepth() {
        var level2 = catalogAt("level-2", "https://example.com/level-2");
        var level1 = catalogAt("level-1", "https://example.com/level-1", level2);
        serve(Map.of(NODE_URL, catalogAt("root-catalog", NODE_URL, level1),
                "https://example.com/level-1", level1, "https://example.com/level-2", level2), Runnable::run);

        var result = fetcher(new CatalogCrawlLimits(1, 100, 1000, 600)).fetch(PARTICIPANT_CONTEXT_ID, NODE_ID, NODE_URL, DATASPACE_PROTOCOL_HTTP_V_2025_1);

        assertThat(result).succeedsWithin(Duration.ofSeconds(5)).satisfies(catalog -> {
            assertThat(catalog.getDatasets()).extracting(Dataset::getId).containsExactly("level-1");
            assertThat(((Catalog) catalog.getDatasets().get(0)).getDatasets()).isEmpty();
        });
        verify(messageDispatcher, times(2)).dispatch(any(), any(), any(CatalogRequestMessage.class));
        verify(monitor).warning(contains("1 deeper than 1 levels"));
    }

    @Test
    void fetch_shouldNotFetchMoreCatalogs_thanTheMaximum() {
        var subCatalogs = List.of(catalogAt("a", "https://example.com/a"), catalogAt("b", "https://example.com/b"), catalogAt("c", "https://example.com/c"));
        serve(Map.of(NODE_URL, catalogAt("root-catalog", NODE_URL, subCatalogs.toArray(Catalog[]::new)),
                "https://example.com/a", subCatalogs.get(0), "https://example.com/b", subCatalogs.get(1), "https://example.com/c", subCatalogs.get(2)), Runnable::run);

        var result = fetcher(new CatalogCrawlLimits(2, 2, 1000, 600)).fetch(PARTICIPANT_CONTEXT_ID, NODE_ID, NODE_URL, DATASPACE_PROTOCOL_HTTP_V_2025_1);

        assertThat(result).succeedsWithin(Duration.ofSeconds(5))
                .satisfies(catalog -> assertThat(catalog.getDatasets()).extracting(Dataset::getId).containsExactly("a"));
        verify(messageDispatcher, times(2)).dispatch(any(), any(), any(CatalogRequestMessage.class));
        verify(monitor).warning(contains("2 beyond the maximum of 2 catalogs"));
    }

    @Test
    void fetch_shouldNotFetchAgain_subCatalogsServedAtTheAddressOfAnEnclosingCatalog() {
        var backToTheNode = catalogAt("back-to-the-node", NODE_URL);
        var backToTheSubCatalog = catalogAt("back-to-the-sub-catalog", "https://example.com/sub");
        var subCatalog = catalogAt("sub-catalog", "https://example.com/sub", backToTheNode, backToTheSubCatalog);
        serve(Map.of(NODE_URL, catalogAt("root-catalog", NODE_URL, subCatalog, catalogAt("itself", NODE_URL)), "https://example.com/sub", subCatalog), Runnable::run);

        assertThat(fetcher.fetch(PARTICIPANT_CONTEXT_ID, NODE_ID, NODE_URL, DATASPACE_PROTOCOL_HTTP_V_2025_1))
                .succeedsWithin(Duration.ofSeconds(5))
                .satisfies(catalog -> {
                    assertThat(catalog.getDatasets()).extracting(Dataset::getId).containsExactly("sub-catalog");
                    assertThat(((Catalog) catalog.getDatasets().get(0)).getDatasets()).isEmpty();
                });
        verify(messageDispatcher, times(2)).dispatch(any(), any(), any(CatalogRequestMessage.class));
        verify(monitor, never()).warning(any(String.class));
    }

    @Test
    void fetch_shouldFetchSubCatalogsServedAtTheSameAddress() {
        var subCatalog = catalogAt("sub-catalog", "https://example.com/sub");
        var sameAddress = catalogAt("same-address", "https://example.com/sub");
        serve(Map.of(NODE_URL, catalogAt("root-catalog", NODE_URL, subCatalog, sameAddress), "https://example.com/sub", subCatalog), Runnable::run);

        assertThat(fetcher.fetch(PARTICIPANT_CONTEXT_ID, NODE_ID, NODE_URL, DATASPACE_PROTOCOL_HTTP_V_2025_1))
                .succeedsWithin(Duration.ofSeconds(5))
                .satisfies(catalog -> assertThat(catalog.getDatasets()).extracting(Dataset::getId).containsExactly("sub-catalog", "sub-catalog"));
        verify(messageDispatcher, times(3)).dispatch(any(), any(), any(CatalogRequestMessage.class));
    }

    @Test
    void fetch_shouldRequestTheSubCatalogsFromTheNodesParticipant() {
        var withoutParticipant = catalogOf(null, "without-participant", "https://example.com/without");
        var ofTheNode = catalogOf(NODE_ID, "of-the-node", "https://example.com/node");
        var ofTheNodeCatalog = catalogOf("test-participant", "of-the-node-catalog", "https://example.com/catalog");
        serve(Map.of(NODE_URL, catalogOf("test-participant", "root-catalog", NODE_URL, withoutParticipant, ofTheNode, ofTheNodeCatalog),
                "https://example.com/without", withoutParticipant, "https://example.com/node", ofTheNode, "https://example.com/catalog", ofTheNodeCatalog), Runnable::run);

        assertThat(fetcher.fetch(PARTICIPANT_CONTEXT_ID, NODE_ID, NODE_URL, DATASPACE_PROTOCOL_HTTP_V_2025_1))
                .succeedsWithin(Duration.ofSeconds(5))
                .satisfies(catalog -> assertThat(catalog.getDatasets()).extracting(Dataset::getId)
                        .containsExactly("without-participant", "of-the-node", "of-the-node-catalog"));
        var requests = ArgumentCaptor.forClass(CatalogRequestMessage.class);
        verify(messageDispatcher, times(4)).dispatch(any(), any(), requests.capture());
        assertThat(requests.getAllValues()).extracting(CatalogRequestMessage::getCounterPartyId).containsOnly(NODE_ID);
    }

    @Test
    void fetch_shouldNotFetchTheSubCatalogsOfOtherParticipants() {
        var ofTheNode = catalogOf(NODE_ID, "of-the-node", "https://example.com/node");
        var ofAnotherParticipant = catalogOf("another-participant", "of-another-participant", "https://example.com/other");
        serve(Map.of(NODE_URL, catalogOf("test-participant", "root-catalog", NODE_URL, ofAnotherParticipant, ofTheNode),
                "https://example.com/node", ofTheNode, "https://example.com/other", ofAnotherParticipant), Runnable::run);

        assertThat(fetcher.fetch(PARTICIPANT_CONTEXT_ID, NODE_ID, NODE_URL, DATASPACE_PROTOCOL_HTTP_V_2025_1))
                .succeedsWithin(Duration.ofSeconds(5))
                .satisfies(catalog -> assertThat(catalog.getDatasets()).extracting(Dataset::getId).containsExactly("of-the-node"));
        var requests = ArgumentCaptor.forClass(CatalogRequestMessage.class);
        verify(messageDispatcher, times(2)).dispatch(any(), any(), requests.capture());
        assertThat(requests.getAllValues()).extracting(CatalogRequestMessage::getCounterPartyAddress).doesNotContain("https://example.com/other");
        verify(monitor).warning(contains("1 of other participants than " + NODE_ID));
    }

    @Test
    void fetch_shouldRequestTheNestedSubCatalogsFromTheNodesParticipant() {
        var withoutParticipant = catalogOf(null, "without-participant", "https://example.com/level-2");
        var ofAnotherParticipant = catalogOf("another-participant", "of-another-participant", "https://example.com/other");
        var listed = catalogOf(NODE_ID, "level-1", "https://example.com/level-1");
        // the catalog served at the address of the sub-catalog declares another participant than its listing
        var served = catalogOf("another-participant", "level-1", "https://example.com/level-1", withoutParticipant, ofAnotherParticipant);
        serve(Map.of(NODE_URL, catalogOf("test-participant", "root-catalog", NODE_URL, listed),
                "https://example.com/level-1", served, "https://example.com/level-2", withoutParticipant,
                "https://example.com/other", ofAnotherParticipant), Runnable::run);

        assertThat(fetcher.fetch(PARTICIPANT_CONTEXT_ID, NODE_ID, NODE_URL, DATASPACE_PROTOCOL_HTTP_V_2025_1))
                .succeedsWithin(Duration.ofSeconds(5))
                .satisfies(catalog -> assertThat(((Catalog) catalog.getDatasets().get(0)).getDatasets())
                        .extracting(Dataset::getId).containsExactly("without-participant"));
        var requests = ArgumentCaptor.forClass(CatalogRequestMessage.class);
        verify(messageDispatcher, times(3)).dispatch(any(), any(), requests.capture());
        assertThat(requests.getAllValues()).extracting(CatalogRequestMessage::getCounterPartyAddress)
                .containsExactly(NODE_URL, "https://example.com/level-1", "https://example.com/level-2");
        assertThat(requests.getAllValues()).extracting(CatalogRequestMessage::getCounterPartyId).containsOnly(NODE_ID);
    }

    @Test
    void fetch_shouldSkipTheSubCatalogs_thatCannotBeFetched() {
        var unreachable = catalogAt("unreachable", "https://example.com/unreachable");
        var notCatalogEndpoint = catalogAt("not-a-catalog-endpoint", "https://example.com/not-a-catalog-endpoint");
        var valid = catalogAt("valid", "https://example.com/valid");
        var root = buildCatalog("root-catalog")
                .dataServices(List.of(DataService.Builder.newInstance().endpointUrl(NODE_URL).build()))
                .datasets(new ArrayList<>(List.of(unreachable, Dataset.Builder.newInstance().id("dataset").build(), notCatalogEndpoint, valid)))
                .build();
        serve(Map.of(NODE_URL, root, "https://example.com/valid", valid), Runnable::run);

        assertThat(fetcher.fetch(PARTICIPANT_CONTEXT_ID, NODE_ID, NODE_URL, DATASPACE_PROTOCOL_HTTP_V_2025_1))
                .succeedsWithin(Duration.ofSeconds(5))
                .satisfies(catalog -> assertThat(catalog.getDatasets()).extracting(Dataset::getId).containsExactly("dataset", "valid"));
        verify(messageDispatcher, times(4)).dispatch(any(), any(), any(CatalogRequestMessage.class));
        verify(monitor).warning(and(contains("2 that could not be fetched"),
                and(contains("https://example.com/unreachable (No catalog at https://example.com/unreachable)"),
                        contains("https://example.com/not-a-catalog-endpoint (No catalog at https://example.com/not-a-catalog-endpoint)"))));
    }

    @Test
    void fetch_shouldKeepTheEnclosingCatalog_whenItsSubCatalogCannotBeFetched() {
        var level2 = catalogAt("level-2", "https://example.com/level-2");
        var level1 = catalogAt("level-1", "https://example.com/level-1", level2);
        serve(Map.of(NODE_URL, catalogAt("root-catalog", NODE_URL, level1), "https://example.com/level-1", level1), Runnable::run);

        assertThat(fetcher.fetch(PARTICIPANT_CONTEXT_ID, NODE_ID, NODE_URL, DATASPACE_PROTOCOL_HTTP_V_2025_1))
                .succeedsWithin(Duration.ofSeconds(5))
                .satisfies(catalog -> {
                    assertThat(catalog.getDatasets()).extracting(Dataset::getId).containsExactly("level-1");
                    assertThat(((Catalog) catalog.getDatasets().get(0)).getDatasets()).isEmpty();
                });
        verify(monitor).warning(contains("1 that could not be fetched: https://example.com/level-2 (No catalog at https://example.com/level-2)"));
    }

    @Test
    void fetch_shouldFail_whenTheNodesCatalogCannotBeFetched() {
        when(messageDispatcher.dispatch(eq(PARTICIPANT_CONTEXT_ID), eq(ProtocolResponse.class), any(CatalogRequestMessage.class)))
                .thenReturn(completedFuture(StatusResult.failure(FATAL_ERROR, "error")));

        assertThat(fetcher.fetch(PARTICIPANT_CONTEXT_ID, NODE_ID, NODE_URL, DATASPACE_PROTOCOL_HTTP_V_2025_1))
                .failsWithin(Duration.ofSeconds(5)).withThrowableThat()
                .havingRootCause().isInstanceOf(EdcException.class).withMessage("error");
    }

    @Test
    void fetch_shouldFail_whenTheCrawlTakesLongerThanTheTimeout() {
        when(messageDispatcher.dispatch(any(), any(), any(CatalogRequestMessage.class))).thenReturn(new CompletableFuture<>());

        var result = fetcher(new CatalogCrawlLimits(2, 100, 1000, 1)).fetch(PARTICIPANT_CONTEXT_ID, NODE_ID, NODE_URL, DATASPACE_PROTOCOL_HTTP_V_2025_1);

        assertThat(result).failsWithin(Duration.ofSeconds(5)).withThrowableThat()
                .havingRootCause().isInstanceOf(CatalogCrawlTimeoutException.class)
                .withMessageContaining("did not complete within 1 seconds");
    }

    @Test
    void fetch_shouldNotRequestFurtherCatalogs_afterTheTimeout() {
        var subCatalog = catalogAt("sub-catalog", "https://example.com/sub");
        var nodeCatalogResponse = new CompletableFuture<StatusResult<ProtocolResponse>>();
        when(messageDispatcher.dispatch(eq(PARTICIPANT_CONTEXT_ID), eq(ProtocolResponse.class), any(CatalogRequestMessage.class)))
                .thenReturn(nodeCatalogResponse)
                .thenReturn(completedFuture(toBytes(subCatalog)));

        var result = fetcher(new CatalogCrawlLimits(2, 100, 1000, 1)).fetch(PARTICIPANT_CONTEXT_ID, NODE_ID, NODE_URL, DATASPACE_PROTOCOL_HTTP_V_2025_1);

        assertThat(result).failsWithin(Duration.ofSeconds(5));
        // the node's catalog, with its sub-catalog, is answered after the timeout
        nodeCatalogResponse.complete(toBytes(catalogAt("root-catalog", NODE_URL, subCatalog)));
        verify(messageDispatcher, times(1)).dispatch(any(), any(), any(CatalogRequestMessage.class));
    }

    private DspCatalogFetcher fetcher(CatalogCrawlLimits limits) {
        return new DspCatalogFetcher(messageDispatcher, monitor, objectMapper, typeTransformerRegistry, new TitaniumJsonLd(mock()), limits);
    }

    /**
     * A catalog served at the given url, that contains the given sub-catalogs.
     */
    private Catalog catalogAt(String id, String url, Catalog... subCatalogs) {
        return buildCatalog(id)
                .dataServices(List.of(DataService.Builder.newInstance().endpointUrl(url).build()))
                .datasets(new ArrayList<>(List.of(subCatalogs)))
                .build();
    }

    /**
     * A catalog of the given participant, served at the given url, that contains the given sub-catalogs.
     */
    private Catalog catalogOf(String participantId, String id, String url, Catalog... subCatalogs) {
        return Catalog.Builder.newInstance()
                .id(id)
                .participantId(participantId)
                .properties(new HashMap<>())
                .dataServices(List.of(DataService.Builder.newInstance().endpointUrl(url).build()))
                .datasets(new ArrayList<>(List.of(subCatalogs)))
                .build();
    }

    /**
     * Serves the catalogs by url, completing the responses on the given executor. The requests to the other urls fail.
     */
    private void serve(Map<String, Catalog> catalogs, Executor executor) {
        when(messageDispatcher.dispatch(eq(PARTICIPANT_CONTEXT_ID), eq(ProtocolResponse.class), any(CatalogRequestMessage.class)))
                .thenAnswer(invocation -> {
                    var url = invocation.getArgument(2, CatalogRequestMessage.class).getCounterPartyAddress();
                    return CompletableFuture.supplyAsync(() -> {
                        if (!catalogs.containsKey(url)) {
                            throw new EdcException("No catalog at " + url);
                        }
                        return toBytes(catalogs.get(url));
                    }, executor);
                });
    }

    private StatusResult<ProtocolResponse> toBytes(Catalog catalog) {
        try {
            var jo = typeTransformerRegistry.transform(catalog, JsonObject.class).getContent();
            var expanded = expand(jo);
            var expandedStr = objectMapper.writeValueAsString(expanded);
            return StatusResult.success(new ProtocolResponse<>(expandedStr.getBytes(), Map.of()));
        } catch (JacksonException e) {
            throw new RuntimeException(e);
        }
    }

}
