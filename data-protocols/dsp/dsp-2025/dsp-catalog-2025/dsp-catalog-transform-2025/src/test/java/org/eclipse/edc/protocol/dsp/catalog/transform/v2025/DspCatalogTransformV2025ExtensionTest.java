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

package org.eclipse.edc.protocol.dsp.catalog.transform.v2025;

import jakarta.json.Json;
import jakarta.json.JsonObject;
import org.eclipse.edc.boot.system.injection.ObjectFactory;
import org.eclipse.edc.junit.extensions.DependencyInjectionExtension;
import org.eclipse.edc.junit.extensions.TestExtensionContext;
import org.eclipse.edc.participant.spi.ParticipantIdMapper;
import org.eclipse.edc.protocol.dsp.catalog.transform.to.JsonObjectToCatalogRequestMessageTransformer;
import org.eclipse.edc.spi.EdcException;
import org.eclipse.edc.spi.query.CriterionOperatorRegistry;
import org.eclipse.edc.spi.query.QuerySpec;
import org.eclipse.edc.spi.system.ServiceExtensionContext;
import org.eclipse.edc.spi.system.configuration.ConfigFactory;
import org.eclipse.edc.spi.types.TypeManager;
import org.eclipse.edc.transform.spi.TransformerContext;
import org.eclipse.edc.transform.spi.TypeTransformer;
import org.eclipse.edc.transform.spi.TypeTransformerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.eclipse.edc.protocol.dsp.spi.type.Dsp2025Constants.DSP_NAMESPACE_V_2025_1;
import static org.eclipse.edc.protocol.dsp.spi.type.Dsp2025Constants.DSP_TRANSFORMER_CONTEXT_V_2025_1;
import static org.eclipse.edc.protocol.dsp.spi.type.DspCatalogPropertyAndTypeNames.DSPACE_PROPERTY_FILTER_TERM;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(DependencyInjectionExtension.class)
class DspCatalogTransformV2025ExtensionTest {

    private static final String MAX_LIMIT = "edc.dsp.catalog.limit.max";

    private final TypeTransformerRegistry registry = mock();
    private final TypeTransformerRegistry dspRegistry = mock();

    @BeforeEach
    void setUp(ServiceExtensionContext context) {
        when(registry.forContext(DSP_TRANSFORMER_CONTEXT_V_2025_1)).thenReturn(dspRegistry);
        context.registerService(TypeTransformerRegistry.class, registry);
        context.registerService(TypeManager.class, mock());
        context.registerService(ParticipantIdMapper.class, mock());
        context.registerService(CriterionOperatorRegistry.class, mock());
    }

    @Test
    void shouldNotCapTheCatalogRequestLimit_whenNoMaximumIsConfigured(DspCatalogTransformV2025Extension extension, ServiceExtensionContext context) {
        extension.initialize(context);

        assertThat(transformedLimit(1000)).isEqualTo(1000);
    }

    @Test
    void shouldCapTheCatalogRequestLimit_whenMaximumIsConfigured(TestExtensionContext context, ObjectFactory factory) {
        context.setConfig(ConfigFactory.fromMap(Map.of(MAX_LIMIT, "10")));
        var extension = factory.constructInstance(DspCatalogTransformV2025Extension.class);

        extension.initialize(context);

        assertThat(transformedLimit(1000)).isEqualTo(10);
        assertThat(transformedLimit(5)).isEqualTo(5);
    }

    @Test
    void shouldFail_whenMaximumIsNotGreaterThanZero(TestExtensionContext context, ObjectFactory factory) {
        context.setConfig(ConfigFactory.fromMap(Map.of(MAX_LIMIT, "0")));
        var extension = factory.constructInstance(DspCatalogTransformV2025Extension.class);

        assertThatThrownBy(() -> extension.initialize(context)).isInstanceOf(EdcException.class).hasMessageContaining(MAX_LIMIT);
    }

    private int transformedLimit(int requestedLimit) {
        var captor = ArgumentCaptor.forClass(TypeTransformer.class);
        verify(dspRegistry, atLeastOnce()).register(captor.capture());
        var transformer = captor.getAllValues().stream()
                .filter(JsonObjectToCatalogRequestMessageTransformer.class::isInstance)
                .map(JsonObjectToCatalogRequestMessageTransformer.class::cast)
                .findFirst().orElseThrow();
        var transformerContext = mock(TransformerContext.class);
        when(transformerContext.transform(any(JsonObject.class), eq(QuerySpec.class)))
                .thenReturn(QuerySpec.Builder.newInstance().limit(requestedLimit).build());
        var message = Json.createObjectBuilder()
                .add(DSP_NAMESPACE_V_2025_1.toIri(DSPACE_PROPERTY_FILTER_TERM), Json.createObjectBuilder())
                .build();

        return transformer.transform(message, transformerContext).getQuerySpec().getLimit();
    }
}
