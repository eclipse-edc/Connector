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

import org.eclipse.edc.connector.controlplane.contract.spi.negotiation.store.ContractNegotiationStore;
import org.eclipse.edc.connector.controlplane.contract.spi.types.agreement.ContractAgreement;
import org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiation;
import org.eclipse.edc.connector.controlplane.contract.spi.types.offer.ContractOffer;
import org.eclipse.edc.controlplane.CallbackAddress;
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
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static io.restassured.http.ContentType.JSON;
import static jakarta.json.Json.createArrayBuilder;
import static jakarta.json.Json.createObjectBuilder;
import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiationStates.FINALIZED;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.CONTEXT;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.ID;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.TYPE;
import static org.eclipse.edc.protocol.dsp.spi.type.Dsp2025Constants.DATASPACE_PROTOCOL_HTTP_V_2025_1;
import static org.eclipse.edc.spi.constants.CoreConstants.EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2;
import static org.eclipse.edc.test.e2e.managementapi.TestFunctions.saveOrReplace;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;

public class ContractAgreementApiV4EndToEndTest {

    @SuppressWarnings("JUnitMalformedDeclaration")
    // The runtime (and its store) is shared across all test methods. In SQL a finalized negotiation carrying an
    // agreement cannot be deleted, so agreements persist for the whole class run: the teardown only clears the
    // in-memory store. The count/lookup tests are therefore ordered first, before any test that introduces the shared
    // "agreement-id".
    @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
    abstract static class Tests {

        @AfterEach
        void teardown(ContractNegotiationStore store) {
            store.queryNegotiations(QuerySpec.none()).forEach(cn -> store.deleteById(cn.getId()));
        }

        @Test
        @Order(1)
        void getAll(ManagementEndToEndTestContext context, ContractNegotiationStore store) {
            saveOrReplace(store, createContractNegotiationBuilder("cn1").contractAgreement(createContractAgreement("cn1")).build());
            saveOrReplace(store, createContractNegotiationBuilder("cn2").contractAgreement(createContractAgreement("cn2")).build());

            var jsonPath = context.baseRequest()
                    .contentType(JSON)
                    .post("/v4/contractagreements/request")
                    .then()
                    .log().ifError()
                    .statusCode(200)
                    .contentType(JSON)
                    .body("size()", is(2))
                    .extract().jsonPath();

            assertThat(jsonPath.getString("[0].assetId")).isNotNull();
            assertThat(jsonPath.getString("[1].assetId")).isNotNull();
            assertThat(jsonPath.getString("[0].@id")).isIn("cn1", "cn2");
            assertThat(jsonPath.getString("[1].@id")).isIn("cn1", "cn2");
            assertThat(jsonPath.getList("[0].@context")).contains(EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2);
            assertThat(jsonPath.getList("[1].@context")).contains(EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2);
        }

        @Test
        void getById(ManagementEndToEndTestContext context, ContractNegotiationStore store) {
            var agreement = ContractAgreement.Builder.newInstance()
                    .id("cn1")
                    .assetId(UUID.randomUUID().toString())
                    .consumerId(UUID.randomUUID() + "-consumer")
                    .providerId(UUID.randomUUID() + "-provider")
                    .policy(Policy.Builder.newInstance().assignee("assignee").assigner("assigner").build())
                    .participantContextId("participantContextId")
                    .claims(Map.of("http://example.com/key", "value"))
                    .build();
            saveOrReplace(store, createContractNegotiationBuilder("cn1").contractAgreement(agreement).build());

            context.baseRequest()
                    .contentType(JSON)
                    .get("/v4/contractagreements/cn1")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200)
                    .contentType(JSON)
                    .body(CONTEXT, contains(EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2))
                    .body(TYPE, equalTo("ContractAgreement"))
                    .body(ID, is(agreement.getId()))
                    .body("agreementId", is(agreement.getAgreementId()))
                    .body("assetId", notNullValue())
                    .body("policy.assignee", is("assignee"))
                    .body("policy.assigner", is("assigner"))
                    .body("claims.'http://example.com/key'", is("value"));

        }

        @Test
        @Order(2)
        void getNegotiationByAgreementId(ManagementEndToEndTestContext context, ContractNegotiationStore store) {
            saveOrReplace(store, createContractNegotiationBuilder("negotiation-id")
                    .contractAgreement(createContractAgreement("agreement-id"))
                    .build());

            context.baseRequest()
                    .contentType(JSON)
                    .get("/v4/contractagreements/agreement-id/negotiation")
                    .then()
                    .statusCode(200)
                    .contentType(JSON)
                    .body(CONTEXT, contains(EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2))
                    .body(TYPE, equalTo("ContractNegotiation"))
                    .body(ID, is("negotiation-id"));

        }

        @Test
        void retire(ManagementEndToEndTestContext context, ContractNegotiationStore store) {
            saveOrReplace(store, createContractNegotiationBuilder("cn1").contractAgreement(createContractAgreement("agreement-id")).build());

            context.baseRequest()
                    .contentType(JSON)
                    .body(retireAgreementBody("a reason"))
                    .post("/v4/contractagreements/agreement-id/retire")
                    .then()
                    .log().ifError()
                    .statusCode(204);

            context.baseRequest()
                    .contentType(JSON)
                    .get("/v4/contractagreements/agreement-id")
                    .then()
                    .statusCode(200)
                    .contentType(JSON)
                    .body("retired", is(true))
                    .body("retirementReason", is("a reason"));
        }

        @Test
        void retire_shouldReturnConflict_whenAlreadyRetired(ManagementEndToEndTestContext context, ContractNegotiationStore store) {
            saveOrReplace(store, createContractNegotiationBuilder("cn1").contractAgreement(createContractAgreement("agreement-id")).build());

            context.baseRequest()
                    .contentType(JSON)
                    .body(retireAgreementBody("a reason"))
                    .post("/v4/contractagreements/agreement-id/retire")
                    .then()
                    .statusCode(204);

            context.baseRequest()
                    .contentType(JSON)
                    .body(retireAgreementBody("another reason"))
                    .post("/v4/contractagreements/agreement-id/retire")
                    .then()
                    .statusCode(409);
        }

        @Test
        void retire_shouldReturnNotFound_whenAgreementDoesNotExist(ManagementEndToEndTestContext context) {
            context.baseRequest()
                    .contentType(JSON)
                    .body(retireAgreementBody("a reason"))
                    .post("/v4/contractagreements/not-exist/retire")
                    .then()
                    .statusCode(404);
        }

        @Test
        void unretire(ManagementEndToEndTestContext context, ContractNegotiationStore store) {
            saveOrReplace(store, createContractNegotiationBuilder("cn1").contractAgreement(createContractAgreement("agreement-id")).build());

            context.baseRequest()
                    .contentType(JSON)
                    .body(retireAgreementBody("a reason"))
                    .post("/v4/contractagreements/agreement-id/retire")
                    .then()
                    .statusCode(204);

            context.baseRequest()
                    .contentType(JSON)
                    .post("/v4/contractagreements/agreement-id/unretire")
                    .then()
                    .log().ifError()
                    .statusCode(204);

            context.baseRequest()
                    .contentType(JSON)
                    .get("/v4/contractagreements/agreement-id")
                    .then()
                    .statusCode(200)
                    .contentType(JSON)
                    .body("retired", is(false));
        }

        @Test
        void unretire_shouldReturnConflict_whenNotRetired(ManagementEndToEndTestContext context, ContractNegotiationStore store) {
            saveOrReplace(store, createContractNegotiationBuilder("cn1").contractAgreement(createContractAgreement("agreement-id")).build());

            context.baseRequest()
                    .contentType(JSON)
                    .post("/v4/contractagreements/agreement-id/unretire")
                    .then()
                    .statusCode(409);
        }

        @Test
        void unretire_shouldReturnNotFound_whenAgreementDoesNotExist(ManagementEndToEndTestContext context) {
            context.baseRequest()
                    .contentType(JSON)
                    .post("/v4/contractagreements/not-exist/unretire")
                    .then()
                    .statusCode(404);
        }

        private jakarta.json.JsonObject retireAgreementBody(String reason) {
            return createObjectBuilder()
                    .add(CONTEXT, createArrayBuilder().add(EDC_CONNECTOR_MANAGEMENT_CONTEXT_V2))
                    .add(TYPE, "RetireAgreement")
                    .add("reason", reason)
                    .build();
        }

        private ContractNegotiation.Builder createContractNegotiationBuilder(String negotiationId) {
            return ContractNegotiation.Builder.newInstance()
                    .id(negotiationId)
                    .counterPartyId(UUID.randomUUID().toString())
                    .counterPartyAddress("address")
                    .callbackAddresses(List.of(CallbackAddress.Builder.newInstance()
                            .uri("local://test")
                            .events(Set.of("test-event1", "test-event2"))
                            .build()))
                    .protocol(DATASPACE_PROTOCOL_HTTP_V_2025_1)
                    .contractOffer(contractOfferBuilder().build())
                    .participantContextId("participantContextId")
                    .state(FINALIZED.code());
        }

        private ContractOffer.Builder contractOfferBuilder() {
            return ContractOffer.Builder.newInstance()
                    .id("test-offer-id")
                    .assetId("test-asset-id")
                    .policy(Policy.Builder.newInstance().build());
        }

        private ContractAgreement createContractAgreement(String negotiationId) {
            return ContractAgreement.Builder.newInstance()
                    .id(negotiationId)
                    .assetId(UUID.randomUUID().toString())
                    .consumerId(UUID.randomUUID() + "-consumer")
                    .providerId(UUID.randomUUID() + "-provider")
                    .policy(Policy.Builder.newInstance().assignee("assignee").assigner("assigner").build())
                    .participantContextId("participantContextId")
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
