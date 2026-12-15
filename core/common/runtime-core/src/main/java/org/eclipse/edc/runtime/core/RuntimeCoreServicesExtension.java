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

package org.eclipse.edc.runtime.core;

import dev.failsafe.RetryPolicy;
import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.OpenTelemetry;
import okhttp3.OkHttpClient;
import okhttp3.Response;
import org.eclipse.edc.encryption.EncryptionAlgorithmRegistry;
import org.eclipse.edc.encryption.EncryptionAlgorithmRegistryImpl;
import org.eclipse.edc.health.HealthCheckServiceImpl;
import org.eclipse.edc.http.client.EdcHttpClientImpl;
import org.eclipse.edc.http.spi.EdcHttpClient;
import org.eclipse.edc.query.CriterionOperatorRegistryImpl;
import org.eclipse.edc.runtime.core.api.ApiVersionServiceImpl;
import org.eclipse.edc.runtime.core.command.CommandHandlerRegistryImpl;
import org.eclipse.edc.runtime.core.event.EventRouterImpl;
import org.eclipse.edc.runtime.core.validator.JsonObjectValidatorRegistryImpl;
import org.eclipse.edc.runtime.metamodel.annotation.Extension;
import org.eclipse.edc.runtime.metamodel.annotation.Inject;
import org.eclipse.edc.runtime.metamodel.annotation.Provider;
import org.eclipse.edc.runtime.metamodel.annotation.Setting;
import org.eclipse.edc.spi.command.CommandHandlerRegistry;
import org.eclipse.edc.spi.event.EventRouter;
import org.eclipse.edc.spi.query.CriterionOperatorRegistry;
import org.eclipse.edc.spi.system.Hostname;
import org.eclipse.edc.spi.system.ServiceExtension;
import org.eclipse.edc.spi.system.ServiceExtensionContext;
import org.eclipse.edc.spi.system.apiversion.ApiVersionService;
import org.eclipse.edc.spi.system.health.HealthCheckResult;
import org.eclipse.edc.spi.system.health.HealthCheckService;
import org.eclipse.edc.spi.telemetry.Telemetry;
import org.eclipse.edc.spi.types.TypeManager;
import org.eclipse.edc.transform.TypeTransformerRegistryImpl;
import org.eclipse.edc.transform.spi.TypeTransformerRegistry;
import org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry;
import org.jetbrains.annotations.NotNull;

import java.time.Clock;
import java.util.List;
import java.util.ServiceLoader;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

import static org.eclipse.edc.runtime.core.RuntimeDefaultCoreServicesExtension.NAME;

@Extension(NAME)
public class RuntimeCoreServicesExtension implements ServiceExtension {

    public static final String NAME = "Runtime Core Services";
    private static final String DEFAULT_EDC_HOSTNAME = "localhost";

    @Setting(
            key = "edc.hostname",
            description = "Runtime hostname, which e.g. is used in referer urls",
            defaultValue = DEFAULT_EDC_HOSTNAME,
            warnOnMissingConfig = true
    )
    public String hostname;

    @Setting(description = "Configures the runtime id. This should be fully or partly randomized, and need not be stable across restarts. It is recommended to leave this value blank.", defaultValue = "<random UUID>")
    public static final String RUNTIME_ID = "edc.runtime.id";

    @Setting(description = "Configures this component's ID. This should be a unique, stable and deterministic identifier.", defaultValue = "<random UUID>")
    public static final String COMPONENT_ID = "edc.component.id";

    @Inject
    private OkHttpClient okHttpClient;
    @Inject
    private RetryPolicy<Response> retryPolicy;
    @Inject
    private Clock clock;
    @Inject
    private TypeManager typeManager;

    @Override
    public String name() {
        return NAME;
    }

    @Provider
    public Hostname hostname(ServiceExtensionContext context) {
        return () -> hostname;
    }

    @Provider
    public EdcHttpClient edcHttpClient(ServiceExtensionContext context) {
        return new EdcHttpClientImpl(okHttpClient, retryPolicy, context.getMonitor());
    }

    @Provider
    public CommandHandlerRegistry commandHandlerRegistry() {
        return new CommandHandlerRegistryImpl();
    }

    @Provider
    public EventRouter eventRouter(ServiceExtensionContext context) {
        return new EventRouterImpl(context.getMonitor(), Executors.newFixedThreadPool(1), clock);
    }

    @Provider
    public TypeTransformerRegistry typeTransformerRegistry(ServiceExtensionContext context) {
        return new TypeTransformerRegistryImpl(context.getMonitor());
    }

    @Provider
    public JsonObjectValidatorRegistry jsonObjectValidator() {
        return new JsonObjectValidatorRegistryImpl();
    }

    @Provider
    public CriterionOperatorRegistry criterionOperatorRegistry() {
        return CriterionOperatorRegistryImpl.ofDefaults();
    }

    @Provider
    public EncryptionAlgorithmRegistry encryptionAlgorithmRegistry() {
        return new EncryptionAlgorithmRegistryImpl();
    }

    @Provider
    public ApiVersionService apiVersionService() {
        return new ApiVersionServiceImpl(typeManager);
    }

    @Provider
    public Telemetry telemetry() {
        var openTelemetries = ServiceLoader.load(OpenTelemetry.class).stream().map(ServiceLoader.Provider::get).toList();
        return new Telemetry(selectOpenTelemetryImpl(openTelemetries));
    }

    @Provider
    public HealthCheckService healthCheckService(ServiceExtensionContext context) {
        var healthCheckService = new HealthCheckServiceImpl(context.getMonitor());
        healthCheckService.addStartupStatusProvider(() -> HealthCheckResult.Builder.newInstance()
                .component("BaseRuntime")
                .success(context.isReady(), "Runtime is not ready yet")
                .build());
        return healthCheckService;
    }

    static @NotNull Supplier<OpenTelemetry> selectOpenTelemetryImpl(List<OpenTelemetry> openTelemetries) {
        if (openTelemetries.size() > 1) {
            throw new IllegalStateException(String.format("Found %s OpenTelemetry implementations. Please provide only one OpenTelemetry service provider.", openTelemetries.size()));
        }
        return openTelemetries.isEmpty() ? GlobalOpenTelemetry::get : () -> openTelemetries.get(0);
    }

}
