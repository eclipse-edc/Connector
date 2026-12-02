/*
 *  Copyright (c) 2023 Bayerische Motoren Werke Aktiengesellschaft (BMW AG)
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Bayerische Motoren Werke Aktiengesellschaft (BMW AG) - initial API and implementation
 *
 */

package org.eclipse.edc.connector.controlplane.transform.edc.catalog.to;

import jakarta.json.Json;
import jakarta.json.JsonObject;
import org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest;
import org.eclipse.edc.spi.query.QuerySpec;
import org.eclipse.edc.transform.spi.ProblemBuilder;
import org.eclipse.edc.transform.spi.TransformerContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest.CATALOG_REQUEST_ADDITIONAL_SCOPES;
import static org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest.CATALOG_REQUEST_COUNTER_PARTY_ADDRESS;
import static org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest.CATALOG_REQUEST_COUNTER_PARTY_ID;
import static org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest.CATALOG_REQUEST_PAGINATION_QUERY;
import static org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest.CATALOG_REQUEST_PROFILE;
import static org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest.CATALOG_REQUEST_PROTOCOL;
import static org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest.CATALOG_REQUEST_QUERY_SPEC;
import static org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest.CATALOG_REQUEST_TYPE;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.TYPE;
import static org.eclipse.edc.jsonld.test.TestJsonLd.expand;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class JsonObjectToCatalogRequestTransformerTest {

    private final TransformerContext context = mock();
    private final JsonObjectToCatalogRequestTransformer transformer = new JsonObjectToCatalogRequestTransformer();

    @Test
    void types() {
        assertThat(transformer.getInputType()).isEqualTo(JsonObject.class);
        assertThat(transformer.getOutputType()).isEqualTo(CatalogRequest.class);
    }

    @Test
    void transform() {
        var querySpec = QuerySpec.Builder.newInstance().build();
        var querySpecJson = Json.createObjectBuilder().build();
        when(context.transform(any(), eq(QuerySpec.class))).thenReturn(querySpec);
        var json = Json.createObjectBuilder()
                .add(TYPE, CATALOG_REQUEST_TYPE)
                .add(CATALOG_REQUEST_PROTOCOL, "protocol")
                .add(CATALOG_REQUEST_COUNTER_PARTY_ADDRESS, "http://provider/url")
                .add(CATALOG_REQUEST_QUERY_SPEC, querySpecJson)
                .build();

        var result = transformer.transform(json, context);

        assertThat(result).isNotNull();
        assertThat(result.getProtocol()).isEqualTo("protocol");
        assertThat(result.getCounterPartyAddress()).isEqualTo("http://provider/url");
        assertThat(result.getCounterPartyId()).isEqualTo("http://provider/url");
        assertThat(result.getQuerySpec()).isEqualTo(querySpec);
        verify(context).transform(querySpecJson, QuerySpec.class);
    }

    @Test
    void transform_withProfile() {
        var querySpec = QuerySpec.Builder.newInstance().build();
        var querySpecJson = Json.createObjectBuilder().build();
        when(context.transform(any(), eq(QuerySpec.class))).thenReturn(querySpec);
        var json = Json.createObjectBuilder()
                .add(TYPE, CATALOG_REQUEST_TYPE)
                .add(CATALOG_REQUEST_PROFILE, "profile")
                .add(CATALOG_REQUEST_COUNTER_PARTY_ADDRESS, "http://provider/url")
                .add(CATALOG_REQUEST_QUERY_SPEC, querySpecJson)
                .build();

        var result = transformer.transform(json, context);

        assertThat(result).isNotNull();
        assertThat(result.getProfile()).isEqualTo("profile");
        assertThat(result.getCounterPartyAddress()).isEqualTo("http://provider/url");
        assertThat(result.getCounterPartyId()).isEqualTo("http://provider/url");
        assertThat(result.getQuerySpec()).isEqualTo(querySpec);
        verify(context).transform(querySpecJson, QuerySpec.class);
    }

    @Test
    void transform_shouldUseCounterPartyId_whenProvided() {
        var querySpec = QuerySpec.Builder.newInstance().build();
        var querySpecJson = Json.createObjectBuilder().build();
        when(context.transform(any(), eq(QuerySpec.class))).thenReturn(querySpec);
        var json = Json.createObjectBuilder()
                .add(TYPE, CATALOG_REQUEST_TYPE)
                .add(CATALOG_REQUEST_PROTOCOL, "protocol")
                .add(CATALOG_REQUEST_COUNTER_PARTY_ADDRESS, "http://provider/url")
                .add(CATALOG_REQUEST_COUNTER_PARTY_ID, "counterPartyId")
                .add(CATALOG_REQUEST_QUERY_SPEC, querySpecJson)
                .build();

        var result = transformer.transform(json, context);

        assertThat(result).isNotNull();
        assertThat(result.getProtocol()).isEqualTo("protocol");
        assertThat(result.getCounterPartyAddress()).isEqualTo("http://provider/url");
        assertThat(result.getCounterPartyId()).isEqualTo("counterPartyId");
        assertThat(result.getQuerySpec()).isEqualTo(querySpec);
        verify(context).transform(querySpecJson, QuerySpec.class);
    }

    @Test
    void transform_withAdditionalScopes() {
        var querySpec = QuerySpec.Builder.newInstance().build();
        var querySpecJson = Json.createObjectBuilder().build();
        when(context.transform(any(), eq(QuerySpec.class))).thenReturn(querySpec);
        var json = Json.createObjectBuilder()
                .add(TYPE, CATALOG_REQUEST_TYPE)
                .add(CATALOG_REQUEST_PROTOCOL, "protocol")
                .add(CATALOG_REQUEST_COUNTER_PARTY_ADDRESS, "http://provider/url")
                .add(CATALOG_REQUEST_COUNTER_PARTY_ID, "counterPartyId")
                .add(CATALOG_REQUEST_QUERY_SPEC, querySpecJson)
                .add(CATALOG_REQUEST_ADDITIONAL_SCOPES, Json.createArrayBuilder(List.of("scope1", "scope2")).build())
                .build();

        var result = transformer.transform(expand(json), context);

        assertThat(result).isNotNull();
        assertThat(result.getAdditionalScopes()).containsExactlyInAnyOrder("scope1", "scope2");
        verify(context).transform(querySpecJson, QuerySpec.class);
    }

    @Test
    void transform_withAdditionalScopes_singleObject() {
        var querySpec = QuerySpec.Builder.newInstance().build();
        var querySpecJson = Json.createObjectBuilder().build();
        when(context.transform(any(), eq(QuerySpec.class))).thenReturn(querySpec);
        var json = Json.createObjectBuilder()
                .add(TYPE, CATALOG_REQUEST_TYPE)
                .add(CATALOG_REQUEST_PROTOCOL, "protocol")
                .add(CATALOG_REQUEST_COUNTER_PARTY_ADDRESS, "http://provider/url")
                .add(CATALOG_REQUEST_COUNTER_PARTY_ID, "counterPartyId")
                .add(CATALOG_REQUEST_QUERY_SPEC, querySpecJson)
                .add(CATALOG_REQUEST_ADDITIONAL_SCOPES, "scope1")
                .build();

        var result = transformer.transform(expand(json), context);

        assertThat(result).isNotNull();
        assertThat(result.getAdditionalScopes()).containsExactly("scope1");
        verify(context).transform(querySpecJson, QuerySpec.class);
    }

    @Test
    void transform_shouldHandleEmptyQuerySpec() {
        var json = Json.createObjectBuilder()
                .add(TYPE, CATALOG_REQUEST_TYPE)
                .add(CATALOG_REQUEST_PROTOCOL, "protocol")
                .add(CATALOG_REQUEST_COUNTER_PARTY_ADDRESS, "http://provider/url")
                .build();

        var result = transformer.transform(json, context);

        assertThat(result).isNotNull();
        assertThat(result.getQuerySpec()).isEqualTo(null);
        verifyNoInteractions(context);
    }

    @Test
    void transform_shouldReadThePaginationQuery() {
        var json = Json.createObjectBuilder()
                .add(TYPE, CATALOG_REQUEST_TYPE)
                .add(CATALOG_REQUEST_PROTOCOL, "protocol")
                .add(CATALOG_REQUEST_COUNTER_PARTY_ADDRESS, "http://provider/url")
                .add(CATALOG_REQUEST_PAGINATION_QUERY, "continuationToken=a+b/c%2B==&x=y")
                .build();

        var result = transformer.transform(expand(json), context);

        assertThat(result).isNotNull();
        assertThat(result.getPaginationQuery()).isEqualTo("continuationToken=a+b/c%2B==&x=y");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "?continuationToken=a", "continuationToken=a#b", "continuationToken=a b", "continuationToken=a\nb",
            "continuationToken=a\r\nHost: other", "continuationToken=a\tb", "continuationToken=a\u0000"})
    void transform_shouldReportProblem_whenThePaginationQueryIsInvalid(String paginationQuery) {
        when(context.problem()).thenReturn(new ProblemBuilder(context));
        var json = Json.createObjectBuilder()
                .add(TYPE, CATALOG_REQUEST_TYPE)
                .add(CATALOG_REQUEST_PROTOCOL, "protocol")
                .add(CATALOG_REQUEST_COUNTER_PARTY_ADDRESS, "http://provider/url")
                .add(CATALOG_REQUEST_PAGINATION_QUERY, paginationQuery)
                .build();

        var result = transformer.transform(expand(json), context);

        assertThat(result).isNull();
        verify(context).reportProblem(contains(CATALOG_REQUEST_PAGINATION_QUERY));
    }

}
