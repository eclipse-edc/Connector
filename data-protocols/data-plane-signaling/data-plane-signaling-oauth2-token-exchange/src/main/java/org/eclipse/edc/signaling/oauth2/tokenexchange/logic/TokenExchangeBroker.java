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

package org.eclipse.edc.signaling.oauth2.tokenexchange.logic;

/**
 * The token exchange broker configured for the runtime.
 *
 * @param endpoint the broker's RFC 8693 token exchange endpoint
 * @param issuer   the expected {@code iss} claim of the tokens minted by the broker
 * @param jwksUri  the broker's JWKS endpoint
 */
public record TokenExchangeBroker(String endpoint, String issuer, String jwksUri) {
}
