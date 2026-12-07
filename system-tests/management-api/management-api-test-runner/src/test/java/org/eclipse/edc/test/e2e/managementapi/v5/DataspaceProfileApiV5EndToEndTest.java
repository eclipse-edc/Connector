/*
 *  Copyright (c) 2026 Metaform Systems, Inc.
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
import jakarta.json.JsonObject;
import org.eclipse.edc.api.authentication.OauthServer;
import org.eclipse.edc.api.authentication.OauthServerEndToEndExtension;
import org.eclipse.edc.junit.annotations.EndToEndTest;
import org.eclipse.edc.junit.annotations.PostgresqlIntegrationTest;
import org.eclipse.edc.junit.extensions.ComponentRuntimeExtension;
import org.eclipse.edc.junit.extensions.RuntimeExtension;
import org.eclipse.edc.participantcontext.spi.service.ParticipantContextService;
import org.eclipse.edc.protocol.spi.service.DataspaceProfileService;
import org.eclipse.edc.spi.query.QuerySpec;
import org.eclipse.edc.sql.testfixtures.PostgresqlEndToEndExtension;
import org.eclipse.edc.test.e2e.managementapi.Runtimes;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.UUID;

import static jakarta.json.Json.createArrayBuilder;
import static jakarta.json.Json.createObjectBuilder;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.CONTEXT;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.TYPE;
import static org.eclipse.edc.spi.constants.CoreConstants.EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2;
import static org.eclipse.edc.test.e2e.managementapi.v5.TestFunction.createParticipant;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;

public class DataspaceProfileApiV5EndToEndTest {

    @SuppressWarnings("JUnitMalformedDeclaration")
    abstract static class Tests {

        @AfterEach
        void tearDown(DataspaceProfileService service) {
            service.search(QuerySpec.none()).getContent()
                    .forEach(profile -> service.deleteById(profile.getName()));
        }

        @Test
        void createGetQueryDelete(ManagementEndToEndV5TestContext context, OauthServer authServer) {
            var token = authServer.createAdminToken();
            var name = "custom-profile";

            context.baseRequest(token)
                    .contentType(ContentType.JSON)
                    .body(profileJson(name))
                    .post("/v5/dataspaceprofiles")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200)
                    .body("@type", equalTo("DataspaceProfile"))
                    .body("name", equalTo(name));

            context.baseRequest(token)
                    .contentType(ContentType.JSON)
                    .get("/v5/dataspaceprofiles/" + name)
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200)
                    .body("name", equalTo(name))
                    .body("protocol.version", equalTo("2025-1"))
                    .body("protocol.binding", equalTo("HTTPS"))
                    .body("protocol.path", equalTo("/" + name))
                    .body("protocol.namespace", equalTo("https://w3id.org/dspace/2025/1/"))
                    .body("jsonLdContextsUrl", equalTo(List.of("https://w3id.org/dspace/2025/1/context.jsonld")))
                    .body("trustedIssuers.size()", equalTo(1))
                    .body("trustedIssuers[0].'@id'", equalTo("did:web:trusted.issuer"))
                    .body("trustedIssuers[0].supportedTypes", equalTo(List.of("MembershipCredential")));

            context.baseRequest(token)
                    .contentType(ContentType.JSON)
                    .body(context.query())
                    .post("/v5/dataspaceprofiles/request")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200)
                    .body("size()", equalTo(1))
                    .body("name", hasItem(name));

            context.baseRequest(token)
                    .delete("/v5/dataspaceprofiles/" + name)
                    .then()
                    .log().ifValidationFails()
                    .statusCode(204);

            context.baseRequest(token)
                    .get("/v5/dataspaceprofiles/" + name)
                    .then()
                    .statusCode(404);
        }

        @Test
        void update(ManagementEndToEndV5TestContext context, OauthServer authServer) {
            var token = authServer.createAdminToken();
            var name = "custom-profile";

            context.baseRequest(token)
                    .contentType(ContentType.JSON)
                    .body(profileJson(name))
                    .post("/v5/dataspaceprofiles")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200);

            var updated = createObjectBuilder()
                    .add(CONTEXT, createArrayBuilder().add(EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2))
                    .add(TYPE, "DataspaceProfile")
                    .add("name", name)
                    .add("protocol", createObjectBuilder()
                            .add("version", "2025-1")
                            .add("path", "/" + name)
                            .add("binding", "HTTP")
                            .add("namespace", "https://w3id.org/dspace/2025/1/"))
                    .add("jsonLdContextsUrl", createArrayBuilder().add("https://w3id.org/dspace/2025/1/context.jsonld"))
                    .build();

            context.baseRequest(token)
                    .contentType(ContentType.JSON)
                    .body(updated)
                    .put("/v5/dataspaceprofiles")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(204);

            context.baseRequest(token)
                    .contentType(ContentType.JSON)
                    .get("/v5/dataspaceprofiles/" + name)
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200)
                    .body("protocol.binding", equalTo("HTTP"));
        }

        @Test
        void update_shouldReturnNotFound_whenMissing(ManagementEndToEndV5TestContext context, OauthServer authServer) {
            var token = authServer.createAdminToken();

            context.baseRequest(token)
                    .contentType(ContentType.JSON)
                    .body(profileJson("unknown-profile"))
                    .put("/v5/dataspaceprofiles")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(404);
        }

        @Test
        void create_shouldReturnConflict_whenProfileAlreadyExists(ManagementEndToEndV5TestContext context, OauthServer authServer) {
            var token = authServer.createAdminToken();
            var name = "duplicate-profile";

            context.baseRequest(token)
                    .contentType(ContentType.JSON)
                    .body(profileJson(name))
                    .post("/v5/dataspaceprofiles")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200);

            context.baseRequest(token)
                    .contentType(ContentType.JSON)
                    .body(profileJson(name))
                    .post("/v5/dataspaceprofiles")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(409);
        }

        @Test
        void delete_shouldReturnNotFound_whenMissing(ManagementEndToEndV5TestContext context, OauthServer authServer) {
            var token = authServer.createAdminToken();

            context.baseRequest(token)
                    .delete("/v5/dataspaceprofiles/unknown")
                    .then()
                    .statusCode(404);
        }

        @Test
        void create_shouldReturnBadRequest_whenSchemaInvalid(ManagementEndToEndV5TestContext context, OauthServer authServer) {
            var token = authServer.createAdminToken();

            // missing the required "protocol" object, so the schema validation must reject it
            var invalidProfile = createObjectBuilder()
                    .add(CONTEXT, createArrayBuilder().add(EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2))
                    .add(TYPE, "DataspaceProfile")
                    .add("name", "invalid-profile")
                    .build();

            context.baseRequest(token)
                    .contentType(ContentType.JSON)
                    .body(invalidProfile)
                    .post("/v5/dataspaceprofiles")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(400);
        }

        @Test
        void mutatingEndpoints_shouldReturnForbidden_whenTokenIsNotAdmin(ManagementEndToEndV5TestContext context, OauthServer authServer,
                                                                        ParticipantContextService participantContextService) {
            var participantId = UUID.randomUUID().toString();
            createParticipant(participantContextService, participantId);
            var writeToken = authServer.createToken(participantId, "management-api:write");
            var name = "forbidden-profile";

            context.baseRequest(writeToken)
                    .contentType(ContentType.JSON)
                    .body(profileJson(name))
                    .post("/v5/dataspaceprofiles")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(403);

            context.baseRequest(writeToken)
                    .contentType(ContentType.JSON)
                    .body(profileJson(name))
                    .put("/v5/dataspaceprofiles")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(403);

            context.baseRequest(writeToken)
                    .delete("/v5/dataspaceprofiles/" + name)
                    .then()
                    .log().ifValidationFails()
                    .statusCode(403);
        }

        private JsonObject profileJson(String name) {
            return createObjectBuilder()
                    .add(CONTEXT, createArrayBuilder().add(EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2))
                    .add(TYPE, "DataspaceProfile")
                    .add("name", name)
                    .add("protocol", createObjectBuilder()
                            .add("version", "2025-1")
                            .add("path", "/" + name)
                            .add("binding", "HTTPS")
                            .add("namespace", "https://w3id.org/dspace/2025/1/"))
                    .add("jsonLdContextsUrl", createArrayBuilder().add("https://w3id.org/dspace/2025/1/context.jsonld"))
                    .add("trustedIssuers", createArrayBuilder().add(
                            createObjectBuilder()
                                    .add("@id", "did:web:trusted.issuer")
                                    .add("supportedTypes", createArrayBuilder().add("MembershipCredential"))
                    ))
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
