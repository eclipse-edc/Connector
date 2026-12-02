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

package org.eclipse.edc.test.e2e.protocol.v2025;

import jakarta.json.JsonObject;
import jakarta.json.JsonObjectBuilder;
import org.eclipse.edc.connector.controlplane.asset.spi.domain.Asset;
import org.eclipse.edc.connector.controlplane.asset.spi.index.AssetIndex;
import org.eclipse.edc.connector.controlplane.contract.spi.offer.store.ContractDefinitionStore;
import org.eclipse.edc.connector.controlplane.contract.spi.types.offer.ContractDefinition;
import org.eclipse.edc.connector.controlplane.policy.spi.PolicyDefinition;
import org.eclipse.edc.connector.controlplane.policy.spi.store.PolicyDefinitionStore;
import org.eclipse.edc.junit.annotations.EndToEndTest;
import org.eclipse.edc.junit.extensions.RuntimeExtension;
import org.eclipse.edc.junit.extensions.RuntimePerClassExtension;
import org.eclipse.edc.policy.model.Policy;
import org.eclipse.edc.spi.system.configuration.ConfigFactory;
import org.eclipse.edc.util.io.Ports;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ArgumentsSource;

import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static io.restassured.http.ContentType.JSON;
import static jakarta.json.Json.createArrayBuilder;
import static jakarta.json.Json.createObjectBuilder;
import static java.util.Arrays.stream;
import static java.util.stream.IntStream.range;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.CONTEXT;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.TYPE;
import static org.eclipse.edc.protocol.dsp.spi.type.DspCatalogPropertyAndTypeNames.DSPACE_PROPERTY_FILTER_TERM;
import static org.eclipse.edc.protocol.dsp.spi.type.DspCatalogPropertyAndTypeNames.DSPACE_TYPE_CATALOG_REQUEST_MESSAGE_TERM;
import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.nullValue;
import static org.hamcrest.Matchers.contains;

/**
 * The catalog of a provider with a maximum page size ({@code edc.dsp.catalog.limit.max}).
 */
@EndToEndTest
public class DspCatalogApi2025MaxLimitEndToEndTest {

    private static final int PROTOCOL_PORT = Ports.getFreePort();
    private static final String AUTHORIZATION = "{\"region\": \"any\", \"audience\": \"any\", \"clientId\":\"any\"}";

    @RegisterExtension
    static RuntimeExtension runtime = new RuntimePerClassExtension(Dsp2025Runtime.createRuntimeWith(
            PROTOCOL_PORT,
            ":data-protocols:dsp:dsp-2025:dsp-catalog-2025"
    ).configurationProvider(() -> ConfigFactory.fromMap(Map.of("edc.dsp.catalog.limit.max", "3"))));

    @BeforeAll
    static void createCatalog() {
        range(0, 7).mapToObj(i -> Asset.Builder.newInstance().id(i + "").participantContextId("anonymous").build())
                .forEach(runtime.getService(AssetIndex.class)::create);
        var policy = PolicyDefinition.Builder.newInstance().policy(Policy.Builder.newInstance().build()).participantContextId("anonymous").build();
        runtime.getService(PolicyDefinitionStore.class).create(policy).orElseThrow(f -> new AssertionError(f.getFailureDetail()));
        runtime.getService(ContractDefinitionStore.class).save(ContractDefinition.Builder.newInstance()
                .accessPolicyId(policy.getId()).contractPolicyId(policy.getId()).participantContextId("anonymous").build());
    }

    @ParameterizedTest
    @ArgumentsSource(ProtocolVersionContextProvider.class)
    void shouldCapThePageSize_andLinkTheFollowingPages(String basePath, List<String> context) {
        var firstPageLink = given()
                .port(PROTOCOL_PORT)
                .basePath("/protocol")
                .contentType(JSON)
                .header("Authorization", AUTHORIZATION)
                .body(catalogRequest(context, createObjectBuilder().add(TYPE, "QuerySpec").add("offset", 0).add("limit", 5)))
                .post(basePath + "/catalog/request")
                .then()
                .log().ifValidationFails()
                .statusCode(200)
                .body("dataset.'@id'", contains("0", "1", "2"))
                .header("Link", containsString("next"))
                .extract().header("Link");

        var secondPageLink = given()
                .urlEncodingEnabled(false)
                .contentType(JSON)
                .header("Authorization", AUTHORIZATION)
                .body(catalogRequest(context, null))
                .post(linkUrl(firstPageLink))
                .then()
                .log().ifValidationFails()
                .statusCode(200)
                .body("dataset.'@id'", contains("3", "4", "5"))
                .header("Link", containsString("next"))
                .extract().header("Link");

        given()
                .urlEncodingEnabled(false)
                .contentType(JSON)
                .header("Authorization", AUTHORIZATION)
                .body(catalogRequest(context, null))
                .post(linkUrl(secondPageLink))
                .then()
                .log().ifValidationFails()
                .statusCode(200)
                .body("dataset.'@id'", contains("6"))
                .header("Link", nullValue());
    }

    @ParameterizedTest
    @ArgumentsSource(ProtocolVersionContextProvider.class)
    void shouldCapThePageSize_whenTheRequestHasNoFilter(String basePath, List<String> context) {
        given()
                .port(PROTOCOL_PORT)
                .basePath("/protocol")
                .contentType(JSON)
                .header("Authorization", AUTHORIZATION)
                .body(catalogRequest(context, null))
                .post(basePath + "/catalog/request")
                .then()
                .log().ifValidationFails()
                .statusCode(200)
                .body("dataset.'@id'", contains("0", "1", "2"))
                .header("Link", containsString("next"));
    }

    private JsonObject catalogRequest(List<String> context, JsonObjectBuilder filter) {
        var builder = createObjectBuilder()
                .add(CONTEXT, createArrayBuilder(context))
                .add(TYPE, DSPACE_TYPE_CATALOG_REQUEST_MESSAGE_TERM);
        if (filter != null) {
            builder.add(DSPACE_PROPERTY_FILTER_TERM, filter);
        }
        return builder.build();
    }

    private String linkUrl(String linkHeader) {
        return stream(linkHeader.split(", ")).filter(it -> it.endsWith("\"next\"")).findAny()
                .map(it -> it.split(">;")).map(it -> it[0]).map(it -> it.substring(1))
                .orElseThrow();
    }
}
