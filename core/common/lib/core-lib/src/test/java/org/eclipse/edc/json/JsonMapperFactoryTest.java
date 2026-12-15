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

package org.eclipse.edc.json;

import org.junit.jupiter.api.Test;
import tools.jackson.core.util.JsonRecyclerPools;

import static org.assertj.core.api.Assertions.assertThat;

class JsonMapperFactoryTest {

    @Test
    void defaultJsonMapper_shouldUseJacksonDefaultPool() {
        var mapper = JsonMapperFactory.defaultJsonMapper();

        assertThat(mapper.tokenStreamFactory()._getRecyclerPool()).isInstanceOf(JsonRecyclerPools.ConcurrentDequePool.class);
    }

    @Test
    void defaultJsonMapper_withRecyclerPool_shouldUseIt() {
        var mapper = JsonMapperFactory.defaultJsonMapper(JsonRecyclerPools.sharedHybridPool());

        assertThat(mapper.tokenStreamFactory()._getRecyclerPool()).isSameAs(JsonRecyclerPools.sharedHybridPool());
    }

    @Test
    void typeManager_shouldKeepRecyclerPoolInEveryContext() {
        var typeManager = new JacksonTypeManager(JsonMapperFactory.defaultJsonMapper(JsonRecyclerPools.sharedHybridPool()));
        typeManager.registerTypes("foo", Object.class);

        assertThat(typeManager.getMapper().tokenStreamFactory()._getRecyclerPool()).isSameAs(JsonRecyclerPools.sharedHybridPool());
        assertThat(typeManager.getMapper("foo").tokenStreamFactory()._getRecyclerPool()).isSameAs(JsonRecyclerPools.sharedHybridPool());
        assertThat(typeManager.getMapper("bar").tokenStreamFactory()._getRecyclerPool()).isSameAs(JsonRecyclerPools.sharedHybridPool());
    }
}
