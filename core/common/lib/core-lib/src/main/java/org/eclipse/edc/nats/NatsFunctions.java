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

import io.nats.client.JetStreamApiException;
import io.nats.client.JetStreamManagement;
import io.nats.client.Options;
import io.nats.client.api.ConsumerConfiguration;
import io.nats.client.api.StorageType;
import io.nats.client.api.StreamConfiguration;
import org.jetbrains.annotations.Nullable;

public class NatsFunctions {

    /**
     * Creates the options of a connection to the NATS server at the given URL, which authenticates as contributed through
     * the given options.
     * <p>
     * The authentication options are not copied as a whole: every {@link Options} object has at least one server, the
     * {@link Options#DEFAULT_URL default one} if none was set, and a server can only be added to a builder, not replaced.
     * A connection that is derived from a copy would try that server as well. Only the authentication and TLS settings
     * are taken over, the given URL is the only server.
     *
     * @param url                   the URL of the NATS server.
     * @param authenticationOptions the options that carry the authentication settings, can be null.
     * @return a builder for the connection options.
     */
    public static Options.Builder connectionOptions(String url, @Nullable Options authenticationOptions) {
        var builder = new Options.Builder().server(url);
        if (authenticationOptions == null) {
            return builder;
        }

        // only what is set is taken over, so that credentials in the URL are still used if the options have none
        if (authenticationOptions.getAuthHandler() != null) {
            builder.authHandler(authenticationOptions.getAuthHandler());
        }
        if (authenticationOptions.getUsernameChars() != null) {
            builder.userInfo(authenticationOptions.getUsernameChars(), authenticationOptions.getPasswordChars());
        }
        if (authenticationOptions.getTokenChars() != null) {
            // the token is read on every connection attempt, a supplier of the options may return a new one
            builder.tokenSupplier(authenticationOptions::getTokenChars);
        }
        if (authenticationOptions.getSslContext() != null) {
            builder.sslContext(authenticationOptions.getSslContext());
        }
        if (authenticationOptions.isTlsFirst()) {
            builder.tlsFirst();
        }
        return builder
                .tlsVerifyHostname(authenticationOptions.isTlsVerifyHostname())
                .tlsServerName(authenticationOptions.getTlsServerName());
    }

    public static void createStream(JetStreamManagement jsm, String streamName, StorageType storageType, String... subject) {
        try {
            if (!streamExists(jsm, streamName)) {
                var streamConfig = StreamConfiguration.builder()
                        .name(streamName)
                        .subjects(subject)
                        .storageType(storageType)
                        .build();
                jsm.addStream(streamConfig);
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public static void createConsumer(JetStreamManagement jsm, String streamName, String consumerName) {
        createConsumer(jsm, streamName, consumerName, null);
    }

    public static void createConsumer(JetStreamManagement jsm, String streamName, String consumerName, String filterSubject) {
        try {
            jsm.addOrUpdateConsumer(streamName, ConsumerConfiguration.builder()
                    .durable(consumerName)
                    .name(consumerName)
                    .filterSubject(filterSubject)
                    .build());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public static boolean streamExists(JetStreamManagement jsm, String streamName) {
        try {
            var si = jsm.getStreamInfo(streamName);
            return si != null;
        } catch (JetStreamApiException e) {
            // This means the stream doesn't exist
            if (e.getErrorCode() == 404) {
                return false;
            }
            throw new RuntimeException(e);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
