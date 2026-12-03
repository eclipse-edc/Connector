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

import org.eclipse.edc.json.JacksonTypeManager;
import org.eclipse.edc.spi.message.Range;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.eclipse.edc.spi.query.Criterion.criterion;

class QuerySpecTest {

    @Test
    void verifyIllegalArguments() {
        assertThatThrownBy(() -> QuerySpec.Builder.newInstance().limit(-10).build()).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> QuerySpec.Builder.newInstance().limit(0).build()).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> QuerySpec.Builder.newInstance().offset(-10).build()).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void verifyDefaults() {
        var spec = QuerySpec.Builder.newInstance().build();
        var assertion = assertThat(spec);

        assertion.extracting(QuerySpec::getFilterExpression).isNotNull();
        assertion.extracting(QuerySpec::getLimit).isEqualTo(Integer.MAX_VALUE);
        assertion.extracting(QuerySpec::getOffset).isEqualTo(0);
        assertion.extracting(QuerySpec::getSortOrder).isEqualTo(SortOrder.ASC);
        assertion.extracting(QuerySpec::getSortField).isNull();
    }

    @Test
    void none_shouldHaveNoLimit() {
        assertThat(QuerySpec.none().getLimit()).isEqualTo(Integer.MAX_VALUE);
    }

    @Test
    void unlimited_shouldNotLimitTheResults() {
        var spec = QuerySpec.Builder.newInstance().limit(10).unlimited().build();

        assertThat(spec.getLimit()).isEqualTo(Integer.MAX_VALUE);
        assertThat(spec.getOffset()).isEqualTo(0);
    }

    @Test
    void firstPage_shouldBeTheFirstPageOfTheDefaultPageSize() {
        var spec = QuerySpec.firstPage();

        assertThat(spec.getLimit()).isEqualTo(50);
        assertThat(spec.getOffset()).isEqualTo(0);
        assertThat(spec.getFilterExpression()).isEmpty();
    }

    @Test
    void defaultPageSize_shouldLimitToTheDefaultPageSize() {
        var spec = QuerySpec.Builder.newInstance().defaultPageSize().build();

        assertThat(spec.getLimit()).isEqualTo(50);
        assertThat(spec.getOffset()).isEqualTo(0);
    }

    @Test
    void verify_filterExprNull() {
        List<Criterion> filter = null;
        var qs = QuerySpec.Builder.newInstance().filter(filter).build();

        assertThat(qs.getFilterExpression()).isNotNull().isEmpty();
    }

    @Test
    void range_verifyCorrectConversion() {
        var spec = QuerySpec.Builder.newInstance()
                .range(new Range(37, 40))
                .build();

        assertThat(spec.getLimit()).isEqualTo(3);
        assertThat(spec.getOffset()).isEqualTo(37);

    }

    @Test
    void getRange_verifyCorrectConversion() {
        var spec = QuerySpec.Builder.newInstance()
                .limit(20)
                .offset(37)
                .build();

        var range = spec.getRange();
        assertThat(range.getFrom()).isEqualTo(37);
        assertThat(range.getTo()).isEqualTo(57);
    }

    @Test
    void getRange_shouldNotOverflow_whenThereIsNoLimit() {
        var spec = QuerySpec.Builder.newInstance()
                .offset(37)
                .build();

        var range = spec.getRange();
        assertThat(range.getFrom()).isEqualTo(37);
        assertThat(range.getTo()).isEqualTo(Integer.MAX_VALUE);
    }

    @Nested
    class Deserialization {

        private final ObjectMapper mapper = new JacksonTypeManager().getMapper();

        @Test
        void shouldLimitToTheDefaultPageSize_whenThereIsNoLimit() {
            var spec = mapper.readValue("""
                    {
                      "offset": 10,
                      "filterExpression": [{"operandLeft": "id", "operator": "=", "operandRight": "an-id"}]
                    }
                    """, QuerySpec.class);

            assertThat(spec.getLimit()).isEqualTo(50);
            assertThat(spec.getOffset()).isEqualTo(10);
            assertThat(spec.getFilterExpression()).containsExactly(criterion("id", "=", "an-id"));
            assertThat(spec.getSortOrder()).isEqualTo(SortOrder.ASC);
            assertThat(spec.getSortField()).isNull();
        }

        @Test
        void shouldReadAllTheProperties() {
            var spec = mapper.readValue("""
                    {
                      "offset": 5,
                      "limit": 7,
                      "filterExpression": [{"operandLeft": "id", "operator": "in", "operandRight": ["a", "b"]}],
                      "sortOrder": "DESC",
                      "sortField": "createdAt"
                    }
                    """, QuerySpec.class);

            assertThat(spec.getOffset()).isEqualTo(5);
            assertThat(spec.getLimit()).isEqualTo(7);
            assertThat(spec.getFilterExpression()).containsExactly(criterion("id", "in", List.of("a", "b")));
            assertThat(spec.getSortOrder()).isEqualTo(SortOrder.DESC);
            assertThat(spec.getSortField()).isEqualTo("createdAt");
        }

        @Test
        void shouldReadTheFilterExpression_withDefaultMapperSettings() {
            var stockMapper = JsonMapper.builder().build();

            var spec = stockMapper.readValue("""
                    {"filterExpression": [{"operandLeft": "id", "operator": "=", "operandRight": "an-id"}]}
                    """, QuerySpec.class);

            assertThat(spec.getFilterExpression()).containsExactly(criterion("id", "=", "an-id"));
            assertThat(spec.getLimit()).isEqualTo(50);
        }

        @Test
        void shouldIgnoreTheRange() {
            var spec = mapper.readValue("""
                    {"offset": 10, "limit": 7, "range": {"from": 0, "to": 1}}
                    """, QuerySpec.class);
            var specWithNullRange = mapper.readValue("{\"range\": null}", QuerySpec.class);

            assertThat(spec.getOffset()).isEqualTo(10);
            assertThat(spec.getLimit()).isEqualTo(7);
            assertThat(specWithNullRange.getLimit()).isEqualTo(50);
        }

        @Test
        void shouldFail_whenTheLimitIsNotValid() {
            assertThatThrownBy(() -> mapper.readValue("{\"limit\": 0}", QuerySpec.class))
                    .isInstanceOf(JacksonException.class)
                    .rootCause().isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void shouldKeepTheLimit_whenSerializedAndDeserialized() {
            var spec = QuerySpec.Builder.newInstance()
                    .offset(3)
                    .filter(criterion("id", "=", "an-id"))
                    .sortOrder(SortOrder.DESC)
                    .sortField("id")
                    .build();

            var deserialized = mapper.readValue(mapper.writeValueAsString(spec), QuerySpec.class);

            assertThat(deserialized).isEqualTo(spec);
            assertThat(deserialized.getLimit()).isEqualTo(Integer.MAX_VALUE);
        }
    }

}
