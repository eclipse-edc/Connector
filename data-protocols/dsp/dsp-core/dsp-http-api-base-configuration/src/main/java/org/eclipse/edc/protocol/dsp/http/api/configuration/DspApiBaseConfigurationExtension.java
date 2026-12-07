/*
 *  Copyright (c) 2025 Cofinity-X
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Cofinity-X - initial API and implementation
 *
 */

package org.eclipse.edc.protocol.dsp.http.api.configuration;

import org.eclipse.edc.jsonld.spi.JsonLd;
import org.eclipse.edc.policy.model.AtomicConstraint;
import org.eclipse.edc.policy.model.LiteralExpression;
import org.eclipse.edc.protocol.dsp.http.spi.api.DspBaseWebhookAddress;
import org.eclipse.edc.runtime.metamodel.annotation.Configuration;
import org.eclipse.edc.runtime.metamodel.annotation.Extension;
import org.eclipse.edc.runtime.metamodel.annotation.Inject;
import org.eclipse.edc.runtime.metamodel.annotation.Provider;
import org.eclipse.edc.runtime.metamodel.annotation.Setting;
import org.eclipse.edc.runtime.metamodel.annotation.Settings;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.system.Hostname;
import org.eclipse.edc.spi.system.ServiceExtension;
import org.eclipse.edc.spi.system.ServiceExtensionContext;
import org.eclipse.edc.spi.types.TypeManager;
import org.eclipse.edc.web.jersey.providers.jsonld.JsonMapperProvider;
import org.eclipse.edc.web.jersey.providers.jsonld.JsonObjectMessageBodyReader;
import org.eclipse.edc.web.jersey.providers.jsonld.ObjectMapperProvider;
import org.eclipse.edc.web.spi.WebService;
import org.eclipse.edc.web.spi.configuration.ApiContext;
import org.eclipse.edc.web.spi.configuration.PortMapping;
import org.eclipse.edc.web.spi.configuration.PortMappingRegistry;
import org.jetbrains.annotations.NotNull;

import static java.lang.String.format;
import static java.util.Optional.ofNullable;
import static org.eclipse.edc.spi.constants.CoreConstants.JSON_LD;

@Extension(DspApiBaseConfigurationExtension.NAME)
public class DspApiBaseConfigurationExtension implements ServiceExtension {

    public static final String NAME = "Dataspace Protocol API Base Configuration Extension";

    static final String DEFAULT_PROTOCOL_PATH = "/api/protocol";
    static final int DEFAULT_PROTOCOL_PORT = 8282;
    static final String DSP_CALLBACK_VIRTUAL = "edc.dsp.callback.virtual";
    @Deprecated(since = "1.0.0")
    static final String DEPRECATED_PROTOCOL_VIRTUAL = "web.http." + ApiContext.PROTOCOL + ".virtual";

    @Setting(description = "Configures endpoint for reaching the Protocol API in the form \"<hostname:protocol.port/protocol.path>\"", key = "edc.dsp.callback.address", required = false)
    private String callbackAddress;

    @Configuration
    private DspApiConfiguration apiConfiguration;

    @Inject
    private Hostname hostname;
    @Inject
    private PortMappingRegistry portMappingRegistry;
    @Inject
    private WebService webService;
    @Inject
    private TypeManager typeManager;
    @Inject
    private JsonLd jsonLd;

    private boolean virtual;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public void initialize(ServiceExtensionContext context) {
        virtual = resolveVirtual(context.getMonitor());

        var portMapping = new PortMapping(ApiContext.PROTOCOL, apiConfiguration.port(), apiConfiguration.path());
        portMappingRegistry.register(portMapping);

        webService.registerResource(ApiContext.PROTOCOL, new ObjectMapperProvider(typeManager, JSON_LD));
        webService.registerResource(ApiContext.PROTOCOL, new JsonMapperProvider(typeManager, JSON_LD));
        webService.registerResource(ApiContext.PROTOCOL, new JsonObjectMessageBodyReader(jsonLd, typeManager, JSON_LD, null));
    }

    @Override
    public void prepare() {
        typeManager.registerTypes(JSON_LD, AtomicConstraint.class, LiteralExpression.class);
    }

    @Provider
    public DspBaseWebhookAddress dspBaseWebhookAddress() {
        var dspWebhookAddress = ofNullable(callbackAddress)
                .orElseGet(this::defaultWebhookAddress);

        return () -> dspWebhookAddress;
    }

    private @NotNull String defaultWebhookAddress() {
        var basePath = format("http://%s:%s%s", hostname.get(), apiConfiguration.port(), apiConfiguration.path());
        return virtual ? basePath + "/%s" : basePath;
    }

    @SuppressWarnings("deprecation")
    private boolean resolveVirtual(Monitor monitor) {
        var deprecatedVirtual = apiConfiguration.deprecatedVirtual();
        if (deprecatedVirtual != null) {
            monitor.warning("Setting %s is deprecated, use %s instead".formatted(DEPRECATED_PROTOCOL_VIRTUAL, DSP_CALLBACK_VIRTUAL));
        }
        return ofNullable(apiConfiguration.virtual())
                .or(() -> ofNullable(deprecatedVirtual))
                .orElse(false);
    }

    @Settings
    record DspApiConfiguration(
            @Setting(key = "web.http." + ApiContext.PROTOCOL + ".port", description = "Port for " + ApiContext.PROTOCOL + " api context", defaultValue = DEFAULT_PROTOCOL_PORT + "")
            int port,
            @Setting(key = "web.http." + ApiContext.PROTOCOL + ".path", description = "Path for " + ApiContext.PROTOCOL + " api context", defaultValue = DEFAULT_PROTOCOL_PATH)
            String path,
            @Setting(key = DSP_CALLBACK_VIRTUAL, description = "Append the participant context placeholder to the default protocol callback address (default false). Only used when edc.dsp.callback.address is not configured", required = false)
            Boolean virtual,
            @Deprecated(since = "1.0.0")
            @Setting(key = DEPRECATED_PROTOCOL_VIRTUAL, description = "Deprecated, use " + DSP_CALLBACK_VIRTUAL, required = false)
            Boolean deprecatedVirtual
    ) {

    }
}
