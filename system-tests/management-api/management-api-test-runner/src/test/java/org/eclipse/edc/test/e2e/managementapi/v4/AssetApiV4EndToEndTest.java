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

import io.restassured.http.ContentType;
import jakarta.json.JsonArray;
import jakarta.json.JsonObjectBuilder;
import org.eclipse.edc.connector.controlplane.asset.spi.domain.Asset;
import org.eclipse.edc.connector.controlplane.asset.spi.domain.DataplaneMetadata;
import org.eclipse.edc.connector.controlplane.asset.spi.index.AssetIndex;
import org.eclipse.edc.connector.controlplane.contract.spi.negotiation.store.ContractNegotiationStore;
import org.eclipse.edc.connector.controlplane.contract.spi.types.agreement.ContractAgreement;
import org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiation;
import org.eclipse.edc.controlplane.DataAddress;
import org.eclipse.edc.junit.annotations.EndToEndTest;
import org.eclipse.edc.junit.annotations.PostgresqlIntegrationTest;
import org.eclipse.edc.junit.extensions.ComponentRuntimeExtension;
import org.eclipse.edc.junit.extensions.RuntimeExtension;
import org.eclipse.edc.policy.model.Policy;
import org.eclipse.edc.spi.query.QuerySpec;
import org.eclipse.edc.sql.testfixtures.PostgresqlEndToEndExtension;
import org.eclipse.edc.test.e2e.managementapi.ManagementEndToEndTestContext;
import org.eclipse.edc.test.e2e.managementapi.Runtimes;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static jakarta.json.Json.createArrayBuilder;
import static jakarta.json.Json.createObjectBuilder;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.map;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiation.Type.CONSUMER;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiation.Type.PROVIDER;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiationStates.FINALIZED;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.CONTEXT;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.ID;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.TYPE;
import static org.eclipse.edc.spi.constants.CoreConstants.EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2;
import static org.eclipse.edc.spi.constants.CoreConstants.EDC_NAMESPACE;
import static org.eclipse.edc.spi.query.Criterion.criterion;
import static org.eclipse.edc.test.e2e.managementapi.TestFunctions.saveOrReplace;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;

/**
 * Asset V4 endpoints end-to-end tests
 */
public class AssetApiV4EndToEndTest {

    @SuppressWarnings("JUnitMalformedDeclaration")
    abstract static class Tests {

        private static final String PARTICIPANT_CONTEXT_ID = "anonymous";

        @AfterEach
        void teardown(ContractNegotiationStore negotiationStore) {
            negotiationStore.queryNegotiations(QuerySpec.none()).forEach(cn -> negotiationStore.deleteById(cn.getId()));
        }

        @Test
        void getAssetById(ManagementEndToEndTestContext context, AssetIndex assetIndex) {
            var id = UUID.randomUUID().toString();
            var asset = createAsset().id(id)
                    .dataAddress(createDataAddress().type("addressType").build())
                    .dataplaneMetadata(DataplaneMetadata.Builder.newInstance()
                            .label("label")
                            .property(EDC_NAMESPACE + "property", "value")
                            .profile("http-profile")
                            .build())
                    .build();
            assetIndex.create(asset);

            var body = context.baseRequest()
                    .get("/v4/assets/" + id)
                    .then()
                    .statusCode(200)
                    .extract().body().jsonPath();

            assertThat(body).isNotNull();
            assertThat(body.getString(ID)).isEqualTo(id);
            assertThat(body.getMap("properties"))
                    .hasSize(4)
                    .containsEntry("name", "test-asset")
                    .containsEntry("description", "test description")
                    .containsEntry("contenttype", "application/json")
                    .containsEntry("version", "0.4.2");
            assertThat(body.getMap("'dataAddress'"))
                    .containsEntry("type", "addressType");
            assertThat(body.getMap("'dataAddress'.'complex'"))
                    .containsEntry("simple", "value")
                    .containsKey("nested");
            assertThat(body.getMap("'dataAddress'.'complex'.'nested'"))
                    .containsEntry("innerValue", "value");
            assertThat(body.getMap("'dataplaneMetadata'"))
                    .containsEntry("labels", List.of("label"))
                    .containsEntry("properties", Map.of("edc:property", "value"))
                    .containsEntry("profiles", List.of("http-profile"));
        }

        @Test
        void createAsset_shouldBeStored(ManagementEndToEndTestContext context, AssetIndex assetIndex) {
            var id = UUID.randomUUID().toString();
            var assetJson = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "Asset")
                    .add(ID, id)
                    .add("properties", createPropertiesBuilder().add("isCatalog", "true").build())
                    .add("privateProperties", createObjectBuilder()
                            .add("anotherProp", "anotherVal")
                            .build())
                    .add("dataplaneMetadata", createObjectBuilder()
                            .add(TYPE, "DataplaneMetadata")
                            .add("properties", createObjectBuilder()
                                    .add("key", "value")
                                    .add("another-key", "another-value")
                            )
                            .add("labels", createArrayBuilder().add("label1").add("label2"))
                            .add("profiles", createArrayBuilder().add("profile1").add("profile2"))
                    )
                    .build();

            context.baseRequest()
                    .contentType(ContentType.JSON)
                    .body(assetJson)
                    .post("/v4/assets")
                    .then()
                    .log().ifError()
                    .statusCode(200)
                    .body(ID, is(id));

            var asset = assetIndex.findById(PARTICIPANT_CONTEXT_ID, id);
            assertThat(asset).isNotNull();
            assertThat(asset.isCatalog()).isTrue();
            assertThat(asset.getPrivateProperty(EDC_NAMESPACE + "anotherProp")).isEqualTo("anotherVal");
            assertThat(asset.getDataplaneMetadata().getProperties()).containsExactlyInAnyOrderEntriesOf(
                    Map.of("key", "value", "another-key", "another-value"));
            assertThat(asset.getDataplaneMetadata().getLabels()).containsExactly("label1", "label2");
            assertThat(asset.getDataplaneMetadata().getProfiles()).containsExactly("profile1", "profile2");
            assertThat(asset.getParticipantContextId()).isNotNull();
        }

        @Test
        void createAsset_shouldFail_whenBodyIsNotValid(ManagementEndToEndTestContext context) {
            var assetJson = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "Asset")
                    .add(ID, " ")
                    .add("properties", createPropertiesBuilder().build())
                    .build();

            context.baseRequest()
                    .contentType(ContentType.JSON)
                    .body(assetJson)
                    .post("/v4/assets")
                    .then()
                    .log().ifError()
                    .statusCode(400);
        }

        @Test
        void createAsset_withoutPrefix_shouldAddEdcNamespace(ManagementEndToEndTestContext context, AssetIndex assetIndex) {
            var id = UUID.randomUUID().toString();
            var assetJson = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "Asset")
                    .add(ID, id)
                    .add("properties", createPropertiesBuilder()
                            .add("unprefixed-key", "test-value").build())
                    .add("dataAddress", createObjectBuilder()
                            .add(TYPE, "DataAddress")
                            .add("type", "test-type")
                            .add("unprefixed-key", "test-value")
                            .build())
                    .build();

            context.baseRequest()
                    .contentType(ContentType.JSON)
                    .body(assetJson)
                    .post("/v4/assets")
                    .then()
                    .log().ifError()
                    .statusCode(200)
                    .body(ID, is(id));

            var asset = assetIndex.findById(PARTICIPANT_CONTEXT_ID, id);
            assertThat(asset).isNotNull();
            //make sure unprefixed keys are caught and prefixed with the EDC_NAMESPACE ns.
            assertThat(asset.getProperties().keySet())
                    .hasSize(5)
                    .allMatch(key -> key.startsWith(EDC_NAMESPACE));

            var dataAddress = assetIndex.resolveForAsset(PARTICIPANT_CONTEXT_ID, asset.getId());
            assertThat(dataAddress).isNotNull();
            assertThat(dataAddress.getProperties().keySet())
                    .hasSize(2)
                    .allMatch(key -> key.startsWith(EDC_NAMESPACE));
        }

        @Test
        void createAsset_whenCatalogAsset_shouldSetProperty(ManagementEndToEndTestContext context, AssetIndex assetIndex) {
            var id = UUID.randomUUID().toString();
            var assetJson = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "CatalogAsset")
                    .add(ID, id)
                    .add("properties", createPropertiesBuilder()
                            .build())
                    .add("dataAddress", createObjectBuilder()
                            .add(TYPE, "DataAddress")
                            .add("type", "test-type")
                            .build())
                    .build();

            context.baseRequest()
                    .contentType(ContentType.JSON)
                    .body(assetJson)
                    .post("/v4/assets")
                    .then()
                    .log().ifError()
                    .statusCode(200)
                    .body(ID, is(id));

            var asset = assetIndex.findById(PARTICIPANT_CONTEXT_ID, id);
            assertThat(asset).isNotNull();
            assertThat(asset.isCatalog()).isTrue();
        }

        @Test
        void createAsset_whenCatalogInPrivateProps_shouldReturnCatalogType(ManagementEndToEndTestContext context, AssetIndex index) {
            var id = UUID.randomUUID().toString();
            var assetJson = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "Asset")
                    .add(ID, id)
                    .add("properties", createPropertiesBuilder().add("isCatalog", "true").build())
                    .add("dataAddress", createObjectBuilder()
                            .add(TYPE, "DataAddress")
                            .add("type", "test-type")
                            .build())
                    .build();

            // create the asset
            context.baseRequest()
                    .contentType(ContentType.JSON)
                    .body(assetJson)
                    .post("/v4/assets")
                    .then()
                    .log().ifError()
                    .statusCode(200)
                    .body(ID, is(id));

            // verify the property was set
            var asset = index.findById(PARTICIPANT_CONTEXT_ID, id);
            assertThat(asset.isCatalog()).isTrue();

            // query the asset, assert that @type: CatalogAsset
            var assets = context.baseRequest()
                    .contentType(ContentType.JSON)
                    .body(context.queryV2(criterion("id", "=", id)))
                    .post("/v4/assets/request")
                    .then()
                    .log().ifError()
                    .statusCode(200)
                    .extract().body().as(JsonArray.class);

            assertThat(assets).isNotNull().hasSize(1);
            assertThat(Asset.EDC_CATALOG_ASSET_TYPE).contains(assets.get(0).asJsonObject().getString(TYPE));
        }

        @Test
        void queryAsset_byCustomStringProperty(ManagementEndToEndTestContext context, AssetIndex assetIndex) {
            assetIndex.create(Asset.Builder.newInstance()
                    .id("test-asset")
                    .property("myProp", "myVal")
                    .dataAddress(createDataAddress().build())
                    .participantContextId(PARTICIPANT_CONTEXT_ID)
                    .build());

            context.baseRequest()
                    .contentType(ContentType.JSON)
                    .body(context.queryV2(criterion("myProp", "=", "myVal")))
                    .post("/v4/assets/request")
                    .then()
                    .log().ifError()
                    .statusCode(200)
                    .body("size()", is(1));
        }

        @Test
        void queryAsset_byCustomComplexProperty(ManagementEndToEndTestContext context) {
            var id = UUID.randomUUID().toString();
            var assetJson = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "Asset")
                    .add(ID, id)
                    .add("properties", createPropertiesBuilder()
                            .add("nested", createPropertiesBuilder()
                                    .add("@id", "test-nested-id")))
                    .add("dataAddress", createObjectBuilder()
                            .add(TYPE, "DataAddress")
                            .add("type", "test-type")
                            .add("unprefixed-key", "test-value")
                            .build())
                    .build();

            context.baseRequest()
                    .contentType(ContentType.JSON)
                    .body(assetJson)
                    .post("/v4/assets")
                    .then()
                    .log().ifError()
                    .statusCode(200)
                    .body(ID, is(id));

            var query = context.queryV2(
                    criterion("'%sid".formatted(EDC_NAMESPACE), "=", id),
                    criterion("'%snested'.@id".formatted(EDC_NAMESPACE), "=", "test-nested-id")
            );

            context.baseRequest()
                    .contentType(ContentType.JSON)
                    .body(query)
                    .post("/v4/assets/request")
                    .then()
                    .log().ifError()
                    .statusCode(200)
                    .body("size()", is(1));
        }

        @Test
        void queryAsset_byCatalogProperty(ManagementEndToEndTestContext context, AssetIndex assetIndex) {
            var id = UUID.randomUUID().toString();
            assetIndex.create(Asset.Builder.newInstance()
                    .property(Asset.PROPERTY_IS_CATALOG, true)
                    .id(id)
                    .dataAddress(createDataAddress().build())
                    .participantContextId(PARTICIPANT_CONTEXT_ID)
                    .build());

            var assets = context.baseRequest()
                    .contentType(ContentType.JSON)
                    .body(context.queryV2(
                            criterion(EDC_NAMESPACE + "isCatalog", "=", "true"),
                            criterion("id", "=", id)))
                    .post("/v4/assets/request")
                    .then()
                    .log().ifError()
                    .statusCode(200)
                    .extract().body().as(JsonArray.class);

            assertThat(assets).isNotNull().hasSize(1);
            assertThat(Asset.EDC_CATALOG_ASSET_TYPE).contains(assets.get(0).asJsonObject().getString(TYPE));

        }

        @Test
        void updateAsset(ManagementEndToEndTestContext context, AssetIndex assetIndex) {
            var asset = createAsset().build();
            assetIndex.create(asset);

            var assetJson = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "Asset")
                    .add(ID, asset.getId())
                    .add("properties", createPropertiesBuilder()
                            .add("some-new-property", "some-new-value").build())
                    .add("dataplaneMetadata", createObjectBuilder()
                            .add(TYPE, "DataplaneMetadata")
                            .add("labels", createArrayBuilder().add("updated-label"))
                            .add("profiles", createArrayBuilder().add("updated-profile"))
                            .add("properties", createObjectBuilder()
                               .add("complex", createObjectBuilder()
                                       .add("nested", "value").build()))
                    )
                    .build();

            context.baseRequest()
                    .contentType(ContentType.JSON)
                    .body(assetJson)
                    .put("/v4/assets")
                    .then()
                    .log().all()
                    .statusCode(204)
                    .body(notNullValue());

            var dbAsset = assetIndex.findById(PARTICIPANT_CONTEXT_ID, asset.getId());
            assertThat(dbAsset).isNotNull();
            assertThat(dbAsset.getProperties()).containsEntry(EDC_NAMESPACE + "some-new-property", "some-new-value");
            assertThat(dbAsset.getDataplaneMetadata().getLabels()).containsExactly("updated-label");
            assertThat(dbAsset.getDataplaneMetadata().getProfiles()).containsExactly("updated-profile");
            assertThat(dbAsset.getDataplaneMetadata().getProperties())
                    .containsKey("complex").extracting(m -> m.get("complex"))
                    .satisfies(complex -> {
                        assertThat(complex).asInstanceOf(map(String.class, Object.class))
                                .containsEntry("nested", "value");
                    });

            assertThat(dbAsset.getParticipantContextId()).isNotNull();
        }

        @Test
        void deleteAsset(ManagementEndToEndTestContext context, AssetIndex assetIndex) {
            var asset = createAsset().build();
            assetIndex.create(asset);

            context.baseRequest()
                    .delete("/v4/assets/" + asset.getId())
                    .then()
                    .log().ifValidationFails()
                    .statusCode(204);

            assertThat(assetIndex.findById(PARTICIPANT_CONTEXT_ID, asset.getId())).isNull();
        }

        @Test
        void deleteAsset_shouldFail_whenReferencedByProviderAgreement(ManagementEndToEndTestContext context,
                                                                     AssetIndex assetIndex,
                                                                     ContractNegotiationStore negotiationStore) {
            var asset = createAsset().build();
            assetIndex.create(asset);
            saveOrReplace(negotiationStore, createNegotiation(PROVIDER, PARTICIPANT_CONTEXT_ID, asset.getId()));

            context.baseRequest()
                    .delete("/v4/assets/" + asset.getId())
                    .then()
                    .log().ifValidationFails()
                    .statusCode(409);

            assertThat(assetIndex.findById(PARTICIPANT_CONTEXT_ID, asset.getId())).isNotNull();
        }

        @Test
        void deleteAsset_whenConsumerAgreementReferencesSameAssetId(ManagementEndToEndTestContext context,
                                                                    AssetIndex assetIndex,
                                                                    ContractNegotiationStore negotiationStore) {
            var asset = createAsset().build();
            assetIndex.create(asset);
            // the local asset happens to have the same id as a remote one this participant consumes
            saveOrReplace(negotiationStore, createNegotiation(CONSUMER, PARTICIPANT_CONTEXT_ID, asset.getId()));

            context.baseRequest()
                    .delete("/v4/assets/" + asset.getId())
                    .then()
                    .log().ifValidationFails()
                    .statusCode(204);

            assertThat(assetIndex.findById(PARTICIPANT_CONTEXT_ID, asset.getId())).isNull();
        }

        @Test
        void deleteAsset_whenProviderAgreementBelongsToAnotherParticipantContext(ManagementEndToEndTestContext context,
                                                                                AssetIndex assetIndex,
                                                                                ContractNegotiationStore negotiationStore) {
            var asset = createAsset().build();
            assetIndex.create(asset);
            saveOrReplace(negotiationStore, createNegotiation(PROVIDER, "another-participant-context", asset.getId()));

            context.baseRequest()
                    .delete("/v4/assets/" + asset.getId())
                    .then()
                    .log().ifValidationFails()
                    .statusCode(204);

            assertThat(assetIndex.findById(PARTICIPANT_CONTEXT_ID, asset.getId())).isNull();
        }

        @Test
        void deleteAsset_shouldFail_whenAssetDoesNotExist(ManagementEndToEndTestContext context) {
            context.baseRequest()
                    .delete("/v4/assets/not-exist")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(404);
        }

        private ContractNegotiation createNegotiation(ContractNegotiation.Type type, String participantContextId, String assetId) {
            return ContractNegotiation.Builder.newInstance()
                    .id(UUID.randomUUID().toString())
                    .counterPartyId(UUID.randomUUID().toString())
                    .counterPartyAddress("address")
                    .protocol("dataspace-protocol-http")
                    .type(type)
                    .participantContextId(participantContextId)
                    .state(FINALIZED.code())
                    .contractAgreement(ContractAgreement.Builder.newInstance()
                            .id(UUID.randomUUID().toString())
                            .assetId(assetId)
                            .consumerId("consumer")
                            .providerId("provider")
                            .policy(Policy.Builder.newInstance().build())
                            .participantContextId(participantContextId)
                            .build())
                    .build();
        }

        private DataAddress.Builder createDataAddress() {
            return DataAddress.Builder.newInstance().type("test-type")
                    .property(EDC_NAMESPACE + "complex", Map.of(
                            EDC_NAMESPACE + "simple", "value",
                            EDC_NAMESPACE + "nested", Map.of(EDC_NAMESPACE + "innerValue", "value")
                    ));
        }

        private Asset.Builder createAsset() {
            return Asset.Builder.newInstance()
                    .id(UUID.randomUUID().toString())
                    .description("test description")
                    .property(EDC_NAMESPACE + "name", "test-asset")
                    .property(EDC_NAMESPACE + "contenttype", "application/json")
                    .property(EDC_NAMESPACE + "version", "0.4.2")
                    .dataAddress(createDataAddress().build())
                    .participantContextId(PARTICIPANT_CONTEXT_ID)
                    .dataplaneMetadata(DataplaneMetadata.Builder.newInstance()
                            .label("label")
                            .property("property", "value")
                            .build());
        }

        private JsonObjectBuilder createPropertiesBuilder() {
            return createObjectBuilder()
                    .add("name", "test-asset")
                    .add("description", "test description")
                    .add("version", "0.4.2")
                    .add("contentType", "application/json");
        }

        private JsonArray jsonLdContext() {
            return createArrayBuilder()
                    .add(EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2)
                    .build();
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
                .configurationProvider(postgres::config)
                .paramProvider(ManagementEndToEndTestContext.class, ManagementEndToEndTestContext::forContext)
                .build();

    }

}
