/*
 *  Copyright (c) 2024 Bayerische Motoren Werke Aktiengesellschaft (BMW AG)
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Bayerische Motoren Werke Aktiengesellschaft (BMW AG) - initial API and implementation
 *
 */

package org.eclipse.edc.connector.controlplane.api.management.catalog;

import jakarta.json.JsonObject;
import jakarta.ws.rs.container.AsyncResponse;
import jakarta.ws.rs.core.Response;
import org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest;
import org.eclipse.edc.connector.controlplane.catalog.spi.DatasetRequest;
import org.eclipse.edc.connector.controlplane.services.spi.catalog.CatalogPage;
import org.eclipse.edc.connector.controlplane.services.spi.catalog.CatalogService;
import org.eclipse.edc.participantcontext.single.spi.SingleParticipantContextSupplier;
import org.eclipse.edc.spi.EdcException;
import org.eclipse.edc.spi.response.StatusResult;
import org.eclipse.edc.transform.spi.TypeTransformerRegistry;
import org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry;
import org.eclipse.edc.web.spi.exception.BadGatewayException;
import org.eclipse.edc.web.spi.exception.InvalidRequestException;
import org.eclipse.edc.web.spi.exception.ValidationFailureException;

import java.util.concurrent.CompletionException;

import static org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest.CATALOG_REQUEST_TYPE;
import static org.eclipse.edc.connector.controlplane.catalog.spi.DatasetRequest.DATASET_REQUEST_TYPE;
import static org.eclipse.edc.connector.controlplane.services.spi.catalog.CatalogPage.NEXT_PAGINATION_QUERY_HEADER;
import static org.eclipse.edc.connector.controlplane.services.spi.catalog.CatalogPage.PREVIOUS_PAGINATION_QUERY_HEADER;
import static org.eclipse.edc.web.spi.exception.ServiceResultHandler.exceptionMapper;


public abstract class BaseCatalogApiController {

    private final CatalogService service;
    private final TypeTransformerRegistry transformerRegistry;
    private final JsonObjectValidatorRegistry validatorRegistry;
    private final SingleParticipantContextSupplier participantContextSupplier;

    public BaseCatalogApiController(CatalogService service, TypeTransformerRegistry transformerRegistry,
                                    JsonObjectValidatorRegistry validatorRegistry, SingleParticipantContextSupplier participantContextSupplier) {
        this.service = service;
        this.transformerRegistry = transformerRegistry;
        this.validatorRegistry = validatorRegistry;
        this.participantContextSupplier = participantContextSupplier;
    }

    public void requestCatalog(JsonObject requestBody, AsyncResponse response) {
        validatorRegistry.validate(CATALOG_REQUEST_TYPE, requestBody).orElseThrow(ValidationFailureException::new);

        var participantContext = participantContextSupplier.get()
                .orElseThrow(exceptionMapper(CatalogRequest.class));

        var request = transformerRegistry.transform(requestBody, CatalogRequest.class)
                .orElseThrow(InvalidRequestException::new);


        service.requestCatalogPage(participantContext, request)
                .whenComplete((result, throwable) -> {
                    try {
                        response.resume(toCatalogResponse(result, throwable));
                    } catch (Throwable mapped) {
                        response.resume(mapped);
                    }
                });
    }

    public void getDataset(JsonObject requestBody, AsyncResponse response) {
        validatorRegistry.validate(DATASET_REQUEST_TYPE, requestBody).orElseThrow(ValidationFailureException::new);

        var participantContext = participantContextSupplier.get()
                .orElseThrow(exceptionMapper(CatalogRequest.class));

        var request = transformerRegistry.transform(requestBody, DatasetRequest.class)
                .orElseThrow(InvalidRequestException::new);

        service.requestDataset(participantContext, request.getId(), request.getCounterPartyId(), request.getCounterPartyAddress(), request.getProtocol())
                .whenComplete((result, throwable) -> {
                    try {
                        response.resume(toResponse(result, throwable));
                    } catch (Throwable mapped) {
                        response.resume(mapped);
                    }
                });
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
