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

package org.eclipse.edc.connector.controlplane.services.catalog;

import org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest;
import org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequestMessage;
import org.eclipse.edc.connector.controlplane.catalog.spi.DatasetRequestMessage;
import org.eclipse.edc.connector.controlplane.services.spi.catalog.CatalogService;
import org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolRemoteMessageDispatcher;
import org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolResponse;
import org.eclipse.edc.participantcontext.spi.types.ParticipantContext;
import org.eclipse.edc.spi.query.QuerySpec;
import org.eclipse.edc.spi.response.StatusResult;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;

import static java.util.concurrent.CompletableFuture.completedFuture;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.edc.junit.assertions.AbstractResultAssert.assertThat;
import static org.eclipse.edc.spi.response.ResponseStatus.FATAL_ERROR;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CatalogServiceImplTest {

    private final ProtocolRemoteMessageDispatcher dispatcher = mock(ProtocolRemoteMessageDispatcher.class);
    private final CatalogService service = new CatalogServiceImpl(dispatcher);
    private final ParticipantContext participantContext = ParticipantContext.Builder.newInstance()
            .id("participantContextId")
            .identity("participantId")
            .build();

    @Test
    void requestCatalog_shouldDispatchRequestAndReturnResult() {
        when(dispatcher.dispatch(any(), eq(byte[].class), any())).thenReturn(completedFuture(StatusResult.success("content".getBytes())));

        var result = service.requestCatalog(participantContext, "counterPartyId", "http://provider/url", "protocol", QuerySpec.none());

        assertThat(result).succeedsWithin(5, SECONDS).satisfies(statusResult -> {
            assertThat(statusResult).isSucceeded().isEqualTo("content".getBytes());
        });
        verify(dispatcher).dispatch(eq(participantContext.getId()), eq(byte[].class), isA(CatalogRequestMessage.class));
    }

    @Test
    void requestCatalogPage_shouldSendTheQuerySpecAndThePaginationQuery_andReturnThePaginationQueriesOfTheResponse() {
        var querySpec = QuerySpec.Builder.newInstance().offset(10).limit(5).build();
        var request = CatalogRequest.Builder.newInstance().counterPartyId("counterPartyId").counterPartyAddress("http://provider/url")
                .protocol("protocol").querySpec(querySpec).paginationQuery("continuationToken=a+b%2B").additionalScopes(List.of("scope")).build();
        var headers = Map.of("Link", List.of("<http://provider/catalog/request?continuationToken=next>; rel=\"next\", " +
                "<http://provider/catalog/request?continuationToken=prev>; rel=\"prev\""));
        when(dispatcher.dispatch(any(), eq(ProtocolResponse.class), any()))
                .thenReturn(completedFuture(StatusResult.success(new ProtocolResponse<>("content".getBytes(), headers))));

        var result = service.requestCatalogPage(participantContext, request);

        assertThat(result).succeedsWithin(5, SECONDS).satisfies(statusResult -> {
            assertThat(statusResult).isSucceeded().satisfies(page -> {
                assertThat(page.catalog()).isEqualTo("content".getBytes());
                assertThat(page.nextPaginationQuery()).isEqualTo("continuationToken=next");
                assertThat(page.previousPaginationQuery()).isEqualTo("continuationToken=prev");
            });
        });
        var captor = ArgumentCaptor.forClass(CatalogRequestMessage.class);
        verify(dispatcher).dispatch(eq(participantContext.getId()), eq(ProtocolResponse.class), captor.capture());
        assertThat(captor.getValue()).satisfies(message -> {
            assertThat(message.getCounterPartyId()).isEqualTo("counterPartyId");
            assertThat(message.getCounterPartyAddress()).isEqualTo("http://provider/url");
            assertThat(message.getProtocol()).isEqualTo("protocol");
            assertThat(message.getQuerySpec()).isEqualTo(querySpec);
            assertThat(message.getPaginationQuery()).isEqualTo("continuationToken=a+b%2B");
            assertThat(message.getAdditionalScopes()).containsExactly("scope");
        });
    }

    @Test
    void requestCatalogPage_shouldRequestTheDefaultPageSize_whenThereIsNoQuerySpec() {
        var request = CatalogRequest.Builder.newInstance().counterPartyId("counterPartyId").counterPartyAddress("http://provider/url").protocol("protocol").build();
        when(dispatcher.dispatch(any(), eq(ProtocolResponse.class), any()))
                .thenReturn(completedFuture(StatusResult.success(new ProtocolResponse<>("content".getBytes(), Map.of()))));

        var result = service.requestCatalogPage(participantContext, request);

        assertThat(result).succeedsWithin(5, SECONDS).satisfies(statusResult -> assertThat(statusResult).isSucceeded());
        var captor = ArgumentCaptor.forClass(CatalogRequestMessage.class);
        verify(dispatcher).dispatch(eq(participantContext.getId()), eq(ProtocolResponse.class), captor.capture());
        assertThat(captor.getValue().getQuerySpec().getLimit()).isEqualTo(50);
        assertThat(captor.getValue().getQuerySpec().getOffset()).isZero();
    }

    @Test
    void requestCatalogPage_shouldReadThePreviousLink_whenNamedPrevious() {
        var request = CatalogRequest.Builder.newInstance().counterPartyId("counterPartyId").counterPartyAddress("http://provider/url").protocol("protocol").build();
        var headers = Map.of("Link", List.of("<http://provider/catalog/request?n=1>; rel=\"previous\""));
        when(dispatcher.dispatch(any(), eq(ProtocolResponse.class), any()))
                .thenReturn(completedFuture(StatusResult.success(new ProtocolResponse<>("content".getBytes(), headers))));

        var result = service.requestCatalogPage(participantContext, request);

        assertThat(result).succeedsWithin(5, SECONDS).satisfies(statusResult -> assertThat(statusResult).isSucceeded().satisfies(page -> {
            assertThat(page.nextPaginationQuery()).isNull();
            assertThat(page.previousPaginationQuery()).isEqualTo("n=1");
        }));
    }

    @Test
    void requestCatalogPage_shouldFail_whenTheDispatchFails() {
        var request = CatalogRequest.Builder.newInstance().counterPartyId("counterPartyId").counterPartyAddress("http://provider/url").protocol("protocol").build();
        when(dispatcher.dispatch(any(), eq(ProtocolResponse.class), any())).thenReturn(completedFuture(StatusResult.failure(FATAL_ERROR, "rejected")));

        var result = service.requestCatalogPage(participantContext, request);

        assertThat(result).succeedsWithin(5, SECONDS).satisfies(statusResult -> assertThat(statusResult).isFailed());
    }

    @Test
    void requestDataset_shouldDispatchRequestAndReturnResult() {
        when(dispatcher.dispatch(any(), eq(byte[].class), any())).thenReturn(completedFuture(StatusResult.success("content".getBytes())));

        var result = service.requestDataset(participantContext, "datasetId", "counterPartyId", "http://provider/url", "protocol");

        assertThat(result).succeedsWithin(5, SECONDS).satisfies(statusResult -> {
            assertThat(statusResult).isSucceeded().isEqualTo("content".getBytes());
        });
        verify(dispatcher).dispatch(eq(participantContext.getId()), eq(byte[].class), isA(DatasetRequestMessage.class));
    }
}
