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

import org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest;
import org.eclipse.edc.participantcontext.spi.types.ParticipantContext;
import org.eclipse.edc.spi.query.QuerySpec;
import org.eclipse.edc.spi.response.StatusResult;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static java.util.concurrent.CompletableFuture.completedFuture;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CatalogServiceTest {

    private final CatalogService delegate = mock();
    private final CatalogService service = new CatalogService() {
        @Override
        public CompletableFuture<StatusResult<byte[]>> requestCatalog(ParticipantContext participantContext, String counterPartyId, String counterPartyAddress,
                                                                      String protocol, QuerySpec querySpec, String... additionalScopes) {
            return delegate.requestCatalog(participantContext, counterPartyId, counterPartyAddress, protocol, querySpec, additionalScopes);
        }

        @Override
        public CompletableFuture<StatusResult<byte[]>> requestDataset(ParticipantContext participantContext, String id, String counterPartyId,
                                                                      String counterPartyAddress, String protocol) {
            return delegate.requestDataset(participantContext, id, counterPartyId, counterPartyAddress, protocol);
        }
    };
    private final ParticipantContext participantContext = ParticipantContext.Builder.newInstance().id("participantContextId").identity("identity").build();

    @Test
    void requestCatalogPage_shouldRequestTheCatalog_byDefault() {
        var querySpec = QuerySpec.Builder.newInstance().limit(5).build();
        var request = CatalogRequest.Builder.newInstance().counterPartyId("id").counterPartyAddress("http://provider").protocol("protocol")
                .querySpec(querySpec).additionalScopes(List.of("scope")).build();
        when(delegate.requestCatalog(any(), any(), any(), any(), any(), any(String[].class))).thenReturn(completedFuture(StatusResult.success("catalog".getBytes())));

        var result = service.requestCatalogPage(participantContext, request);

        assertThat(result).succeedsWithin(5, SECONDS).satisfies(page -> {
            assertThat(page.succeeded()).isTrue();
            assertThat(page.getContent().catalog()).isEqualTo("catalog".getBytes());
            assertThat(page.getContent().nextPaginationQuery()).isNull();
            assertThat(page.getContent().previousPaginationQuery()).isNull();
        });
        verify(delegate).requestCatalog(participantContext, "id", "http://provider", "protocol", querySpec, "scope");
    }

    @Test
    void requestCatalogPage_shouldFail_byDefault_whenTheRequestHasPaginationQuery() {
        var request = CatalogRequest.Builder.newInstance().counterPartyId("id").counterPartyAddress("http://provider").protocol("protocol")
                .paginationQuery("continuationToken=abc").build();

        var result = service.requestCatalogPage(participantContext, request);

        assertThat(result).succeedsWithin(5, SECONDS).satisfies(page -> assertThat(page.failed()).isTrue());
        verifyNoInteractions(delegate);
    }
}
