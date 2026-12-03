/*
 *  Copyright (c) 2023 Fraunhofer-Gesellschaft zur Förderung der angewandten Forschung e.V.
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Fraunhofer-Gesellschaft zur Förderung der angewandten Forschung e.V. - initial API and implementation
 *
 */

package org.eclipse.edc.protocol.dsp.catalog.transform.to;

import jakarta.json.Json;
import jakarta.json.JsonBuilderFactory;
import jakarta.json.JsonObject;
import org.eclipse.edc.jsonld.spi.JsonLdNamespace;
import org.eclipse.edc.spi.query.QuerySpec;
import org.eclipse.edc.spi.query.SortOrder;
import org.eclipse.edc.transform.spi.TransformerContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.TYPE;
import static org.eclipse.edc.protocol.dsp.spi.type.DspCatalogPropertyAndTypeNames.DSPACE_PROPERTY_FILTER_TERM;
import static org.eclipse.edc.protocol.dsp.spi.type.DspCatalogPropertyAndTypeNames.DSPACE_TYPE_CATALOG_REQUEST_MESSAGE_TERM;
import static org.eclipse.edc.spi.query.Criterion.criterion;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JsonObjectToCatalogRequestMessageTransformerTest {

    private static final JsonLdNamespace DSP_NAMESPACE = new JsonLdNamespace("http://www.w3.org/ns/dsp#");

    private final JsonBuilderFactory jsonFactory = Json.createBuilderFactory(Map.of());
    private final TransformerContext context = mock();

    private JsonObjectToCatalogRequestMessageTransformer transformer;

    @BeforeEach
    void setUp() {
        transformer = new JsonObjectToCatalogRequestMessageTransformer(DSP_NAMESPACE);
    }

    @Test
    void transform_returnCatalogRequestMessage() {
        var querySpecJson = jsonFactory.createObjectBuilder().build();
        var querySpec = QuerySpec.Builder.newInstance().build();
        when(context.transform(querySpecJson, QuerySpec.class)).thenReturn(querySpec);

        var message = jsonFactory.createObjectBuilder()
                .add(TYPE, DSP_NAMESPACE.toIri(DSPACE_TYPE_CATALOG_REQUEST_MESSAGE_TERM))
                .add(DSP_NAMESPACE.toIri(DSPACE_PROPERTY_FILTER_TERM), querySpecJson)
                .build();

        var result = transformer.transform(message, context);

        assertThat(result).isNotNull();
        assertThat(result.getQuerySpec()).isNotNull().isEqualTo(querySpec);

        verify(context, never()).reportProblem(anyString());
    }

    @Test
    void transform_shouldCapTheLimit_whenGreaterThanTheMaximum() {
        transformer = new JsonObjectToCatalogRequestMessageTransformer(DSP_NAMESPACE, 10);
        var querySpecJson = jsonFactory.createObjectBuilder().build();
        var querySpec = QuerySpec.Builder.newInstance().offset(5).limit(1000).sortField("id").sortOrder(SortOrder.DESC)
                .filter(criterion("id", ">", "a")).build();
        when(context.transform(querySpecJson, QuerySpec.class)).thenReturn(querySpec);

        var result = transformer.transform(requestMessage(querySpecJson), context);

        assertThat(result).isNotNull();
        assertThat(result.getQuerySpec()).usingRecursiveComparison().isEqualTo(querySpec.toBuilder().limit(10).build());
    }

    @Test
    void transform_shouldKeepTheLimit_whenNotGreaterThanTheMaximum() {
        transformer = new JsonObjectToCatalogRequestMessageTransformer(DSP_NAMESPACE, 10);
        var querySpecJson = jsonFactory.createObjectBuilder().build();
        var querySpec = QuerySpec.Builder.newInstance().limit(10).build();
        when(context.transform(querySpecJson, QuerySpec.class)).thenReturn(querySpec);

        var result = transformer.transform(requestMessage(querySpecJson), context);

        assertThat(result).isNotNull();
        assertThat(result.getQuerySpec()).isSameAs(querySpec);
    }

    @Test
    void transform_shouldLimitToTheDefaultPageSize_whenThereIsNoFilter() {
        var message = jsonFactory.createObjectBuilder()
                .add(TYPE, DSP_NAMESPACE.toIri(DSPACE_TYPE_CATALOG_REQUEST_MESSAGE_TERM))
                .build();

        var result = transformer.transform(message, context);

        assertThat(result).isNotNull();
        assertThat(result.getQuerySpec().getLimit()).isEqualTo(50);
        assertThat(result.getQuerySpec().getOffset()).isZero();
    }

    @Test
    void transform_shouldCapTheDefaultLimit_whenThereIsNoFilter() {
        transformer = new JsonObjectToCatalogRequestMessageTransformer(DSP_NAMESPACE, 10);
        var message = jsonFactory.createObjectBuilder()
                .add(TYPE, DSP_NAMESPACE.toIri(DSPACE_TYPE_CATALOG_REQUEST_MESSAGE_TERM))
                .build();

        var result = transformer.transform(message, context);

        assertThat(result).isNotNull();
        assertThat(result.getQuerySpec().getLimit()).isEqualTo(10);
        assertThat(result.getQuerySpec().getOffset()).isZero();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void shouldRejectMaximumNotGreaterThanZero(int maxLimit) {
        assertThatThrownBy(() -> new JsonObjectToCatalogRequestMessageTransformer(DSP_NAMESPACE, maxLimit))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private JsonObject requestMessage(JsonObject querySpecJson) {
        return jsonFactory.createObjectBuilder()
                .add(TYPE, DSP_NAMESPACE.toIri(DSPACE_TYPE_CATALOG_REQUEST_MESSAGE_TERM))
                .add(DSP_NAMESPACE.toIri(DSPACE_PROPERTY_FILTER_TERM), querySpecJson)
                .build();
    }
}
