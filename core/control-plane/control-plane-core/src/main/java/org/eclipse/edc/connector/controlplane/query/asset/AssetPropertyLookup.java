/*
 *  Copyright (c) 2024 Bayerische Motoren Werke Aktiengesellschaft (BMW AG)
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

package org.eclipse.edc.connector.controlplane.query.asset;

import org.eclipse.edc.connector.controlplane.asset.spi.domain.Asset;
import org.eclipse.edc.connector.controlplane.asset.spi.index.AssetIdCompatibility;
import org.eclipse.edc.query.ReflectionPropertyLookup;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.query.PropertyLookup;

import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Stream;

import static java.util.Map.entry;
import static org.eclipse.edc.connector.controlplane.asset.spi.index.AssetIdCompatibility.ASSET_ID_FIELD;

public class AssetPropertyLookup implements PropertyLookup {

    private static final String PARTICIPANT_CONTEXT_ID = "participantContextId";

    private final PropertyLookup fallbackPropertyLookup = new ReflectionPropertyLookup();
    private final AssetIdCompatibility assetIdCompatibility;

    public AssetPropertyLookup(Monitor monitor) {
        this.assetIdCompatibility = new AssetIdCompatibility(monitor);
    }

    @Override
    public Object getProperty(String key, Object object) {
        if (object instanceof Asset asset) {
            if (AssetIdCompatibility.isLegacyIdOperand(key)) {
                assetIdCompatibility.warnOnce();
                return asset.getId();
            }

            // the asset id must not be shadowed by a property with the same name, as in the SQL asset index
            if (ASSET_ID_FIELD.equals(key)) {
                return asset.getId();
            }

            // the participant context filter must not be shadowed by a property with the same name
            if (PARTICIPANT_CONTEXT_ID.equals(key)) {
                return asset.getParticipantContextId();
            }

            Stream<Map.Entry<String, Function<Asset, Map<String, Object>>>> mappings = Stream.of(
                    entry("%s", Asset::getProperties),
                    entry("'%s'", Asset::getProperties),
                    entry("%s", Asset::getPrivateProperties),
                    entry("'%s'", Asset::getPrivateProperties));

            return mappings
                    .map(entry -> fallbackPropertyLookup.getProperty(entry.getKey().formatted(key), entry.getValue().apply(asset)))
                    .filter(Objects::nonNull)
                    .findFirst()
                    .orElseGet(() -> fallbackPropertyLookup.getProperty(key, asset));
        }

        return null;
    }
}
