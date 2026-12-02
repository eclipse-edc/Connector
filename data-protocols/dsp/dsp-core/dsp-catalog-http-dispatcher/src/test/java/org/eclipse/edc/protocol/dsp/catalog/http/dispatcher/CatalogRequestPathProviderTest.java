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

package org.eclipse.edc.protocol.dsp.catalog.http.dispatcher;

import okhttp3.HttpUrl;
import org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequestMessage;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogRequestPathProviderTest {

    private final CatalogRequestPathProvider pathProvider = new CatalogRequestPathProvider();

    @Test
    void shouldReturnCatalogRequestPath_whenNoPaginationQuery() {
        var path = pathProvider.providePath(message(null));

        assertThat(path).isEqualTo("/catalog/request");
    }

    @Test
    void shouldAppendThePaginationQueryAsItIs() {
        var query = "continuationToken=eyJvZmZzZXQiOjB9-_&other=a%2Bb+c/d=";

        var path = pathProvider.providePath(message(query));

        assertThat(path).isEqualTo("/catalog/request?" + query);
        assertThat(HttpUrl.get("http://provider/api/dsp" + path).encodedQuery()).isEqualTo(query);
    }

    private CatalogRequestMessage message(String paginationQuery) {
        return CatalogRequestMessage.Builder.newInstance()
                .protocol("protocol")
                .counterPartyAddress("http://provider/api/dsp")
                .paginationQuery(paginationQuery)
                .build();
    }
}
