/*
 *  Copyright (c) 2022 Amadeus
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Amadeus - Initial implementation
 *
 */

package org.eclipse.edc.health;

import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.system.health.HealthCheckResult;
import org.eclipse.edc.spi.system.health.HealthCheckService;
import org.eclipse.edc.spi.system.health.HealthStatus;
import org.eclipse.edc.spi.system.health.LivenessProvider;
import org.eclipse.edc.spi.system.health.ReadinessProvider;
import org.eclipse.edc.spi.system.health.StartupStatusProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.function.Supplier;

public class HealthCheckServiceImpl implements HealthCheckService {
    private final List<LivenessProvider> livenessProviders;
    private final List<ReadinessProvider> readinessProviders;
    private final List<StartupStatusProvider> startupStatusProviders;
    private final @Nullable Monitor monitor;

    public HealthCheckServiceImpl() {
        this(null);
    }

    /**
     * Creates the service.
     *
     * @param monitor the monitor an exception thrown by a provider is logged to, null to not log it.
     */
    public HealthCheckServiceImpl(@Nullable Monitor monitor) {
        readinessProviders = new CopyOnWriteArrayList<>();
        livenessProviders = new CopyOnWriteArrayList<>();
        startupStatusProviders = new CopyOnWriteArrayList<>();
        this.monitor = monitor;
    }

    @Override
    public void addLivenessProvider(LivenessProvider provider) {
        livenessProviders.add(provider);
    }

    @Override
    public void addReadinessProvider(ReadinessProvider provider) {
        readinessProviders.add(provider);
    }

    @Override
    public void addStartupStatusProvider(StartupStatusProvider provider) {
        startupStatusProviders.add(provider);
    }

    @Override
    public HealthStatus isLive() {
        return new HealthStatus(livenessProviders.stream().map(getSilent()).toList());
    }

    @Override
    public HealthStatus isReady() {
        return new HealthStatus(readinessProviders.stream().map(getSilent()).toList());
    }

    @Override
    public HealthStatus getStartupStatus() {
        return new HealthStatus(startupStatusProviders.stream().map(getSilent()).toList());
    }

    private @NotNull Function<Supplier<HealthCheckResult>, HealthCheckResult> getSilent() {
        return supplier -> {
            try {
                return supplier.get();
            } catch (Exception e) {
                // the health status can be served without authentication: the exception is only logged
                if (monitor != null) {
                    monitor.warning("Health check provider %s failed".formatted(supplier.getClass().getName()), e);
                }
                return HealthCheckResult.Builder.newInstance().component(supplier.getClass().getName()).failure("Health check failed").build();
            }
        };
    }
}
