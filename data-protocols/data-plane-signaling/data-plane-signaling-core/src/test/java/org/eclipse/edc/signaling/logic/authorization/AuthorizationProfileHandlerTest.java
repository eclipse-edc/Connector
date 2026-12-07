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

package org.eclipse.edc.signaling.logic.authorization;

import org.eclipse.edc.connector.controlplane.dataplane.spi.instance.AuthorizationProfile;
import org.eclipse.edc.connector.controlplane.dataplane.spi.instance.DataPlaneInstance;
import org.eclipse.edc.signaling.spi.authorization.SignalingAuthorization;
import org.eclipse.edc.signaling.spi.authorization.SignalingAuthorizationRegistry;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.result.Result;
import org.eclipse.edc.spi.result.ServiceFailure;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.edc.junit.assertions.AbstractResultAssert.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AuthorizationProfileHandlerTest {

    private final SignalingAuthorizationRegistry registry = mock();
    private final SignalingAuthorization authorization = mock();
    private final Monitor monitor = mock();
    private final AuthorizationProfileHandler handler = new AuthorizationProfileHandler(registry, monitor);

    private DataPlaneInstance instance(AuthorizationProfile profile) {
        return DataPlaneInstance.Builder.newInstance().id("dp-id").url("http://any").participantContextId("pc-id")
                .authorizationProfile(profile).build();
    }

    @Nested
    class Prepare {

        @Test
        void shouldReturnInstance_whenNoAuthorizationProfile() {
            var instance = instance(null);

            var result = handler.prepare(instance);

            assertThat(result).isSucceeded().isSameAs(instance);
            verifyNoInteractions(registry);
        }

        @Test
        void shouldFail_whenTypeNotRegistered() {
            var result = handler.prepare(instance(new AuthorizationProfile("unknown", Map.of())));

            assertThat(result).isFailed();
            assertThat(result.reason()).isEqualTo(ServiceFailure.Reason.BAD_REQUEST);
            assertThat(result.getFailureDetail()).contains("'unknown'");
        }

        @Test
        void shouldFail_whenProfileInvalid() {
            var profile = new AuthorizationProfile("type", Map.of());
            when(registry.findByType("type")).thenReturn(authorization);
            when(authorization.validate(any(), any(), any())).thenReturn(Result.failure("missing property"));

            var result = handler.prepare(instance(profile));

            assertThat(result).isFailed();
            assertThat(result.reason()).isEqualTo(ServiceFailure.Reason.BAD_REQUEST);
            assertThat(result.getFailureDetail()).isEqualTo("missing property");
            verify(authorization).validate("pc-id", "dp-id", profile);
            verify(authorization, never()).prepare(any(), any(), any());
        }

        @Test
        void shouldReturnInstanceWithPreparedProfile() {
            var profile = new AuthorizationProfile("type", Map.of("secret", "value"));
            var prepared = new AuthorizationProfile("type", Map.of("secretAlias", "alias"));
            when(registry.findByType("type")).thenReturn(authorization);
            when(authorization.validate(any(), any(), any())).thenReturn(Result.success());
            when(authorization.prepare(any(), any(), any())).thenReturn(Result.success(prepared));

            var result = handler.prepare(instance(profile));

            assertThat(result).isSucceeded().satisfies(instance -> {
                assertThat(instance.getAuthorizationProfile()).isEqualTo(prepared);
                assertThat(instance.getId()).isEqualTo("dp-id");
                assertThat(instance.getParticipantContextId()).isEqualTo("pc-id");
            });
            verify(authorization).prepare("pc-id", "dp-id", profile);
        }

        @Test
        void shouldFailUnexpected_whenProfileCannotBePrepared() {
            when(registry.findByType("type")).thenReturn(authorization);
            when(authorization.validate(any(), any(), any())).thenReturn(Result.success());
            when(authorization.prepare(any(), any(), any())).thenReturn(Result.failure("vault not available"));

            var result = handler.prepare(instance(new AuthorizationProfile("type", Map.of())));

            assertThat(result).isFailed();
            assertThat(result.reason()).isEqualTo(ServiceFailure.Reason.UNEXPECTED);
            assertThat(result.getFailureDetail()).isEqualTo("vault not available");
        }
    }

    @Nested
    class Release {

        @Test
        void shouldReleaseProfile() {
            var profile = new AuthorizationProfile("type", Map.of());
            when(registry.findByType("type")).thenReturn(authorization);
            when(authorization.release(any(), any(), any())).thenReturn(Result.success());

            handler.release(instance(profile));

            verify(authorization).release("pc-id", "dp-id", profile);
            verify(monitor, never()).warning(anyString());
        }

        @Test
        void shouldWarn_whenReleaseFails() {
            when(registry.findByType("type")).thenReturn(authorization);
            when(authorization.release(any(), any(), any())).thenReturn(Result.failure("vault not available"));

            handler.release(instance(new AuthorizationProfile("type", Map.of())));

            verify(monitor).warning(anyString());
        }

        @Test
        void shouldDoNothing_whenNoProfileOrUnknownType() {
            handler.release(instance(null));
            handler.release(instance(new AuthorizationProfile("unknown", Map.of())));

            verifyNoInteractions(authorization, monitor);
        }
    }
}
