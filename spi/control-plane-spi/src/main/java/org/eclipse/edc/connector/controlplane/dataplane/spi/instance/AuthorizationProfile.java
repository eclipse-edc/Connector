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

package org.eclipse.edc.connector.controlplane.dataplane.spi.instance;

import java.util.Map;

/**
 * The authorization profile registered to a DataPlaneInstance
 *
 * @param type the type.
 * @param properties the properties.
 */
public record AuthorizationProfile(String type, Map<String, Object> properties) {

    /**
     * Prints the property names only, as the values can contain secrets.
     */
    @Override
    public String toString() {
        return "AuthorizationProfile[type=%s, properties=%s]".formatted(type, properties == null ? null : properties.keySet());
    }
}
