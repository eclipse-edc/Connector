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

import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.JsonValue;
import org.assertj.core.api.Assertions;
import org.eclipse.edc.api.authentication.OauthServer;
import org.eclipse.edc.api.authentication.OauthServerEndToEndExtension;
import org.eclipse.edc.connector.controlplane.policy.spi.store.PolicyDefinitionStore;
import org.eclipse.edc.junit.annotations.EndToEndTest;
import org.eclipse.edc.junit.annotations.PostgresqlIntegrationTest;
import org.eclipse.edc.junit.extensions.ComponentRuntimeExtension;
import org.eclipse.edc.junit.extensions.RuntimeExtension;
import org.eclipse.edc.participantcontext.spi.service.ParticipantContextService;
import org.eclipse.edc.participantcontext.spi.store.ParticipantContextStore;
import org.eclipse.edc.policy.cel.model.CelExpression;
import org.eclipse.edc.policy.cel.service.CelPolicyExpressionService;
import org.eclipse.edc.policy.cel.store.CelExpressionStore;
import org.eclipse.edc.policy.model.Operator;
import org.eclipse.edc.spi.query.QuerySpec;
import org.eclipse.edc.spi.system.configuration.Config;
import org.eclipse.edc.spi.system.configuration.ConfigFactory;
import org.eclipse.edc.sql.testfixtures.PostgresqlEndToEndExtension;
import org.eclipse.edc.test.e2e.managementapi.Runtimes;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static io.restassured.http.ContentType.JSON;
import static jakarta.json.Json.createArrayBuilder;
import static jakarta.json.Json.createObjectBuilder;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.CONTEXT;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.ID;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.TYPE;
import static org.eclipse.edc.junit.assertions.AbstractResultAssert.assertThat;
import static org.eclipse.edc.spi.constants.CoreConstants.EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2;
import static org.eclipse.edc.spi.constants.CoreConstants.EDC_NAMESPACE;
import static org.eclipse.edc.spi.query.Criterion.criterion;
import static org.eclipse.edc.test.e2e.managementapi.v5.TestFunction.createParticipant;
import static org.eclipse.edc.test.e2e.managementapi.v5.TestFunction.jsonLdContext;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.matchesRegex;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.params.provider.Arguments.arguments;


public class CelExpressionApiV5EndToEndTest {

    private static final String CONFIGURED_EXPRESSION_ID = "configured-expression";

    private static Config configuredExpression() {
        return ConfigFactory.fromMap(Map.of(
                "edc.policy.cel.expressions.configured.id", CONFIGURED_EXPRESSION_ID,
                "edc.policy.cel.expressions.configured.left.operand", "https://example.org/policy/configured",
                "edc.policy.cel.expressions.configured.expression", "ctx.partners.byIdentity(ctx.agent.id).inGroup(this.rightOperand)",
                "edc.policy.cel.expressions.configured.description", "Loaded from configuration",
                "edc.policy.cel.expressions.configured.scopes", "catalog,contract.negotiation",
                "edc.policy.cel.expressions.configured.actions", "https://example.org/policy/configured-action",
                "edc.policy.cel.expressions.configured.supported.operators", "EQ,IN"));
    }

    @SuppressWarnings("JUnitMalformedDeclaration")
    abstract static class Tests {

        private static final String PARTICIPANT_CONTEXT_ID = "test-participant";
        protected String adminToken;

        private CelExpression expression(String leftOperand, String expr) {
            return expressionBuilder(leftOperand, expr).build();
        }

        private CelExpression.Builder expressionBuilder(String leftOperand, String expr) {
            return CelExpression.Builder.newInstance().id(UUID.randomUUID().toString())
                    .leftOperand(leftOperand)
                    .expression(expr)
                    .description("description");
        }

        private JsonObject policyDefinition(String leftOperand, String operator) {
            return createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "PolicyDefinition")
                    .add("policy", createObjectBuilder()
                            .add(TYPE, "Set")
                            .add("permission", createArrayBuilder()
                                    .add(createObjectBuilder()
                                            .add("action", "use")
                                            .add("constraint", createArrayBuilder()
                                                    .add(createObjectBuilder()
                                                            .add("leftOperand", leftOperand)
                                                            .add("operator", operator)
                                                            .add("rightOperand", "value"))))))
                    .build();
        }

        @BeforeEach
        void setup(OauthServer authServer, ParticipantContextService participantContextService) {
            createParticipant(participantContextService, PARTICIPANT_CONTEXT_ID);

            adminToken = authServer.createAdminToken();
        }

        @AfterEach
        void teardown(PolicyDefinitionStore store, ParticipantContextStore participantContextStore) {
            participantContextStore.deleteById(PARTICIPANT_CONTEXT_ID)
                    .orElseThrow(f -> new AssertionError(f.getFailureDetail()));

            store.findAll(QuerySpec.none()).forEach(pd -> store.delete(pd.getParticipantContextId(), pd.getId()));
        }

        @Test
        void configuredExpression_isLoadedAtStartup(CelPolicyExpressionService service) {
            assertThat(service.findById(CONFIGURED_EXPRESSION_ID)).isSucceeded()
                    .satisfies(expression -> {
                        Assertions.assertThat(expression.getLeftOperand()).isEqualTo("https://example.org/policy/configured");
                        Assertions.assertThat(expression.getExpression()).isEqualTo("ctx.partners.byIdentity(ctx.agent.id).inGroup(this.rightOperand)");
                        Assertions.assertThat(expression.getScopes()).containsExactlyInAnyOrder("catalog", "contract.negotiation");
                        Assertions.assertThat(expression.getActions()).containsExactly("https://example.org/policy/configured-action");
                        Assertions.assertThat(expression.getSupportedOperators()).containsExactlyInAnyOrder(Operator.EQ, Operator.IS_PART_OF);
                    });
        }

        @Test
        void create(ManagementEndToEndV5TestContext context, CelPolicyExpressionService service) {
            var requestBody = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "CelExpression")
                    .add("leftOperand", "leftOperand")
                    .add("expression", "ctx.agent.id == 'agent-123'")
                    .add("description", "desc")
                    .build();

            var id = context.baseRequest(adminToken)
                    .body(requestBody.toString())
                    .contentType(JSON)
                    .post("/v5/celexpressions")
                    .then()
                    .log().ifValidationFails()
                    .contentType(JSON)
                    .statusCode(200)
                    .extract().jsonPath().getString(ID);

            assertThat(service.findById(id)).isSucceeded()
                    .satisfies(c -> {
                        Assertions.assertThat(c.getId()).isEqualTo(id);
                    });

        }

        @Test
        void create_withSupportedOperators(ManagementEndToEndV5TestContext context, CelPolicyExpressionService service) {
            var requestBody = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "CelExpression")
                    .add("leftOperand", "leftOperand")
                    .add("expression", "ctx.agent.id == 'agent-123'")
                    .add("description", "desc")
                    .add("supportedOperators", createArrayBuilder().add("EQ").add("IS_PART_OF"))
                    .build();

            var id = context.baseRequest(adminToken)
                    .body(requestBody.toString())
                    .contentType(JSON)
                    .post("/v5/celexpressions")
                    .then()
                    .log().ifValidationFails()
                    .contentType(JSON)
                    .statusCode(200)
                    .extract().jsonPath().getString(ID);

            assertThat(service.findById(id)).isSucceeded()
                    .satisfies(c -> Assertions.assertThat(c.getSupportedOperators()).containsExactlyInAnyOrder(Operator.EQ, Operator.IS_PART_OF));

            context.baseRequest(adminToken)
                    .contentType(JSON)
                    .get("/v5/celexpressions/" + id)
                    .then()
                    .log().ifError()
                    .statusCode(200)
                    .body("supportedOperators", containsInAnyOrder("EQ", "IS_PART_OF"));
        }

        @Test
        void create_withInvalidSupportedOperator(ManagementEndToEndV5TestContext context) {
            var requestBody = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "CelExpression")
                    .add("leftOperand", "leftOperand")
                    .add("expression", "ctx.agent.id == 'agent-123'")
                    .add("description", "desc")
                    .add("supportedOperators", createArrayBuilder().add("eq"))
                    .build();

            context.baseRequest(adminToken)
                    .body(requestBody.toString())
                    .contentType(JSON)
                    .post("/v5/celexpressions")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(400);
        }

        @Test
        void createPolicyDefinition_whenOperatorSupported(ManagementEndToEndV5TestContext context, OauthServer authServer, CelPolicyExpressionService service) {
            var leftOperand = EDC_NAMESPACE + "celOperand-" + UUID.randomUUID();
            service.create(expressionBuilder(leftOperand, "this.rightOperand == 'value'")
                            .supportedOperators(Set.of(Operator.EQ, Operator.IS_PART_OF))
                            .build())
                    .orElseThrow(f -> new AssertionError(f.getFailureDetail()));

            context.baseRequest(authServer.createToken(PARTICIPANT_CONTEXT_ID))
                    .body(policyDefinition(leftOperand, "eq").toString())
                    .contentType(JSON)
                    .post("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/policydefinitions")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200);
        }

        @Test
        void createPolicyDefinition_whenOperatorNotSupported(ManagementEndToEndV5TestContext context, OauthServer authServer, CelPolicyExpressionService service) {
            var leftOperand = EDC_NAMESPACE + "celOperand-" + UUID.randomUUID();
            service.create(expressionBuilder(leftOperand, "this.rightOperand == 'value'")
                            .supportedOperators(Set.of(Operator.EQ, Operator.IS_PART_OF))
                            .build())
                    .orElseThrow(f -> new AssertionError(f.getFailureDetail()));

            context.baseRequest(authServer.createToken(PARTICIPANT_CONTEXT_ID))
                    .body(policyDefinition(leftOperand, "neq").toString())
                    .contentType(JSON)
                    .post("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/policydefinitions")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(400)
                    .contentType(JSON)
                    .body("size()", is(1))
                    .body("[0].message", is("No CEL expression registered for left operand '%s' supports operator 'NEQ'".formatted(leftOperand)));
        }

        @Test
        void createPolicyDefinition_whenAnyExpressionSupportsOperator(ManagementEndToEndV5TestContext context, OauthServer authServer, CelPolicyExpressionService service) {
            var leftOperand = EDC_NAMESPACE + "celOperand-" + UUID.randomUUID();
            service.create(expressionBuilder(leftOperand, "this.rightOperand == 'value'")
                            .supportedOperators(Set.of(Operator.EQ))
                            .build())
                    .orElseThrow(f -> new AssertionError(f.getFailureDetail()));
            service.create(expressionBuilder(leftOperand, "this.rightOperand != 'value'")
                            .supportedOperators(Set.of(Operator.NEQ))
                            .build())
                    .orElseThrow(f -> new AssertionError(f.getFailureDetail()));

            context.baseRequest(authServer.createToken(PARTICIPANT_CONTEXT_ID))
                    .body(policyDefinition(leftOperand, "neq").toString())
                    .contentType(JSON)
                    .post("/v5/participants/" + PARTICIPANT_CONTEXT_ID + "/policydefinitions")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200);
        }

        @Test
        void create_validationFails(ManagementEndToEndV5TestContext context) {
            var requestBody = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "CelExpression")
                    .build();

            context.baseRequest(adminToken)
                    .body(requestBody.toString())
                    .contentType(JSON)
                    .post("/v5/celexpressions")
                    .then()
                    .log().ifValidationFails()
                    .contentType(JSON)
                    .statusCode(400);
        }

        @Test
        void create_notAdmin(ManagementEndToEndV5TestContext context, OauthServer authServer) {
            var requestBody = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "CelExpression")
                    .add("leftOperand", "leftOperand")
                    .add("expression", "ctx.agent.id == 'agent-123'")
                    .build();

            var token = authServer.createToken(PARTICIPANT_CONTEXT_ID, Map.of("scope", "management-api:write"));

            context.baseRequest(token)
                    .body(requestBody.toString())
                    .contentType(JSON)
                    .post("/v5/celexpressions")
                    .then()
                    .log().ifError()
                    .statusCode(403)
                    .body(matchesRegex("(?s).*Required scope.*management-api:admin.*missing.*"));
        }

        @Test
        void get(ManagementEndToEndV5TestContext context, CelExpressionStore store) {
            var expr = expression("leftOperand", "ctx.agent.id == 'agent-123'");
            store.create(expr)
                    .orElseThrow(f -> new AssertionError(f.getFailureDetail()));

            context.baseRequest(adminToken)
                    .contentType(JSON)
                    .get("/v5/celexpressions/" + expr.getId())
                    .then()
                    .log().ifError()
                    .statusCode(200)
                    .body(ID, is(expr.getId()))
                    .body(CONTEXT, contains(EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2))
                    .body("leftOperand", is(expr.getLeftOperand()))
                    .body("expression", is(expr.getExpression()))
                    .body("description", is(expr.getDescription()))
                    .body("scopes", is(new ArrayList<>(expr.getScopes())));
        }


        @Test
        void get_notAdmin(ManagementEndToEndV5TestContext context, CelExpressionStore store, OauthServer authServer) {

            var expr = expression("leftOperand", "ctx.agent.id == 'agent-123'");
            store.create(expr)
                    .orElseThrow(f -> new AssertionError(f.getFailureDetail()));

            var token = authServer.createToken(PARTICIPANT_CONTEXT_ID, Map.of("scope", "management-api:read"));

            context.baseRequest(token)
                    .contentType(JSON)
                    .get("/v5/celexpressions/" + expr.getId())
                    .then()
                    .log().ifError()
                    .statusCode(403)
                    .body(matchesRegex("(?s).*Required scope.*management-api:admin.*missing.*"));

        }

        @Test
        void query(ManagementEndToEndV5TestContext context, CelExpressionStore store) {
            var expr = expression("leftOperand", "ctx.agent.id == 'agent-123'");
            store.create(expr)
                    .orElseThrow(f -> new AssertionError(f.getFailureDetail()));

            var matchingQuery = context.query(
                    criterion("id", "=", expr.getId())
            );

            context.baseRequest(adminToken)
                    .body(matchingQuery.toString())
                    .contentType(JSON)
                    .post("/v5/celexpressions/request")
                    .then()
                    .log().ifError()
                    .statusCode(200)
                    .body("size()", is(1));


            var nonMatchingQuery = context.query(
                    criterion("id", "=", "notFound")
            );

            context.baseRequest(adminToken)
                    .body(nonMatchingQuery.toString())
                    .contentType(JSON)
                    .post("/v5/celexpressions/request")
                    .then()
                    .log().ifError()
                    .statusCode(200)
                    .body("size()", is(0));
        }

        @Test
        void query_notAdmin(ManagementEndToEndV5TestContext context, CelExpressionStore store, OauthServer authServer) {
            var expr = expression("leftOperand", "ctx.agent.id == 'agent-123'");
            store.create(expr)
                    .orElseThrow(f -> new AssertionError(f.getFailureDetail()));

            var matchingQuery = context.query(
                    criterion("id", "=", expr.getId())
            );

            var token = authServer.createToken(PARTICIPANT_CONTEXT_ID, Map.of("scope", "management-api:read"));

            context.baseRequest(token)
                    .body(matchingQuery.toString())
                    .contentType(JSON)
                    .post("/v5/celexpressions/request")
                    .then()
                    .log().ifError()
                    .statusCode(403)
                    .body(matchesRegex("(?s).*Required scope.*management-api:admin.*missing.*"));

        }

        @Test
        void update(ManagementEndToEndV5TestContext context, CelPolicyExpressionService service) {
            var expr = expression("leftOperand", "ctx.agent.id == 'agent-123'");
            service.create(expr)
                    .orElseThrow(f -> new AssertionError(f.getFailureDetail()));

            var requestBody = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "CelExpression")
                    .add(ID, expr.getId())
                    .add("leftOperand", "leftOperand")
                    .add("expression", "ctx.agent.id == 'agent-125'")
                    .add("description", "desc")
                    .build();

            context.baseRequest(adminToken)
                    .body(requestBody.toString())
                    .contentType(JSON)
                    .put("/v5/celexpressions/" + expr.getId())
                    .then()
                    .statusCode(204);

            assertThat(service.findById(expr.getId())).isSucceeded()
                    .extracting(CelExpression::getExpression)
                    .isEqualTo("ctx.agent.id == 'agent-125'");
        }


        @Test
        void update_whenSchemaValidationFails(ManagementEndToEndV5TestContext context) {
            var requestBody = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "CelExpression")
                    .build();

            context.baseRequest(adminToken)
                    .body(requestBody.toString())
                    .contentType(JSON)
                    .put("/v5/celexpressions/id")
                    .then()
                    .log().ifValidationFails()
                    .contentType(JSON)
                    .statusCode(400);
        }

        @Test
        void update_notAdmin(ManagementEndToEndV5TestContext context, OauthServer authServer) {

            var requestBody = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "CelExpression")
                    .build();

            var token = authServer.createToken(PARTICIPANT_CONTEXT_ID, Map.of("scope", "management-api:write"));

            context.baseRequest(token)
                    .contentType(JSON)
                    .body(requestBody.toString())
                    .put("/v5/celexpressions/id")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(403)
                    .body(matchesRegex("(?s).*Required scope.*management-api:admin.*missing.*"));
        }


        @Test
        void delete(ManagementEndToEndV5TestContext context, CelPolicyExpressionService service) {
            var expr = expression("leftOperand", "ctx.agent.id == 'agent-123'");
            service.create(expr)
                    .orElseThrow(f -> new AssertionError(f.getFailureDetail()));


            context.baseRequest(adminToken)
                    .delete("/v5/celexpressions/" + expr.getId())
                    .then()
                    .statusCode(204);

            context.baseRequest(adminToken)
                    .delete("/v5/celexpressions/" + expr.getId())
                    .then()
                    .statusCode(404);
        }


        @Test
        void delete_notAdmin(ManagementEndToEndV5TestContext context, OauthServer authServer) {

            var token = authServer.createToken(PARTICIPANT_CONTEXT_ID, Map.of("scope", "management-api:write"));

            context.baseRequest(token)
                    .delete("/v5/celexpressions/id")
                    .then()
                    .statusCode(403)
                    .body(matchesRegex("(?s).*Required scope.*management-api:admin.*missing.*"));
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
                .configurationProvider(CelExpressionApiV5EndToEndTest::configuredExpression)
                .build();

        // We can just test in memory
        @Test
        void test(ManagementEndToEndV5TestContext context) {
            var requestBody = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "CelExpressionTestRequest")
                    .add("leftOperand", "leftOperand")
                    .add("expression", "ctx.agent.id == 'agent-125'")
                    .add("rightOperand", "rightOperand")
                    .add("operator", "EQ")
                    .add("params", createObjectBuilder().add("agent", createObjectBuilder().add("id", "agent-125")))
                    .build();

            context.baseRequest(adminToken)
                    .body(requestBody.toString())
                    .contentType(JSON)
                    .post("/v5/celexpressions/test")
                    .then()
                    .statusCode(200)
                    .log().ifError()
                    .body(CONTEXT, contains(EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2))
                    .body(TYPE, is("CelExpressionTestResponse"))
                    .body("error", nullValue())
                    .body("evaluationResult", is(true));
        }

        @Test
        void test_evaluateFalse(ManagementEndToEndV5TestContext context) {
            var requestBody = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "CelExpressionTestRequest")
                    .add("leftOperand", "leftOperand")
                    .add("expression", "ctx.agent.id == 'agent-125'")
                    .add("rightOperand", "rightOperand")
                    .add("operator", "EQ")
                    .add("params", createObjectBuilder().add("agent", createObjectBuilder().add("id", "agent-600")))
                    .build();

            context.baseRequest(adminToken)
                    .body(requestBody.toString())
                    .contentType(JSON)
                    .post("/v5/celexpressions/test")
                    .then()
                    .statusCode(200)
                    .log().ifError()
                    .body(CONTEXT, contains(EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2))
                    .body(TYPE, is("CelExpressionTestResponse"))
                    .body("error", nullValue())
                    .body("evaluationResult", is(false));
        }

        @Test
        void test_evaluationError(ManagementEndToEndV5TestContext context) {
            var requestBody = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "CelExpressionTestRequest")
                    .add("leftOperand", "leftOperand")
                    .add("expression", "ctx.agent.id == 'agent-125'")
                    .add("rightOperand", "rightOperand")
                    .add("operator", "EQ")
                    .build();

            context.baseRequest(adminToken)
                    .body(requestBody.toString())
                    .contentType(JSON)
                    .post("/v5/celexpressions/test")
                    .then()
                    .statusCode(200)
                    .log().ifError()
                    .body(CONTEXT, contains(EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2))
                    .body(TYPE, is("CelExpressionTestResponse"))
                    .body("error", containsString("key 'agent' is not present in map"))
                    .body("evaluationResult", nullValue());
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("rightOperands")
        void test_rightOperandOfAnyType(String type, JsonValue rightOperand, String operator, String expression, ManagementEndToEndV5TestContext context) {
            var requestBody = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "CelExpressionTestRequest")
                    .add("leftOperand", "leftOperand")
                    .add("expression", expression)
                    .add("rightOperand", rightOperand)
                    .add("operator", operator)
                    .build();

            context.baseRequest(adminToken)
                    .body(requestBody.toString())
                    .contentType(JSON)
                    .post("/v5/celexpressions/test")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200)
                    .body(TYPE, is("CelExpressionTestResponse"))
                    .body("error", nullValue())
                    .body("evaluationResult", is(true));
        }

        @Test
        void test_singleValueOfSetOperatorIsList(ManagementEndToEndV5TestContext context) {
            var requestBody = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "CelExpressionTestRequest")
                    .add("leftOperand", "leftOperand")
                    .add("expression", "ctx.agent.attributes.region in this.rightOperand")
                    .add("rightOperand", createArrayBuilder().add("eu"))
                    .add("operator", "IS_PART_OF")
                    .add("params", createObjectBuilder().add("agent", createObjectBuilder().add("attributes", createObjectBuilder().add("region", "eu"))))
                    .build();

            context.baseRequest(adminToken)
                    .body(requestBody.toString())
                    .contentType(JSON)
                    .post("/v5/celexpressions/test")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200)
                    .body("error", nullValue())
                    .body("evaluationResult", is(true));
        }

        static Stream<Arguments> rightOperands() {
            return Stream.of(
                    arguments("array", createArrayBuilder().add("gold").add("silver").build(), "IS_ANY_OF",
                            "size(this.rightOperand) == 2 && 'silver' in this.rightOperand"),
                    arguments("number", Json.createValue(5), "EQ", "this.rightOperand == 5.0"),
                    arguments("boolean", JsonValue.TRUE, "EQ", "this.rightOperand == true")
            );
        }

        @Test
        void test_validationError(ManagementEndToEndV5TestContext context) {
            var requestBody = createObjectBuilder()
                    .add(CONTEXT, jsonLdContext())
                    .add(TYPE, "CelExpressionTestRequest")
                    .build();

            context.baseRequest(adminToken)
                    .body(requestBody.toString())
                    .contentType(JSON)
                    .post("/v5/celexpressions/test")
                    .then()
                    .statusCode(400)
                    .log().ifError()
                    .body("[0].message", containsString("required property 'leftOperand' not found"))
                    .body("[1].message", containsString("required property 'expression' not found"))
                    .body("[2].message", containsString("required property 'rightOperand' not found"))
                    .body("[3].message", containsString("required property 'operator' not found"));
        }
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
                .configurationProvider(CelExpressionApiV5EndToEndTest::configuredExpression)
                .paramProvider(ManagementEndToEndV5TestContext.class, ManagementEndToEndV5TestContext::forContext)
                .build();

    }

}
