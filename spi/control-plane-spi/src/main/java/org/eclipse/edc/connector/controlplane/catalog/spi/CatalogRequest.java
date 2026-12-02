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

package org.eclipse.edc.connector.controlplane.catalog.spi;

import com.fasterxml.jackson.annotation.JsonCreator;
import org.eclipse.edc.spi.query.QuerySpec;
import org.jetbrains.annotations.Nullable;
import tools.jackson.databind.annotation.JsonPOJOBuilder;

import java.util.ArrayList;
import java.util.List;

import static org.eclipse.edc.spi.constants.CoreConstants.EDC_NAMESPACE;

public class CatalogRequest {

    public static final String CATALOG_REQUEST_TYPE_TERM = "CatalogRequest";
    public static final String CATALOG_REQUEST_TYPE = EDC_NAMESPACE + CATALOG_REQUEST_TYPE_TERM;
    @Deprecated(since = "management-api:v4")
    public static final String CATALOG_REQUEST_PROTOCOL = EDC_NAMESPACE + "protocol";
    public static final String CATALOG_REQUEST_PROFILE = EDC_NAMESPACE + "profile";
    public static final String CATALOG_REQUEST_COUNTER_PARTY_ADDRESS = EDC_NAMESPACE + "counterPartyAddress";
    public static final String CATALOG_REQUEST_COUNTER_PARTY_ID = EDC_NAMESPACE + "counterPartyId";
    public static final String CATALOG_REQUEST_QUERY_SPEC = EDC_NAMESPACE + "querySpec";
    public static final String CATALOG_REQUEST_ADDITIONAL_SCOPES = EDC_NAMESPACE + "additionalScopes";
    public static final String CATALOG_REQUEST_PAGINATION_QUERY = EDC_NAMESPACE + "paginationQuery";
    private List<String> additionalScopes = new ArrayList<>();
    private QuerySpec querySpec;
    private String counterPartyAddress;
    private String counterPartyId;
    private String protocol;
    private String paginationQuery;

    private CatalogRequest() {
    }

    public List<String> getAdditionalScopes() {
        return additionalScopes;
    }

    public String getCounterPartyAddress() {
        return counterPartyAddress;
    }

    public String getCounterPartyId() {
        return counterPartyId;
    }

    public QuerySpec getQuerySpec() {
        return querySpec;
    }

    @Deprecated(since = "management-api:v4")
    public String getProtocol() {
        return protocol;
    }

    public String getProfile() {
        return protocol;
    }

    /**
     * The query of a pagination link of the provider's catalog, as the provider sent it (see
     * {@link org.eclipse.edc.connector.controlplane.services.spi.catalog.CatalogPage}): the request is sent with it, to get
     * the page the link leads to.
     *
     * @return the pagination query, or null to request the catalog with the query spec only.
     */
    @Nullable
    public String getPaginationQuery() {
        return paginationQuery;
    }

    @JsonPOJOBuilder(withPrefix = "")
    public static final class Builder {
        private final CatalogRequest instance;

        private Builder() {
            instance = new CatalogRequest();
        }

        @JsonCreator
        public static Builder newInstance() {
            return new Builder();
        }

        public Builder querySpec(QuerySpec querySpec) {
            instance.querySpec = querySpec;
            return this;
        }

        public Builder counterPartyAddress(String counterPartyAddress) {
            instance.counterPartyAddress = counterPartyAddress;
            return this;
        }

        public Builder counterPartyId(String counterPartyId) {
            instance.counterPartyId = counterPartyId;
            return this;
        }

        @Deprecated(since = "management-api:v4")
        public Builder protocol(String protocol) {
            instance.protocol = protocol;
            return this;
        }

        public Builder profile(String profile) {
            instance.protocol = profile;
            return this;
        }

        public Builder paginationQuery(String paginationQuery) {
            instance.paginationQuery = paginationQuery;
            return this;
        }

        public Builder additionalScopes(List<String> additionalScopes) {
            instance.additionalScopes = additionalScopes;
            return this;
        }

        public Builder additionalScope(String additionalScope) {
            instance.additionalScopes.add(additionalScope);
            return this;
        }

        public CatalogRequest build() {
            return instance;
        }
    }
}
