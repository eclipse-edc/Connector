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

package org.eclipse.edc.connector.controlplane.api.management.authentication;

import org.eclipse.edc.api.auth.spi.registry.ApiAuthenticationRegistry;
import org.eclipse.edc.runtime.metamodel.annotation.Extension;
import org.eclipse.edc.runtime.metamodel.annotation.Inject;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.system.ServiceExtension;
import org.eclipse.edc.web.spi.configuration.ApiContext;

import static org.eclipse.edc.connector.controlplane.api.management.authentication.ManagementApiAuthenticationCheckExtension.NAME;

/**
 * Logs a warning at start-up when no authentication is configured for the Management API, i.e. when no
 * {@link org.eclipse.edc.api.auth.spi.AuthenticationService} is registered for the {@code management} context, e.g.
 * through {@code web.http.management.auth.type}.
 */
@Extension(NAME)
public class ManagementApiAuthenticationCheckExtension implements ServiceExtension {

    public static final String NAME = "Management API Authentication Check";

    @Inject
    private ApiAuthenticationRegistry authenticationRegistry;

    @Inject
    private Monitor monitor;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public void start() {
        if (!authenticationRegistry.hasService(ApiContext.MANAGEMENT)) {
            monitor.warning("No authentication is configured for the Management API: every request to it is accepted. " +
                    "Configure 'web.http.%s.auth.type', or make sure that only trusted clients can reach the Management API port.".formatted(ApiContext.MANAGEMENT));
        }
    }
}
