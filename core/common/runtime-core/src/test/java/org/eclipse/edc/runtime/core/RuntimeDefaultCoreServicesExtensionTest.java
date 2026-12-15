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

package org.eclipse.edc.runtime.core;

import org.eclipse.edc.boot.system.injection.ObjectFactory;
import org.eclipse.edc.junit.extensions.DependencyInjectionExtension;
import org.eclipse.edc.junit.extensions.TestExtensionContext;
import org.eclipse.edc.spi.EdcException;
import org.eclipse.edc.spi.system.configuration.ConfigFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import tools.jackson.core.util.JsonRecyclerPools;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(DependencyInjectionExtension.class)
class RuntimeDefaultCoreServicesExtensionTest {

    @Test
    void typeManager_shouldUseJacksonDefaultPool_byDefault(RuntimeDefaultCoreServicesExtension extension) {
        var mapper = extension.typeManager().getMapper();

        assertThat(mapper.tokenStreamFactory()._getRecyclerPool()).isInstanceOf(JsonRecyclerPools.ConcurrentDequePool.class);
    }

    @Test
    void typeManager_shouldUseHybridPool_whenConfigured(ObjectFactory factory, TestExtensionContext context) {
        context.setConfig(ConfigFactory.fromMap(Map.of("edc.json.recycler.pool", "hybrid")));

        var extension = factory.constructInstance(RuntimeDefaultCoreServicesExtension.class);

        assertThat(extension.typeManager().getMapper().tokenStreamFactory()._getRecyclerPool()).isSameAs(JsonRecyclerPools.sharedHybridPool());
    }

    @Test
    void typeManager_shouldFail_whenPoolIsUnknown(ObjectFactory factory, TestExtensionContext context) {
        context.setConfig(ConfigFactory.fromMap(Map.of("edc.json.recycler.pool", "unknown")));

        var extension = factory.constructInstance(RuntimeDefaultCoreServicesExtension.class);

        assertThatThrownBy(extension::typeManager).isInstanceOf(EdcException.class).hasMessageContaining("unknown");
    }
}
