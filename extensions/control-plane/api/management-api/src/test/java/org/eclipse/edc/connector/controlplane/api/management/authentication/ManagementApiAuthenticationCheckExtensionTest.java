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
import org.eclipse.edc.junit.extensions.DependencyInjectionExtension;
import org.eclipse.edc.junit.extensions.TestExtensionContext;
import org.eclipse.edc.spi.monitor.Monitor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(DependencyInjectionExtension.class)
class ManagementApiAuthenticationCheckExtensionTest {

    private final ApiAuthenticationRegistry authenticationRegistry = mock();
    private final Monitor monitor = mock();

    @BeforeEach
    void setUp(TestExtensionContext context) {
        context.registerService(ApiAuthenticationRegistry.class, authenticationRegistry);
        context.registerService(Monitor.class, monitor);
    }

    @Test
    void start_shouldWarn_whenNoAuthenticationIsConfigured(ManagementApiAuthenticationCheckExtension extension) {
        when(authenticationRegistry.hasService("management")).thenReturn(false);

        extension.start();

        verify(monitor).warning(contains("web.http.management.auth.type"));
    }

    @Test
    void start_shouldNotWarn_whenAuthenticationIsConfigured(ManagementApiAuthenticationCheckExtension extension) {
        when(authenticationRegistry.hasService("management")).thenReturn(true);

        extension.start();

        verify(monitor, never()).warning(anyString());
    }
}
