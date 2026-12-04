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

package org.eclipse.edc.connector.controlplane.query.asset;

import org.eclipse.edc.connector.controlplane.asset.spi.domain.Asset;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.query.PropertyLookup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.edc.spi.constants.CoreConstants.EDC_NAMESPACE;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class AssetPropertyLookupTest {

    private final Monitor monitor = mock();
    private final PropertyLookup propertyLookup = new AssetPropertyLookup(monitor);

    @Test
    void shouldGetProperty() {
        var asset = Asset.Builder.newInstance()
                .property(EDC_NAMESPACE + "name", "test-asset")
                .build();

        var property = propertyLookup.getProperty(EDC_NAMESPACE + "name", asset);

        assertThat(property).isEqualTo("test-asset");
    }

    @Test
    void shouldGetPrivateProperty() {
        var asset = Asset.Builder.newInstance()
                .property("test-property", "some-value")
                .privateProperty("test-private-property", "somePrivateValue")
                .build();

        var property = propertyLookup.getProperty("test-private-property", asset);

        assertThat(property).isEqualTo("somePrivateValue");
    }

    @Test
    void shouldReturnNull_whenPropertyDoesNotExist() {
        var asset = Asset.Builder.newInstance().build();

        var property = propertyLookup.getProperty("not-existent", asset);

        assertThat(property).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = { EDC_NAMESPACE + "id", "'" + EDC_NAMESPACE + "id'", "'" + EDC_NAMESPACE + "id" })
    void shouldReturnAssetId_whenLegacyIdProperty(String key) {
        var asset = Asset.Builder.newInstance().id("asset-id").build();

        var property = propertyLookup.getProperty(key, asset);

        assertThat(property).isEqualTo("asset-id");
        assertThat(asset.getProperties()).doesNotContainKey(EDC_NAMESPACE + "id");
    }

    @Test
    void shouldWarnOnlyOnce_whenLegacyIdProperty() {
        var asset = Asset.Builder.newInstance().id("asset-id").build();

        propertyLookup.getProperty(EDC_NAMESPACE + "id", asset);
        propertyLookup.getProperty(EDC_NAMESPACE + "id", asset);

        verify(monitor, times(1)).warning(anyString());
    }

    @Test
    void shouldReturnAssetId_whenPropertyWithSameNameExists() {
        var asset = Asset.Builder.newInstance()
                .id("asset-id")
                .property("id", "other-id")
                .privateProperty("id", "other-private-id")
                .build();

        var property = propertyLookup.getProperty("id", asset);

        assertThat(property).isEqualTo("asset-id");
    }

    @Test
    void shouldReturnParticipantContextId_whenPropertyWithSameNameExists() {
        var asset = Asset.Builder.newInstance()
                .participantContextId("participant-context-id")
                .property("participantContextId", "other-participant-context-id")
                .privateProperty("participantContextId", "other-participant-context-id")
                .build();

        var property = propertyLookup.getProperty("participantContextId", asset);

        assertThat(property).isEqualTo("participant-context-id");
    }

    @Test
    void shouldReturnNull_whenObjectIsNotAnAsset() {
        var property = propertyLookup.getProperty("not-existent", "not-an-asset");

        assertThat(property).isNull();
    }
}
