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
 *
 */

package org.eclipse.edc.test.e2e.managementapi.v4;

import org.eclipse.edc.connector.controlplane.asset.spi.domain.Asset;
import org.eclipse.edc.connector.controlplane.asset.spi.index.AssetIndex;
import org.eclipse.edc.connector.controlplane.contract.spi.offer.store.ContractDefinitionStore;
import org.eclipse.edc.connector.controlplane.contract.spi.types.offer.ContractDefinition;
import org.eclipse.edc.connector.controlplane.dataplane.spi.instance.DataPlaneInstance;
import org.eclipse.edc.connector.controlplane.dataplane.spi.store.DataPlaneInstanceStore;
import org.eclipse.edc.connector.controlplane.policy.spi.PolicyDefinition;
import org.eclipse.edc.connector.controlplane.policy.spi.store.PolicyDefinitionStore;
import org.eclipse.edc.controlplane.DataAddress;
import org.eclipse.edc.junit.annotations.EndToEndTest;
import org.eclipse.edc.junit.annotations.PostgresqlIntegrationTest;
import org.eclipse.edc.junit.extensions.ComponentRuntimeExtension;
import org.eclipse.edc.junit.extensions.RuntimeExtension;
import org.eclipse.edc.policy.model.Policy;
import org.eclipse.edc.spi.query.Criterion;
import org.eclipse.edc.sql.testfixtures.PostgresqlEndToEndExtension;
import org.eclipse.edc.test.e2e.managementapi.ManagementEndToEndTestContext;
import org.eclipse.edc.test.e2e.managementapi.Runtimes;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

import static io.restassured.http.ContentType.JSON;
import static jakarta.json.Json.createArrayBuilder;
import static jakarta.json.Json.createObjectBuilder;
import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.CONTEXT;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.ID;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.TYPE;
import static org.eclipse.edc.jsonld.spi.PropertyAndTypeNames.DCAT_ENDPOINT_URL_ATTRIBUTE;
import static org.eclipse.edc.spi.constants.CoreConstants.EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2;
import static org.eclipse.edc.spi.constants.CoreConstants.EDC_NAMESPACE;
import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.notNullValue;
import static org.hamcrest.CoreMatchers.nullValue;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.is;

public class CatalogApiV4EndToEndTest {

    public static final String PARTICIPANT_CONTEXT_ID = "anonymous";

    @SuppressWarnings("JUnitMalformedDeclaration")
    abstract static class Tests {

        @Test
        void requestCatalog_shouldReturnCatalog_withoutQuerySpec(ManagementEndToEndTestContext context) {
            var requestBody = createObjectBuilder()
                    .add(CONTEXT, createArrayBuilder().add(EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2))
                    .add(TYPE, "CatalogRequest")
                    .add("counterPartyAddress", context.providerDsp2025url())
                    .add("counterPartyId", "counter-party-id")
                    .add("protocol", "dataspace-protocol-http:2025-1")
                    .build();

            context.baseRequest()
                    .contentType(JSON)
                    .body(requestBody)
                    .post("/v4/catalog/request")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200)
                    .contentType(JSON)
                    .body(TYPE, is("Catalog"));
        }

        @Test
        void requestCatalog_shouldReturnCatalog_withQuerySpec(ManagementEndToEndTestContext context, AssetIndex assetIndex,
                                                              PolicyDefinitionStore policyDefinitionStore,
                                                              ContractDefinitionStore contractDefinitionStore) {

            assetIndex.create(createAsset("id-1").build());
            assetIndex.create(createAsset("id-2").build());
            createContractOffer(policyDefinitionStore, contractDefinitionStore, List.of());

            var criteria = createArrayBuilder()
                    .add(createObjectBuilder()
                            .add(TYPE, "Criterion")
                            .add("operandLeft", EDC_NAMESPACE + "id")
                            .add("operator", "=")
                            .add("operandRight", "id-2")
                            .build()
                    )
                    .build();

            var querySpec = createObjectBuilder()
                    .add(TYPE, "QuerySpec")
                    .add("filterExpression", criteria)
                    .add("limit", 1);

            var requestBody = createObjectBuilder()
                    .add(CONTEXT, createArrayBuilder().add(EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2))
                    .add(TYPE, "CatalogRequest")
                    .add("counterPartyAddress", context.providerDsp2025url())
                    .add("counterPartyId", "counter-party-id")
                    .add("protocol", "dataspace-protocol-http:2025-1")
                    .add("querySpec", querySpec)
                    .build();

            context.baseRequest()
                    .contentType(JSON)
                    .body(requestBody)
                    .post("/v4/catalog/request")
                    .then()
                    .log().all()
                    .statusCode(200)
                    .contentType(JSON)
                    .body(TYPE, is("Catalog"))
                    .body("dataset[0].'@id'", is("id-2"));
        }

        @ParameterizedTest
        @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
                "id                                                   | =    | %s",
                "https://w3id.org/edc/v0.0.1/ns/id                    | =    | %s",
                "https://w3id.org/edc/v0.0.1/ns/region                | =    | eu",
                "'https://w3id.org/edc/v0.0.1/ns/region'              | =    | eu",
                "properties.'https://w3id.org/edc/v0.0.1/ns/region'   | =    | eu",
                "category                                             | like | sens%%",
                "properties.category                                  | =    | sensors",
                "'http://purl.org/dc/terms/type'.'@id'                | =    | https://example.com/sensor",
        })
        void requestCatalog_shouldFilterOnTheIdAndThePublicProperties(String operandLeft, String operator, String operandRight,
                                                                      ManagementEndToEndTestContext context, AssetIndex assetIndex,
                                                                      PolicyDefinitionStore policyDefinitionStore,
                                                                      ContractDefinitionStore contractDefinitionStore) {
            var assetId = UUID.randomUUID().toString();
            assetIndex.create(assetWithHiddenFields(assetId).build());
            createContractOffer(policyDefinitionStore, contractDefinitionStore, List.of());

            context.baseRequest()
                    .contentType(JSON)
                    .body(catalogRequest(context, assetId, operandLeft, operator, operandRight.formatted(assetId)))
                    .post("/v4/catalog/request")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200)
                    .body("dataset.'@id'", contains(assetId));
        }

        @ParameterizedTest
        @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
                "privateProperties.'https://w3id.org/edc/v0.0.1/ns/note'       | =    | internal",
                "https://w3id.org/edc/v0.0.1/ns/note                           | =    | internal",
                "dataAddress.'https://w3id.org/edc/v0.0.1/ns/baseUrl'          | like | https://internal%",
                "dataAddress.properties.'https://w3id.org/edc/v0.0.1/ns/baseUrl' | like | https://internal%",
        })
        void requestCatalog_shouldNotFilterOnTheFieldsThatAreNotPartOfTheDataset(String operandLeft, String operator, String operandRight,
                                                                                 ManagementEndToEndTestContext context, AssetIndex assetIndex,
                                                                                 PolicyDefinitionStore policyDefinitionStore,
                                                                                 ContractDefinitionStore contractDefinitionStore) {
            var assetId = UUID.randomUUID().toString();
            assetIndex.create(assetWithHiddenFields(assetId).build());
            createContractOffer(policyDefinitionStore, contractDefinitionStore, List.of());

            var response = context.baseRequest()
                    .contentType(JSON)
                    .body(catalogRequest(context, assetId, operandLeft, operator, operandRight))
                    .post("/v4/catalog/request")
                    .then()
                    .log().ifValidationFails()
                    .extract().asString();

            assertThat(response).doesNotContain(assetId);
        }

        @Test
        void requestCatalog_shouldReturnBadRequest_withMissingFields(ManagementEndToEndTestContext context) {
            var requestBody = createObjectBuilder()
                    .add(CONTEXT, createArrayBuilder().add(EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2))
                    .add(TYPE, "CatalogRequest")
                    .build();

            context.baseRequest()
                    .contentType(JSON)
                    .body(requestBody)
                    .post("/v4/catalog/request")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(400)
                    .contentType(JSON)
                    .body("[1].message", containsString("required property 'protocol' not found"))
                    .body("[3].message", containsString("required property 'counterPartyAddress' not found"))
                    .body("[4].message", containsString("required property 'counterPartyId' not found"));
        }

        @Test
        void requestCatalog_whenAssetIsCatalogAsset_shouldReturnCatalogOfCatalogs(ManagementEndToEndTestContext context, AssetIndex assetIndex,
                                                                                  PolicyDefinitionStore policyDefinitionStore,
                                                                                  ContractDefinitionStore contractDefinitionStore) {

            // create CatalogAsset
            var catalogAssetId = "catalog-asset-" + UUID.randomUUID();
            var httpData = createAsset(catalogAssetId)
                    .property(Asset.PROPERTY_IS_CATALOG, true)
                    .property(DCAT_ENDPOINT_URL_ATTRIBUTE, "http://quizzqua.zz/buzz")
                    .build();
            assetIndex.create(httpData);

            // create conventional asset
            var normalAssetId = "normal-asset-" + UUID.randomUUID();
            assetIndex.create(createAsset(normalAssetId).build());

            var assetSelectorCriteria = List.of(Criterion.criterion("id", "in", List.of(catalogAssetId, normalAssetId)));

            createContractOffer(policyDefinitionStore, contractDefinitionStore, assetSelectorCriteria);


            // request all assets
            var requestBody = createObjectBuilder()
                    .add(CONTEXT, createArrayBuilder().add(EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2))
                    .add(TYPE, "CatalogRequest")
                    .add("counterPartyAddress", context.providerDsp2025url())
                    .add("counterPartyId", "counter-party-id")
                    .add("protocol", "dataspace-protocol-http:2025-1")
                    .build();

            context.baseRequest()
                    .contentType(JSON)
                    .body(requestBody)
                    .post("/v4/catalog/request")
                    .then()
                    .statusCode(200)
                    .contentType(JSON)
                    .body(TYPE, is("Catalog"))
                    .body("'service'", notNullValue())
                    // findAll is the restAssured way to express JSON Path filters
                    .body("catalog[0].'@type'", equalTo("Catalog"))
                    .body("catalog[0].isCatalog", equalTo(true))
                    .body("catalog[0].'@id'", equalTo(catalogAssetId))
                    .body("catalog[0].service[0].endpointURL", equalTo("http://quizzqua.zz/buzz"))
                    .body("catalog[0].distribution[0].accessService.'@id'", equalTo(Base64.getUrlEncoder().encodeToString(catalogAssetId.getBytes())));
        }

        @Test
        void getDataset_shouldReturnDataset(ManagementEndToEndTestContext context, AssetIndex assetIndex,
                                            PolicyDefinitionStore policyDefinitionStore,
                                            ContractDefinitionStore contractDefinitionStore,
                                            DataPlaneInstanceStore dataPlaneInstanceStore) {
            var dataPlaneInstance = DataPlaneInstance.Builder.newInstance()
                    .participantContextId("anonymous").url("http://localhost/any")
                    .allowedSourceType("test-type").allowedTransferType("any-PULL").build();
            dataPlaneInstanceStore.save(dataPlaneInstance);

            createContractOffer(policyDefinitionStore, contractDefinitionStore, List.of());
            assetIndex.create(createAsset("asset-id").build());
            var requestBody = createObjectBuilder()
                    .add(CONTEXT, createArrayBuilder().add(EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2))
                    .add(TYPE, "DatasetRequest")
                    .add(ID, "asset-id")
                    .add("counterPartyAddress", context.providerDsp2025url())
                    .add("counterPartyId", "counter-party-id")
                    .add("protocol", "dataspace-protocol-http:2025-1")
                    .build();

            context.baseRequest()
                    .contentType(JSON)
                    .body(requestBody)
                    .post("/v4/catalog/dataset/request")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200)
                    .contentType(JSON)
                    .body(ID, is("asset-id"))
                    .body(TYPE, is("Dataset"))
                    .body("distribution[0].accessService.'@id'", notNullValue());
        }

        @Test
        void requestCatalog_shouldWalkTheCatalogThroughThePaginationHeader(ManagementEndToEndTestContext context, AssetIndex assetIndex,
                                                                           PolicyDefinitionStore policyDefinitionStore,
                                                                           ContractDefinitionStore contractDefinitionStore) {
            var group = UUID.randomUUID().toString();
            var assetIds = IntStream.range(0, 7).mapToObj(i -> group + "-" + i).toList();
            assetIds.forEach(id -> assetIndex.create(createAsset(id).property(EDC_NAMESPACE + "group", group).build()));
            createContractOffer(policyDefinitionStore, contractDefinitionStore, List.of());

            var datasetIds = new ArrayList<String>();
            var pages = 0;
            String paginationQuery = null;
            do {
                var response = context.baseRequest()
                        .contentType(JSON)
                        .body(paginatedCatalogRequest(context.providerDsp2025url(), "counter-party-id", group, 0, paginationQuery))
                        .post("/v4/catalog/request")
                        .then()
                        .log().ifValidationFails()
                        .statusCode(200)
                        .contentType(JSON)
                        .header("Access-Control-Expose-Headers", containsString("Edc-Pagination-Next"))
                        .extract();
                datasetIds.addAll(response.jsonPath().getList("dataset.'@id'", String.class));
                paginationQuery = response.header("Edc-Pagination-Next");
                pages++;
            } while (paginationQuery != null && pages < 10);

            assertThat(pages).isEqualTo(3);
            assertThat(datasetIds).containsExactlyElementsOf(assetIds);
        }

        @Test
        void requestCatalog_shouldReturnThePreviousPage_throughThePaginationHeader(ManagementEndToEndTestContext context, AssetIndex assetIndex,
                                                                                  PolicyDefinitionStore policyDefinitionStore,
                                                                                  ContractDefinitionStore contractDefinitionStore) {
            var group = UUID.randomUUID().toString();
            var assetIds = IntStream.range(0, 7).mapToObj(i -> group + "-" + i).toList();
            assetIds.forEach(id -> assetIndex.create(createAsset(id).property(EDC_NAMESPACE + "group", group).build()));
            createContractOffer(policyDefinitionStore, contractDefinitionStore, List.of());

            var previousPage = context.baseRequest()
                    .contentType(JSON)
                    .body(paginatedCatalogRequest(context.providerDsp2025url(), "counter-party-id", group, 3, null))
                    .post("/v4/catalog/request")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200)
                    .body("dataset.'@id'", contains(assetIds.subList(3, 6).toArray()))
                    .header("Edc-Pagination-Prev", notNullValue())
                    .extract().header("Edc-Pagination-Prev");

            context.baseRequest()
                    .contentType(JSON)
                    .body(paginatedCatalogRequest(context.providerDsp2025url(), "counter-party-id", group, 3, previousPage))
                    .post("/v4/catalog/request")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200)
                    .body("dataset.'@id'", contains(assetIds.subList(0, 3).toArray()))
                    .header("Edc-Pagination-Prev", nullValue());
        }

        @Test
        void requestCatalog_shouldReturnBadRequest_whenPaginationQueryIsInvalid(ManagementEndToEndTestContext context) {
            context.baseRequest()
                    .contentType(JSON)
                    .body(paginatedCatalogRequest(context.providerDsp2025url(), "counter-party-id", "any", 0, "continuationToken=a#b"))
                    .post("/v4/catalog/request")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(400);
        }

        private String paginatedCatalogRequest(String counterPartyAddress, String counterPartyId, String group, int offset, String paginationQuery) {
            var querySpec = createObjectBuilder()
                    .add(TYPE, "QuerySpec")
                    .add("offset", offset)
                    .add("limit", 3)
                    .add("filterExpression", createArrayBuilder().add(createObjectBuilder()
                            .add(TYPE, "Criterion")
                            .add("operandLeft", EDC_NAMESPACE + "group")
                            .add("operator", "=")
                            .add("operandRight", group)));
            var requestBody = createObjectBuilder()
                    .add(CONTEXT, createArrayBuilder().add(EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2))
                    .add(TYPE, "CatalogRequest")
                    .add("counterPartyAddress", counterPartyAddress)
                    .add("counterPartyId", counterPartyId)
                    .add("protocol", "dataspace-protocol-http:2025-1")
                    .add("querySpec", querySpec);
            if (paginationQuery != null) {
                requestBody.add("paginationQuery", paginationQuery);
            }
            return requestBody.build().toString();
        }

        private void createContractOffer(PolicyDefinitionStore policyStore, ContractDefinitionStore contractDefStore, List<Criterion> assetsSelectorCritera) {

            var policyId = UUID.randomUUID().toString();

            var policy = Policy.Builder.newInstance()
                    .build();

            var contractDefinition = ContractDefinition.Builder.newInstance()
                    .id(UUID.randomUUID().toString())
                    .contractPolicyId(policyId)
                    .accessPolicyId(policyId)
                    .assetsSelector(assetsSelectorCritera)
                    .participantContextId(PARTICIPANT_CONTEXT_ID)
                    .build();


            policyStore.create(PolicyDefinition.Builder.newInstance().id(policyId)
                    .participantContextId(PARTICIPANT_CONTEXT_ID)
                    .policy(policy).build());
            contractDefStore.save(contractDefinition);

        }

        /**
         * A catalog request for the given asset, filtered with the given criterion.
         */
        private String catalogRequest(ManagementEndToEndTestContext context, String assetId, String operandLeft, String operator, String operandRight) {
            var querySpec = createObjectBuilder()
                    .add(TYPE, "QuerySpec")
                    .add("filterExpression", createArrayBuilder()
                            .add(createObjectBuilder()
                                    .add(TYPE, "Criterion")
                                    .add("operandLeft", "id")
                                    .add("operator", "=")
                                    .add("operandRight", assetId))
                            .add(createObjectBuilder()
                                    .add(TYPE, "Criterion")
                                    .add("operandLeft", operandLeft)
                                    .add("operator", operator)
                                    .add("operandRight", operandRight)));
            return createObjectBuilder()
                    .add(CONTEXT, createArrayBuilder().add(EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2))
                    .add(TYPE, "CatalogRequest")
                    .add("counterPartyAddress", context.providerDsp2025url())
                    .add("counterPartyId", "counter-party-id")
                    .add("protocol", "dataspace-protocol-http:2025-1")
                    .add("querySpec", querySpec)
                    .build()
                    .toString();
        }

        /**
         * An asset with public properties, a private property and a data address, that are not part of its dataset.
         */
        private Asset.Builder assetWithHiddenFields(String id) {
            return createAsset(id)
                    .property(EDC_NAMESPACE + "region", "eu")
                    .property("category", "sensors")
                    .property("http://purl.org/dc/terms/type", Map.of("@id", "https://example.com/sensor"))
                    .privateProperty(EDC_NAMESPACE + "note", "internal")
                    .dataAddress(DataAddress.Builder.newInstance()
                            .type("HttpData")
                            .property(EDC_NAMESPACE + "baseUrl", "https://internal.example.com/data")
                            .build());
        }

        private Asset.Builder createAsset(String id) {
            return Asset.Builder.newInstance()
                    .participantContextId(PARTICIPANT_CONTEXT_ID)
                    .id(id);
        }

    }

    @Nested
    @EndToEndTest
    class InMemory extends Tests {

        @RegisterExtension
        static RuntimeExtension runtime = ComponentRuntimeExtension.Builder.newInstance()
                .name(Runtimes.ControlPlane.NAME)
                .modules(Runtimes.ControlPlane.MODULES)
                .endpoints(Runtimes.ControlPlane.ENDPOINTS.build())
                .configurationProvider(Runtimes.ControlPlane::config)
                .paramProvider(ManagementEndToEndTestContext.class, ManagementEndToEndTestContext::forContext)
                .build();
    }

    @Nested
    @PostgresqlIntegrationTest
    class Postgres extends Tests {

        @RegisterExtension
        @Order(0)
        static PostgresqlEndToEndExtension postgres = new PostgresqlEndToEndExtension().withMigrations("controlplane");

        @RegisterExtension
        static RuntimeExtension runtime = ComponentRuntimeExtension.Builder.newInstance()
                .name(Runtimes.ControlPlane.NAME)
                .modules(Runtimes.ControlPlane.MODULES)
                .modules(Runtimes.ControlPlane.SQL_MODULES)
                .endpoints(Runtimes.ControlPlane.ENDPOINTS.build())
                .configurationProvider(Runtimes.ControlPlane::config)
                .configurationProvider(postgres::config)
                .paramProvider(ManagementEndToEndTestContext.class, ManagementEndToEndTestContext::forContext)
                .build();

    }

}
