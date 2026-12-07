/*
 *  Copyright (c) 2026 Think-it GmbH
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Think-it GmbH - initial API and implementation
 *
 */

package org.eclipse.edc.signaling.oauth2.logic;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.eclipse.edc.connector.controlplane.dataplane.spi.instance.AuthorizationProfile;
import org.eclipse.edc.iam.oauth2.spi.client.Oauth2Client;
import org.eclipse.edc.iam.oauth2.spi.client.SharedSecretOauth2CredentialsRequest;
import org.eclipse.edc.keys.resolver.JwksPublicKeyResolver;
import org.eclipse.edc.keys.spi.KeyParserRegistry;
import org.eclipse.edc.keys.spi.PublicKeyResolver;
import org.eclipse.edc.signaling.oauth2.DataPlaneSignalingOauth2Extension;
import org.eclipse.edc.signaling.spi.authorization.Header;
import org.eclipse.edc.signaling.spi.authorization.SignalingAuthorization;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.result.Result;
import org.eclipse.edc.spi.security.Vault;
import org.eclipse.edc.token.spi.TokenValidationRulesRegistry;
import org.eclipse.edc.token.spi.TokenValidationService;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.function.Function;

/**
 * {@link SignalingAuthorization} implementation for the OAuth2 Client Credentials grant type.
 *
 * <p>This implementation serves two roles in the Data Plane Signaling protocol:
 * <ul>
 *   <li><strong>Inbound authorization</strong> ({@link #isAuthorized}): validates that an incoming
 *       signaling request carries a Bearer JWT in its {@code Authorization} header and extracts the
 *       caller identity from the token's {@code sub} claim.</li>
 *   <li><strong>Outbound credential provisioning</strong> ({@link #evaluate}): obtains a fresh
 *       access token from an OAuth2 token endpoint using the client-credentials grant and returns
 *       it as a {@code Authorization: Bearer <token>} header to be attached to the outgoing
 *       signaling request.</li>
 * </ul>
 *
 * <p>The type identifier returned by {@link #getType()} is {@code "oauth2_client_credentials"},
 * which must match the {@link AuthorizationProfile#type()} value stored on the target
 * {@code DataPlaneInstance}.
 *
 * <p>The {@link AuthorizationProfile} passed to {@link #evaluate} must contain the following
 * properties:
 * <ul>
 *   <li>{@code tokenEndpoint} – URL of the OAuth2 token endpoint</li>
 *   <li>{@code clientId} – client identifier</li>
 *   <li>{@code clientSecret} – shared secret for the client</li>
 * </ul>
 *
 * <p>When a data plane registers, the {@code clientSecret} is moved to the vault, in the partition of the data plane's
 * participant context, and the stored profile only keeps its alias in {@code clientSecretAlias} (see {@link #prepare}).
 */
public class Oauth2CredentialsSignalingAuthorization implements SignalingAuthorization {

    static final String CLIENT_SECRET = "clientSecret";
    static final String CLIENT_SECRET_ALIAS = "clientSecretAlias";
    private static final String BEARER = "Bearer ";
    private final Oauth2Client oauth2Client;
    private final TokenValidationService tokenValidationService;
    private final TokenValidationRulesRegistry tokenValidationRulesRegistry;
    private final KeyParserRegistry keyParserRegistry;
    private final Monitor monitor;
    private final Vault vault;

    public Oauth2CredentialsSignalingAuthorization(Oauth2Client oauth2Client, TokenValidationService tokenValidationService,
                                                   TokenValidationRulesRegistry tokenValidationRulesRegistry,
                                                   KeyParserRegistry keyParserRegistry, Monitor monitor, Vault vault) {
        this.oauth2Client = oauth2Client;
        this.tokenValidationService = tokenValidationService;
        this.tokenValidationRulesRegistry = tokenValidationRulesRegistry;
        this.keyParserRegistry = keyParserRegistry;
        this.monitor = monitor;
        this.vault = vault;
    }

    /**
     * Returns {@code "oauth2_client_credentials"}, the type identifier for this strategy.
     */
    @Override
    public String getType() {
        return "oauth2_client_credentials";
    }

    /**
     * Validates the {@code Authorization} header of an incoming signaling request.
     *
     * <p>Expects a {@code Bearer <jwt>} value. The JWT is parsed and its {@code sub} claim is
     * returned as the caller identity on success.
     *
     * <p>If the {@code authorizationProfile} contains a {@code jwksUri} property, signature
     * verification is performed by fetching the JWKS from that URL. If it contains an inline
     * {@code jwks} property (a {@link Map} representing a JWK Set), the keys are used directly.
     * When neither is present the signature is not verified, as specified by the
     * Data Plane Signaling protocol.
     *
     * @param headerGetter         a function that retrieves an HTTP header value by name
     * @param authorizationProfile the authorization profile of the target Data Plane instance
     * @return a successful {@link Result} containing the {@code sub} claim string, or a failed
     *         result if the header is absent/malformed or the JWT cannot be validated
     */
    @Override
    public Result<String> isAuthorized(Function<String, String> headerGetter, AuthorizationProfile authorizationProfile) {
        var authorization = headerGetter.apply("Authorization");
        if (authorization == null || authorization.isBlank() || authorization.length() <= BEARER.length()) {
            return Result.failure("No valid Authorization header present");
        }

        var token = authorization.substring(BEARER.length());
        var rules = tokenValidationRulesRegistry.getRules(DataPlaneSignalingOauth2Extension.VALIDATION_RULES_CONTEXT);

        var resolverResult = buildPublicKeyResolver(authorizationProfile.properties());
        if (resolverResult.failed()) {
            return resolverResult.mapFailure();
        }

        var tokenValidation = tokenValidationService.validate(token, resolverResult.getContent(), rules);
        if (tokenValidation.failed()) {
            return tokenValidation.mapFailure();
        }
        var claimToken = tokenValidation.getContent();

        var sub = claimToken.getStringClaim("sub");
        if (sub == null) {
            return Result.failure("No 'sub' claim exists in the token");
        }
        return Result.success(sub);
    }

    /**
     * Obtains an OAuth2 access token for the given {@link AuthorizationProfile} and returns it as
     * an {@code Authorization: Bearer <token>} header.
     *
     * <p>Uses the OAuth2 Client Credentials grant via {@link Oauth2Client#requestToken}. The
     * {@code profile} must contain {@code tokenEndpoint}, {@code clientId}, and
     * {@code clientSecret} entries in its {@link AuthorizationProfile#properties()} map.
     *
     * @param profile the authorization profile of the target Data Plane instance
     * @return a successful {@link Result} containing the {@link Header} to attach to the outgoing
     *         request, or a failed result if the token request fails
     */
    @Override
    public Result<Header> evaluate(AuthorizationProfile profile) {
        return evaluate(null, profile);
    }

    /**
     * Obtains a token with the client credentials of the profile. The client secret is resolved from the vault partition
     * of the participant context when the profile refers to it by {@code clientSecretAlias}, otherwise it is read from the
     * profile, as stored by earlier versions.
     */
    @Override
    public Result<Header> evaluate(String participantContextId, AuthorizationProfile profile) {
        var properties = profile.properties();
        var clientSecret = resolveClientSecret(participantContextId, properties);
        if (clientSecret.failed()) {
            return clientSecret.mapFailure();
        }

        var credentialsRequest = SharedSecretOauth2CredentialsRequest.Builder.newInstance()
                .grantType("client_credentials")
                .url((String) properties.get("tokenEndpoint"))
                .clientId((String) properties.get("clientId"))
                .clientSecret(clientSecret.getContent())
                .build();

        return oauth2Client.requestToken(credentialsRequest)
                .map(token -> new Header("Authorization", "Bearer " + token.getToken()));
    }

    /**
     * Moves the {@code clientSecret} to the vault partition of the participant context, and returns the profile with its
     * alias instead of the secret. The alias is derived from the participant context and the data plane id, so that it is
     * unique per participant context also when vault partitions are not isolated, and stable across registrations of the
     * same data plane.
     */
    @Override
    public Result<AuthorizationProfile> prepare(String participantContextId, String dataPlaneId, AuthorizationProfile authorizationProfile) {
        var properties = authorizationProfile.properties();
        if (properties == null || !(properties.get(CLIENT_SECRET) instanceof String clientSecret)) {
            return Result.success(authorizationProfile);
        }

        var alias = clientSecretAlias(participantContextId, dataPlaneId);
        return vault.storeSecret(participantContextId, alias, clientSecret)
                .map(v -> {
                    var stored = new HashMap<>(properties);
                    stored.remove(CLIENT_SECRET);
                    stored.put(CLIENT_SECRET_ALIAS, alias);
                    return new AuthorizationProfile(authorizationProfile.type(), stored);
                });
    }

    /**
     * Deletes the client secret of the data plane from the vault.
     */
    @Override
    public Result<Void> release(String participantContextId, String dataPlaneId, AuthorizationProfile authorizationProfile) {
        var properties = authorizationProfile.properties();
        if (properties == null || !(properties.get(CLIENT_SECRET_ALIAS) instanceof String alias)) {
            return Result.success();
        }
        return vault.deleteSecret(participantContextId, alias);
    }

    /**
     * Accepts every profile. A profile without {@code jwks} or {@code jwksUri} is allowed by the Data Plane Signaling
     * authorization profiles, but the signature of the incoming tokens is then not verified, so a warning is logged.
     */
    @Override
    public Result<Void> validate(String dataPlaneId, AuthorizationProfile authorizationProfile) {
        var properties = authorizationProfile.properties() != null ? authorizationProfile.properties() : Map.<String, Object>of();
        // the alias is set by the control plane itself, a registration must not refer to another secret of the vault
        if (properties.containsKey(CLIENT_SECRET_ALIAS)) {
            return Result.failure("The '%s' property is not permitted in a registration, use '%s'".formatted(CLIENT_SECRET_ALIAS, CLIENT_SECRET));
        }
        if (properties.get("jwks") == null && properties.get("jwksUri") == null) {
            monitor.warning(("Data plane %s is registered with an '%s' authorization profile without 'jwks' or 'jwksUri': the signature " +
                    "of its tokens is not verified, so the signaling API must only be reachable by trusted clients")
                    .formatted(dataPlaneId, getType()));
        }
        return Result.success();
    }

    private Result<String> resolveClientSecret(String participantContextId, Map<String, Object> properties) {
        if (properties.get(CLIENT_SECRET_ALIAS) instanceof String alias) {
            var secret = vault.resolveSecret(participantContextId, alias);
            return secret != null ? Result.success(secret) : Result.failure("The client secret '%s' could not be resolved from the vault".formatted(alias));
        }
        return Result.success((String) properties.get(CLIENT_SECRET));
    }

    private String clientSecretAlias(String participantContextId, String dataPlaneId) {
        // the length prefix keeps the encoding unambiguous, the digest keeps tenant-chosen ids out of the vault path
        var key = participantContextId.length() + ":" + participantContextId + dataPlaneId;
        try {
            var digest = MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
            return "dataplane-oauth2-client-secret-" + HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            // every Java platform supports SHA-256
            throw new IllegalStateException(e);
        }
    }

    private Result<PublicKeyResolver> buildPublicKeyResolver(Map<String, Object> properties) {
        var jwksUri = (String) properties.get("jwksUri");
        if (jwksUri != null) {
            try {
                return Result.success(JwksPublicKeyResolver.create(keyParserRegistry, jwksUri, monitor));
            } catch (Exception e) {
                return Result.failure("Cannot create PublicKeyResolver for '" + jwksUri + "'. " + e.getMessage());
            }
        }

        var jwks = properties.get("jwks");
        if (jwks != null) {
            return parseJwks(jwks)
                    .map(ImmutableJWKSet::new)
                    .map(jwkSource -> JwksPublicKeyResolver.create(keyParserRegistry, monitor, jwkSource));
        }

        return Result.success(TokenValidationService.NO_SIGNATURE_VERIFICATION);
    }

    private Result<JWKSet> parseJwks(Object jwks) {
        try {
            var jwkSet = JWKSet.parse((Map<String, Object>) jwks);
            return Result.success(jwkSet);
        } catch (Exception e) {
            return Result.failure("Failed to parse inline jwks: " + e.getMessage());
        }
    }

}
