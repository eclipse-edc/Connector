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

package org.eclipse.edc.connector.controlplane.api.management.contractagreement;

import io.restassured.specification.RequestSpecification;
import jakarta.json.Json;
import jakarta.json.JsonObject;
import org.eclipse.edc.api.auth.spi.AuthorizationService;
import org.eclipse.edc.connector.controlplane.contract.spi.types.agreement.ContractAgreement;
import org.eclipse.edc.connector.controlplane.contract.spi.types.agreement.RetireAgreement;
import org.eclipse.edc.connector.controlplane.contract.spi.types.negotiation.ContractNegotiation;
import org.eclipse.edc.connector.controlplane.services.spi.contractagreement.ContractAgreementService;
import org.eclipse.edc.controlplane.CallbackAddress;
import org.eclipse.edc.junit.annotations.ApiTest;
import org.eclipse.edc.policy.model.Policy;
import org.eclipse.edc.spi.query.QuerySpec;
import org.eclipse.edc.spi.result.Result;
import org.eclipse.edc.spi.result.ServiceResult;
import org.eclipse.edc.transform.spi.TypeTransformerRegistry;
import org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry;
import org.eclipse.edc.validator.spi.ValidationResult;
import org.eclipse.edc.validator.spi.Violation;
import org.eclipse.edc.web.jersey.testfixtures.RestControllerTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static io.restassured.http.ContentType.JSON;
import static jakarta.json.Json.createObjectBuilder;
import static java.util.Collections.emptyList;
import static java.util.UUID.randomUUID;
import static org.eclipse.edc.jsonld.spi.JsonLdKeywords.TYPE;
import static org.eclipse.edc.spi.query.QuerySpec.EDC_QUERY_SPEC_TYPE;
import static org.eclipse.edc.spi.query.QuerySpec.EDC_QUERY_SPEC_TYPE_TERM;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ApiTest
public abstract class BaseContractAgreementApiV5ControllerTest extends RestControllerTestBase {

    protected final ContractAgreementService service = mock();
    protected final TypeTransformerRegistry transformerRegistry = mock();
    protected final JsonObjectValidatorRegistry validatorRegistry = mock();
    protected final AuthorizationService authorizationService = mock();
    private final String participantContextId = "test-participant-context-id";

    protected abstract String versionPath();

    @BeforeEach
    void setup() {
        when(authorizationService.authorize(any(), any(), any(), any())).thenReturn(ServiceResult.success());
    }

    @Test
    void queryAllAgreements_whenExists() {
        var expanded = Json.createObjectBuilder().build();
        when(validatorRegistry.validate(any(), any())).thenReturn(ValidationResult.success());
        when(transformerRegistry.transform(any(JsonObject.class), eq(QuerySpec.class))).thenReturn(Result.success(QuerySpec.none()));
        when(service.search(any(QuerySpec.class))).thenReturn(ServiceResult.success(List.of(createContractAgreement("id1"), createContractAgreement("id2"))));
        when(transformerRegistry.transform(any(ContractAgreement.class), eq(JsonObject.class))).thenReturn(Result.success(expanded));

        baseRequest(participantContextId)
                .contentType(JSON)
                .body(createObjectBuilder().add(TYPE, EDC_QUERY_SPEC_TYPE_TERM).build())
                .post("/request")
                .then()
                .statusCode(200)
                .body("size()", equalTo(2));

        verify(validatorRegistry).validate(eq(EDC_QUERY_SPEC_TYPE), any());
        verify(transformerRegistry).transform(any(JsonObject.class), eq(QuerySpec.class));
        verify(service).search(any(QuerySpec.class));
        verify(transformerRegistry, times(2)).transform(any(ContractAgreement.class), eq(JsonObject.class));
        verifyNoMoreInteractions(service, transformerRegistry);
    }

    @Test
    void queryAllAgreements_whenNoneExists() {
        when(validatorRegistry.validate(any(), any())).thenReturn(ValidationResult.success());
        when(transformerRegistry.transform(any(JsonObject.class), eq(QuerySpec.class))).thenReturn(Result.success(QuerySpec.none()));
        when(service.search(any(QuerySpec.class))).thenReturn(ServiceResult.success(emptyList()));

        baseRequest(participantContextId)
                .contentType(JSON)
                .body(createObjectBuilder().add(TYPE, EDC_QUERY_SPEC_TYPE_TERM).build())
                .post("/request")
                .then()
                .statusCode(200)
                .body("size()", equalTo(0));

        verify(transformerRegistry).transform(any(JsonObject.class), eq(QuerySpec.class));
        verify(service).search(any(QuerySpec.class));
        verify(transformerRegistry, never()).transform(any(ContractAgreement.class), eq(JsonObject.class));
        verifyNoMoreInteractions(service, transformerRegistry);
    }

    @Test
    void queryAllAgreements_shouldReturnBadRequest_whenValidationFails() {
        when(validatorRegistry.validate(any(), any())).thenReturn(ValidationResult.failure(Violation.violation("failure", "failing path")));

        baseRequest(participantContextId)
                .contentType(JSON)
                .body(createObjectBuilder().add(TYPE, EDC_QUERY_SPEC_TYPE_TERM).build())
                .post("/request")
                .then()
                .statusCode(400);

        verifyNoInteractions(service, transformerRegistry);
    }

    @Test
    void queryAllAgreements_whenTransformationFails() {
        when(validatorRegistry.validate(any(), any())).thenReturn(ValidationResult.success());
        when(transformerRegistry.transform(any(JsonObject.class), eq(QuerySpec.class))).thenReturn(Result.success(QuerySpec.none()));
        when(service.search(any(QuerySpec.class))).thenReturn(ServiceResult.success(List.of(createContractAgreement("id1"), createContractAgreement("id2"))));
        when(transformerRegistry.transform(any(ContractAgreement.class), eq(JsonObject.class))).thenReturn(Result.failure("test-failure"));

        baseRequest(participantContextId)
                .contentType(JSON)
                .body(createObjectBuilder().add(TYPE, EDC_QUERY_SPEC_TYPE_TERM).build())
                .post("/request")
                .then()
                .statusCode(200)
                .body("size()", equalTo(0));

        verify(transformerRegistry).transform(any(JsonObject.class), eq(QuerySpec.class));
        verify(service).search(any(QuerySpec.class));
        verify(transformerRegistry, times(2)).transform(any(ContractAgreement.class), eq(JsonObject.class));
        verify(monitor, times(2)).warning(eq("test-failure"));
        verifyNoMoreInteractions(service, transformerRegistry);
    }

    @Test
    void queryAllAgreements_shouldQueryTheDefaultPageSize_whenThereIsNoBody() {
        when(service.search(any(QuerySpec.class))).thenReturn(ServiceResult.success(emptyList()));

        baseRequest(participantContextId)
                .contentType(JSON)
                .post("/request")
                .then()
                .log().ifError()
                .statusCode(200)
                .contentType(JSON)
                .body("size()", equalTo(0));

        verify(service).search(argThat(s -> s.getLimit() == 50 && s.getOffset() == 0));
        verifyNoInteractions(validatorRegistry);
    }

    @Test
    void getContractAgreement() {
        when(service.findById(eq("id1"))).thenReturn(createContractAgreement("id1"));
        when(transformerRegistry.transform(any(ContractAgreement.class), eq(JsonObject.class))).thenReturn(Result.success(Json.createObjectBuilder().build()));

        baseRequest(participantContextId)
                .contentType(JSON)
                .get("/id1")
                .then()
                .statusCode(200)
                .body(notNullValue());

        verify(service).findById(eq("id1"));
        verify(transformerRegistry).transform(any(ContractAgreement.class), eq(JsonObject.class));
        verifyNoMoreInteractions(service, transformerRegistry);
    }

    @Test
    void getContractAgreement_notFound() {
        when(service.findById(eq("id1"))).thenReturn(null);

        baseRequest(participantContextId)
                .contentType(JSON)
                .get("/id1")
                .then()
                .statusCode(404)
                .body(notNullValue());

        verify(service).findById(eq("id1"));
        verifyNoMoreInteractions(service, transformerRegistry);
    }

    @Test
    void getContractAgreement_transformationFails() {
        when(service.findById(eq("id1"))).thenReturn(createContractAgreement("id1"));
        when(transformerRegistry.transform(any(ContractAgreement.class), eq(JsonObject.class))).thenReturn(Result.failure("test-failure"));

        baseRequest(participantContextId)
                .contentType(JSON)
                .get("/id1")
                .then()
                .statusCode(500);

        verify(service).findById(eq("id1"));
        verify(transformerRegistry).transform(any(ContractAgreement.class), eq(JsonObject.class));
        verifyNoMoreInteractions(service, transformerRegistry);
    }


    @Test
    void getContractNegotiation() {
        when(service.findNegotiation(any())).thenReturn(createContractNegotiationBuilder("negotiation-id").build());
        when(transformerRegistry.transform(any(ContractNegotiation.class), eq(JsonObject.class))).thenReturn(Result.success(Json.createObjectBuilder().build()));

        baseRequest(participantContextId)
                .contentType(JSON)
                .get("/agreement-id/negotiation")
                .then()
                .statusCode(200)
                .body(notNullValue());

        verify(service).findNegotiation(eq("agreement-id"));
        verify(transformerRegistry).transform(any(ContractNegotiation.class), eq(JsonObject.class));
        verifyNoMoreInteractions(service, transformerRegistry);
    }

    @Test
    void getContractNegotiation_notFound() {
        when(service.findNegotiation(any())).thenReturn(null);

        baseRequest(participantContextId)
                .contentType(JSON)
                .get("/agreement-id/negotiation")
                .then()
                .statusCode(404)
                .body(notNullValue());

        verify(service).findNegotiation("agreement-id");
        verifyNoMoreInteractions(service, transformerRegistry);
    }

    @Test
    void getContractNegotiation_transformationFails() {
        when(service.findNegotiation(any())).thenReturn(createContractNegotiationBuilder("agreement-id").build());
        when(transformerRegistry.transform(any(), eq(JsonObject.class))).thenReturn(Result.failure("test-failure"));

        baseRequest(participantContextId)
                .contentType(JSON)
                .get("/agreement-id/negotiation")
                .then()
                .statusCode(500);

        verify(service).findNegotiation("agreement-id");
        verify(transformerRegistry).transform(isA(ContractNegotiation.class), eq(JsonObject.class));
        verifyNoMoreInteractions(service, transformerRegistry);
    }

    @Test
    void retireAgreement() {
        when(validatorRegistry.validate(any(), any())).thenReturn(ValidationResult.success());
        when(transformerRegistry.transform(any(JsonObject.class), eq(RetireAgreement.class))).thenReturn(Result.success(new RetireAgreement("a reason")));
        when(service.retireAgreement(eq("id1"), eq("a reason"))).thenReturn(ServiceResult.success());

        baseRequest(participantContextId)
                .contentType(JSON)
                .body(createObjectBuilder().add(TYPE, "RetireAgreement").build())
                .post("/id1/retire")
                .then()
                .statusCode(204);

        verify(validatorRegistry).validate(any(), any());
        verify(service).retireAgreement("id1", "a reason");
        verifyNoMoreInteractions(service);
    }

    @Test
    void retireAgreement_shouldReturnBadRequest_whenValidationFails() {
        when(validatorRegistry.validate(any(), any())).thenReturn(ValidationResult.failure(Violation.violation("failure", "failing path")));

        baseRequest(participantContextId)
                .contentType(JSON)
                .body(createObjectBuilder().add(TYPE, "RetireAgreement").build())
                .post("/id1/retire")
                .then()
                .statusCode(400);

        verifyNoInteractions(service);
    }

    @Test
    void retireAgreement_shouldReturnNotFound_whenAgreementDoesNotExist() {
        when(validatorRegistry.validate(any(), any())).thenReturn(ValidationResult.success());
        when(transformerRegistry.transform(any(JsonObject.class), eq(RetireAgreement.class))).thenReturn(Result.success(new RetireAgreement("a reason")));
        when(service.retireAgreement(eq("id1"), any())).thenReturn(ServiceResult.notFound("not found"));

        baseRequest(participantContextId)
                .contentType(JSON)
                .body(createObjectBuilder().add(TYPE, "RetireAgreement").build())
                .post("/id1/retire")
                .then()
                .statusCode(404);

        verify(service).retireAgreement("id1", "a reason");
    }

    @Test
    void unretireAgreement() {
        when(service.unretireAgreement(eq("id1"))).thenReturn(ServiceResult.success());

        baseRequest(participantContextId)
                .contentType(JSON)
                .post("/id1/unretire")
                .then()
                .statusCode(204);

        verify(service).unretireAgreement("id1");
        verifyNoMoreInteractions(service);
    }

    @Test
    void unretireAgreement_shouldReturnNotFound_whenAgreementDoesNotExist() {
        when(service.unretireAgreement(eq("id1"))).thenReturn(ServiceResult.notFound("not found"));

        baseRequest(participantContextId)
                .contentType(JSON)
                .post("/id1/unretire")
                .then()
                .statusCode(404);

        verify(service).unretireAgreement("id1");
    }

    @Test
    void unretireAgreement_shouldReturnConflict_whenAgreementNotRetired() {
        when(service.unretireAgreement(eq("id1"))).thenReturn(ServiceResult.conflict("not retired"));

        baseRequest(participantContextId)
                .contentType(JSON)
                .post("/id1/unretire")
                .then()
                .statusCode(409);

        verify(service).unretireAgreement("id1");
    }

    private RequestSpecification baseRequest(String participantContextId) {
        return given()
                .baseUri("http://localhost:" + port + "/" + versionPath() + "/participants/" + participantContextId + "/contractagreements")
                .when();
    }

    private ContractAgreement createContractAgreement(String negotiationId) {
        return ContractAgreement.Builder.newInstance()
                .id(negotiationId)
                .consumerId("test-consumer")
                .providerId("test-provider")
                .assetId(UUID.randomUUID().toString())
                .policy(Policy.Builder.newInstance().build())
                .build();
    }


    private ContractNegotiation.Builder createContractNegotiationBuilder(String negotiationId) {
        return ContractNegotiation.Builder.newInstance()
                .id(negotiationId)
                .counterPartyId(randomUUID().toString())
                .counterPartyAddress("address")
                .callbackAddresses(List.of(CallbackAddress.Builder.newInstance()
                        .uri("local://test")
                        .build()))
                .protocol("protocol");
    }

}
