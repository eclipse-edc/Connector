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

import org.eclipse.edc.spi.EdcException;

/**
 * The crawl of a node did not complete within {@link CatalogCrawlLimits#timeoutSeconds()}.
 */
public class CatalogCrawlTimeoutException extends EdcException {

    public CatalogCrawlTimeoutException(String message) {
        super(message);
    }
}
