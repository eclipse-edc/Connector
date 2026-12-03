/*
 *  Copyright (c) 2023 Fraunhofer-Gesellschaft zur Förderung der angewandten Forschung e.V.
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Fraunhofer-Gesellschaft zur Förderung der angewandten Forschung e.V. - initial API and implementation
 *
 */

package org.eclipse.edc.protocol.dsp.catalog.transform.to;

import jakarta.json.JsonObject;
import org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequestMessage;
import org.eclipse.edc.jsonld.spi.JsonLdNamespace;
import org.eclipse.edc.jsonld.spi.transformer.NamespacedJsonLdToModelTransformer;
import org.eclipse.edc.spi.query.QuerySpec;
import org.eclipse.edc.transform.spi.TransformerContext;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

import static org.eclipse.edc.protocol.dsp.spi.type.DspCatalogPropertyAndTypeNames.DSPACE_PROPERTY_FILTER_TERM;

/**
 * Transforms a {@link JsonObject} in JSON-LD expanded form to a {@link CatalogRequestMessage}. The limit of the query is
 * capped to a maximum page size, if one is set: the catalog then returns at most that many datasets, and the pagination
 * links continue from there.
 */
public class JsonObjectToCatalogRequestMessageTransformer extends NamespacedJsonLdToModelTransformer<JsonObject, CatalogRequestMessage> {

    private final int maxLimit;

    public JsonObjectToCatalogRequestMessageTransformer(JsonLdNamespace namespace) {
        this(namespace, Integer.MAX_VALUE);
    }

    /**
     * Instantiates the transformer.
     *
     * @param namespace the DSP namespace.
     * @param maxLimit  the maximum limit of a catalog request query, greater than 0.
     */
    public JsonObjectToCatalogRequestMessageTransformer(JsonLdNamespace namespace, int maxLimit) {
        super(JsonObject.class, CatalogRequestMessage.class, namespace);
        if (maxLimit <= 0) {
            throw new IllegalArgumentException("The maximum limit of a catalog request must be greater than 0, but was " + maxLimit);
        }
        this.maxLimit = maxLimit;
    }

    @Override
    public @Nullable CatalogRequestMessage transform(@NotNull JsonObject object, @NotNull TransformerContext context) {
        var querySpec = Optional.of(object)
                .map(it -> it.get(forNamespace(DSPACE_PROPERTY_FILTER_TERM)))
                .map(it -> transformObject(it, QuerySpec.class, context))
                .orElseGet(QuerySpec::firstPage);

        return CatalogRequestMessage.Builder.newInstance()
                .querySpec(capped(querySpec))
                .build();
    }

    private QuerySpec capped(QuerySpec querySpec) {
        if (querySpec.getLimit() <= maxLimit) {
            return querySpec;
        }
        return querySpec.toBuilder().limit(maxLimit).build();
    }

}
