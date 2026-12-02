/*
 *  Copyright (c) 2025 Metaform Systems, Inc.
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

package org.eclipse.edc.protocol.dsp.catalog.transform.v2025;

import jakarta.json.Json;
import org.eclipse.edc.participant.spi.ParticipantIdMapper;
import org.eclipse.edc.protocol.dsp.catalog.transform.from.JsonObjectFromCatalogErrorTransformer;
import org.eclipse.edc.protocol.dsp.catalog.transform.from.JsonObjectFromCatalogRequestMessageTransformer;
import org.eclipse.edc.protocol.dsp.catalog.transform.from.JsonObjectFromCatalogV2025Transformer;
import org.eclipse.edc.protocol.dsp.catalog.transform.from.JsonObjectFromDataServiceTransformer;
import org.eclipse.edc.protocol.dsp.catalog.transform.from.JsonObjectFromDatasetTransformer;
import org.eclipse.edc.protocol.dsp.catalog.transform.from.JsonObjectFromDistributionTransformer;
import org.eclipse.edc.protocol.dsp.catalog.transform.to.JsonObjectToCatalogRequestMessageTransformer;
import org.eclipse.edc.protocol.dsp.catalog.transform.to.JsonObjectToDataServiceTransformer;
import org.eclipse.edc.protocol.dsp.catalog.transform.to.JsonObjectToDatasetTransformer;
import org.eclipse.edc.protocol.dsp.catalog.transform.to.JsonObjectToDistributionTransformer;
import org.eclipse.edc.protocol.dsp.catalog.transform.v2025.to.JsonObjectToCatalogTransformer;
import org.eclipse.edc.runtime.metamodel.annotation.Extension;
import org.eclipse.edc.runtime.metamodel.annotation.Inject;
import org.eclipse.edc.runtime.metamodel.annotation.Setting;
import org.eclipse.edc.spi.EdcException;
import org.eclipse.edc.spi.query.CriterionOperatorRegistry;
import org.eclipse.edc.spi.system.ServiceExtension;
import org.eclipse.edc.spi.system.ServiceExtensionContext;
import org.eclipse.edc.spi.types.TypeManager;
import org.eclipse.edc.transform.spi.TypeTransformerRegistry;
import org.eclipse.edc.transform.transformer.edc.to.JsonObjectToCriterionTransformer;
import org.eclipse.edc.transform.transformer.edc.to.JsonObjectToQuerySpecTransformer;

import java.util.Map;

import static org.eclipse.edc.protocol.dsp.spi.type.Dsp2025Constants.DSP_NAMESPACE_V_2025_1;
import static org.eclipse.edc.protocol.dsp.spi.type.Dsp2025Constants.DSP_TRANSFORMER_CONTEXT_V_2025_1;
import static org.eclipse.edc.spi.constants.CoreConstants.JSON_LD;

/**
 * Provides the transformers for DSP v2025/1 catalog message types via the {@link TypeTransformerRegistry}.
 */
@Extension(value = DspCatalogTransformV2025Extension.NAME)
public class DspCatalogTransformV2025Extension implements ServiceExtension {

    public static final String NAME = "Dataspace Protocol 2025/1 Catalog Transform Extension";

    @Setting(key = "edc.dsp.catalog.limit.max", required = false,
            description = "Maximum number of datasets in a page of the DSP catalog. A catalog request with a greater limit gets this many datasets, " +
                    "and a next link to the following ones. Consumers that page by offset and stop at the first page that is not full " +
                    "(e.g. the catalog crawler before it followed the next links) get only part of the catalog when this is lower than their page size. " +
                    "Not set: no maximum.")
    private Integer catalogMaxLimit;

    @Inject
    private TypeTransformerRegistry registry;
    @Inject
    private TypeManager typeManager;
    @Inject
    private ParticipantIdMapper participantIdMapper;
    @Inject
    private CriterionOperatorRegistry criterionOperatorRegistry;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public void initialize(ServiceExtensionContext context) {
        if (catalogMaxLimit != null && catalogMaxLimit <= 0) {
            throw new EdcException("edc.dsp.catalog.limit.max must be greater than 0, but was " + catalogMaxLimit);
        }
        registerTransformers();
    }

    private void registerTransformers() {
        var jsonFactory = Json.createBuilderFactory(Map.of());

        var dspApiTransformerRegistry = registry.forContext(DSP_TRANSFORMER_CONTEXT_V_2025_1);
        dspApiTransformerRegistry.register(new JsonObjectFromCatalogRequestMessageTransformer(jsonFactory, DSP_NAMESPACE_V_2025_1));
        dspApiTransformerRegistry.register(catalogMaxLimit == null
                ? new JsonObjectToCatalogRequestMessageTransformer(DSP_NAMESPACE_V_2025_1)
                : new JsonObjectToCatalogRequestMessageTransformer(DSP_NAMESPACE_V_2025_1, catalogMaxLimit));

        dspApiTransformerRegistry.register(new JsonObjectToCatalogTransformer());
        dspApiTransformerRegistry.register(new JsonObjectToDatasetTransformer());
        dspApiTransformerRegistry.register(new JsonObjectToDataServiceTransformer());
        dspApiTransformerRegistry.register(new JsonObjectToDistributionTransformer());
        dspApiTransformerRegistry.register(new JsonObjectToQuerySpecTransformer());
        dspApiTransformerRegistry.register(new JsonObjectToCriterionTransformer(criterionOperatorRegistry));


        dspApiTransformerRegistry.register(new JsonObjectFromCatalogV2025Transformer(jsonFactory, typeManager, JSON_LD, participantIdMapper, DSP_NAMESPACE_V_2025_1));
        dspApiTransformerRegistry.register(new JsonObjectFromDatasetTransformer(jsonFactory, typeManager, JSON_LD));
        dspApiTransformerRegistry.register(new JsonObjectFromDistributionTransformer(jsonFactory));
        dspApiTransformerRegistry.register(new JsonObjectFromDataServiceTransformer(jsonFactory));
        dspApiTransformerRegistry.register(new JsonObjectFromCatalogErrorTransformer(jsonFactory, DSP_NAMESPACE_V_2025_1));
    }

}
