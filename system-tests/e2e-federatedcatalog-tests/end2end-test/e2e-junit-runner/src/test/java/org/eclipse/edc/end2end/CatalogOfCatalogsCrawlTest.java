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

package org.eclipse.edc.end2end;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import org.eclipse.edc.crawler.spi.TargetNode;
import org.eclipse.edc.crawler.spi.TargetNodeDirectory;
import org.eclipse.edc.junit.annotations.EndToEndTest;
import org.eclipse.edc.junit.extensions.EmbeddedRuntime;
import org.eclipse.edc.junit.extensions.RuntimeExtension;
import org.eclipse.edc.junit.extensions.RuntimePerClassExtension;
import org.eclipse.edc.runtime.metamodel.annotation.Inject;
import org.eclipse.edc.spi.system.ServiceExtension;
import org.eclipse.edc.spi.system.configuration.ConfigFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.stream.IntStream;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static java.time.Duration.ofSeconds;
import static java.util.Map.entry;
import static java.util.Map.ofEntries;
import static org.awaitility.Awaitility.await;
import static org.eclipse.edc.protocol.dsp.spi.type.Dsp2025Constants.DATASPACE_PROTOCOL_HTTP_V_2025_1;
import static org.eclipse.edc.util.io.Ports.getFreePort;

/**
 * Crawls nodes that are served by the same host, e.g. a catalog server and the connectors of its participant behind one
 * ingress, whose catalogs contain a sub-catalog served by that host as well.
 */
@EndToEndTest
class CatalogOfCatalogsCrawlTest {

    // above the number of concurrent requests per host of the HTTP client (edc.http.client.max.requests.per.host, 5)
    private static final int NODES = 6;
    private static final String PARTICIPANT_CONTEXT_ID = "test-catalog";

    @RegisterExtension
    @Order(0)
    static final WireMockExtension NODE_HOST = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            // the nodes are stubbed once for all the crawls
            .resetOnEachTest(false)
            .build();

    @RegisterExtension
    @Order(1)
    static final RuntimeExtension CATALOG = new RuntimePerClassExtension(
            new EmbeddedRuntime("catalog", ":dist:bom:federatedcatalog-base-bom", ":extensions:common:iam:iam-mock")
                    .configurationProvider(() -> ConfigFactory.fromMap(ofEntries(
                            // leaves the time to stub the nodes before the first crawl, a node that is not stubbed yet is crawled again after 10 seconds
                            entry("edc.catalog.cache.execution.delay.seconds", "2"),
                            entry("edc.catalog.cache.execution.period.seconds", "60"),
                            entry("edc.participant.id", PARTICIPANT_CONTEXT_ID),
                            entry("web.http.port", String.valueOf(getFreePort())),
                            entry("web.http.path", "/api/v1"),
                            entry("web.http.protocol.port", String.valueOf(getFreePort())),
                            entry("web.http.protocol.path", "/api/v1/dsp"),
                            entry("web.http.management.port", String.valueOf(getFreePort())),
                            entry("web.http.management.path", "/management"),
                            entry("web.http.version.port", String.valueOf(getFreePort())),
                            entry("web.http.version.path", "/.well-known/version")
                    )))
                    .registerSystemExtension(ServiceExtension.class, new SeedNodesExtension())
    );

    @BeforeAll
    static void stubNodes() {
        // the root catalogs are answered slowly, so that the crawls of all the nodes are in progress at the same time
        IntStream.range(0, NODES).forEach(i -> {
            NODE_HOST.stubFor(post(urlEqualTo("/node-%d/catalog/request".formatted(i)))
                    .willReturn(aResponse().withStatus(200).withHeader("Content-Type", "application/json")
                            .withFixedDelay(1000)
                            .withBody(rootCatalog(i))));
            NODE_HOST.stubFor(post(urlEqualTo("/node-%d/sub/catalog/request".formatted(i)))
                    .willReturn(aResponse().withStatus(200).withHeader("Content-Type", "application/json")
                            .withBody(subCatalog(i))));
        });
    }

    @Test
    void crawl_shouldExpandSubCatalogs_whenNodesAndSubCatalogsAreServedBySameHost() {
        await().atMost(ofSeconds(30)).untilAsserted(() ->
                NODE_HOST.verify(NODES, postRequestedFor(urlMatching("/node-\\d+/sub/catalog/request"))));
    }

    private static String rootCatalog(int node) {
        return """
                {
                  "@context": {
                    "@vocab": "https://w3id.org/edc/v0.0.1/ns/",
                    "dcat": "http://www.w3.org/ns/dcat#",
                    "dct": "http://purl.org/dc/terms/",
                    "odrl": "http://www.w3.org/ns/odrl/2/",
                    "dspace": "https://w3id.org/dspace/2025/1/"
                  },
                  "@id": "root-catalog-%1$d",
                  "@type": "dcat:Catalog",
                  "dcat:catalog": [
                    {
                      "@id": "sub-catalog-%1$d",
                      "@type": "dcat:Catalog",
                      "dcat:dataset": [],
                      "dcat:service": {
                        "@id": "sub-catalog-service-%1$d",
                        "@type": "dcat:DataService",
                        "dcat:endpointURL": "%2$s/node-%1$d/sub"
                      }
                    }
                  ],
                  "dspace:participantId": "participant-%1$d"
                }
                """.formatted(node, NODE_HOST.baseUrl());
    }

    private static String subCatalog(int node) {
        return """
                {
                  "@context": {
                    "@vocab": "https://w3id.org/edc/v0.0.1/ns/",
                    "dcat": "http://www.w3.org/ns/dcat#",
                    "dspace": "https://w3id.org/dspace/2025/1/"
                  },
                  "@id": "sub-catalog-%1$d",
                  "@type": "dcat:Catalog",
                  "dcat:dataset": [],
                  "dspace:participantId": "participant-%1$d"
                }
                """.formatted(node);
    }

    private static class SeedNodesExtension implements ServiceExtension {

        @Inject
        private TargetNodeDirectory targetNodeDirectory;

        @Override
        public void prepare() {
            IntStream.range(0, NODES).forEach(i -> targetNodeDirectory.insert(new TargetNode(
                    "node-" + i, "participant-" + i, "participant-" + i, NODE_HOST.baseUrl() + "/node-" + i,
                    PARTICIPANT_CONTEXT_ID, List.of(DATASPACE_PROTOCOL_HTTP_V_2025_1))));
        }
    }
}
