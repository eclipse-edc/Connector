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

package org.eclipse.edc.virtual.controlplane.contract.negotiation.subscriber;

import io.nats.client.Options;
import org.eclipse.edc.controlplane.contract.spi.negotiation.ContractNegotiationTaskExecutor;
import org.eclipse.edc.controlplane.tasks.TaskService;
import org.eclipse.edc.runtime.metamodel.annotation.Configuration;
import org.eclipse.edc.runtime.metamodel.annotation.Extension;
import org.eclipse.edc.runtime.metamodel.annotation.Inject;
import org.eclipse.edc.runtime.metamodel.annotation.Setting;
import org.eclipse.edc.runtime.metamodel.annotation.Settings;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.system.ExecutorInstrumentation;
import org.eclipse.edc.spi.system.ServiceExtension;
import org.eclipse.edc.spi.system.ServiceExtensionContext;
import org.eclipse.edc.spi.system.health.HealthCheckResult;
import org.eclipse.edc.spi.system.health.HealthCheckService;
import org.eclipse.edc.spi.types.TypeManager;
import org.eclipse.edc.transaction.spi.TransactionContext;

import java.time.Clock;
import java.time.Duration;

import static org.eclipse.edc.controlplane.StateMachineFeature.FEATURE_KEY;
import static org.eclipse.edc.controlplane.StateMachineFeature.TASK;

@Extension(value = NatsContractNegotiationSubscriberExtension.NAME, featureKey = FEATURE_KEY, featureValue = TASK)
public class NatsContractNegotiationSubscriberExtension implements ServiceExtension {

    public static final String NAME = "NATS Contract Negotiation Task Subscriber Extension";

    @Configuration
    private NatsSubscriberConfig subscriberConfig;

    @Inject
    private TypeManager typeManager;

    @Inject
    private ContractNegotiationTaskExecutor taskExecutor;

    @Inject
    private ExecutorInstrumentation executorInstrumentation;

    @Inject
    private Monitor monitor;

    @Inject
    private TaskService taskService;

    @Inject
    private TransactionContext transactionContext;

    @Inject
    private HealthCheckService healthCheckService;

    @Inject
    private Clock clock;

    // authentication options can be contributed from the outside (e.g. the NKey auth extension).
    // Note that the 'server' will be overwritten!
    @Inject(required = false)
    private Options authenticationOptions;

    // visible for testing
    NatsContractNegotiationTaskSubscriber subscriber;


    @Override
    public void initialize(ServiceExtensionContext context) {
        subscriber = NatsContractNegotiationTaskSubscriber.Builder.newInstance()
                .url(subscriberConfig.url())
                .authenticationOptions(authenticationOptions)
                .name(subscriberConfig.name())
                .stream(subscriberConfig.stream)
                .subject(subscriberConfig.subject())
                .monitor(monitor)
                .mapperSupplier(() -> typeManager.getMapper())
                .taskExecutor(taskExecutor)
                .autoCreateStream(subscriberConfig.autoCreate() || subscriberConfig.autoCreateStream())
                .autoCreateConsumer(subscriberConfig.autoCreate() || subscriberConfig.autoCreateConsumer())
                .executorInstrumentation(executorInstrumentation)
                .batchSize(subscriberConfig.batchSize)
                .workers(subscriberConfig.workers)
                .prefetch(subscriberConfig.prefetch)
                .maxWait(subscriberConfig.maxWait)
                .taskService(taskService)
                .transactionContext(transactionContext)
                .maxRetries(subscriberConfig.maxRetries)
                .notFoundRetryDelay(Duration.ofMillis(subscriberConfig.notFoundRetryDelay))
                .retryBaseDelayMillis(subscriberConfig.retryBaseDelay)
                .retryLimit(subscriberConfig.retryLimit)
                .clock(clock)
                .build();
        healthCheckService.addLivenessProvider(() -> HealthCheckResult.Builder.newInstance()
                .component("NATS contract negotiation task subscriber")
                .success(subscriber.isHealthy(), "subscriber is not consuming messages")
                .build());
    }

    @Override
    public void prepare() {
        if (subscriber != null) {
            subscriber.prepare();
        }
    }

    @Override
    public void start() {
        if (subscriber != null) {
            subscriber.start();
        }
    }

    @Override
    public void shutdown() {
        if (subscriber != null) {
            subscriber.stop();
        }
    }

    @Settings
    public record NatsSubscriberConfig(
            @Setting(key = "edc.nats.cn.subscriber.url", description = "The URL of the NATS server to connect to for contract negotiation events.", defaultValue = "nats://localhost:4222")
            String url,
            @Setting(key = "edc.nats.cn.subscriber.name", description = "The name of the consumer for contract negotiation events", defaultValue = "cn-subscriber")
            String name,
            @Setting(key = "edc.nats.cn.subscriber.autocreate", description = "Convenience flag: when true, it will automatically create both the stream and the consumer if not present", defaultValue = "false")
            Boolean autoCreate,
            @Setting(key = "edc.nats.cn.subscriber.stream.autocreate", description = "When true, it will automatically create the stream if not present", defaultValue = "false")
            Boolean autoCreateStream,
            @Setting(key = "edc.nats.cn.subscriber.consumer.autocreate", description = "When true, it will automatically create the consumer if not present", defaultValue = "false")
            Boolean autoCreateConsumer,
            @Setting(key = "edc.nats.cn.subscriber.stream", description = "The stream name where to attach the consumer", defaultValue = "cn-stream")
            String stream,
            @Setting(key = "edc.nats.cn.subscriber.subject", description = "The subject of the consumer for contract negotiation events", defaultValue = "negotiations.>")
            String subject,
            @Setting(key = "edc.nats.cn.subscriber.batch-size", description = "The maximum number of messages per fetch", defaultValue = "100")
            Integer batchSize,
            @Setting(key = "edc.nats.cn.subscriber.workers", description = "The number of messages handled concurrently", defaultValue = "1")
            Integer workers,
            @Setting(key = "edc.nats.cn.subscriber.prefetch", description = "The number of messages fetched ahead of the workers", defaultValue = "10")
            Integer prefetch,
            @Setting(key = "edc.nats.cn.subscriber.max-wait", description = "The max waiting time for messages (ms)", defaultValue = "100")
            Integer maxWait,
            @Setting(key = "edc.nats.cn.subscriber.max-retries",
                    description = "Max number of message deliveries while the referenced task is not yet visible in the store " +
                            "(e.g. published before its transaction committed), after which the message is dropped. It does not cap " +
                            "processor/business retries, which are bounded by edc.negotiation.send.retry.limit.",
                    defaultValue = "7")
            Integer maxRetries,
            @Setting(key = "edc.nats.cn.subscriber.notfound.retry.delay.ms",
                    description = "The delay (ms) before a message whose task is not yet visible in the store is delivered again; " +
                            "it doubles at every delivery, up to edc.nats.cn.subscriber.max-retries deliveries.",
                    defaultValue = "100")
            Long notFoundRetryDelay,
            @Setting(key = "edc.negotiation.send.retry.base-delay.ms",
                    description = "The base delay (ms) before a contract negotiation task that failed with a retryable error is delivered again; it doubles at every delivery." +
                            " Shared with the polling state machine.",
                    defaultValue = "1000")
            Long retryBaseDelay,
            @Setting(key = "edc.negotiation.send.retry.limit",
                    description = "The number of deliveries after which a contract negotiation task whose handling keeps throwing an exception is given up." +
                            " Shared with the polling state machine.",
                    defaultValue = "7")
            Integer retryLimit
    ) {
    }
}
