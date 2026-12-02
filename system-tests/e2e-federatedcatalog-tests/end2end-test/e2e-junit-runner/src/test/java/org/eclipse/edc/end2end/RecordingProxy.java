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

package org.eclipse.edc.end2end;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

/**
 * A reverse proxy that forwards every request to a target and records the path, query and status of each of them. It
 * stands for a proxy in front of the provider, whose URL the provider does not know: the links of the provider point
 * to the provider itself.
 */
class RecordingProxy implements AutoCloseable {

    private static final Set<String> FORWARDED_REQUEST_HEADERS = Set.of("authorization", "content-type", "accept");
    private static final Set<String> FORWARDED_RESPONSE_HEADERS = Set.of("content-type", "link");

    private final HttpServer server;
    private final HttpClient client = HttpClient.newHttpClient();
    private final String target;
    private final List<Exchange> exchanges = new CopyOnWriteArrayList<>();

    RecordingProxy(int port, String target) throws IOException {
        this.target = target;
        server = HttpServer.create(new InetSocketAddress("localhost", port), 0);
        server.createContext("/", this::forward);
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();
    }

    /**
     * The requests forwarded so far whose path ends with the given suffix.
     */
    List<Exchange> exchanges(String pathSuffix) {
        return exchanges.stream().filter(exchange -> exchange.path().endsWith(pathSuffix)).toList();
    }

    void clear() {
        exchanges.clear();
    }

    @Override
    public void close() {
        server.stop(0);
    }

    private void forward(HttpExchange exchange) throws IOException {
        try (exchange) {
            var uri = exchange.getRequestURI();
            var body = exchange.getRequestBody().readAllBytes();
            var request = HttpRequest.newBuilder(URI.create(target + uri.getRawPath() + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery())))
                    .method(exchange.getRequestMethod(), body.length == 0 ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(body));
            exchange.getRequestHeaders().forEach((name, values) -> {
                if (FORWARDED_REQUEST_HEADERS.contains(name.toLowerCase())) {
                    values.forEach(value -> request.header(name, value));
                }
            });

            var response = client.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
            exchanges.add(new Exchange(exchange.getRequestMethod(), uri.getRawPath(), uri.getRawQuery(), response.statusCode()));

            response.headers().map().forEach((name, values) -> {
                if (FORWARDED_RESPONSE_HEADERS.contains(name.toLowerCase())) {
                    values.forEach(value -> exchange.getResponseHeaders().add(name, value));
                }
            });
            var responseBody = response.body();
            exchange.sendResponseHeaders(response.statusCode(), responseBody.length == 0 ? -1 : responseBody.length);
            exchange.getResponseBody().write(responseBody);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(e);
        }
    }

    /**
     * A forwarded request.
     *
     * @param method   the HTTP method.
     * @param path     the raw path.
     * @param rawQuery the raw query, or null.
     * @param status   the status of the response of the target.
     */
    record Exchange(String method, String path, String rawQuery, int status) {
    }
}
