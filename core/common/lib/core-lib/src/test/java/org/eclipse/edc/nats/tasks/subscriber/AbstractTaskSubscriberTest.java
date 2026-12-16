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

package org.eclipse.edc.nats.tasks.subscriber;

import io.nats.client.Message;
import io.nats.client.impl.NatsJetStreamMetaData;
import org.eclipse.edc.controlplane.contract.spi.negotiation.tasks.ContractNegotiationTaskPayload;
import org.eclipse.edc.controlplane.contract.spi.negotiation.tasks.RequestNegotiation;
import org.eclipse.edc.controlplane.tasks.Task;
import org.eclipse.edc.controlplane.tasks.TaskService;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.response.ResponseStatus;
import org.eclipse.edc.spi.response.StatusResult;
import org.eclipse.edc.transaction.spi.NoopTransactionContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AbstractTaskSubscriberTest {

    private static final long RETRY_BASE_DELAY = 1000;
    private static final Duration NOT_FOUND_RETRY_DELAY = Duration.ofMillis(100);
    private static final ObjectMapper MAPPER = JsonMapper.builder().registerSubtypes(RequestNegotiation.class).build();

    private final TaskService taskService = mock();
    private final Monitor monitor = mock();
    private final TestTaskSubscriber subscriber = TestTaskSubscriber.Builder.newInstance()
            .url("nats://localhost:4222")
            .stream("stream")
            .subject("negotiations.>")
            .name("test")
            .monitor(monitor)
            .mapperSupplier(() -> MAPPER)
            .taskService(taskService)
            .transactionContext(new NoopTransactionContext())
            .clock(Clock.systemUTC())
            .maxRetries(7)
            .retryBaseDelayMillis(RETRY_BASE_DELAY)
            .notFoundRetryDelay(NOT_FOUND_RETRY_DELAY)
            .build();

    @ParameterizedTest
    @CsvSource({"1, 100", "2, 200", "3, 400", "6, 3200"})
    void retryDelay_shouldDoubleTheNotFoundDelay_whenTaskIsNotFound(long deliveredCount, long expectedDelayMillis) {
        when(taskService.findById(any())).thenReturn(null);
        var message = message(deliveredCount);

        var result = subscriber.handleMessage(message);

        assertThat(result.failed()).isTrue();
        assertThat(result.getFailure().status()).isEqualTo(ResponseStatus.ERROR_RETRY);
        assertThat(subscriber.retryDelay(message, result.getFailure())).isEqualTo(Duration.ofMillis(expectedDelayMillis));
    }

    @Test
    void retryDelay_shouldBeRetryBackoff_whenHandlingFailsWithRetryableError() {
        when(taskService.findById(any())).thenReturn(task());
        subscriber.payloadResult = StatusResult.failure(ResponseStatus.ERROR_RETRY, "counter-party not reachable");
        var message = message(1);

        var result = subscriber.handleMessage(message);

        assertThat(result.failed()).isTrue();
        assertThat(subscriber.retryDelay(message, result.getFailure())).isEqualTo(Duration.ofMillis(RETRY_BASE_DELAY * 2));
    }

    @Test
    void logRetry_shouldBeDebug_whenTaskIsNotFound() {
        when(taskService.findById(any())).thenReturn(null);
        var message = message(1);
        var result = subscriber.handleMessage(message);

        subscriber.logRetry(message, result.getFailure(), NOT_FOUND_RETRY_DELAY);

        verify(monitor).debug(contains("Task not found: task-id"));
        verify(monitor, never()).warning(anyString());
    }

    @Test
    void logRetry_shouldBeWarning_whenHandlingFailsWithRetryableError() {
        when(taskService.findById(any())).thenReturn(task());
        subscriber.payloadResult = StatusResult.failure(ResponseStatus.ERROR_RETRY, "counter-party not reachable");
        var message = message(1);
        var result = subscriber.handleMessage(message);

        subscriber.logRetry(message, result.getFailure(), Duration.ofSeconds(2));

        verify(monitor).warning(contains("counter-party not reachable"));
    }

    @Test
    void handleMessage_shouldDropMessage_whenTaskIsNotFoundAfterMaxRetries() {
        when(taskService.findById(any())).thenReturn(null);

        var result = subscriber.handleMessage(message(7));

        assertThat(result.succeeded()).isTrue();
        verify(monitor).severe(contains("not found after 7 deliveries"));
    }

    private Message message(long deliveredCount) {
        var message = mock(Message.class);
        var metaData = mock(NatsJetStreamMetaData.class);
        when(metaData.deliveredCount()).thenReturn(deliveredCount);
        when(message.metaData()).thenReturn(metaData);
        when(message.getData()).thenReturn(MAPPER.writeValueAsBytes(task()));
        return message;
    }

    private Task task() {
        return Task.Builder.newInstance()
                .id("task-id")
                .at(System.currentTimeMillis())
                .payload(RequestNegotiation.Builder.newInstance()
                        .processId("negotiation-id")
                        .processState(100)
                        .processType("CONSUMER")
                        .build())
                .build();
    }

    private static class TestTaskSubscriber extends AbstractTaskSubscriber<ContractNegotiationTaskPayload> {

        private StatusResult<Void> payloadResult = StatusResult.success();

        TestTaskSubscriber() {
            super(ContractNegotiationTaskPayload.class);
        }

        @Override
        protected StatusResult<Void> handlePayload(ContractNegotiationTaskPayload payload) {
            return payloadResult;
        }

        static class Builder extends AbstractTaskSubscriber.Builder<TestTaskSubscriber, Builder, ContractNegotiationTaskPayload> {

            private Builder() {
                super(new TestTaskSubscriber());
            }

            static Builder newInstance() {
                return new Builder();
            }

            @Override
            public Builder self() {
                return this;
            }
        }
    }
}
