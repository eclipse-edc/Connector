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

package org.eclipse.edc.connector.controlplane.services.spi.protocol;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ProtocolResponseTest {

    @Test
    void headers_shouldIgnoreTheCaseOfTheName() {
        var response = new ProtocolResponse<>("body", Map.of("Link", List.of("a"), "link", List.of("b")));

        assertThat(response.headers("LINK")).containsExactlyInAnyOrder("a", "b");
        assertThat(response.headers("Missing")).isEmpty();
    }

    @Test
    void linkQuery_shouldReturnTheRawQueryOfTheLinkWithTheRelationType() {
        var response = withLinks("<http://provider/catalog/request?continuationToken=a+b/c%2B==&x=y>; rel=\"next\", " +
                "<http://provider/catalog/request?continuationToken=prev>; rel=\"prev\"");

        assertThat(response.linkQuery("next")).isEqualTo("continuationToken=a+b/c%2B==&x=y");
        assertThat(response.linkQuery("prev", "previous")).isEqualTo("continuationToken=prev");
    }

    @Test
    void linkQuery_shouldFindTheLinkInAnyHeader() {
        var response = new ProtocolResponse<>("body", Map.of("link", List.of("<http://provider?first>; rel=\"first\"", "<http://provider?n=1>; rel=previous")));

        assertThat(response.linkQuery("prev", "previous")).isEqualTo("n=1");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "<http://provider?n=1>; rel=next",
            "<http://provider?n=1>; rel=\"NEXT\"",
            "<http://provider?n=1>; title=\"page\"; rel=\"last next\"",
            "<http://provider?n=1> ;rel = \"next\""
    })
    void linkQuery_shouldMatchTheRelationType(String link) {
        assertThat(withLinks(link).linkQuery("next")).isEqualTo("n=1");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "<http://provider?n=1>; rel=\"prev\"",
            "<http://provider?n=1>; rel=\"nextpage\"",
            "<http://provider?n=1>; title=\"next\"",
            "<http://provider/catalog/request>; rel=\"next\"",
            "<http://provider/catalog/request?>; rel=\"next\"",
            "<http://provider/catalog request?n=1>; rel=\"next\""
    })
    void linkQuery_shouldReturnNull_whenThereIsNoMatchingLinkWithQuery(String link) {
        assertThat(withLinks(link).linkQuery("next")).isNull();
    }

    @Test
    void linkQuery_shouldSkipInvalidLinks() {
        var response = withLinks("<http://provider/a b?n=0>; rel=\"next\", <http://provider?n=1>; rel=\"next\"");

        assertThat(response.linkQuery("next")).isEqualTo("n=1");
    }

    @Test
    void linkQuery_shouldReturnNull_whenThereAreNoLinks() {
        assertThat(new ProtocolResponse<>("body", null).linkQuery("next")).isNull();
    }

    private ProtocolResponse<String> withLinks(String linkHeader) {
        return new ProtocolResponse<>("body", Map.of("Link", List.of(linkHeader)));
    }
}
