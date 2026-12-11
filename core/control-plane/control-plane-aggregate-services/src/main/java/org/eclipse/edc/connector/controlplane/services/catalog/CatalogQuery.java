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

package org.eclipse.edc.connector.controlplane.services.catalog;

import org.eclipse.edc.spi.query.Criterion;
import org.eclipse.edc.spi.query.QuerySpec;
import org.eclipse.edc.spi.result.ServiceResult;

import java.util.List;

import static java.lang.String.format;
import static org.eclipse.edc.connector.controlplane.asset.spi.index.AssetIdCompatibility.ASSET_ID_FIELD;
import static org.eclipse.edc.connector.controlplane.asset.spi.index.AssetIdCompatibility.isLegacyIdOperand;

/**
 * The query of a counter-party's catalog request applies to what the datasets expose: the asset id and the public
 * properties of the asset. The private properties and the data address are only accessible through the Management API.
 */
final class CatalogQuery {

    private static final String PROPERTIES = "properties";
    private static final List<String> NOT_EXPOSED = List.of("privateProperties", "dataAddress", "dataplaneMetadata", "participantContextId", "createdAt");

    private CatalogQuery() {
    }

    /**
     * Restricts the query to the asset id and the public properties of the asset. A key other than the asset id is a
     * public property: e.g. {@code region} becomes {@code properties.'region'}, in the filter and in the sort field. A
     * filter on a field of the asset that is not part of the dataset, e.g. {@code privateProperties.'key'}, is rejected.
     *
     * @param querySpec the query of the counter-party.
     * @return the query on the asset id and the public properties, or a bad request.
     */
    static ServiceResult<QuerySpec> restrict(QuerySpec querySpec) {
        var notExposed = querySpec.getFilterExpression().stream()
                .map(Criterion::getOperandLeft)
                .filter(operand -> !(operand instanceof String key) || isNotExposed(key))
                .map(String::valueOf)
                .toList();
        if (!notExposed.isEmpty()) {
            return ServiceResult.badRequest(format("The catalog can only be filtered by the asset id and its public properties: %s", notExposed));
        }

        return ServiceResult.success(QuerySpec.Builder.newInstance()
                .offset(querySpec.getOffset())
                .limit(querySpec.getLimit())
                .sortOrder(querySpec.getSortOrder())
                .sortField(querySpec.getSortField() == null ? null : toPublic(querySpec.getSortField()))
                .filter(querySpec.getFilterExpression().stream()
                        .map(criterion -> criterion.withLeftOperand(toPublic((String) criterion.getOperandLeft())))
                        .toList())
                .build());
    }

    private static boolean isNotExposed(String key) {
        return NOT_EXPOSED.stream().anyMatch(field -> key.equals(field) || key.startsWith(field + "."));
    }

    /**
     * The key on the asset id, or on a public property, as the SQL asset index maps a key that is not a field of the asset.
     */
    private static String toPublic(String key) {
        if (ASSET_ID_FIELD.equals(key) || isLegacyIdOperand(key) || key.startsWith(PROPERTIES + ".")) {
            return key;
        }
        return key.contains("'") ? PROPERTIES + "." + key : format("%s.'%s'", PROPERTIES, key);
    }
}
