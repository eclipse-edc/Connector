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

package org.eclipse.edc.jsonld.spi;

import jakarta.json.JsonObject;
import org.eclipse.edc.spi.result.Result;

import java.net.URI;
import java.util.List;

/**
 * Provides JsonLD expansion/compaction functionalities.
 */
public interface JsonLd {
    String DEFAULT_SCOPE = "*";

    /**
     * Expand a JsonLD document
     *
     * @param json the compacted json.
     * @return a successful {@link Result} containing the expanded {@link JsonObject} if the operation succeed, a failed one otherwise
     */
    Result<JsonObject> expand(JsonObject json);

    /**
     * Compact a JsonLD document. The context will be generated from registered contexts and namespaces.
     *
     * @param json the expanded json.
     * @return a successful {@link Result} containing the compacted {@link JsonObject} if the operation succeed, a failed one otherwise
     */
    default Result<JsonObject> compact(JsonObject json) {
        return compact(json, DEFAULT_SCOPE);
    }

    /**
     * Compact a JsonLD document. The context will be generated from registered contexts and namespaces.
     *
     * @param json  the expanded json.
     * @param scope the scope to apply during the compaction process
     * @return a successful {@link Result} containing the compacted {@link JsonObject} if the operation succeed, a failed one otherwise
     */
    Result<JsonObject> compact(JsonObject json, String scope);

    /**
     * Compact a JsonLD document. The context will be generated from registered contexts and namespaces.
     *
     * @param json               the expanded json.
     * @param additionalContexts a list of additional contexts to apply during the compaction process. The list can contain both context IRIs or JsonObjects representing the context.
     * @return a successful {@link Result} containing the compacted {@link JsonObject} if the operation succeed, a failed one otherwise
     */
    default Result<JsonObject> compact(JsonObject json, List<Object> additionalContexts) {
        return compact(json, DEFAULT_SCOPE, additionalContexts);
    }

    /**
     * Compact a JsonLD document. The context will be generated from registered contexts and namespaces.
     *
     * @param json               the expanded json.
     * @param scope              the scope to apply during the compaction process
     * @param additionalContexts a list of additional contexts to apply during the compaction process. The list can contain both context IRIs or JsonObjects representing the context.
     * @return a successful {@link Result} containing the compacted {@link JsonObject} if the operation succeed, a failed one otherwise
     */
    Result<JsonObject> compact(JsonObject json, String scope, List<Object> additionalContexts);

    /**
     * Register a JsonLD namespace in the default scope
     *
     * @param prefix     the prefix
     * @param contextIri the string representing the IRI where the context is located
     */
    default void registerNamespace(String prefix, String contextIri) {
        registerNamespace(prefix, contextIri, DEFAULT_SCOPE);
    }

    /**
     * Register a JsonLD namespace in a provided scope
     *
     * @param prefix     the prefix
     * @param contextIri the string representing the IRI where the context is located
     * @param scope      the scope where the prefix will be applied
     */
    void registerNamespace(String prefix, String contextIri, String scope);

    /**
     * Register a JsonLD context URL in the default scope
     *
     * @param contextIri the string representing the IRI where the context is located
     */
    default void registerContext(String contextIri) {
        registerContext(contextIri, DEFAULT_SCOPE);
    }

    /**
     * Register a JsonLD context URL in the provided scope
     *
     * @param contextIri the string representing the IRI where the context is located
     */
    void registerContext(String contextIri, String scope);


    /**
     * Register a JsonLD file document loader.
     * When a document is cached, that url won't be called through http/https, but the content will be
     * loaded from the URI parameter.
     *
     * @param url the url
     * @param uri the file
     */
    void registerCachedDocument(String url, URI uri);

    /**
     * Register a cached JsonLD document directly from its (already parsed) JSON content.
     * When a document is cached, that url won't be resolved through http/https, but the provided content
     * will be served instead. Unlike {@link #registerCachedDocument(String, URI)}, this method is meant to
     * be used at runtime to add or replace cached documents dynamically.
     *
     * @param url      the context url
     * @param document the JSON-LD document content
     */
    void registerCachedDocument(String url, JsonObject document);

    /**
     * Removes a document registered with {@link #registerCachedDocument(String, JsonObject)}. After removal, the
     * document registered with {@link #registerCachedDocument(String, URI)} for the url, e.g. a bundled one, is used
     * again; if there is none, the url will be resolved normally again (through the configured loaders) or fail if
     * resolution is disabled.
     *
     * @param url the context url to evict from the cache
     */
    void unregisterCachedDocument(String url);

}
