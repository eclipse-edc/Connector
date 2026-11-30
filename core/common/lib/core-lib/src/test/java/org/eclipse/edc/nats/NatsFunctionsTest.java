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

package org.eclipse.edc.nats;

import io.nats.client.AuthHandler;
import io.nats.client.Options;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.concurrent.atomic.AtomicReference;
import javax.net.ssl.SSLContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.edc.nats.NatsFunctions.connectionOptions;
import static org.mockito.Mockito.mock;

class NatsFunctionsTest {

    @Nested
    class ConnectionOptions {

        private static final String URL = "nats://nats.example.com:5222";

        @Test
        void shouldConnectToTheGivenServer_whenNoAuthenticationOptions() {
            var options = connectionOptions(URL, null).build();

            assertThat(options.getServers()).containsExactly(URI.create(URL));
            assertThat(options.getAuthHandler()).isNull();
        }

        @Test
        void shouldOnlyConnectToTheGivenServer_whenAuthenticationOptionsHaveNoServer() {
            // options that are built without a server contain the default one
            var authHandler = mock(AuthHandler.class);
            var authenticationOptions = new Options.Builder().authHandler(authHandler).build();
            assertThat(authenticationOptions.getServers()).containsExactly(URI.create(Options.DEFAULT_URL));

            var options = connectionOptions(URL, authenticationOptions).build();

            assertThat(options.getServers()).containsExactly(URI.create(URL));
            assertThat(options.getAuthHandler()).isSameAs(authHandler);
        }

        @Test
        void shouldOnlyConnectToTheGivenServer_whenAuthenticationOptionsHaveAnotherServer() {
            var authenticationOptions = new Options.Builder().server("nats://another.example.com:4222").build();

            var options = connectionOptions(URL, authenticationOptions).build();

            assertThat(options.getServers()).containsExactly(URI.create(URL));
        }

        @Test
        void shouldTakeOverUserInfo() {
            var authenticationOptions = new Options.Builder().userInfo("user".toCharArray(), "password".toCharArray()).build();

            var options = connectionOptions(URL, authenticationOptions).build();

            assertThat(options.getUsernameChars()).containsExactly("user".toCharArray());
            assertThat(options.getPasswordChars()).containsExactly("password".toCharArray());
        }

        @Test
        void shouldReadTheTokenFromTheAuthenticationOptionsOnEveryUse() {
            var token = new AtomicReference<>("first");
            var authenticationOptions = new Options.Builder().tokenSupplier(() -> token.get().toCharArray()).build();

            var options = connectionOptions(URL, authenticationOptions).build();

            assertThat(options.getTokenChars()).containsExactly("first".toCharArray());
            token.set("second");
            assertThat(options.getTokenChars()).containsExactly("second".toCharArray());
        }

        @Test
        void shouldTakeOverTlsSettings() throws Exception {
            var sslContext = SSLContext.getDefault();
            var authenticationOptions = new Options.Builder()
                    .sslContext(sslContext)
                    .tlsFirst()
                    .tlsVerifyHostname(false)
                    .tlsServerName("nats.internal")
                    .build();

            var options = connectionOptions(URL, authenticationOptions).build();

            assertThat(options.getSslContext()).isSameAs(sslContext);
            assertThat(options.isTlsFirst()).isTrue();
            assertThat(options.isTlsVerifyHostname()).isFalse();
            assertThat(options.getTlsServerName()).isEqualTo("nats.internal");
        }

        @Test
        void shouldNotSetCredentials_whenAuthenticationOptionsHaveNone() {
            // the client uses the credentials of the URL only if the options do not have any
            var urlWithCredentials = "nats://user:password@nats.example.com:5222";
            var authenticationOptions = new Options.Builder().build();

            var options = connectionOptions(urlWithCredentials, authenticationOptions).build();

            assertThat(options.getUnprocessedServers()).containsExactly(urlWithCredentials);
            assertThat(options.getAuthHandler()).isNull();
            assertThat(options.getUsernameChars()).isNull();
            assertThat(options.getTokenChars()).isNull();
        }
    }
}
