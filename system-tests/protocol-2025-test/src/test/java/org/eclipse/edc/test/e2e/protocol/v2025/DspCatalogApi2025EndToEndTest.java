/*
 *  Copyright (c) 2025 Metaform Systems, Inc.
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Metaform Systems, Inc. - initial API and implementation
 *       Cofinity-X - make DSP versions pluggable
 *
 */

package org.eclipse.edc.test.e2e.protocol.v2025;

import jakarta.json.Json;
import jakarta.json.JsonObject;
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
import org.eclipse.edc.util.io.Ports;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ArgumentsSource;

import java.util.List;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static io.restassured.http.ContentType.JSON;
import static jakarta.json.Json.createArrayBuilder;
import static jakarta.json.Json.createObjectBuilder;
import static java.util.Arrays.stream;
import static java.util.stream.IntStream.range;
import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.CONTEXT;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.TYPE;
import static org.eclipse.edc.protocol.dsp.spi.type.DspCatalogPropertyAndTypeNames.DSPACE_PROPERTY_FILTER_TERM;
import static org.eclipse.edc.protocol.dsp.spi.type.DspCatalogPropertyAndTypeNames.DSPACE_TYPE_CATALOG_ERROR_TERM;
import static org.eclipse.edc.protocol.dsp.spi.type.DspCatalogPropertyAndTypeNames.DSPACE_TYPE_CATALOG_REQUEST_MESSAGE_TERM;
import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.CoreMatchers.notNullValue;
import static org.hamcrest.CoreMatchers.nullValue;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.not;

@EndToEndTest
public class DspCatalogApi2025EndToEndTest {

    private static final int PROTOCOL_PORT = Ports.getFreePort();

    @RegisterExtension
    static RuntimeExtension runtime = new RuntimePerClassExtension(Dsp2025Runtime.createRuntimeWith(
            PROTOCOL_PORT,
            ":data-protocols:dsp:dsp-2025:dsp-catalog-2025"
    ));

    @ParameterizedTest
    @ArgumentsSource(ProtocolVersionContextProvider.class)
    void shouldExposeVersion(String basePath, List<String> context) {
        given()
                .port(PROTOCOL_PORT)
                .basePath("/protocol")
                .contentType(JSON)
                .header("Authorization", "{\"region\": \"any\", \"audience\": \"any\", \"clientId\":\"any\"}")
                .body(createObjectBuilder()
                        .add(CONTEXT, createArrayBuilder(context))
                        .add(TYPE, DSPACE_TYPE_CATALOG_REQUEST_MESSAGE_TERM)
                        .build())
                .post(basePath + "/catalog/request")
                .then()
                .log().ifValidationFails()
                .statusCode(200)
                .contentType(JSON)
                .body("participantId", notNullValue())
                .body("'@context'", equalTo(context));
    }

    @ParameterizedTest
    @ArgumentsSource(ProtocolVersionContextProvider.class)
    void shouldPermitPaginationWithLinkHeader(String basePath, List<String> context) {
        var assetIndex = runtime.getService(AssetIndex.class);

        // inserted in descending order; the datasets are returned by ascending id: 0, 1, 10, 11, 2, ..., 9
        range(0, 12).map(i -> 11 - i)
                .mapToObj(i -> Asset.Builder.newInstance().id(i + "").participantContextId("anonymous").build())
                .forEach(assetIndex::create);
        var policyDefinitionStore = runtime.getService(PolicyDefinitionStore.class);
        policyDefinitionStore.create(PolicyDefinition.Builder.newInstance().policy(Policy.Builder.newInstance().build()).participantContextId("anonymous").build())
                .onSuccess(policy -> {
                    var contractDefinition = ContractDefinition.Builder.newInstance().accessPolicyId(policy.getId()).contractPolicyId(policy.getId())
                            .participantContextId("anonymous")
                            .build();
                    runtime.getService(ContractDefinitionStore.class).save(contractDefinition);
                });

        var firstPageLink = given()
                .port(PROTOCOL_PORT)
                .basePath("/protocol")
                .contentType(JSON)
                .header("Authorization", "{\"region\": \"any\", \"audience\": \"any\", \"clientId\":\"any\"}")
                .body(catalogRequest(context, 0))
                .post(basePath + "/catalog/request")
                .then()
                .log().ifValidationFails()
                .statusCode(200)
                .contentType(JSON)
                .body("dataset.'@id'", contains("0", "1", "10", "11", "2"))
                .body("'@context'", equalTo(context))
                .header("Link", containsString(basePath + "/catalog/request"))
                .header("Link", containsString("next"))
                .header("Link", not(containsString("prev")))
                .extract().header("Link");

        // the links are followed as they are, without encoding them again
        var secondPageLink = given()
                .urlEncodingEnabled(false)
                .contentType(JSON)
                .header("Authorization", "{\"region\": \"any\", \"audience\": \"any\", \"clientId\":\"any\"}")
                .body(catalogRequest(context))
                .post(linkUrl(firstPageLink, "next"))
                .then()
                .log().ifValidationFails()
                .statusCode(200)
                .contentType(JSON)
                .body("dataset.'@id'", contains("3", "4", "5", "6", "7"))
                .body("@context", equalTo(context))
                .header("Link", containsString("next"))
                .header("Link", not(containsString("prev")))
                .extract().header("Link");

        given()
                .urlEncodingEnabled(false)
                .contentType(JSON)
                .header("Authorization", "{\"region\": \"any\", \"audience\": \"any\", \"clientId\":\"any\"}")
                .body(catalogRequest(context))
                .post(linkUrl(secondPageLink, "next"))
                .then()
                .log().ifValidationFails()
                .statusCode(200)
                .contentType(JSON)
                .body("dataset.'@id'", contains("8", "9"))
                .header("Link", nullValue());

        // a page requested with an offset has an offset based prev link
        var offsetPageLinks = given()
                .port(PROTOCOL_PORT)
                .basePath("/protocol")
                .contentType(JSON)
                .header("Authorization", "{\"region\": \"any\", \"audience\": \"any\", \"clientId\":\"any\"}")
                .body(catalogRequest(context, 5))
                .post(basePath + "/catalog/request")
                .then()
                .log().ifValidationFails()
                .statusCode(200)
                .body("dataset.'@id'", contains("3", "4", "5", "6", "7"))
                .extract().headers().getValues("Link");
        assertThat(offsetPageLinks).hasSize(2).anyMatch(it -> it.endsWith("rel=\"next\"")).anyMatch(it -> it.endsWith("rel=\"prev\""));
        var offsetPageLink = String.join(", ", offsetPageLinks);

        given()
                .urlEncodingEnabled(false)
                .contentType(JSON)
                .header("Authorization", "{\"region\": \"any\", \"audience\": \"any\", \"clientId\":\"any\"}")
                .body(catalogRequest(context))
                .post(linkUrl(offsetPageLink, "prev"))
                .then()
                .log().ifValidationFails()
                .statusCode(200)
                .body("dataset.'@id'", contains("0", "1", "10", "11", "2"));
    }

    @ParameterizedTest
    @ArgumentsSource(ProtocolVersionContextProvider.class)
    void shouldReturnBadRequest_whenTheFilterIsOnFieldsThatAreNotPartOfTheDataset(String basePath, List<String> context) {
        given()
                .port(PROTOCOL_PORT)
                .basePath("/protocol")
                .contentType(JSON)
                .header("Authorization", "{\"region\": \"any\", \"audience\": \"any\", \"clientId\":\"any\"}")
                .body(catalogRequest(context, "properties.'key'"))
                .post(basePath + "/catalog/request")
                .then()
                .log().ifValidationFails()
                .statusCode(200);

        given()
                .port(PROTOCOL_PORT)
                .basePath("/protocol")
                .contentType(JSON)
                .header("Authorization", "{\"region\": \"any\", \"audience\": \"any\", \"clientId\":\"any\"}")
                .body(catalogRequest(context, "privateProperties.'key'"))
                .post(basePath + "/catalog/request")
                .then()
                .log().ifValidationFails()
                .statusCode(400)
                .body(containsString("privateProperties.'key'"));
    }

    private JsonObject catalogRequest(List<String> context, String filteredKey) {
        return createObjectBuilder()
                .add(CONTEXT, createArrayBuilder(context))
                .add(TYPE, DSPACE_TYPE_CATALOG_REQUEST_MESSAGE_TERM)
                .add(DSPACE_PROPERTY_FILTER_TERM, Json.createObjectBuilder()
                        .add(TYPE, "QuerySpec")
                        .add("filterExpression", createArrayBuilder().add(createObjectBuilder()
                                .add(TYPE, "Criterion")
                                .add("operandLeft", filteredKey)
                                .add("operator", "=")
                                .add("operandRight", "value"))))
                .build();
    }

    private JsonObject catalogRequest(List<String> context, int offset) {
        return createObjectBuilder()
                .add(CONTEXT, createArrayBuilder(context))
                .add(TYPE, DSPACE_TYPE_CATALOG_REQUEST_MESSAGE_TERM)
                .add(DSPACE_PROPERTY_FILTER_TERM, Json.createObjectBuilder()
                        .add(TYPE, "QuerySpec")
                        .add("offset", offset)
                        .add("limit", 5))
                .build();
    }

    private JsonObject catalogRequest(List<String> context) {
        return createObjectBuilder()
                .add(CONTEXT, createArrayBuilder(context))
                .add(TYPE, DSPACE_TYPE_CATALOG_REQUEST_MESSAGE_TERM)
                .build();
    }

    private String linkUrl(String linkHeader, String rel) {
        return stream(linkHeader.split(", ")).filter(it -> it.endsWith("\"" + rel + "\"")).findAny()
                .map(it -> it.split(">;")).map(it -> it[0]).map(it -> it.substring(1))
                .orElseThrow();
    }

    @ParameterizedTest
    @ArgumentsSource(ProtocolVersionContextProvider.class)
    void catalogRequest_shouldReturnError_whenNotAuthorized(String basePath, List<String> context) {

        var authorizationHeader = "{\"clientId\":\"faultyClientId\"}";
        given()
                .port(PROTOCOL_PORT)
                .basePath("/protocol")
                .contentType(JSON)
                .header("Authorization", authorizationHeader)
                .body(createObjectBuilder()
                        .add(CONTEXT, createArrayBuilder(context))
                        .add(TYPE, DSPACE_TYPE_CATALOG_REQUEST_MESSAGE_TERM)
                        .build())
                .post(basePath + "/catalog/request")
                .then()
                .log().ifValidationFails()
                .statusCode(401)
                .contentType(JSON)
                .body("'@type'", equalTo(DSPACE_TYPE_CATALOG_ERROR_TERM))
                .body("code", equalTo("401"))
                .body("reason[0]", equalTo("Unauthorized"))
                .body("'@context'", equalTo(context));

    }

    @ParameterizedTest
    @ArgumentsSource(ProtocolVersionContextProvider.class)
    void catalogRequest_shouldReturnError_whenMissingToken(String basePath, List<String> context) {

        given()
                .port(PROTOCOL_PORT)
                .basePath("/protocol")
                .contentType(JSON)
                .body(createObjectBuilder()
                        .add(CONTEXT, createArrayBuilder(context))
                        .add(TYPE, DSPACE_TYPE_CATALOG_REQUEST_MESSAGE_TERM)
                        .build())
                .post(basePath + "/catalog/request")
                .then()
                .log().ifValidationFails()
                .statusCode(401)
                .contentType(JSON)
                .body("'@type'", equalTo(DSPACE_TYPE_CATALOG_ERROR_TERM))
                .body("code", equalTo("401"))
                .body("reason[0]", equalTo("Unauthorized."))
                .body("'@context'", equalTo(context));

    }

    @ParameterizedTest
    @ArgumentsSource(ProtocolVersionContextProvider.class)
    void catalogRequest_shouldReturnError_whenValidationFails(String basePath, List<String> context) {
        var authorizationHeader = "{\"clientId\":\"any\"}";
        given()
                .port(PROTOCOL_PORT)
                .basePath("/protocol")
                .header("Authorization", authorizationHeader)
                .contentType(JSON)
                .body(createObjectBuilder()
                        .add(CONTEXT, createArrayBuilder(context))
                        .add(TYPE, "FakeType")
                        .build())
                .post(basePath + "/catalog/request")
                .then()
                .log().ifValidationFails()
                .statusCode(400)
                .contentType(JSON)
                .body("'@type'", equalTo(DSPACE_TYPE_CATALOG_ERROR_TERM))
                .body("code", equalTo("400"))
                .body("reason[0]", equalTo("Bad request."))
                .body("'@context'", equalTo(context));

    }

    @ParameterizedTest
    @ArgumentsSource(ProtocolVersionContextProvider.class)
    void shouldReturnError_whenDatasetNotFound(String basePath, List<String> context) {

        var id = UUID.randomUUID().toString();
        var authorizationHeader = "{\"clientId\":\"any\"}";
        given()
                .port(PROTOCOL_PORT)
                .basePath("/protocol")
                .contentType(JSON)
                .header("Authorization", authorizationHeader)
                .get(basePath + "/catalog/datasets/" + id)
                .then()
                .log().ifValidationFails()
                .statusCode(404)
                .contentType(JSON)
                .body("'@type'", equalTo(DSPACE_TYPE_CATALOG_ERROR_TERM))
                .body("code", equalTo("404"))
                .body("reason[0]", equalTo("Dataset %s does not exist".formatted(id)))
                .body("'@context'", equalTo(context));

    }
}
