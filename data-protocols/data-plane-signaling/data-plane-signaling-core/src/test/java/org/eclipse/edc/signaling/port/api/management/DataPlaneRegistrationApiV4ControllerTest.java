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

package org.eclipse.edc.signaling.port.api.management;

import io.restassured.http.ContentType;
import org.eclipse.edc.connector.controlplane.dataplane.spi.DataPlaneSelectorService;
import org.eclipse.edc.connector.controlplane.dataplane.spi.instance.DataPlaneInstance;
import org.eclipse.edc.participantcontext.single.spi.SingleParticipantContextSupplier;
import org.eclipse.edc.participantcontext.spi.types.ParticipantContext;
import org.eclipse.edc.signaling.domain.DataPlaneRegistrationMessage;
import org.eclipse.edc.signaling.logic.authorization.AuthorizationProfileHandler;
import org.eclipse.edc.spi.result.ServiceResult;
import org.eclipse.edc.web.jersey.testfixtures.RestControllerTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static io.restassured.RestAssured.given;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DataPlaneRegistrationApiV4ControllerTest extends RestControllerTestBase {

    private final DataPlaneSelectorService dataPlaneSelectorService = mock();
    private final AuthorizationProfileHandler authorizationProfileHandler = mock();

    private final SingleParticipantContextSupplier participantContextSupplier = () ->
            ServiceResult.success(ParticipantContext.Builder.newInstance().id("participant-context-id").identity("identity").build());

    @Override
    protected Object controller() {
        return new DataPlaneRegistrationApiV4Controller(dataPlaneSelectorService, participantContextSupplier, authorizationProfileHandler);
    }

    @BeforeEach
    void setUp() {
        when(authorizationProfileHandler.prepare(any())).thenAnswer(i -> ServiceResult.success(i.getArgument(0)));
    }

    @Nested
    class Register {

        @Test
        void shouldRegisterDataPlane() {
            when(dataPlaneSelectorService.register(any())).thenReturn(ServiceResult.success());
            var message = new DataPlaneRegistrationMessage("dp-id", "http://dataplane/endpoint", Set.of("HttpData-PUSH"), Set.of("label"), null);

            given()
                    .port(port)
                    .contentType(ContentType.JSON)
                    .body(message)
                    .put("/v4/dataplanes")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200);

            verify(dataPlaneSelectorService).register(argThat(instance ->
                    instance.getId().equals("dp-id") &&
                            instance.getUrl().toString().equals("http://dataplane/endpoint") &&
                            instance.getAllowedTransferTypes().contains("HttpData-PUSH") &&
                            instance.getLabels().contains("label") &&
                            instance.getAuthorizationProfile() == null
            ));
        }

        @Test
        void shouldRegisterDataPlane_withAuthorizationProfile() {
            when(dataPlaneSelectorService.register(any())).thenReturn(ServiceResult.success());
            var authProfile = Map.<String, Object>of("type", "oauth2", "tokenUrl", "http://token-url");
            var message = new DataPlaneRegistrationMessage("dp-id", "http://dataplane/endpoint",
                    Set.of("HttpData-PUSH"), Set.of(), authProfile);

            given()
                    .port(port)
                    .contentType(ContentType.JSON)
                    .body(message)
                    .put("/v4/dataplanes")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200);

            verify(dataPlaneSelectorService).register(argThat(instance ->
                    instance.getAuthorizationProfile() != null &&
                            instance.getAuthorizationProfile().type().equals("oauth2")
            ));
        }

        @Test
        void shouldReturnError_whenServiceCallFails() {
            when(dataPlaneSelectorService.register(any())).thenReturn(ServiceResult.conflict("already exists"));
            var message = new DataPlaneRegistrationMessage("dp-id", "http://dataplane/endpoint", Set.of(), Set.of(), null);

            given()
                    .port(port)
                    .contentType(ContentType.JSON)
                    .body(message)
                    .put("/v4/dataplanes")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(409);
        }

        @Test
        void shouldReturnBadRequest_whenAuthorizationProfileInvalid() {
            when(authorizationProfileHandler.prepare(any())).thenReturn(ServiceResult.badRequest("invalid profile"));
            var message = new DataPlaneRegistrationMessage("dp-id", "http://dataplane/endpoint", Set.of(), Set.of(),
                    Map.of("type", "unknown"));

            given()
                    .port(port)
                    .contentType(ContentType.JSON)
                    .body(message)
                    .put("/v4/dataplanes")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(400);

            verify(dataPlaneSelectorService, never()).register(any());
        }
    }

    @Nested
    class Delete {

        @Test
        void shouldDeleteDataPlane() {
            var instance = DataPlaneInstance.Builder.newInstance().id("dp-id").url("http://any").participantContextId("participant-context-id").build();
            when(dataPlaneSelectorService.findById(any(), any())).thenReturn(ServiceResult.success(instance));
            when(dataPlaneSelectorService.delete(any(), any())).thenReturn(ServiceResult.success());

            given()
                    .port(port)
                    .contentType(ContentType.JSON)
                    .delete("/v4/dataplanes/{dataplaneId}", "dp-id")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(200);

            verify(dataPlaneSelectorService).delete("participant-context-id", "dp-id");
            verify(authorizationProfileHandler).release(instance);
        }

        @Test
        void shouldReturnNotFound_whenDataPlaneDoesNotExist() {
            when(dataPlaneSelectorService.findById(any(), any())).thenReturn(ServiceResult.notFound("not found"));

            given()
                    .port(port)
                    .contentType(ContentType.JSON)
                    .delete("/v4/dataplanes/{dataplaneId}", "dp-id")
                    .then()
                    .log().ifValidationFails()
                    .statusCode(404);
        }
    }
}
