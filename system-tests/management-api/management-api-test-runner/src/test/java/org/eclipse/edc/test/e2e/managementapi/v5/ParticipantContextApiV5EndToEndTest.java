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

import org.eclipse.edc.api.authentication.OauthServer;
import org.eclipse.edc.api.authentication.OauthServerEndToEndExtension;
import org.eclipse.edc.connector.controlplane.asset.spi.domain.Asset;
import org.eclipse.edc.connector.controlplane.asset.spi.index.AssetIndex;
import org.eclipse.edc.controlplane.DataAddress;
import org.eclipse.edc.junit.annotations.EndToEndTest;
import org.eclipse.edc.junit.annotations.PostgresqlIntegrationTest;
import org.eclipse.edc.junit.extensions.ComponentRuntimeExtension;
import org.eclipse.edc.junit.extensions.RuntimeExtension;
import org.eclipse.edc.participantcontext.spi.config.model.ParticipantContextConfiguration;
import org.eclipse.edc.participantcontext.spi.config.store.ParticipantContextConfigStore;
import org.eclipse.edc.participantcontext.spi.service.ParticipantContextService;
import org.eclipse.edc.participantcontext.spi.store.ParticipantContextStore;
import org.eclipse.edc.spi.query.QuerySpec;
import org.eclipse.edc.sql.testfixtures.PostgresqlEndToEndExtension;
import org.eclipse.edc.test.e2e.managementapi.Runtimes;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Map;

import static io.restassured.http.ContentType.JSON;
import static jakarta.json.Json.createObjectBuilder;
import static java.util.stream.IntStream.range;
import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.CONTEXT;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.ID;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.TYPE;
import static org.eclipse.edc.junit.assertions.AbstractResultAssert.assertThat;
import static org.eclipse.edc.participantcontext.spi.types.ParticipantContextState.ACTIVATED;
import static org.eclipse.edc.participantcontext.spi.types.ParticipantContextState.CREATED;
import static org.eclipse.edc.participantcontext.spi.types.ParticipantContextState.DEACTIVATED;
import static org.eclipse.edc.test.e2e.managementapi.v5.TestFunction.createParticipant;
import static org.eclipse.edc.test.e2e.managementapi.v5.TestFunction.jsonLdContext;
import static org.eclipse.edc.test.e2e.managementapi.v5.TestFunction.participantContext;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.not;

public class ParticipantContextApiV5EndToEndTest {

    @SuppressWarnings("JUnitMalformedDeclaration")
    abstract static class Tests {


        @AfterEach
        void tearDown(ParticipantContextService pcService, ParticipantContextStore participantContextStore) {
            pcService.search(QuerySpec.none()).getContent()
                    .forEach(pc -> participantContextStore.deleteById(pc.getId()).getContent());

        }

        @Test
        void create(ManagementEndToEndV5TestContext context, OauthServer authServer) {
            var participantContextId = "test-user";

            var body = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "ParticipantContext")
                    .add(ID, participantContextId)
                    .add("identity", participantContextId)
                    .add("properties", createObjectBuilder().add("test", "test"))
                    .build()
                    .toString();

            var token = authServer.createAdminToken();

            var su = context.baseRequest(token)
                    .contentType(JSON)
                    .body(body)
                    .post("/v5/participants")
                    .then()
                    .statusCode(200)
                    .extract().body().as(Map.class);
            assertThat(su.get("@id")).isEqualTo(participantContextId);
        }

        @Test
        void create_validationFails(ManagementEndToEndV5TestContext context, OauthServer authServer) {

            var body = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "ParticipantContext")
                    .add("properties", "invalidValue") // should be an object
                    .build()
                    .toString();

            var token = authServer.createAdminToken();

            context.baseRequest(token)
                    .contentType(JSON)
                    .body(body)
                    .post("/v5/participants")
                    .then()
                    .statusCode(400)
                    .body("[0].message", equalTo("string found, object expected"))
                    .body("[0].path", equalTo("/properties"));
        }

        @Test
        void create_notAuthorized(ManagementEndToEndV5TestContext context, OauthServer authServer, ParticipantContextService srv) {
            var participantContextId = "test-user";
            createParticipant(srv, participantContextId);

            var body = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "ParticipantContext")
                    .add(ID, participantContextId)
                    .add("properties", createObjectBuilder().add("test", "test"))
                    .build()
                    .toString();

            var token = authServer.createToken(participantContextId);

            context.baseRequest(token)
                    .contentType(JSON)
                    .body(body)
                    .post("/v5/participants")
                    .then()
                    .statusCode(403);

        }

        @Test
        void getParticipantContext(ManagementEndToEndV5TestContext context, OauthServer authServer, ParticipantContextService srv) {
            var participantContextId = "test-user";
            Map<String, Object> properties = Map.of("key1", "value1", "key2", "value2");
            createParticipant(srv, participantContextId, properties);

            var token = authServer.createAdminToken();

            var su = context.baseRequest(token)
                    .get("/v5/participants/" + participantContextId)
                    .then()
                    .statusCode(200)
                    .extract().body().as(Map.class);
            assertThat(su.get("@id")).isEqualTo(participantContextId);
            assertThat(su.get("properties")).isEqualTo(properties);
        }

        @Test
        void getParticipantContext_notAuthorized(ManagementEndToEndV5TestContext context, OauthServer authServer, ParticipantContextService srv) {
            var participantContextId = "test-user";
            createParticipant(srv, participantContextId);

            var token = authServer.createToken(participantContextId);

            context.baseRequest(token)
                    .get("/v5/participants/" + participantContextId)
                    .then()
                    .statusCode(403);

        }

        @Test
        void update(ManagementEndToEndV5TestContext context, OauthServer authServer, ParticipantContextService service) {
            var participantContextId = "test-user";

            service.createParticipantContext(participantContext(participantContextId));

            var props = Map.of("newKey", "newValue");
            var body = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "ParticipantContext")
                    .add(ID, participantContextId)
                    .add("identity", participantContextId)
                    .add("properties", createObjectBuilder(props))
                    .build()
                    .toString();

            var token = authServer.createAdminToken();

            context.baseRequest(token)
                    .contentType(JSON)
                    .body(body)
                    .put("/v5/participants/" + participantContextId)
                    .then()
                    .statusCode(204);

            var ctx = service.getParticipantContext(participantContextId).orElseThrow(f -> new AssertionError("Participant not found"));

            assertThat(ctx.getProperties()).isEqualTo(props);
        }

        @Test
        void update_shouldKeepState(ManagementEndToEndV5TestContext context, OauthServer authServer, ParticipantContextService service) {
            var participantContextId = "test-user";
            service.createParticipantContext(participantContext(participantContextId));
            service.deactivateParticipantContext(participantContextId);

            var body = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "ParticipantContext")
                    .add(ID, participantContextId)
                    .add("identity", participantContextId)
                    .add("properties", createObjectBuilder(Map.of("newKey", "newValue")))
                    .build()
                    .toString();

            context.baseRequest(authServer.createAdminToken())
                    .contentType(JSON)
                    .body(body)
                    .put("/v5/participants/" + participantContextId)
                    .then()
                    .statusCode(204);

            var ctx = service.getParticipantContext(participantContextId).orElseThrow(f -> new AssertionError("Participant not found"));
            assertThat(ctx.getStateAsEnum()).isEqualTo(DEACTIVATED);
            assertThat(ctx.getProperties()).containsEntry("newKey", "newValue");
        }

        @Test
        void update_validationFails(ManagementEndToEndV5TestContext context, OauthServer authServer) {

            var body = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "ParticipantContext")
                    .add("properties", "invalidValue") // should be an object
                    .build()
                    .toString();

            var token = authServer.createAdminToken();

            context.baseRequest(token)
                    .contentType(JSON)
                    .body(body)
                    .put("/v5/participants/1")
                    .then()
                    .statusCode(400)
                    .body("[0].message", equalTo("string found, object expected"))
                    .body("[0].path", equalTo("/properties"));
        }

        @Test
        void update_notAuthorized(ManagementEndToEndV5TestContext context, OauthServer authServer, ParticipantContextService srv) {
            var participantContextId = "test-user";
            createParticipant(srv, participantContextId);

            var body = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "ParticipantContext")
                    .add(ID, participantContextId)
                    .add("properties", createObjectBuilder().add("test", "test"))
                    .build()
                    .toString();

            var token = authServer.createToken(participantContextId);

            context.baseRequest(token)
                    .contentType(JSON)
                    .body(body)
                    .put("/v5/participants/1")
                    .then()
                    .statusCode(403);

        }

        @Test
        void deactivate_shouldRejectParticipantToken(ManagementEndToEndV5TestContext context, OauthServer authServer, ParticipantContextService service) {
            var participantContextId = "test-user";
            createParticipant(service, participantContextId);
            var participantToken = authServer.createToken(participantContextId);
            var query = context.query().toString();

            context.baseRequest(participantToken)
                    .contentType(JSON)
                    .body(query)
                    .post("/v5/participants/" + participantContextId + "/assets/request")
                    .then()
                    .statusCode(200);

            context.baseRequest(authServer.createAdminToken())
                    .contentType(JSON)
                    .post("/v5/participants/" + participantContextId + "/deactivate")
                    .then()
                    .statusCode(204);

            assertThat(service.getParticipantContext(participantContextId).getContent().getStateAsEnum()).isEqualTo(DEACTIVATED);
            context.baseRequest(participantToken)
                    .contentType(JSON)
                    .body(query)
                    .post("/v5/participants/" + participantContextId + "/assets/request")
                    .then()
                    .statusCode(401);
        }

        @Test
        void activate(ManagementEndToEndV5TestContext context, OauthServer authServer, ParticipantContextService service) {
            var participantContextId = "test-user";
            createParticipant(service, participantContextId);

            context.baseRequest(authServer.createAdminToken())
                    .contentType(JSON)
                    .post("/v5/participants/" + participantContextId + "/activate")
                    .then()
                    .statusCode(204);

            assertThat(service.getParticipantContext(participantContextId).getContent().getStateAsEnum()).isEqualTo(ACTIVATED);
        }

        @Test
        void deactivate_notAuthorized(ManagementEndToEndV5TestContext context, OauthServer authServer, ParticipantContextService service) {
            var participantContextId = "test-user";
            createParticipant(service, participantContextId);

            context.baseRequest(authServer.createToken(participantContextId))
                    .contentType(JSON)
                    .post("/v5/participants/" + participantContextId + "/deactivate")
                    .then()
                    .statusCode(403);

            assertThat(service.getParticipantContext(participantContextId).getContent().getStateAsEnum()).isNotEqualTo(DEACTIVATED);
        }

        @Test
        void deactivate_notFound(ManagementEndToEndV5TestContext context, OauthServer authServer) {
            context.baseRequest(authServer.createAdminToken())
                    .contentType(JSON)
                    .post("/v5/participants/unknown/deactivate")
                    .then()
                    .statusCode(404);
        }

        @Test
        void delete_shouldDelete_whenActivated(ManagementEndToEndV5TestContext context, OauthServer authServer, ParticipantContextService service) {
            var participantContextId = "test-user";
            createParticipant(service, participantContextId);

            context.baseRequest(authServer.createAdminToken())
                    .delete("/v5/participants/" + participantContextId)
                    .then()
                    .statusCode(204);

            assertThat(service.getParticipantContext(participantContextId)).isFailed();
        }

        @Test
        void delete_shouldFail_untilTheDataIsDeleted(ManagementEndToEndV5TestContext context, OauthServer authServer, ParticipantContextService service,
                                                     ParticipantContextConfigStore configStore, AssetIndex assetIndex) {
            var participantContextId = "test-user";
            createParticipant(service, participantContextId);
            configStore.save(ParticipantContextConfiguration.Builder.newInstance()
                    .participantContextId(participantContextId)
                    .entries(Map.of("key", "value"))
                    .build());
            assetIndex.create(Asset.Builder.newInstance()
                    .id("test-asset")
                    .dataAddress(DataAddress.Builder.newInstance().type("test").build())
                    .participantContextId(participantContextId)
                    .build());

            context.baseRequest(authServer.createAdminToken())
                    .delete("/v5/participants/" + participantContextId)
                    .then()
                    .statusCode(409)
                    .body("[0].message", containsString("config, assets"));

            context.baseRequest(authServer.createAdminToken())
                    .delete("/v5/participants/" + participantContextId + "/config")
                    .then()
                    .statusCode(204);
            assertThat(configStore.get(participantContextId)).isNull();

            context.baseRequest(authServer.createAdminToken())
                    .delete("/v5/participants/" + participantContextId)
                    .then()
                    .statusCode(409)
                    .body("[0].message", containsString("assets"))
                    .body("[0].message", not(containsString("config")));

            assetIndex.deleteById(participantContextId, "test-asset");

            context.baseRequest(authServer.createAdminToken())
                    .delete("/v5/participants/" + participantContextId)
                    .then()
                    .statusCode(204);

            context.baseRequest(authServer.createAdminToken())
                    .get("/v5/participants/" + participantContextId)
                    .then()
                    .statusCode(404);
        }

        @Test
        void delete_shouldDelete_whenCreated(ManagementEndToEndV5TestContext context, OauthServer authServer, ParticipantContextService service) {
            var participantContextId = "test-user";
            service.createParticipantContext(participantContext(participantContextId).toBuilder().state(CREATED).build())
                    .orElseThrow(f -> new AssertionError(f.getFailureDetail()));

            context.baseRequest(authServer.createAdminToken())
                    .delete("/v5/participants/" + participantContextId)
                    .then()
                    .statusCode(204);

            assertThat(service.getParticipantContext(participantContextId)).isFailed();
        }

        @Test
        void deleteConfig_shouldDelete_whenTheParticipantContextIsDeleted(ManagementEndToEndV5TestContext context, OauthServer authServer,
                                                                           ParticipantContextConfigStore configStore) {
            var participantContextId = "deleted-user";
            configStore.save(ParticipantContextConfiguration.Builder.newInstance()
                    .participantContextId(participantContextId)
                    .entries(Map.of("key", "value"))
                    .build());

            context.baseRequest(authServer.createAdminToken())
                    .delete("/v5/participants/" + participantContextId + "/config")
                    .then()
                    .statusCode(204);

            assertThat(configStore.get(participantContextId)).isNull();

            context.baseRequest(authServer.createAdminToken())
                    .delete("/v5/participants/" + participantContextId + "/config")
                    .then()
                    .statusCode(404);
        }

        @Test
        void deleteConfig_notAuthorized(ManagementEndToEndV5TestContext context, OauthServer authServer, ParticipantContextService service,
                                        ParticipantContextConfigStore configStore) {
            var participantContextId = "test-user";
            createParticipant(service, participantContextId);
            configStore.save(ParticipantContextConfiguration.Builder.newInstance()
                    .participantContextId(participantContextId)
                    .entries(Map.of("key", "value"))
                    .build());

            context.baseRequest(authServer.createToken(participantContextId))
                    .delete("/v5/participants/" + participantContextId + "/config")
                    .then()
                    .statusCode(403);

            assertThat(configStore.get(participantContextId)).isNotNull();
            configStore.delete(participantContextId);
        }

        @Test
        void query(ManagementEndToEndV5TestContext context, OauthServer authServer, ParticipantContextService service) {

            range(0, 10).forEach(i -> {
                var participantContextId = "user" + i;
                service.createParticipantContext(participantContext(participantContextId));
            });

            var token = authServer.createAdminToken();
            context.baseRequest(token)
                    .contentType(JSON)
                    .get("/v5/participants")
                    .then()
                    .statusCode(200)
                    .body("size()", equalTo(10));
        }

        @Test
        void query_withPaging(ManagementEndToEndV5TestContext context, OauthServer authServer, ParticipantContextService service) {

            range(0, 10).forEach(i -> {
                var participantContextId = "user" + i;
                service.createParticipantContext(participantContext(participantContextId));
            });

            var token = authServer.createAdminToken();
            context.baseRequest(token)
                    .contentType(JSON)
                    .get("/v5/participants?offset=2&limit=4")
                    .then()
                    .statusCode(200)
                    .body("size()", equalTo(4));
        }

        @Test
        void query_notAuthorized(ManagementEndToEndV5TestContext context, OauthServer authServer, ParticipantContextService service) {

            var otherParticipantId = "test-user";
            createParticipant(service, otherParticipantId);

            range(0, 10).forEach(i -> {
                var participantContextId = "user" + i;
                service.createParticipantContext(participantContext(participantContextId));
            });

            var token = authServer.createToken(otherParticipantId);

            context.baseRequest(token)
                    .contentType(JSON)
                    .get("/v5/participants")
                    .then()
                    .statusCode(403);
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
                .paramProvider(ManagementEndToEndV5TestContext.class, ManagementEndToEndV5TestContext::forContext)
                .configurationProvider(AUTH_SERVER_EXTENSION::getConfig)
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
