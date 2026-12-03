/*
 *  Copyright (c) 2020 - 2022 Microsoft Corporation
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Microsoft Corporation - initial API and implementation
 *
 */

package org.eclipse.edc.spi.query;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.eclipse.edc.spi.message.Range;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonPOJOBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static org.eclipse.edc.spi.constants.CoreConstants.EDC_NAMESPACE;

/**
 * Specifies various query parameters for collection-like queries. Typical uses include API endpoints, where the query
 * is tunnelled through to the database level.
 * <p>
 * A {@link QuerySpec} without an explicit limit has no limit: the query returns all the results from the offset on.
 * Code that turns a user request into a {@link QuerySpec} should set a page size when the request has none, e.g. with
 * {@link #firstPage()} or {@link Builder#defaultPageSize()}.
 * <p>
 * A {@link QuerySpec} deserialized with Jackson is a request, so it has a limit of {@link #DEFAULT_PAGE_SIZE} when the
 * JSON has none.
 */
@JsonDeserialize(builder = QuerySpec.Builder.class)
public class QuerySpec {

    /**
     * The page size of the APIs that return a page of results, when the request does not set a limit.
     */
    public static final int DEFAULT_PAGE_SIZE = 50;

    public static final String EDC_QUERY_SPEC_TYPE_TERM = "QuerySpec";
    public static final String EDC_QUERY_SPEC_TYPE = EDC_NAMESPACE + EDC_QUERY_SPEC_TYPE_TERM;
    public static final String EDC_QUERY_SPEC_OFFSET = EDC_NAMESPACE + "offset";
    public static final String EDC_QUERY_SPEC_LIMIT = EDC_NAMESPACE + "limit";
    public static final String EDC_QUERY_SPEC_FILTER_EXPRESSION = EDC_NAMESPACE + "filterExpression";
    public static final String EDC_QUERY_SPEC_SORT_ORDER = EDC_NAMESPACE + "sortOrder";
    public static final String EDC_QUERY_SPEC_SORT_FIELD = EDC_NAMESPACE + "sortField";
    private final List<Criterion> filterExpression = new ArrayList<>();
    private int offset = 0;
    private int limit = Integer.MAX_VALUE;
    private SortOrder sortOrder = SortOrder.ASC;
    private String sortField;

    /**
     * Generates a {@link QuerySpec} without filter and without limit.
     */
    public static QuerySpec none() {
        return new QuerySpec();
    }

    /**
     * Generates a {@link QuerySpec} without filter and with a limit of {@link #DEFAULT_PAGE_SIZE}: the first page of an
     * API that returns a page of results, for a request that sets no query.
     */
    public static QuerySpec firstPage() {
        return Builder.newInstance().defaultPageSize().build();
    }

    /**
     * Generates a {@link QuerySpec} with limit = {@link Integer#MAX_VALUE} and offset = 0
     *
     * @deprecated a {@link QuerySpec} has no limit by default, use {@link #none()}.
     */
    @Deprecated(since = "1.0.0")
    public static QuerySpec max() {
        return none();
    }

    public String getSortField() {
        return sortField;
    }

    public int getOffset() {
        return offset;
    }

    public int getLimit() {
        return limit;
    }

    @JsonIgnore
    public Range getRange() {
        return new Range(offset, (int) Math.min((long) offset + limit, Integer.MAX_VALUE));
    }

    public List<Criterion> getFilterExpression() {
        return filterExpression;
    }

    public SortOrder getSortOrder() {
        return sortOrder;
    }

    /**
     * Checks whether any {@link Criterion} contains the given left-hand operand
     */
    public boolean containsAnyLeftOperand(String leftOperand) {
        return getFilterExpression().stream().anyMatch(c -> c.getOperandLeft().toString().startsWith(leftOperand));
    }

    public Builder toBuilder() {
        return new Builder()
                .offset(offset)
                .limit(limit)
                .filter(filterExpression)
                .sortOrder(sortOrder)
                .sortField(sortField);
    }

    @Override
    public int hashCode() {
        return Objects.hash(offset, limit, filterExpression, sortOrder, sortField);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        QuerySpec querySpec = (QuerySpec) o;
        return offset == querySpec.offset && limit == querySpec.limit && Objects.equals(filterExpression, querySpec.filterExpression) && sortOrder == querySpec.sortOrder && Objects.equals(sortField, querySpec.sortField);
    }

    @Override
    public String toString() {
        return "QuerySpec{" +
                "offset=" + offset +
                ", pageSize=" + limit +
                ", filterExpression=" + filterExpression +
                ", sortOrder=" + sortOrder +
                ", sortField=" + sortField +
                '}';
    }


    @JsonPOJOBuilder(withPrefix = "")
    public static final class Builder {
        private final QuerySpec querySpec;

        private Builder() {
            querySpec = new QuerySpec();
        }

        public static Builder newInstance() {
            return new Builder();
        }

        /**
         * The builder used by Jackson: a {@link QuerySpec} read from JSON is a request, so without a limit it gets
         * {@link QuerySpec#DEFAULT_PAGE_SIZE}.
         */
        @JsonCreator
        private static Builder forDeserialization() {
            return new Builder().defaultPageSize();
        }

        public Builder offset(Integer offset) {
            if (offset != null) {
                querySpec.offset = offset;
            }
            return this;
        }

        public Builder limit(Integer limit) {
            if (limit != null) {
                querySpec.limit = limit;
            }
            return this;
        }

        /**
         * Removes the limit, so that the query returns all the results from the offset on. This is the default, use it
         * to remove a limit set before, e.g. on a builder obtained with {@link QuerySpec#toBuilder()}.
         */
        public Builder unlimited() {
            return limit(Integer.MAX_VALUE);
        }

        /**
         * Sets the limit to {@link QuerySpec#DEFAULT_PAGE_SIZE}. Use it where a user request without a limit is turned
         * into a query that returns a page of results.
         */
        public Builder defaultPageSize() {
            return limit(DEFAULT_PAGE_SIZE);
        }

        @JsonIgnore
        public Builder range(Range range) {
            offset(range.getFrom());
            limit(range.getTo() - range.getFrom());
            return this;
        }

        public Builder sortOrder(SortOrder sortOrder) {
            querySpec.sortOrder = sortOrder;
            return this;
        }

        public Builder sortField(String sortField) {
            querySpec.sortField = sortField;
            return this;
        }

        public Builder filter(Criterion criterion) {
            querySpec.filterExpression.add(criterion);
            return this;
        }

        @JsonProperty("filterExpression")
        public Builder filter(List<Criterion> criteria) {
            if (criteria != null) {
                querySpec.filterExpression.addAll(criteria);
            }
            return this;
        }

        public QuerySpec build() {
            if (querySpec.offset < 0) {
                throw new IllegalArgumentException("offset");
            }
            if (querySpec.limit <= 0) {
                throw new IllegalArgumentException("limit");
            }
            return querySpec;
        }


    }
}
