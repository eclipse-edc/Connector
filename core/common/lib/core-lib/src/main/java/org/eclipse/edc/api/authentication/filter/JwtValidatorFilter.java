/*
 *  Copyright (c) 2025 Metaform Systems, Inc.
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

package org.eclipse.edc.api.authentication.filter;

import jakarta.annotation.Priority;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.PreMatching;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.edc.keys.spi.PublicKeyResolver;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.token.spi.TokenValidationRule;
import org.eclipse.edc.token.spi.TokenValidationService;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static jakarta.ws.rs.HttpMethod.OPTIONS;
import static org.eclipse.edc.api.authentication.filter.Constants.REQUEST_PROPERTY_CLAIMS;

/**
 * Validates the JWT signature against the IdP's public key and validates basic claims, such as {@code iss} and {@code exp}.
 * A request whose token is missing or not valid is answered with {@code 401} and a generic error: the reason is only
 * logged, at debug level.
 */
@PreMatching
@Priority(Priorities.AUTHENTICATION)
public class JwtValidatorFilter implements ContainerRequestFilter {

    private final TokenValidationService tokenValidationService;
    private final PublicKeyResolver publicKeyResolver;
    private final List<TokenValidationRule> rules;
    private final @Nullable Monitor monitor;

    public JwtValidatorFilter(TokenValidationService tokenValidationService, PublicKeyResolver publicKeyResolver, List<TokenValidationRule> rules) {
        this(tokenValidationService, publicKeyResolver, rules, null);
    }

    /**
     * Creates the filter.
     *
     * @param monitor the monitor the reason of a failed validation is logged to, at debug level, null to not log it.
     */
    public JwtValidatorFilter(TokenValidationService tokenValidationService, PublicKeyResolver publicKeyResolver, List<TokenValidationRule> rules,
                              @Nullable Monitor monitor) {
        this.publicKeyResolver = publicKeyResolver;
        this.rules = rules;
        this.tokenValidationService = tokenValidationService;
        this.monitor = monitor;
    }


    @Override
    public void filter(ContainerRequestContext requestContext) {
        // OPTIONS requests don't have credentials - do not authenticate
        if (!OPTIONS.equalsIgnoreCase(requestContext.getMethod())) {
            var authHeader = requestContext.getHeaderString("Authorization");
            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                abort(requestContext, "Missing Authorization header");
                return;
            }

            var token = authHeader.substring("Bearer ".length()).trim();

            var tokenValidationResult = tokenValidationService.validate(token, publicKeyResolver, rules);

            if (tokenValidationResult.failed()) {
                if (monitor != null) {
                    monitor.debug(() -> "Token validation failed: %s".formatted(tokenValidationResult.getFailureDetail()));
                }
                abort(requestContext, "Invalid token");
                return;
            }

            requestContext.setProperty(REQUEST_PROPERTY_CLAIMS, tokenValidationResult.getContent());
        }
    }


    /**
     * Aborts the request with {@code 401}. The message must be a constant: it is not escaped.
     */
    private void abort(ContainerRequestContext ctx, String message) {
        ctx.abortWith(Response.status(Response.Status.UNAUTHORIZED)
                .type(MediaType.APPLICATION_JSON)
                .entity("{\"error\":\"" + message + "\"}")
                .build());
    }
}
