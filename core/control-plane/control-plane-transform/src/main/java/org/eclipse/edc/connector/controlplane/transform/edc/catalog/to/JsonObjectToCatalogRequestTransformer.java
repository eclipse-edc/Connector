/*
 *  Copyright (c) 2023 Bayerische Motoren Werke Aktiengesellschaft (BMW AG)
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

package org.eclipse.edc.connector.controlplane.transform.edc.catalog.to;

import jakarta.json.JsonObject;
import org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest;
import org.eclipse.edc.jsonld.spi.transformer.JsonLdToModelTransformer;
import org.eclipse.edc.spi.query.QuerySpec;
import org.eclipse.edc.transform.spi.TransformerContext;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.regex.Pattern;

import static java.util.Optional.ofNullable;
import static org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest.CATALOG_REQUEST_ADDITIONAL_SCOPES;
import static org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest.CATALOG_REQUEST_COUNTER_PARTY_ADDRESS;
import static org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest.CATALOG_REQUEST_COUNTER_PARTY_ID;
import static org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest.CATALOG_REQUEST_PAGINATION_QUERY;
import static org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest.CATALOG_REQUEST_PROFILE;
import static org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest.CATALOG_REQUEST_PROTOCOL;
import static org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequest.CATALOG_REQUEST_QUERY_SPEC;

public class JsonObjectToCatalogRequestTransformer extends JsonLdToModelTransformer<JsonObject, CatalogRequest> {

    /**
     * The pagination query is appended to the provider's URL as it is: it must not end the URL early ({@code #}) or
     * contain characters that cannot be in a URL.
     */
    private static final Pattern PAGINATION_QUERY = Pattern.compile("[^?#\\s\\p{Cntrl}][^#\\s\\p{Cntrl}]*");

    public JsonObjectToCatalogRequestTransformer() {
        super(JsonObject.class, CatalogRequest.class);
    }

    @Override
    public @Nullable CatalogRequest transform(@NotNull JsonObject object, @NotNull TransformerContext context) {
        var counterPartyAddress = transformString(object.get(CATALOG_REQUEST_COUNTER_PARTY_ADDRESS), context);

        // For backward compatibility if the ID is not sent, fallback to the counterPartyAddress
        var counterPartyId = ofNullable(object.get(CATALOG_REQUEST_COUNTER_PARTY_ID))
                .map(it -> transformString(it, context))
                .orElse(counterPartyAddress);

        var querySpec = ofNullable(object.get(CATALOG_REQUEST_QUERY_SPEC))
                .map(it -> transformObject(it, QuerySpec.class, context))
                .orElse(null);

        var builder = CatalogRequest.Builder.newInstance()

                .counterPartyAddress(counterPartyAddress)
                .counterPartyId(counterPartyId)
                .querySpec(querySpec);

        ofNullable(transformString(object.get(CATALOG_REQUEST_PROTOCOL), context)).ifPresent(builder::protocol);
        ofNullable(transformString(object.get(CATALOG_REQUEST_PROFILE), context)).ifPresent(builder::profile);
        var paginationQuery = transformString(object.get(CATALOG_REQUEST_PAGINATION_QUERY), context);
        if (paginationQuery != null) {
            if (!PAGINATION_QUERY.matcher(paginationQuery).matches()) {
                context.problem()
                        .invalidProperty()
                        .property(CATALOG_REQUEST_PAGINATION_QUERY)
                        .value(paginationQuery)
                        .error("must be the query of a pagination link as the provider sent it: not empty, without '?' at the start, '#', whitespace or control characters")
                        .report();
                return null;
            }
            builder.paginationQuery(paginationQuery);
        }

        ofNullable(object.getJsonArray(CATALOG_REQUEST_ADDITIONAL_SCOPES))
                .ifPresent(ja -> builder.additionalScopes(ja.stream().map(this::nodeValue).toList()));

        return builder.build();
    }

}
