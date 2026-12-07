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

package org.eclipse.edc.test.e2e.managementapi.v5;

import io.restassured.http.ContentType;
import jakarta.json.JsonArray;
import jakarta.json.JsonObjectBuilder;
import org.eclipse.edc.api.authentication.OauthServer;
import org.eclipse.edc.api.authentication.OauthServerEndToEndExtension;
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
import org.eclipse.edc.participantcontext.spi.service.ParticipantContextService;
import org.eclipse.edc.participantcontext.spi.store.ParticipantContextStore;
import org.eclipse.edc.policy.model.Policy;
import org.eclipse.edc.spi.query.QuerySpec;
import org.eclipse.edc.sql.testfixtures.PostgresqlEndToEndExtension;
import org.eclipse.edc.test.e2e.managementapi.Runtimes;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

import static jakarta.json.Json.createArrayBuilder;
import static jakarta.json.Json.createObjectBuilder;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.MAP;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiation.Type.CONSUMER;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiation.Type.PROVIDER;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiationStates.FINALIZED;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.CONTEXT;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.ID;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.TYPE;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.VALUE;
import static org.eclipse.edc.jsonld.spi.PropertyAndTypeNames.DCAT_ENDPOINT_URL_ATTRIBUTE;
import static org.eclipse.edc.jsonld.spi.PropertyAndTypeNames.DCT_CONFORMS_TO_ATTRIBUTE;
import static org.eclipse.edc.jsonld.spi.PropertyAndTypeNames.DCT_FORMAT_ATTRIBUTE;
import static org.eclipse.edc.spi.constants.CoreConstants.EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2;
import static org.eclipse.edc.spi.constants.CoreConstants.EDC_NAMESPACE;
import static org.eclipse.edc.spi.query.Criterion.criterion;
import static org.eclipse.edc.test.e2e.managementapi.TestFunctions.saveOrReplace;
import static org.eclipse.edc.test.e2e.managementapi.v5.TestFunction.createParticipant;
import static org.eclipse.edc.test.e2e.managementapi.v5.TestFunction.participantContext;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.matchesRegex;
import static org.hamcrest.Matchers.notNullValue;

/**
 * Asset v5 endpoints end-to-end tests
 */
public class AssetApiV5EndToEndTest {

    @SuppressWarnings("JUnitMalformedDeclaration")
    abstract static class Tests {

        private static final String PARTICIPANT_CONTEXT_ID = "test-participant";

        private String participantTokenJwt;

        @BeforeEach
        void setup(OauthServer authServer, ParticipantContextService participantContextService) {
            createParticipant(participantContextService, PARTICIPANT_CONTEXT_ID);

            participantTokenJwt = authServer.createToken(PARTICIPANT_CONTEXT_ID);

        }

        @AfterEach
        void teardown(ContractNegotiationStore negotiationStore, ParticipantContextStore participantContextStore) {
            participantContextStore.deleteById(PARTICIPANT_CONTEXT_ID)
                    .orElseThrow(f -> new AssertionError(f.getFailureDetail()));

            negotiationStore.queryNegotiations(QuerySpec.none()).forEach(cn -> negotiationStore.deleteById(cn.getId()));
        }

        @Test
        void updateAsset(ManagementEndToEndV5TestContext context, AssetIndex assetIndex) {
            var asset = createAsset().build();
            assetIndex.create(asset);

            var assetJson = createAssetJson(asset);

            context.baseRequest(participantTokenJwt)
                    .contentType(ContentType.JSON)
                    .body(assetJson)
                    .put("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets")
                    .then()
                    .log().all()
                    .statusCode(204)
                    .body(notNullValue());

            var dbAsset = assetIndex.findById(PARTICIPANT_CONTEXT_ID, asset.getId());
            assertThat(dbAsset).isNotNull();
            assertThat(dbAsset.getProperties()).containsEntry(EDC_NAMESPACE + "some-new-property",
                    "some-new-value");
            assertThat(dbAsset.getDataAddress().getType()).isEqualTo("addressType");
            assertThat(dbAsset.getDataAddress().getProperty(EDC_NAMESPACE + "complex"))
                    .asInstanceOf(MAP)
                    .containsEntry(EDC_NAMESPACE + "nested", List.of(Map.of(VALUE, "value")));

            assertThat(asset.getParticipantContextId()).isEqualTo(PARTICIPANT_CONTEXT_ID);
        }

        @Test
        void createAsset_shouldAllowSameIdInAnotherParticipantContext(ManagementEndToEndV5TestContext context, OauthServer authServer,
                                                                      AssetIndex assetIndex, ParticipantContextService srv) {
            var otherParticipantId = UUID.randomUUID().toString();
            createParticipant(srv, otherParticipantId);
            var otherToken = authServer.createToken(otherParticipantId);
            var asset = createAsset().build();
            var assetJson = createAssetJson(asset);

            context.baseRequest(participantTokenJwt)
                    .contentType(ContentType.JSON)
                    .body(assetJson)
                    .post("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200)
                    .body(ID, is(asset.getId()));

            // the same id is available to the other participant: no conflict, no existence oracle
            context.baseRequest(otherToken)
                    .contentType(ContentType.JSON)
                    .body(assetJson)
                    .post("/v5/participants/" + otherParticipantId + "/assets")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200)
                    .body(ID, is(asset.getId()));

            context.baseRequest(otherToken)
                    .get("/v5/participants/" + otherParticipantId + "/assets/" + asset.getId())
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200)
                    .body(ID, is(asset.getId()));

            assertThat(assetIndex.findById(PARTICIPANT_CONTEXT_ID, asset.getId())).isNotNull()
                    .extracting(Asset::getParticipantContextId).isEqualTo(PARTICIPANT_CONTEXT_ID);
            assertThat(assetIndex.findById(otherParticipantId, asset.getId())).isNotNull()
                    .extracting(Asset::getParticipantContextId).isEqualTo(otherParticipantId);

            // deleting the asset of one participant leaves the other one untouched
            context.baseRequest(otherToken)
                    .delete("/v5/participants/" + otherParticipantId + "/assets/" + asset.getId())
                    .then()
                    .log().ifValidationFails()
                    .statusCode(204);

            assertThat(assetIndex.findById(otherParticipantId, asset.getId())).isNull();
            assertThat(assetIndex.findById(PARTICIPANT_CONTEXT_ID, asset.getId())).isNotNull();
        }

        @Test
        void updateAsset_doesNotOwnResource(ManagementEndToEndV5TestContext context, AssetIndex assetIndex) {
            var asset = createAsset().build();
            assetIndex.create(asset);

            var assetJson = createAssetJson(asset);

            context.baseRequest(participantTokenJwt)
                    .contentType(ContentType.JSON)
                    .body(assetJson)
                    .put("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets")
                    .then()
                    .log().all()
                    .statusCode(204)
                    .body(notNullValue());

            var dbAsset = assetIndex.findById(PARTICIPANT_CONTEXT_ID, asset.getId());
            assertThat(dbAsset).isNotNull();
            assertThat(dbAsset.getProperties()).containsEntry(EDC_NAMESPACE + "some-new-property",
                    "some-new-value");
            assertThat(dbAsset.getDataAddress().getType()).isEqualTo("addressType");
            assertThat(dbAsset.getDataAddress().getProperty(EDC_NAMESPACE + "complex"))
                    .asInstanceOf(MAP)
                    .containsEntry(EDC_NAMESPACE + "nested", List.of(Map.of(VALUE, "value")));
        }

        @Test
        void updateAsset_tokenBearerDoesNotOwnResource(ManagementEndToEndV5TestContext context,
                                                       OauthServer authServer,
                                                       AssetIndex assetIndex, ParticipantContextService srv) {
            var asset = createAsset().build();
            assetIndex.create(asset);

            var assetJson = createAssetJson(asset);

            var otherParticipantId = UUID.randomUUID().toString();
            createParticipant(srv, otherParticipantId);
            var token = authServer.createToken(otherParticipantId);

            context.baseRequest(token)
                    .contentType(ContentType.JSON)
                    .body(assetJson)
                    .put("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets")
                    .then()
                    .log().all()
                    .statusCode(403)
                    .body(notNullValue());
        }

        @Test
        void updateAsset_tokenLacksRequiredScope(ManagementEndToEndV5TestContext context, AssetIndex assetIndex,
                                                 OauthServer authServer) {
            var asset = createAsset().build();
            assetIndex.create(asset);

            var assetJson = createAssetJson(asset);

            var token = authServer.createToken(PARTICIPANT_CONTEXT_ID, Map.of("scope", "management-api:read"));

            context.baseRequest(token)
                    .contentType(ContentType.JSON)
                    .body(assetJson)
                    .put("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(403)
                    .body(notNullValue());
        }

        @Test
        void updateAsset_tokenBearerIsAdmin(ManagementEndToEndV5TestContext context,
                                            OauthServer authServer,
                                            AssetIndex assetIndex) {
            var asset = createAsset().build();
            assetIndex.create(asset);

            var assetJson = createAssetJson(asset);

            var adminToken = authServer.createAdminToken();

            context.baseRequest(adminToken)
                    .contentType(ContentType.JSON)
                    .body(assetJson)
                    .put("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets")
                    .then()
                    .log().all()
                    .statusCode(204)
                    .body(notNullValue());
        }

        @Test
        void queryAsset_byCustomStringProperty(ManagementEndToEndV5TestContext context, AssetIndex assetIndex) {
            assetIndex.create(Asset.Builder.newInstance()
                    .id("test-asset")
                    .property("myProp", "myVal")
                    .dataAddress(createDataAddress().build())
                    .participantContextId(PARTICIPANT_CONTEXT_ID)
                    .build());

            context.baseRequest(participantTokenJwt)
                    .contentType(ContentType.JSON)
                    .body(context.query(criterion("myProp", "=", "myVal")).toString())
                    .post("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets/request")
                    .then()
                    .log().ifError()
                    .statusCode(200)
                    .body("size()", is(1));
        }

        @Test
        void queryAsset_byCustomComplexProperty(ManagementEndToEndV5TestContext context) {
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
                    .build()
                    .toString();

            context.baseRequest(participantTokenJwt)
                    .contentType(ContentType.JSON)
                    .body(assetJson)
                    .post("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets")
                    .then()
                    .log().ifError()
                    .statusCode(200)
                    .body(ID, is(id));

            var query = context.query(
                            criterion("'%sid".formatted(EDC_NAMESPACE), "=", id),
                            criterion("'%snested'.@id".formatted(EDC_NAMESPACE), "=", "test-nested-id"))
                    .toString();

            context.baseRequest(participantTokenJwt)
                    .contentType(ContentType.JSON)
                    .body(query)
                    .post("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets/request")
                    .then()
                    .log().ifError()
                    .statusCode(200)
                    .body("size()", is(1));
        }

        @Test
        void queryAsset_byCatalogProperty(ManagementEndToEndV5TestContext context, AssetIndex assetIndex) {
            var id = UUID.randomUUID().toString();
            assetIndex.create(Asset.Builder.newInstance()
                    .property(Asset.PROPERTY_IS_CATALOG, true)
                    .id(id)
                    .dataAddress(createDataAddress().build())
                    .participantContextId(PARTICIPANT_CONTEXT_ID)
                    .build());

            var body = context.baseRequest(participantTokenJwt)
                    .contentType(ContentType.JSON)
                    .body(context.query(
                                    criterion(Asset.PROPERTY_IS_CATALOG, "=", "true"),
                                    criterion("id", "=", id))
                            .toString())
                    .post("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets/request")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200)
                    .extract().body();

            var assets = body.as(Map[].class);

            assertThat(assets).isNotNull().hasSize(1);
            assertThat(Asset.EDC_CATALOG_ASSET_TYPE).contains(assets[0].get(TYPE).toString());
        }

        @Test
        void queryAsset_tokenBearerIsAdmin_shouldReturnAllAssets(ManagementEndToEndV5TestContext context,
                                                                 OauthServer authServer,
                                                                 AssetIndex assetIndex) {
            IntStream.range(0, 10)
                    .forEach(i -> {
                        // create assets for participant
                        assetIndex.create(Asset.Builder.newInstance()
                                        .id(UUID.randomUUID().toString())
                                        .property("quizz", "quazz")
                                        .dataAddress(createDataAddress().build())
                                        .participantContextId(PARTICIPANT_CONTEXT_ID)
                                        .build())
                                .orElseThrow(f -> new AssertionError(
                                        f.getFailureDetail()));

                    });

            var token = authServer.createAdminToken();

            var result = context.baseRequest(token)
                    .contentType(ContentType.JSON)
                    .body(context.query(criterion("quizz", "=", "quazz")).toString())
                    .post("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets/request")
                    .then()
                    .log().ifError()
                    .statusCode(200)
                    .extract().body().as(Map[].class);

            assertThat(result).isNotNull().hasSize(10);

        }

        @Test
        void queryAsset_shouldLimitToResourceOwner(ManagementEndToEndV5TestContext context, AssetIndex assetIndex,
                                                   ParticipantContextService srv) {
            var otherParticipantId = UUID.randomUUID().toString();

            srv.createParticipantContext(participantContext(otherParticipantId))
                    .orElseThrow(f -> new AssertionError(f.getFailureDetail()));

            var ownAssetId = UUID.randomUUID().toString();
            var otherAssetId = UUID.randomUUID().toString();

            assetIndex.create(createAsset()
                            .id(ownAssetId)
                            .property("kind", "limit")
                            .participantContextId(PARTICIPANT_CONTEXT_ID)
                            .build())
                    .orElseThrow(f -> new AssertionError(f.getFailureDetail()));
            assetIndex.create(createAsset()
                            .id(otherAssetId)
                            .property("kind", "limit")
                            .participantContextId(otherParticipantId)
                            .build())
                    .orElseThrow(f -> new AssertionError(f.getFailureDetail()));

            var query = context.query(criterion("kind", "=", "limit")).toString(); // empty query

            var result = context.baseRequest(participantTokenJwt)
                    .contentType(ContentType.JSON)
                    .body(query)
                    .post("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets/request")
                    .then()
                    .log().ifError()
                    .statusCode(200)
                    .extract().body().as(Map[].class);

            assertThat(result).isNotNull().hasSize(1)
                    .allMatch(m -> m.get("@id").equals(ownAssetId));

        }

        @Test
        void queryAsset_tokenBearerNotEqualResourceOwner(ManagementEndToEndV5TestContext context,
                                                         OauthServer authServer,
                                                         AssetIndex assetIndex, ParticipantContextService srv) {
            var participantId = UUID.randomUUID().toString();
            srv.createParticipantContext(participantContext(participantId))
                    .orElseThrow(f -> new AssertionError(
                            "ParticipantContext " + participantId + " not created."));

            var token = authServer.createToken(participantId);

            var id = UUID.randomUUID().toString();
            assetIndex.create(Asset.Builder.newInstance()
                    .id(id)
                    .property("foo", "bar")
                    .dataAddress(createDataAddress().build())
                    .participantContextId(PARTICIPANT_CONTEXT_ID)
                    .build());

            var query = context.query(criterion("foo", "=", "bar")).toString();

            context.baseRequest(token)
                    .contentType(ContentType.JSON)
                    .body(query)
                    .post("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets/request")
                    .then()
                    .log().ifError()
                    .statusCode(403)
                    .body(containsString("User '%s' is not authorized to access this resource."
                            .formatted(participantId)));

        }

        @Test
        void createAsset_shouldBeStored(ManagementEndToEndV5TestContext context, AssetIndex assetIndex) {
            var id = UUID.randomUUID().toString();
            var assetJson = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "Asset")
                    .add(ID, id)
                    .add("properties", createPropertiesBuilder()
                            .add("conformsTo", "http://example.com/spec")
                            .build())
                    .add("privateProperties", createObjectBuilder()
                            .add("anotherProp", "anotherVal")
                            .build())
                    .add("dataAddress", createObjectBuilder()
                            .add(TYPE, "DataAddress")
                            .add("type", "test-type")
                            .add("complex", createObjectBuilder()
                                    .add("simple", "value")
                                    .add("nested", createObjectBuilder()
                                            .add("innerValue", "value"))
                                    .build())
                            .build())
                    .build()
                    .toString();

            context.baseRequest(participantTokenJwt)
                    .contentType(ContentType.JSON)
                    .body(assetJson)
                    .post("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets")
                    .then()
                    .log().ifError()
                    .statusCode(200)
                    .body(ID, is(id));

            var asset = assetIndex.findById(PARTICIPANT_CONTEXT_ID, id);
            assertThat(asset).isNotNull();
            assertThat(asset.isCatalog()).isFalse();
            assertThat(asset.getProperty(DCT_CONFORMS_TO_ATTRIBUTE)).isEqualTo(Map.of(ID, "http://example.com/spec"));
            assertThat(asset.getPrivateProperty(EDC_NAMESPACE + "anotherProp")).isEqualTo("anotherVal");
            assertThat(asset.getDataAddress().getProperty("complex"))
                    .asInstanceOf(MAP)
                    .containsEntry(EDC_NAMESPACE + "simple", List.of(Map.of(VALUE, "value")))
                    .containsEntry(EDC_NAMESPACE + "nested",
                            List.of(Map.of(EDC_NAMESPACE + "innerValue",
                                    List.of(Map.of(VALUE, "value")))));
            assertThat(asset.getParticipantContextId()).isEqualTo(PARTICIPANT_CONTEXT_ID);
        }

        @Test
        void createAsset_withDataplaneMetadataProfiles_shouldBeStored(ManagementEndToEndV5TestContext context, AssetIndex assetIndex) {
            var id = UUID.randomUUID().toString();
            var assetJson = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "Asset")
                    .add(ID, id)
                    .add("properties", createPropertiesBuilder().build())
                    .add("dataplaneMetadata", createObjectBuilder()
                            .add(TYPE, "DataplaneMetadata")
                            .add("profiles", createArrayBuilder().add("profile1").add("profile2"))
                    )
                    .add("dataAddress", createObjectBuilder()
                            .add(TYPE, "DataAddress")
                            .add("type", "test-type")
                            .build())
                    .build()
                    .toString();

            context.baseRequest(participantTokenJwt)
                    .contentType(ContentType.JSON)
                    .body(assetJson)
                    .post("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets")
                    .then()
                    .log().ifError()
                    .statusCode(200)
                    .body(ID, is(id));

            var asset = assetIndex.findById(PARTICIPANT_CONTEXT_ID, id);
            assertThat(asset).isNotNull();
            assertThat(asset.getDataplaneMetadata()).isNotNull();
            assertThat(asset.getDataplaneMetadata().getProfiles()).containsExactly("profile1", "profile2");
        }

        @Test
        void findById_withDataplaneMetadataProfiles_shouldReturnProfiles(ManagementEndToEndV5TestContext context, AssetIndex assetIndex) {
            var id = UUID.randomUUID().toString();
            var metadata = DataplaneMetadata.Builder.newInstance().profile("http-profile").profile("s3-profile").build();
            var asset = createAsset().id(id).dataplaneMetadata(metadata).build();
            assetIndex.create(asset);

            var body = context.baseRequest(participantTokenJwt)
                    .get("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets/" + id)
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200)
                    .extract().body().jsonPath();

            assertThat(body.getList("'dataplaneMetadata'.'profiles'", String.class))
                    .containsExactlyInAnyOrder("http-profile", "s3-profile");
        }

        @Test
        void createAsset_shouldFail_whenBodyIsNotValid(ManagementEndToEndV5TestContext context) {
            var assetJson = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "Asset")
                    .add(ID, " ")
                    .build()
                    .toString();

            context.baseRequest(participantTokenJwt)
                    .contentType(ContentType.JSON)
                    .body(assetJson)
                    .post("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets")
                    .then()
                    .log().ifError()
                    .statusCode(400);
        }

        @Test
        void createAsset_withoutPrefix_shouldAddEdcNamespace(ManagementEndToEndV5TestContext context,
                                                             AssetIndex assetIndex) {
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
                    .build()
                    .toString();

            context.baseRequest(participantTokenJwt)
                    .contentType(ContentType.JSON)
                    .body(assetJson)
                    .post("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets")
                    .then()
                    .log().ifError()
                    .statusCode(200)
                    .body(ID, is(id));

            var asset = assetIndex.findById(PARTICIPANT_CONTEXT_ID, id);
            assertThat(asset).isNotNull();
            // make sure unprefixed keys are caught and prefixed with the EDC_NAMESPACE ns.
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
        void createAsset_whenCatalogAsset_shouldSetProperty(ManagementEndToEndV5TestContext context,
                                                            AssetIndex assetIndex) {
            var id = UUID.randomUUID().toString();
            var assetJson = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "CatalogAsset")
                    .add(ID, id)
                    .add("properties", createPropertiesBuilder()
                            .add("endpointURL", "http://catalog-url")
                            .add("format", "http://format")
                            .build())
                    .build()
                    .toString();

            context.baseRequest(participantTokenJwt)
                    .contentType(ContentType.JSON)
                    .body(assetJson)
                    .post("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200)
                    .body(ID, is(id));

            context.baseRequest(participantTokenJwt)
                    .get("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets/" + id)
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200)
                    .body("properties.endpointURL", equalTo("http://catalog-url"))
                    .body("properties.format", equalTo("http://format"));

            var asset = assetIndex.findById(PARTICIPANT_CONTEXT_ID, id);
            assertThat(asset).isNotNull();
            assertThat(asset.isCatalog()).isTrue();
            assertThat(asset.getPropertyAsString(DCAT_ENDPOINT_URL_ATTRIBUTE)).isNotNull();
            assertThat(asset.getPropertyAsString(DCT_FORMAT_ATTRIBUTE)).isNotNull();
        }

        @Test
        void createAsset_whenCatalogInPrivateProps_shouldReturnCatalogType(
                ManagementEndToEndV5TestContext context, AssetIndex index) {
            var id = UUID.randomUUID().toString();
            var assetJson = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "CatalogAsset")
                    .add(ID, id)
                    .add("properties", createPropertiesBuilder()
                            .add("endpointURL", "http://catalog-url")
                            .add("format", "http://format")
                            .build()
                    )
                    .add("dataAddress", createObjectBuilder()
                            .add(TYPE, "DataAddress")
                            .add("type", "test-type")
                            .build())
                    .build()
                    .toString();

            // create the asset
            context.baseRequest(participantTokenJwt)
                    .contentType(ContentType.JSON)
                    .body(assetJson)
                    .post("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets")
                    .then()
                    .log().ifError()
                    .statusCode(200)
                    .body(ID, is(id));

            var asset = index.findById(PARTICIPANT_CONTEXT_ID, id);
            assertThat(asset.isCatalog()).isTrue();

            context.baseRequest(participantTokenJwt)
                    .get("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets/" + id)
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200)
                    .body("'@type'", equalTo(Asset.EDC_CATALOG_ASSET_TYPE_TERM));
        }

        @Test
        void createAsset_tokenBearerWrong(ManagementEndToEndV5TestContext context,
                                          OauthServer authServer,
                                          ParticipantContextService service) {
            var json = createAssetJson(createAsset().build());
            var id = "other-participant";
            service.createParticipantContext(participantContext(id))
                    .orElseThrow(f -> new AssertionError(
                            "ParticipantContext " + id + " not created."));

            var token = authServer.createToken(id);

            context.baseRequest(token)
                    .contentType(ContentType.JSON)
                    .body(json)
                    .post("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(403)
                    .body(containsString("User '%s' is not authorized to access this resource."
                            .formatted(id)));
        }

        @Test
        void createAsset_tokenLacksWriteScope(ManagementEndToEndV5TestContext context, OauthServer authServer) {
            var json = createAssetJson(createAsset().build());

            var token = authServer.createToken(PARTICIPANT_CONTEXT_ID,
                    Map.of("scope", "management-api:read"));

            context.baseRequest(token)
                    .contentType(ContentType.JSON)
                    .body(json)
                    .post("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(403)
                    .body(matchesRegex("(?s).*Required scope.*missing.*"));
        }

        @Test
        void createAsset_tokenBearerIsAdmin(ManagementEndToEndV5TestContext context, OauthServer authServer) {
            var json = createAssetJson(createAsset().build());

            var token = authServer.createAdminToken();

            context.baseRequest(token)
                    .contentType(ContentType.JSON)
                    .body(json)
                    .post("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200);
        }

        @Test
        void createAsset_tokenBearerIsAdmin_participantNotFound(ManagementEndToEndV5TestContext context, OauthServer authServer) {
            var json = createAssetJson(createAsset().build());

            var token = authServer.createAdminToken();

            context.baseRequest(token)
                    .contentType(ContentType.JSON)
                    .body(json)
                    .post("/v5/participants/who-is-this/assets")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(404);
        }

        @Test
        void findById(ManagementEndToEndV5TestContext context, AssetIndex assetIndex) {

            var id = UUID.randomUUID().toString();
            var asset = createAsset().id(id)
                    .property(DCT_CONFORMS_TO_ATTRIBUTE, Map.of(ID, "http://example.com/spec"))
                    .dataAddress(createDataAddress().type("addressType").build())
                    .build();
            assetIndex.create(asset);

            var body = context.baseRequest(participantTokenJwt)
                    .get("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets/" + id)
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200)
                    .extract().body().jsonPath();

            assertThat(body).isNotNull();
            assertThat(body.getString(ID)).isEqualTo(id);
            assertThat(body.getMap("properties"))
                    .hasSize(2)
                    .containsEntry("description", "test description")
                    .containsEntry("conformsTo", "http://example.com/spec");
            assertThat(body.getMap("'dataAddress'"))
                    .containsEntry("type", "addressType");
            assertThat(body.getMap("'dataAddress'.'complex'"))
                    .containsEntry("simple", "value")
                    .containsKey("nested");
            assertThat(body.getMap("'dataAddress'.'complex'.'nested'"))
                    .containsEntry("innerValue", "value");
        }

        @Test
        void findById_assetNotFound(ManagementEndToEndV5TestContext context) {

            var id = "not-exist";
            context.baseRequest(participantTokenJwt)
                    .get("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets/" + id)
                    .then()
                    .statusCode(404);
        }

        @Test
        void findById_tokenBearerDoesNotOwnResource(ManagementEndToEndV5TestContext context,
                                                    OauthServer authServer,
                                                    AssetIndex assetIndex, ParticipantContextService srv) {
            var id = UUID.randomUUID().toString();
            var asset = createAsset().id(id)
                    .dataAddress(createDataAddress().type("addressType").build())
                    .build();
            assetIndex.create(asset);

            var participantContextId = UUID.randomUUID().toString();
            createParticipant(srv, participantContextId);
            var token = authServer.createToken(participantContextId);

            var body = context.baseRequest(token)
                    .header("Authorization", "Bearer " + token)
                    .get("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets/" + id)
                    .then()
                    .log().ifValidationFails()
                    .statusCode(401)
                    .extract().body().jsonPath();

            assertThat(body).isNotNull();
        }

        @Test
        void findById_tokenBearerIsAdmin(ManagementEndToEndV5TestContext context, OauthServer authServer, AssetIndex assetIndex) {
            var id = UUID.randomUUID().toString();
            var asset = createAsset().id(id)
                    .dataAddress(createDataAddress().type("addressType").build())
                    .build();
            assetIndex.create(asset);

            var adminToken = authServer.createAdminToken();
            var body = context.baseRequest(adminToken)
                    .get("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets/" + id)
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200)
                    .extract().body().jsonPath();

            assertThat(body).isNotNull();
            assertThat(body.getString(ID)).isEqualTo(id);
            assertThat(body.getMap("properties"))
                    .hasSize(1)
                    .containsEntry("description", "test description");
            assertThat(body.getMap("'dataAddress'"))
                    .containsEntry("type", "addressType");
            assertThat(body.getMap("'dataAddress'.'complex'"))
                    .containsEntry("simple", "value")
                    .containsKey("nested");
            assertThat(body.getMap("'dataAddress'.'complex'.'nested'"))
                    .containsEntry("innerValue", "value");
        }

        @Test
        void findById_tokenBearerIsAdmin_wrongOwner(ManagementEndToEndV5TestContext context,
                                                    OauthServer authServer,
                                                    AssetIndex assetIndex) {
            var id = UUID.randomUUID().toString();
            var asset = createAsset().id(id)
                    .dataAddress(createDataAddress().type("addressType").build())
                    .build();
            assetIndex.create(asset);

            var adminToken = authServer.createAdminToken();
            context.baseRequest(adminToken)
                    .get("/v5/participants/some-other-owner/assets/" + id)
                    .then()
                    .log().ifValidationFails()
                    .statusCode(404)
                    .log().ifValidationFails();

        }

        @Test
        void deleteAsset_tokenLacksRequiredScope(ManagementEndToEndV5TestContext context, AssetIndex assetIndex,
                                                 OauthServer authServer) {
            var asset = createAsset().build();
            assetIndex.create(asset);

            var token = authServer.createToken(PARTICIPANT_CONTEXT_ID, Map.of("scope", "management-api:read"));

            context.baseRequest(token)
                    .delete("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets/" + asset.getId())
                    .then()
                    .log().ifValidationFails()
                    .statusCode(403);

            assertThat(assetIndex.findById(PARTICIPANT_CONTEXT_ID, asset.getId())).isNotNull();
        }

        @Test
        void deleteAsset(ManagementEndToEndV5TestContext context, AssetIndex assetIndex) {
            var asset = createAsset().build();
            assetIndex.create(asset);

            context.baseRequest(participantTokenJwt)
                    .delete("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets/" + asset.getId())
                    .then()
                    .log().ifValidationFails()
                    .statusCode(204);

            assertThat(assetIndex.findById(PARTICIPANT_CONTEXT_ID, asset.getId())).isNull();
        }

        @Test
        void deleteAsset_shouldFail_whenReferencedByProviderAgreement(ManagementEndToEndV5TestContext context,
                                                                      AssetIndex assetIndex,
                                                                      ContractNegotiationStore negotiationStore) {
            var asset = createAsset().build();
            assetIndex.create(asset);
            saveOrReplace(negotiationStore, createNegotiation(PROVIDER, PARTICIPANT_CONTEXT_ID, asset.getId()));

            context.baseRequest(participantTokenJwt)
                    .delete("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets/" + asset.getId())
                    .then()
                    .log().ifValidationFails()
                    .statusCode(409);

            assertThat(assetIndex.findById(PARTICIPANT_CONTEXT_ID, asset.getId())).isNotNull();
        }

        @Test
        void deleteAsset_whenConsumerAgreementReferencesSameAssetId(ManagementEndToEndV5TestContext context,
                                                                    AssetIndex assetIndex,
                                                                    ContractNegotiationStore negotiationStore) {
            var asset = createAsset().build();
            assetIndex.create(asset);
            // the local asset happens to have the same id as a remote one this participant consumes
            saveOrReplace(negotiationStore, createNegotiation(CONSUMER, PARTICIPANT_CONTEXT_ID, asset.getId()));

            context.baseRequest(participantTokenJwt)
                    .delete("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets/" + asset.getId())
                    .then()
                    .log().ifValidationFails()
                    .statusCode(204);

            assertThat(assetIndex.findById(PARTICIPANT_CONTEXT_ID, asset.getId())).isNull();
        }

        @Test
        void deleteAsset_whenProviderAgreementBelongsToAnotherParticipantContext(ManagementEndToEndV5TestContext context,
                                                                                 AssetIndex assetIndex,
                                                                                 ContractNegotiationStore negotiationStore,
                                                                                 ParticipantContextService participantContextService,
                                                                                 ParticipantContextStore participantContextStore) {
            var otherParticipantId = UUID.randomUUID().toString();
            createParticipant(participantContextService, otherParticipantId);
            var asset = createAsset().build();
            assetIndex.create(asset);
            saveOrReplace(negotiationStore, createNegotiation(PROVIDER, otherParticipantId, asset.getId()));

            context.baseRequest(participantTokenJwt)
                    .delete("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets/" + asset.getId())
                    .then()
                    .log().ifValidationFails()
                    .statusCode(204);

            assertThat(assetIndex.findById(PARTICIPANT_CONTEXT_ID, asset.getId())).isNull();

            participantContextStore.deleteById(otherParticipantId);
        }

        @Test
        void deleteAsset_shouldFail_whenAssetDoesNotExist(ManagementEndToEndV5TestContext context) {
            context.baseRequest(participantTokenJwt)
                    .delete("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/assets/not-exist")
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

        private String createAssetJson(Asset asset) {
            return createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "Asset")
                    .add(ID, asset.getId())
                    .add("properties", createPropertiesBuilder()
                            .add("some-new-property", "some-new-value").build())
                    .add("dataAddress", createObjectBuilder()
                            .add(TYPE, "DataAddress")
                            .add("type", "addressType")
                            .add("complex", createObjectBuilder().add("nested", "value")
                                    .build()))
                    .build()
                    .toString();
        }

        private DataAddress.Builder createDataAddress() {
            return DataAddress.Builder.newInstance().type("test-type")
                    .property(EDC_NAMESPACE + "complex", Map.of(
                            EDC_NAMESPACE + "simple", "value",
                            EDC_NAMESPACE + "nested",
                            Map.of(EDC_NAMESPACE + "innerValue", "value")));
        }

        private Asset.Builder createAsset() {
            return Asset.Builder.newInstance()
                    .id(UUID.randomUUID().toString())
                    .description("test description")
                    .dataAddress(createDataAddress().build())
                    .participantContextId(PARTICIPANT_CONTEXT_ID);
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

        @Order(0)
        @RegisterExtension
        static final OauthServerEndToEndExtension AUTH_SERVER_EXTENSION = OauthServerEndToEndExtension.Builder.newInstance().build();

        @Order(1)
        @RegisterExtension
        static RuntimeExtension runtime = ComponentRuntimeExtension.Builder.newInstance()
                .name(Runtimes.ControlPlane.NAME)
                .modules(Runtimes.ControlPlane.VIRTUAL_MODULES)
                .endpoints(Runtimes.ControlPlane.ENDPOINTS.build())
                .configurationProvider(Runtimes.ControlPlane::config)
                .configurationProvider(AUTH_SERVER_EXTENSION::getConfig)
                .paramProvider(ManagementEndToEndV5TestContext.class, ManagementEndToEndV5TestContext::forContext)
                .build();
    }

    @Nested
    @PostgresqlIntegrationTest
    class Postgres extends Tests {

        @Order(0)
        @RegisterExtension
        static final OauthServerEndToEndExtension AUTH_SERVER_EXTENSION = OauthServerEndToEndExtension.Builder.newInstance().build();

        @RegisterExtension
        @Order(0)
        static final PostgresqlEndToEndExtension POSTGRES_EXTENSION = new PostgresqlEndToEndExtension().withMigrations("controlplane");

        @Order(1)
        @RegisterExtension
        static final BeforeAllCallback SETUP = context -> {
            POSTGRES_EXTENSION.createDatabase(Runtimes.ControlPlane.NAME.toLowerCase());
        };


        @Order(2)
        @RegisterExtension
        static RuntimeExtension runtime = ComponentRuntimeExtension.Builder.newInstance()
                .name(Runtimes.ControlPlane.NAME)
                .modules(Runtimes.ControlPlane.VIRTUAL_MODULES)
                .modules(Runtimes.ControlPlane.VIRTUAL_SQL_MODULES)
                .endpoints(Runtimes.ControlPlane.ENDPOINTS.build())
                .configurationProvider(Runtimes.ControlPlane::config)
                .configurationProvider(() -> POSTGRES_EXTENSION.configFor(Runtimes.ControlPlane.NAME.toLowerCase()))
                .configurationProvider(AUTH_SERVER_EXTENSION::getConfig)
                .paramProvider(ManagementEndToEndV5TestContext.class, ManagementEndToEndV5TestContext::forContext)
                .build();

    }

}
