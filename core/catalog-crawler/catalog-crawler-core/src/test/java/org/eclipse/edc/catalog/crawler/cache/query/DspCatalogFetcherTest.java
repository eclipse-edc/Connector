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
import org.eclipse.edc.json.JsonMapperFactory;
import org.eclipse.edc.jsonld.TitaniumJsonLd;
import org.eclipse.edc.spi.response.StatusResult;
import org.eclipse.edc.transform.TypeTransformerRegistryImpl;
import org.eclipse.edc.transform.spi.TypeTransformerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.edc.catalog.crawler.TestUtil.createCatalog;
import static org.eclipse.edc.catalog.crawler.TestUtil.registerTransformers;
import static org.eclipse.edc.jsonld.test.TestJsonLd.expand;
import static org.eclipse.edc.protocol.dsp.spi.type.Dsp2025Constants.DATASPACE_PROTOCOL_HTTP_V_2025_1;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DspCatalogFetcherTest {

    private static final String PARTICIPANT_CONTEXT_ID = "participant-context-id";
    private static final String NODE_ID = "test-node-id";
    private static final String NODE_URL = "https://example.com/test-node-id";
    private final ProtocolRemoteMessageDispatcher messageDispatcher = mock();
    private final TypeTransformerRegistry typeTransformerRegistry = new TypeTransformerRegistryImpl(mock());
    private final ObjectMapper objectMapper = JsonMapperFactory.defaultJsonMapper();
    private final DspCatalogFetcher fetcher = new DspCatalogFetcher(messageDispatcher,
            mock(), objectMapper, typeTransformerRegistry, new TitaniumJsonLd(mock()));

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
