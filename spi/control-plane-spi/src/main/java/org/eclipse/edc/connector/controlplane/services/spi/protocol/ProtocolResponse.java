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

package org.eclipse.edc.connector.controlplane.services.spi.protocol;

import java.util.List;
import java.util.Map;

/**
 * The response to a {@link ProtocolRemoteMessageDispatcher#dispatch} with this class as response type: the body, as the
 * registered {@link ProtocolResponseBodyExtractor} extracts it, and the headers of the response, e.g. the pagination
 * {@code Link} headers of a catalog response.
 *
 * @param body    the extracted body.
 * @param headers the response headers, by name. Use {@link #headers(String)} to get them ignoring the case of the name.
 * @param <T>     the type of the extracted body.
 */
public record ProtocolResponse<T>(T body, Map<String, List<String>> headers) {

    public ProtocolResponse {
        headers = headers == null ? Map.of() : headers;
    }

    /**
     * The values of the headers with the given name, ignoring its case.
     *
     * @param name the header name.
     * @return the values, in the order of the response, or an empty list.
     */
    public List<String> headers(String name) {
        return headers.entrySet().stream()
                .filter(header -> header.getKey().equalsIgnoreCase(name))
                .flatMap(header -> header.getValue().stream())
                .toList();
    }
}
