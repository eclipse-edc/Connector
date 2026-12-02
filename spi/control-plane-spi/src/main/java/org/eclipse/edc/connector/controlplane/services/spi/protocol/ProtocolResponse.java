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

import org.jetbrains.annotations.Nullable;

import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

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

    private static final Pattern LINK = Pattern.compile("<([^>]*)>([^<]*)");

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

    /**
     * The query of the first {@code Link} header link (RFC 8288) with one of the given relation types, e.g. the
     * {@code next} link of a paginated catalog, as it is in the link: still encoded, without the leading {@code ?}.
     * Links whose target is not a valid URI are ignored.
     *
     * @param relationTypes the relation types, compared ignoring the case.
     * @return the query, or null if there is no such link, or it has no query.
     */
    public @Nullable String linkQuery(String... relationTypes) {
        for (var header : headers("Link")) {
            var links = LINK.matcher(header);
            while (links.find()) {
                if (hasRelationType(links.group(2), relationTypes)) {
                    var query = rawQuery(links.group(1));
                    if (query != null) {
                        return query;
                    }
                }
            }
        }
        return null;
    }

    private static boolean hasRelationType(String linkParameters, String... relationTypes) {
        return Arrays.stream(linkParameters.split("[;,]"))
                .map(parameter -> parameter.split("=", 2))
                .filter(parameter -> parameter.length == 2 && parameter[0].trim().equalsIgnoreCase("rel"))
                .map(parameter -> parameter[1].replace("\"", "").trim())
                .flatMap(relations -> Arrays.stream(relations.split("\\s+")))
                .anyMatch(relation -> Arrays.stream(relationTypes).anyMatch(relation::equalsIgnoreCase));
    }

    private static @Nullable String rawQuery(String uri) {
        try {
            var query = URI.create(uri).getRawQuery();
            return query == null || query.isBlank() ? null : query;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
