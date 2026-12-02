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

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.json.JsonObject;
import jakarta.ws.rs.container.AsyncResponse;
import jakarta.ws.rs.container.Suspended;
import jakarta.ws.rs.core.SecurityContext;
import org.eclipse.edc.api.management.schema.ManagementApiJsonSchema;

@OpenAPIDefinition(info = @Info(version = "v5"))
@Tag(name = "Catalog v5")
public interface CatalogApiV5 {

    @Operation(
            requestBody = @RequestBody(content = @Content(schema = @Schema(ref = ManagementApiJsonSchema.V4.CATALOG_REQUEST))),
            responses = {@ApiResponse(
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(ref = "https://w3id.org/dspace/2025/1/catalog/catalog-schema.json")
                    ),
                    headers = {
                            @Header(name = "Edc-Pagination-Next", description = "The query of the provider's next page link, if any: " +
                                    "send the same request again with it as paginationQuery to get the next page",
                                    schema = @Schema(type = "string")),
                            @Header(name = "Edc-Pagination-Prev", description = "The query of the provider's previous page link, if any: " +
                                    "send the same request again with it as paginationQuery to get the previous page",
                                    schema = @Schema(type = "string"))
                    },
                    description = "Gets contract offers (=catalog) of a single connector")}
    )
    void requestCatalogV5(String participantContextId, JsonObject request, @Suspended AsyncResponse response, SecurityContext context);

    @Operation(
            requestBody = @RequestBody(content = @Content(schema = @Schema(ref = ManagementApiJsonSchema.V4.CATALOG_REQUEST))),
            responses = {@ApiResponse(
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(ref = "https://w3id.org/dspace/2025/1/catalog/dataset-schema.json")
                    ),
                    description = "Gets single dataset from a connector")}
    )
    void getDatasetV5(String participantContextId, JsonObject request, @Suspended AsyncResponse response, SecurityContext context);

}
