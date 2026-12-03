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

package org.eclipse.edc.connector.controlplane.dataplane.spi.instance;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AuthorizationProfileTest {

    @Test
    void toString_shouldNotContainPropertyValues() {
        var profile = new AuthorizationProfile("oauth2_client_credentials", Map.of("clientId", "my-client-id", "clientSecret", "my-client-secret"));

        assertThat(profile.toString())
                .contains("oauth2_client_credentials", "clientId", "clientSecret")
                .doesNotContain("my-client-id", "my-client-secret");
    }
}
