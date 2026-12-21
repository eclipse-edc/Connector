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

package org.eclipse.edc.catalog.crawler.cache.query;

import org.eclipse.edc.runtime.metamodel.annotation.Setting;
import org.eclipse.edc.runtime.metamodel.annotation.Settings;

/**
 * How much is fetched when crawling a node. What is beyond a limit is not fetched, the crawl keeps what was fetched. A
 * crawl that takes longer than the timeout fails.
 */
@Settings
public record CatalogCrawlLimits(

        @Setting(
                description = "How deep the sub-catalogs of a node's catalog are fetched: 1 fetches the sub-catalogs of the node's catalog, 2 their sub-catalogs too, and so on. Deeper sub-catalogs are not fetched, which is logged",
                key = MAX_DEPTH_SETTING,
                defaultValue = "2")
        int maxDepth,

        @Setting(
                description = "The maximum number of catalogs, the node's catalog and its sub-catalogs, fetched when crawling a node. Further sub-catalogs are not fetched, which is logged",
                key = MAX_CATALOGS_SETTING,
                defaultValue = "100")
        int maxCatalogs,

        @Setting(
                description = "The maximum number of pages fetched for one catalog. Further pages are not fetched, which is logged",
                key = "edc.catalog.cache.crawl.pages.max",
                defaultValue = "1000")
        int maxPages,

        @Setting(
                description = "The maximum time, in seconds, of the crawl of a node, sub-catalogs and pages included. A crawl that takes longer fails, and is retried as any failed crawl",
                key = TIMEOUT_SETTING,
                defaultValue = "600")
        long timeoutSeconds

) {

    public static final String MAX_DEPTH_SETTING = "edc.catalog.cache.crawl.depth.max";
    public static final String MAX_CATALOGS_SETTING = "edc.catalog.cache.crawl.catalogs.max";
    public static final String TIMEOUT_SETTING = "edc.catalog.cache.crawl.timeout.seconds";

}
