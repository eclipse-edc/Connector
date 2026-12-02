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

package org.eclipse.edc.connector.controlplane.api.management.catalog.v5;

import jakarta.json.JsonObject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.container.AsyncResponse;
import jakarta.ws.rs.container.Suspended;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import org.eclipse.edc.api.auth.spi.AuthorizationService;
import org.eclipse.edc.api.auth.spi.RequiredScope;
import org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest;
import org.eclipse.edc.connector.controlplane.catalog.spi.DatasetRequest;
import org.eclipse.edc.connector.controlplane.services.spi.catalog.CatalogPage;
import org.eclipse.edc.connector.controlplane.services.spi.catalog.CatalogService;
import org.eclipse.edc.participantcontext.spi.service.ParticipantContextService;
import org.eclipse.edc.participantcontext.spi.types.ParticipantContext;
import org.eclipse.edc.protocol.spi.ParticipantProfileService;
import org.eclipse.edc.spi.EdcException;
import org.eclipse.edc.spi.response.StatusResult;
import org.eclipse.edc.transform.spi.TypeTransformerRegistry;
import org.eclipse.edc.web.spi.exception.BadGatewayException;
import org.eclipse.edc.web.spi.exception.InvalidRequestException;
import org.eclipse.edc.web.spi.exception.ValidationFailureException;
import org.eclipse.edc.web.spi.validation.SchemaType;

import java.util.List;
import java.util.concurrent.CompletionException;

import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;
import static org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest.CATALOG_REQUEST_TYPE_TERM;
import static org.eclipse.edc.connector.controlplane.catalog.spi.DatasetRequest.DATASET_REQUEST_TYPE_TERM;
import static org.eclipse.edc.connector.controlplane.services.spi.catalog.CatalogPage.NEXT_PAGINATION_QUERY_HEADER;
import static org.eclipse.edc.connector.controlplane.services.spi.catalog.CatalogPage.PREVIOUS_PAGINATION_QUERY_HEADER;
import static org.eclipse.edc.validator.spi.Violation.violation;
import static org.eclipse.edc.web.spi.exception.ServiceResultHandler.exceptionMapper;

@Consumes(APPLICATION_JSON)
@Produces(APPLICATION_JSON)
@Path("/v5/participants/{participantContextId}/catalog")
public class CatalogApiV5Controller implements CatalogApiV5 {
    private final AuthorizationService authorizationService;
    private final CatalogService service;
    private final TypeTransformerRegistry transformerRegistry;
    private final ParticipantContextService participantContextService;
    private final ParticipantProfileService profileResolver;


    public CatalogApiV5Controller(CatalogService service, TypeTransformerRegistry transformerRegistry,
                                  AuthorizationService authorizationService, ParticipantContextService participantContextService, ParticipantProfileService profileResolver) {
        this.service = service;
        this.transformerRegistry = transformerRegistry;
        this.authorizationService = authorizationService;
        this.participantContextService = participantContextService;
        this.profileResolver = profileResolver;
    }


    @POST
    @Path("/request")
    @RequiredScope("management-api:catalog:read")
    @Override
    public void requestCatalogV5(@PathParam("participantContextId") String participantContextId,
                                 @SchemaType(value = CATALOG_REQUEST_TYPE_TERM, version = "v4") JsonObject requestBody,
                                 @Suspended AsyncResponse response,
                                 @Context SecurityContext securityContext) {

        var participantContext = preAuthorize(participantContextId, securityContext);

        var request = transformerRegistry.transform(requestBody, CatalogRequest.class)
                .orElseThrow(InvalidRequestException::new);

        checkProfile(participantContextId, request.getProfile());

        service.requestCatalogPage(participantContext, request)
                .whenComplete((result, throwable) -> {
                    try {
                        response.resume(toCatalogResponse(result, throwable));
                    } catch (Throwable mapped) {
                        response.resume(mapped);
                    }
                });
    }

    @POST
    @Path("/dataset/request")
    @RequiredScope("management-api:catalog:read")
    @Override
    public void getDatasetV5(@PathParam("participantContextId") String participantContextId,
                             @SchemaType(value = DATASET_REQUEST_TYPE_TERM, version = "v4") JsonObject requestBody,
                             @Suspended AsyncResponse response,
                             @Context SecurityContext securityContext) {

        var participantContext = preAuthorize(participantContextId, securityContext);

        var request = transformerRegistry.transform(requestBody, DatasetRequest.class)
                .orElseThrow(InvalidRequestException::new);

        checkProfile(participantContextId, request.getProfile());

        service.requestDataset(participantContext, request.getId(), request.getCounterPartyId(), request.getCounterPartyAddress(), request.getProtocol())
                .whenComplete((result, throwable) -> {
                    try {
                        response.resume(toResponse(result, throwable));
                    } catch (Throwable mapped) {
                        response.resume(mapped);
                    }
                });
    }


    private void checkProfile(String participantContextId, String profileId) {
        var profile = profileResolver.resolve(participantContextId, profileId);
        if (profile == null) {
            throw new ValidationFailureException(List.of(violation("No profile '%s' for participant '%s'".formatted(profileId, participantContextId), null)));
        }
    }

    /**
     * utility method that performs authorization on the participant context with the given ID and return the {@link ParticipantContext}
     * throws an exception if the authorization fails. the exception does not need to be caught.
     */

    private ParticipantContext preAuthorize(String participantContextId, SecurityContext securityContext) {
        authorizationService.authorize(securityContext, participantContextId, participantContextId, ParticipantContext.class)
                .orElseThrow(exceptionMapper(ParticipantContext.class, participantContextId));

        return participantContextService.getParticipantContext(participantContextId)
                .orElseThrow(exceptionMapper(ParticipantContext.class, participantContextId));
    }

    /**
     * The provider's catalog, with the queries of its pagination links in the {@link CatalogPage#NEXT_PAGINATION_QUERY_HEADER}
     * and {@link CatalogPage#PREVIOUS_PAGINATION_QUERY_HEADER} headers, exposed to browser clients.
     */
    private Response toCatalogResponse(StatusResult<CatalogPage> result, Throwable throwable) throws Throwable {
        var page = toResponse(result, throwable);
        var response = Response.ok(page.catalog())
                .header("Access-Control-Expose-Headers", NEXT_PAGINATION_QUERY_HEADER + ", " + PREVIOUS_PAGINATION_QUERY_HEADER);
        if (page.nextPaginationQuery() != null) {
            response.header(NEXT_PAGINATION_QUERY_HEADER, page.nextPaginationQuery());
        }
        if (page.previousPaginationQuery() != null) {
            response.header(PREVIOUS_PAGINATION_QUERY_HEADER, page.previousPaginationQuery());
        }
        return response.build();
    }

    private <T> T toResponse(StatusResult<T> result, Throwable throwable) throws Throwable {
        if (throwable == null) {
            if (result.succeeded()) {
                return result.getContent();
            } else {
                throw new BadGatewayException(result.getFailureDetail());
            }
        } else {
            // a failure of a dependent stage comes wrapped in a CompletionException, whose message is the cause's toString
            var cause = throwable instanceof CompletionException && throwable.getCause() != null ? throwable.getCause() : throwable;
            if (cause instanceof EdcException || cause.getCause() instanceof EdcException) {
                throw new BadGatewayException(cause.getMessage());
            } else {
                throw throwable;
            }
        }
    }

}
