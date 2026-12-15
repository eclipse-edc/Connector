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
import okhttp3.EventListener;
import okhttp3.OkHttpClient;
import org.eclipse.edc.json.JacksonTypeManager;
import org.eclipse.edc.json.JsonMapperFactory;
import org.eclipse.edc.participantcontext.single.spi.SingleParticipantContextSupplier;
import org.eclipse.edc.runtime.core.http.OkHttpClientConfiguration;
import org.eclipse.edc.runtime.core.http.OkHttpClientFactory;
import org.eclipse.edc.runtime.core.retry.RetryPolicyConfiguration;
import org.eclipse.edc.runtime.core.retry.RetryPolicyFactory;
import org.eclipse.edc.runtime.metamodel.annotation.Configuration;
import org.eclipse.edc.runtime.metamodel.annotation.Extension;
import org.eclipse.edc.runtime.metamodel.annotation.Inject;
import org.eclipse.edc.runtime.metamodel.annotation.Provider;
import org.eclipse.edc.runtime.metamodel.annotation.Setting;
import org.eclipse.edc.spi.EdcException;
import org.eclipse.edc.spi.security.Vault;
import org.eclipse.edc.spi.system.ExecutorInstrumentation;
import org.eclipse.edc.spi.system.ServiceExtension;
import org.eclipse.edc.spi.system.ServiceExtensionContext;
import org.eclipse.edc.spi.types.TypeManager;
import org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry;
import org.eclipse.edc.transaction.datasource.spi.DefaultDataSourceRegistry;
import org.eclipse.edc.transaction.spi.NoopTransactionContext;
import org.eclipse.edc.transaction.spi.TransactionContext;
import org.eclipse.edc.vault.InMemoryVault;
import tools.jackson.core.util.BufferRecycler;
import tools.jackson.core.util.JsonRecyclerPools;
import tools.jackson.core.util.RecyclerPool;

import java.time.Clock;

import static org.eclipse.edc.runtime.core.RuntimeDefaultCoreServicesExtension.NAME;

@Extension(NAME)
public class RuntimeDefaultCoreServicesExtension implements ServiceExtension {

    public static final String NAME = "Runtime Default Core Services";

    public static final String JSON_RECYCLER_POOL_DEFAULT = "default";
    public static final String JSON_RECYCLER_POOL_HYBRID = "hybrid";

    @Setting(
            key = "edc.json.recycler.pool",
            description = "How the JSON mappers recycle the buffers of their parsers and generators: '" + JSON_RECYCLER_POOL_DEFAULT + "' " +
                    "(Jackson's default, a concurrent deque shared by all the threads) or '" + JSON_RECYCLER_POOL_HYBRID + "' (one set of buffers per " +
                    "platform thread, a striped pool for virtual threads). '" + JSON_RECYCLER_POOL_HYBRID + "' avoids the contention of the deque " +
                    "when many threads (de)serialize at once, e.g. the SQL stores reading the policies of a large catalog.",
            defaultValue = JSON_RECYCLER_POOL_DEFAULT)
    private String jsonRecyclerPool;

    @Configuration
    private RetryPolicyConfiguration retryPolicyConfiguration;
    @Configuration
    private OkHttpClientConfiguration configuration;

    /**
     * An optional OkHttp {@link EventListener} that can be used to instrument OkHttp client for collecting metrics.
     */
    @Inject(required = false)
    private EventListener okHttpEventListener;

    @Inject(required = false)
    private SingleParticipantContextSupplier singleParticipantContextSupplier;

    @Override
    public String name() {
        return NAME;
    }

    @Provider(isDefault = true)
    public TransactionContext defaultTransactionContext(ServiceExtensionContext context) {
        context.getMonitor().warning("No TransactionContext registered, a no-op implementation will be used, not suitable for production environments");
        return new NoopTransactionContext();
    }

    @Provider(isDefault = true)
    public DataSourceRegistry dataSourceRegistry(ServiceExtensionContext context) {
        context.getMonitor().warning("No DataSourceRegistry registered, DefaultDataSourceRegistry will be used, not suitable for production environments");
        return new DefaultDataSourceRegistry();
    }

    @Provider
    public <T> RetryPolicy<T> retryPolicy(ServiceExtensionContext context) {
        return RetryPolicyFactory.create(retryPolicyConfiguration, context.getMonitor());
    }

    @Provider
    public OkHttpClient okHttpClient(ServiceExtensionContext context) {
        return OkHttpClientFactory.create(configuration, okHttpEventListener, context.getMonitor());
    }

    @Provider
    public TypeManager typeManager() {
        return new JacksonTypeManager(JsonMapperFactory.defaultJsonMapper(recyclerPool()));
    }

    @Provider
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Provider(isDefault = true)
    public ExecutorInstrumentation defaultInstrumentation() {
        return ExecutorInstrumentation.noop();
    }

    @Provider(isDefault = true)
    public Vault createInmemVault(ServiceExtensionContext context) {
        context.getMonitor().warning("Using the InMemoryVault is not suitable for production scenarios and should be replaced with an actual Vault!");
        return new InMemoryVault(context.getMonitor(), singleParticipantContextSupplier);
    }

    private RecyclerPool<BufferRecycler> recyclerPool() {
        return switch (jsonRecyclerPool) {
            case JSON_RECYCLER_POOL_DEFAULT -> JsonRecyclerPools.defaultPool();
            case JSON_RECYCLER_POOL_HYBRID -> JsonRecyclerPools.sharedHybridPool();
            default -> throw new EdcException("Invalid value '%s' of edc.json.recycler.pool: expected '%s' or '%s'"
                    .formatted(jsonRecyclerPool, JSON_RECYCLER_POOL_DEFAULT, JSON_RECYCLER_POOL_HYBRID));
        };
    }

}
