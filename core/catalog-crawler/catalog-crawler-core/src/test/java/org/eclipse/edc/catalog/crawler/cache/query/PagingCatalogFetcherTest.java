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
import org.eclipse.edc.connector.controlplane.catalog.spi.Dataset;
import org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolRemoteMessageDispatcher;
import org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolResponse;
import org.eclipse.edc.json.JsonMapperFactory;
import org.eclipse.edc.jsonld.TitaniumJsonLd;
import org.eclipse.edc.junit.annotations.ComponentTest;
import org.eclipse.edc.spi.message.Range;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.response.StatusResult;
import org.eclipse.edc.transform.TypeTransformerRegistryImpl;
import org.eclipse.edc.transform.spi.TypeTransformerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static java.util.Collections.emptyList;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.eclipse.edc.catalog.crawler.TestUtil.createDataset;
import static org.eclipse.edc.catalog.crawler.TestUtil.registerTransformers;
import static org.eclipse.edc.jsonld.test.TestJsonLd.expand;
import static org.eclipse.edc.protocol.dsp.spi.type.Dsp2025Constants.DATASPACE_PROTOCOL_HTTP_V_2025_1;
import static org.eclipse.edc.spi.response.ResponseStatus.ERROR_RETRY;
import static org.eclipse.edc.spi.response.ResponseStatus.FATAL_ERROR;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ComponentTest
class PagingCatalogFetcherTest {

    private static final String PARTICIPANT_CONTEXT_ID = "participant-context-id";
    private final ProtocolRemoteMessageDispatcher messageDispatcherMock = mock();
    private final Monitor monitor = mock();
    private final ObjectMapper objectMapper = JsonMapperFactory.defaultJsonMapper();
    private final TypeTransformerRegistry typeTransformerRegistry = new TypeTransformerRegistryImpl(mock());
    private PagingCatalogFetcher fetcher;

    @BeforeEach
    void setup() {
        registerTransformers(typeTransformerRegistry);

        fetcher = new PagingCatalogFetcher(messageDispatcherMock, monitor, objectMapper,
                typeTransformerRegistry, new TitaniumJsonLd(mock()), 1000);
    }

    @Test
    void fetchAll_shouldNotRequestTheNextPages_whenTheCrawlIsStopped() throws JacksonException {
        respond(page(catalog(0, 5)), page(catalog(5, 5)));

        var catalog = fetcher.fetch(PARTICIPANT_CONTEXT_ID, createRequest(), 0, 5, () -> true);

        assertThat(catalog).succeedsWithin(timeout()).satisfies(c -> assertThat(datasetIds(c)).isEqualTo(ids(0, 5)));
        assertThat(requests(1)).hasSize(1);
    }

    @Test
    void fetchAll_shouldStopAtTheMaximumNumberOfPages() throws JacksonException {
        var limited = new PagingCatalogFetcher(messageDispatcherMock, monitor, objectMapper, typeTransformerRegistry, new TitaniumJsonLd(mock()), 2);
        respond(page(catalog(0, 5)), page(catalog(5, 5)), page(catalog(10, 5)));

        var catalog = limited.fetch(PARTICIPANT_CONTEXT_ID, createRequest(), 0, 5);

        assertThat(catalog).succeedsWithin(timeout()).satisfies(c -> assertThat(datasetIds(c)).isEqualTo(ids(0, 10)));
        assertThat(requests(2)).hasSize(2);
        verify(monitor).warning(contains("more than 2 pages"));
    }

    @Test
    void fetchAll_shouldStopAtTheMaximumNumberOfPages_whenFollowingTheNextLinks() throws JacksonException {
        var limited = new PagingCatalogFetcher(messageDispatcherMock, monitor, objectMapper, typeTransformerRegistry, new TitaniumJsonLd(mock()), 2);
        respond(page(catalog(0, 5), "<http://provider/catalog/request?continuationToken=1>; rel=\"next\""),
                page(catalog(5, 5), "<http://provider/catalog/request?continuationToken=2>; rel=\"next\""),
                page(catalog(10, 5), "<http://provider/catalog/request?continuationToken=3>; rel=\"next\""));

        var catalog = limited.fetch(PARTICIPANT_CONTEXT_ID, createRequest(), 0, 5);

        assertThat(catalog).succeedsWithin(timeout()).satisfies(c -> assertThat(datasetIds(c)).isEqualTo(ids(0, 10)));
        assertThat(requests(2)).extracting(CatalogRequestMessage::getPaginationQuery).containsExactly(null, "continuationToken=1");
        verify(monitor).warning(contains("more than 2 pages"));
    }

    @Test
    void fetchAll_shouldRequestTheNextOffsets_whenThereIsNoNextLink() throws JacksonException {
        respond(page(catalog(0, 5)), page(catalog(5, 5)), page(catalog(10, 3)), page(catalog(13, 0)));

        var catalog = fetcher.fetch(PARTICIPANT_CONTEXT_ID, createRequest(), 0, 5);

        assertThat(catalog).succeedsWithin(timeout()).satisfies(c -> assertThat(datasetIds(c)).isEqualTo(ids(0, 13)));
        assertThat(requests(3))
                .extracting(r -> r.getQuerySpec().getRange(), CatalogRequestMessage::getPaginationQuery)
                .usingRecursiveFieldByFieldElementComparator()
                .containsExactly(
                        tuple(new Range(0, 5), null),
                        tuple(new Range(5, 10), null),
                        tuple(new Range(10, 15), null));
    }

    @Test
    void fetchAll_shouldFollowTheNextLinks() throws JacksonException {
        respond(page(catalog(0, 5), "<http://provider/catalog/request?continuationToken=first>; rel=\"next\""),
                page(catalog(5, 5), "<http://provider/catalog/request?continuationToken=prev>; rel=\"previous\"",
                        "<http://provider/catalog/request?continuationToken=second>; rel=\"next\""),
                page(catalog(10, 3), "<http://provider/catalog/request?continuationToken=prev>; rel=\"previous\""));

        var catalog = fetcher.fetch(PARTICIPANT_CONTEXT_ID, createRequest(), 0, 5);

        assertThat(catalog).succeedsWithin(timeout()).satisfies(c -> assertThat(datasetIds(c)).isEqualTo(ids(0, 13)));
        assertThat(requests(3)).extracting(CatalogRequestMessage::getPaginationQuery)
                .containsExactly(null, "continuationToken=first", "continuationToken=second");
        assertThat(requests(3)).allSatisfy(request -> assertThat(request.getCounterPartyAddress()).isEqualTo("http://provider"));
    }

    @Test
    void fetchAll_shouldSendTheQueryOfTheLinkAsItIs() throws JacksonException {
        respond(page(catalog(0, 5), "<http://other-host/x?prev=1>; rel=\"previous\", <https://internal:8282/api/dsp/catalog/request?continuationToken=a+b/c%2B==&x=y>; rel=\"next\""),
                page(catalog(5, 0)));

        var catalog = fetcher.fetch(PARTICIPANT_CONTEXT_ID, createRequest(), 0, 5);

        assertThat(catalog).succeedsWithin(timeout());
        assertThat(requests(2).get(1).getPaginationQuery()).isEqualTo("continuationToken=a+b/c%2B==&x=y");
    }

    @Test
    void fetchAll_shouldFollowTheNextLink_whenThePageIsSmallerThanTheBatch() throws JacksonException {
        respond(page(catalog(0, 3), "<http://provider/catalog/request?continuationToken=first>; rel=next"),
                page(catalog(3, 2)));

        var catalog = fetcher.fetch(PARTICIPANT_CONTEXT_ID, createRequest(), 0, 5);

        assertThat(catalog).succeedsWithin(timeout()).satisfies(c -> assertThat(datasetIds(c)).isEqualTo(ids(0, 5)));
        assertThat(requests(2)).extracting(CatalogRequestMessage::getPaginationQuery).containsExactly(null, "continuationToken=first");
    }

    @Test
    void fetchAll_shouldRequestByOffset_whenTheProviderRejectsTheNextLink() throws JacksonException {
        respond(page(catalog(0, 5), "<http://provider/catalog/request?continuationToken=a+b>; rel=\"next\""),
                StatusResult.failure(FATAL_ERROR, "bad request"),
                page(catalog(5, 5), "<http://provider/catalog/request?continuationToken=c+d>; rel=\"next\""),
                page(catalog(10, 3)));

        var catalog = fetcher.fetch(PARTICIPANT_CONTEXT_ID, createRequest(), 0, 5);

        assertThat(catalog).succeedsWithin(timeout()).satisfies(c -> assertThat(datasetIds(c)).isEqualTo(ids(0, 13)));
        assertThat(requests(4))
                .extracting(r -> r.getQuerySpec().getRange().getFrom(), CatalogRequestMessage::getPaginationQuery)
                .containsExactly(
                        tuple(0, null),
                        tuple(5, "continuationToken=a+b"),
                        tuple(5, null),
                        tuple(10, null));
    }

    @Test
    void fetchAll_shouldFail_whenTheProviderFailsWithRetryError() throws JacksonException {
        respond(page(catalog(0, 5), "<http://provider/catalog/request?continuationToken=first>; rel=\"next\""),
                StatusResult.failure(ERROR_RETRY, "unavailable"));

        var catalog = fetcher.fetch(PARTICIPANT_CONTEXT_ID, createRequest(), 0, 5);

        assertThat(catalog).failsWithin(timeout());
    }

    @Test
    void fetchAll_shouldRequestByOffset_whenTheProviderReturnsTheSameNextLinkAgain() throws JacksonException {
        var link = "<http://provider/catalog/request?continuationToken=same>; rel=\"next\"";
        respond(page(catalog(0, 5), link), page(catalog(5, 5), link), page(catalog(10, 5), link), page(catalog(15, 1), link));

        var catalog = fetcher.fetch(PARTICIPANT_CONTEXT_ID, createRequest(), 0, 5);

        assertThat(catalog).succeedsWithin(timeout()).satisfies(c -> assertThat(datasetIds(c)).isEqualTo(ids(0, 16)));
        assertThat(requests(4))
                .extracting(r -> r.getQuerySpec().getRange().getFrom(), CatalogRequestMessage::getPaginationQuery)
                .containsExactly(
                        tuple(0, null),
                        tuple(5, "continuationToken=same"),
                        tuple(10, null),
                        tuple(15, null));
    }

    @Test
    void fetchAll_shouldStop_whenPageIsEmpty() throws JacksonException {
        respond(page(catalog(0, 5), "<http://provider/catalog/request?continuationToken=first>; rel=\"next\""),
                page(catalog(5, 0), "<http://provider/catalog/request?continuationToken=second>; rel=\"next\""));

        var catalog = fetcher.fetch(PARTICIPANT_CONTEXT_ID, createRequest(), 0, 5);

        assertThat(catalog).succeedsWithin(timeout()).satisfies(c -> assertThat(datasetIds(c)).isEqualTo(ids(0, 5)));
        requests(2);
    }

    @Test
    void fetchAll_shouldIgnoreNextLinkWithoutQuery() throws JacksonException {
        respond(page(catalog(0, 3), "<http://provider/catalog/request>; rel=\"next\""));

        var catalog = fetcher.fetch(PARTICIPANT_CONTEXT_ID, createRequest(), 0, 5);

        assertThat(catalog).succeedsWithin(timeout()).satisfies(c -> assertThat(datasetIds(c)).isEqualTo(ids(0, 3)));
        requests(1);
        verify(monitor).warning(contains("has no query that can be followed"));
    }

    @Test
    void fetchAll_shouldWarnAndRequestByOffset_whenTheNextLinkIsNotValid() throws JacksonException {
        respond(page(catalog(0, 5), "<http://provider/catalog request?continuationToken=a>; rel=\"next\""), page(catalog(5, 2)));

        var catalog = fetcher.fetch(PARTICIPANT_CONTEXT_ID, createRequest(), 0, 5);

        assertThat(catalog).succeedsWithin(timeout()).satisfies(c -> assertThat(datasetIds(c)).isEqualTo(ids(0, 7)));
        assertThat(requests(2)).extracting(CatalogRequestMessage::getPaginationQuery).containsOnlyNulls();
        verify(monitor).warning(contains("has no query that can be followed"));
    }

    @SafeVarargs
    private void respond(StatusResult<ProtocolResponse>... responses) {
        var stubbing = when(messageDispatcherMock.dispatch(eq(PARTICIPANT_CONTEXT_ID), eq(ProtocolResponse.class), any(CatalogRequestMessage.class)))
                .thenReturn(completedFuture(responses[0]));
        for (var i = 1; i < responses.length; i++) {
            stubbing = stubbing.thenReturn(completedFuture(responses[i]));
        }
    }

    private List<CatalogRequestMessage> requests(int count) {
        var captor = forClass(CatalogRequestMessage.class);
        verify(messageDispatcherMock, times(count)).dispatch(eq(PARTICIPANT_CONTEXT_ID), eq(ProtocolResponse.class), captor.capture());
        return captor.getAllValues();
    }

    private StatusResult<ProtocolResponse> page(Catalog catalog, String... links) throws JacksonException {
        var jo = typeTransformerRegistry.transform(catalog, JsonObject.class).getContent();
        var expandedStr = objectMapper.writeValueAsString(expand(jo));
        var headers = links.length == 0 ? Map.<String, List<String>>of() : Map.of("link", Arrays.asList(links));
        return StatusResult.success(new ProtocolResponse<>(expandedStr.getBytes(), headers));
    }

    private Catalog catalog(int from, int count) {
        var datasets = IntStream.range(from, from + count).mapToObj(i -> createDataset("dataset-" + i)).toList();
        return Catalog.Builder.newInstance().id("id").participantId("test-participant").datasets(datasets).dataServices(emptyList()).build();
    }

    private List<String> datasetIds(Catalog catalog) {
        return catalog.getDatasets().stream().map(Dataset::getId).toList();
    }

    private List<String> ids(int from, int to) {
        return IntStream.range(from, to).mapToObj(i -> "dataset-" + i).toList();
    }

    private Duration timeout() {
        return Duration.ofSeconds(5);
    }

    private CatalogRequestMessage createRequest() {
        return CatalogRequestMessage.Builder.newInstance()
                .counterPartyAddress("http://provider")
                .protocol(DATASPACE_PROTOCOL_HTTP_V_2025_1)
                .build();
    }
}
