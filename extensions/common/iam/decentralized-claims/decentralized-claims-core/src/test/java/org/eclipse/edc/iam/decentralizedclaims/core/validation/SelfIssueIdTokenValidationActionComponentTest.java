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

package org.eclipse.edc.iam.decentralizedclaims.core.validation;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import org.eclipse.edc.iam.decentralizedclaims.core.DcpCoreExtension;
import org.eclipse.edc.iam.decentralizedclaims.spi.SecureTokenService;
import org.eclipse.edc.iam.did.resolution.DidPublicKeyResolverImpl;
import org.eclipse.edc.iam.did.spi.document.DidConstants;
import org.eclipse.edc.iam.did.spi.document.DidDocument;
import org.eclipse.edc.iam.did.spi.document.VerificationMethod;
import org.eclipse.edc.iam.did.spi.resolution.DidPublicKeyResolver;
import org.eclipse.edc.iam.did.spi.resolution.DidResolverRegistry;
import org.eclipse.edc.json.JacksonTypeManager;
import org.eclipse.edc.junit.annotations.ComponentTest;
import org.eclipse.edc.junit.extensions.DependencyInjectionExtension;
import org.eclipse.edc.jwt.validation.jti.JtiValidationStore;
import org.eclipse.edc.keys.KeyParserRegistryImpl;
import org.eclipse.edc.keys.keyparsers.JwkParser;
import org.eclipse.edc.keys.spi.KeyParserRegistry;
import org.eclipse.edc.spi.iam.TokenRepresentation;
import org.eclipse.edc.spi.result.Result;
import org.eclipse.edc.spi.system.ExecutorInstrumentation;
import org.eclipse.edc.spi.system.ServiceExtensionContext;
import org.eclipse.edc.spi.system.configuration.ConfigFactory;
import org.eclipse.edc.spi.types.TypeManager;
import org.eclipse.edc.token.TokenValidationRulesRegistryImpl;
import org.eclipse.edc.token.TokenValidationServiceImpl;
import org.eclipse.edc.token.spi.TokenValidationRulesRegistry;
import org.eclipse.edc.token.spi.TokenValidationService;
import org.eclipse.edc.transform.spi.TypeTransformerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.edc.iam.decentralizedclaims.core.DcpCoreExtension.PARTICIPANT_DID;
import static org.eclipse.edc.iam.decentralizedclaims.spi.TestFunctions.createToken;
import static org.eclipse.edc.junit.assertions.AbstractResultAssert.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ComponentTest
@ExtendWith(DependencyInjectionExtension.class)
public class SelfIssueIdTokenValidationActionComponentTest {


    public static final String PARTICIPANT_CONTEXT_ID = "participant-context-id";
    public static final String CONSUMER_DID = "did:web:consumer";
    public static final String CONSUMER_DID_KEY = "did:web:consumer#key";
    public static final String EXPECTED_AUDIENCE = "did:web:test";
    private static final String CLEANUP_PERIOD = "edc.sql.store.jti.cleanup.period";
    private static final ECKeyGenerator EC_KEY_GENERATOR = new ECKeyGenerator(Curve.P_256);
    private final JtiValidationStore storeMock = mock();
    private final TypeTransformerRegistry transformerRegistry = mock();
    private final DidResolverRegistry didResolverRegistry = mock();
    private final KeyParserRegistry keyParserRegistry = new KeyParserRegistryImpl();
    private final DidPublicKeyResolver publicKeyResolver = new DidPublicKeyResolverImpl(keyParserRegistry, didResolverRegistry);
    private final TokenValidationRulesRegistryImpl ruleRegistry = new TokenValidationRulesRegistryImpl();
    private final TokenValidationService tokenValidationService = new TokenValidationServiceImpl();
    private final SelfIssueIdTokenValidationAction verifier = new SelfIssueIdTokenValidationAction(tokenValidationService, ruleRegistry, publicKeyResolver, (it) -> EXPECTED_AUDIENCE);

    public static ECKey generateEcKey(String kid) {
        try {
            return EC_KEY_GENERATOR.keyUse(KeyUse.SIGNATURE).keyID(kid).generate();
        } catch (JOSEException e) {
            throw new RuntimeException(e);
        }
    }

    @BeforeEach
    void setUp(ServiceExtensionContext context) {
        context.registerService(SecureTokenService.class, mock());
        context.registerService(TypeManager.class, new JacksonTypeManager());
        context.registerService(Clock.class, Clock.systemUTC());
        context.registerService(JtiValidationStore.class, storeMock);
        context.registerService(ExecutorInstrumentation.class, ExecutorInstrumentation.noop());
        context.registerService(TypeTransformerRegistry.class, transformerRegistry);
        context.registerService(TokenValidationRulesRegistry.class, ruleRegistry);
        context.registerService(TokenValidationService.class, tokenValidationService);

        var config = ConfigFactory.fromMap(Map.of(
                PARTICIPANT_DID, EXPECTED_AUDIENCE,
                CLEANUP_PERIOD, "1"
        ));
        when(context.getConfig()).thenReturn(config);

        keyParserRegistry.register(new JwkParser(new ObjectMapper(), mock()));
    }

    @Test
    void verify_invalidToken(ServiceExtensionContext context, DcpCoreExtension extension) {
        extension.initialize(context);

        var result = verifier.validate(PARTICIPANT_CONTEXT_ID, TokenRepresentation.Builder.newInstance().token("token").build());

        assertThat(result).isFailed().messages().anySatisfy(m -> assertThat(m).contains("Failed to decode token"));
    }

    @Test
    void verify(ServiceExtensionContext context, DcpCoreExtension extension) throws JOSEException {
        extension.initialize(context);
        var key = generateEcKey(CONSUMER_DID_KEY);
        var claims = baseClaims()
                .issuer(CONSUMER_DID)
                .subject(CONSUMER_DID)
                .audience(EXPECTED_AUDIENCE)
                .claim("token", "accessToken")
                .expirationTime(Date.from(Instant.now().plusSeconds(10)))
                .build();

        publishDidDocument(key, List.of(key.getKeyID()), List.of());
        var token = createToken(claims, key);
        assertThat(verifier.validate(PARTICIPANT_CONTEXT_ID, token)).isSucceeded();
    }

    @Test
    void verify_whenKeyNotInCapabilityInvocation(ServiceExtensionContext context, DcpCoreExtension extension) throws JOSEException {
        extension.initialize(context);
        var key = generateEcKey(CONSUMER_DID_KEY);
        var claims = baseClaims()
                .issuer(CONSUMER_DID)
                .subject(CONSUMER_DID)
                .audience(EXPECTED_AUDIENCE)
                .claim("token", "accessToken")
                .expirationTime(Date.from(Instant.now().plusSeconds(10)))
                .build();

        // the key is in the DID document, but it has other verification relationships only
        publishDidDocument(key, List.of(), List.of(key.getKeyID()));
        var token = createToken(claims, key);
        assertThat(verifier.validate(PARTICIPANT_CONTEXT_ID, token)).isFailed()
                .detail()
                .contains("is not listed in the 'capabilityInvocation' section");
    }


    @Test
    void verify_whenIssuerMismatchKid(ServiceExtensionContext context, DcpCoreExtension extension) throws JOSEException {
        extension.initialize(context);

        var key = generateEcKey(CONSUMER_DID_KEY);
        var claims = baseClaims()
                .issuer("wrongIssuer")
                .subject("wrongIssuer")
                .audience(EXPECTED_AUDIENCE)
                .claim("token", "accessToken")
                .expirationTime(Date.from(Instant.now().plusSeconds(10)))
                .build();

        publishDidDocument(key, List.of(key.getKeyID()), List.of());
        var token = createToken(claims, key);
        assertThat(verifier.validate(PARTICIPANT_CONTEXT_ID, token)).isFailed().detail()
                .isEqualTo("kid header 'did:web:consumer#key' expected to correlate to 'iss' claim ('wrongIssuer'), but it did not.");
    }

    @Test
    void verify_whenIssuerMismatchSubject(ServiceExtensionContext context, DcpCoreExtension extension) throws JOSEException {
        extension.initialize(context);

        var key = generateEcKey("did:web:issuer#key");
        var claims = baseClaims()
                .issuer("did:web:issuer")
                .subject("wrongIssuer")
                .audience(EXPECTED_AUDIENCE)
                .claim("token", "accessToken")
                .expirationTime(Date.from(Instant.now().plusSeconds(10)))
                .build();

        publishDidDocument(key, List.of(key.getKeyID()), List.of());
        var token = createToken(claims, key);
        assertThat(verifier.validate(PARTICIPANT_CONTEXT_ID, token)).isFailed().detail()
                .isEqualTo("The 'iss' and 'sub' claims must be non-null and identical.");
    }

    @Test
    void verify_whenUnexpectedAudience(ServiceExtensionContext context, DcpCoreExtension extension) throws JOSEException {
        extension.initialize(context);

        var key = generateEcKey(CONSUMER_DID_KEY);
        var claims = baseClaims()
                .issuer(CONSUMER_DID)
                .subject(CONSUMER_DID)
                .audience("unexpectedAudience")
                .claim("token", "accessToken")
                .expirationTime(Date.from(Instant.now().plusSeconds(10)))
                .build();

        publishDidDocument(key, List.of(key.getKeyID()), List.of());
        var token = createToken(claims, key);
        assertThat(verifier.validate(PARTICIPANT_CONTEXT_ID, token)).isFailed().detail()
                .isEqualTo("Token audience claim (aud -> [unexpectedAudience]) did not contain expected audience: did:web:test");
    }

    @Test
    void verify_whenMissingAccessToken(ServiceExtensionContext context, DcpCoreExtension extension) throws JOSEException {
        extension.initialize(context);

        var key = generateEcKey(CONSUMER_DID_KEY);
        var claims = baseClaims()
                .issuer(CONSUMER_DID)
                .subject(CONSUMER_DID)
                .audience(EXPECTED_AUDIENCE)
                .expirationTime(Date.from(Instant.now().plusSeconds(10)))
                .build();

        publishDidDocument(key, List.of(key.getKeyID()), List.of());
        var token = createToken(claims, key);
        assertThat(verifier.validate(PARTICIPANT_CONTEXT_ID, token)).isFailed().detail()
                .isEqualTo("The 'token' claim is mandatory and must not be null.");
    }

    @Test
    void verify_whenMissingExpiration(ServiceExtensionContext context, DcpCoreExtension extension) throws JOSEException {
        extension.initialize(context);

        var key = generateEcKey(CONSUMER_DID_KEY);
        var claims = baseClaims()
                .issuer(CONSUMER_DID)
                .subject(CONSUMER_DID)
                .audience(EXPECTED_AUDIENCE)
                .build();

        publishDidDocument(key, List.of(key.getKeyID()), List.of());
        var token = createToken(claims, key);
        assertThat(verifier.validate(PARTICIPANT_CONTEXT_ID, token)).isFailed().detail()
                .isEqualTo("Required expiration time (exp) claim is missing in token, The 'token' claim is mandatory and must not be null.");
    }

    @Test
    void verify_whenSubJwkIsNotNull(ServiceExtensionContext context, DcpCoreExtension extension) throws JOSEException {
        extension.initialize(context);

        var key = generateEcKey(CONSUMER_DID_KEY);
        var claims = baseClaims()
                .issuer(CONSUMER_DID)
                .subject(CONSUMER_DID)
                .audience(EXPECTED_AUDIENCE)
                .expirationTime(Date.from(Instant.now().plusSeconds(10)))
                .claim("token", "accessToken")
                .claim("sub_jwk", "sub_jwk")
                .build();

        publishDidDocument(key, List.of(key.getKeyID()), List.of());
        var token = createToken(claims, key);
        assertThat(verifier.validate(PARTICIPANT_CONTEXT_ID, token)).isFailed().detail()
                .isEqualTo("The 'sub_jwk' claim must not be present.");
    }

    @Test
    void verify_whenMissingJti(ServiceExtensionContext context, DcpCoreExtension extension) throws JOSEException {
        extension.initialize(context);

        var key = generateEcKey(CONSUMER_DID_KEY);
        var claims = new JWTClaimsSet.Builder()
                .issuer(CONSUMER_DID)
                .subject(CONSUMER_DID)
                .audience(EXPECTED_AUDIENCE)
                .issueTime(new Date())
                .expirationTime(Date.from(Instant.now().plusSeconds(10)))
                .claim("token", "accessToken")
                .build();

        publishDidDocument(key, List.of(key.getKeyID()), List.of());
        var token = createToken(claims, key);
        assertThat(verifier.validate(PARTICIPANT_CONTEXT_ID, token)).isFailed().detail()
                .isEqualTo("Required claim 'jti' not present on the token");
    }

    @Test
    void verify_whenMissingIssuedAt(ServiceExtensionContext context, DcpCoreExtension extension) throws JOSEException {
        extension.initialize(context);

        var key = generateEcKey(CONSUMER_DID_KEY);
        var claims = new JWTClaimsSet.Builder()
                .issuer(CONSUMER_DID)
                .subject(CONSUMER_DID)
                .audience(EXPECTED_AUDIENCE)
                .jwtID(UUID.randomUUID().toString())
                .expirationTime(Date.from(Instant.now().plusSeconds(10)))
                .claim("token", "accessToken")
                .build();

        publishDidDocument(key, List.of(key.getKeyID()), List.of());
        var token = createToken(claims, key);
        assertThat(verifier.validate(PARTICIPANT_CONTEXT_ID, token)).isFailed().detail()
                .isEqualTo("Required claim 'iat' not present on the token");
    }

    /**
     * Makes the DID of the key resolve to a DID document that contains the key, listed under the given verification relationships.
     */
    private void publishDidDocument(ECKey key, List<String> capabilityInvocation, List<String> otherRelationships) {
        var did = key.getKeyID().substring(0, key.getKeyID().indexOf('#'));
        var didDocument = DidDocument.Builder.newInstance()
                .id(did)
                .verificationMethod(List.of(VerificationMethod.Builder.newInstance()
                        .id(key.getKeyID())
                        .type(DidConstants.JSON_WEB_KEY_2020)
                        .controller(did)
                        .publicKeyJwk(key.toPublicJWK().toJSONObject())
                        .build()))
                .capabilityInvocation(capabilityInvocation)
                .authentication(otherRelationships)
                .assertionMethod(otherRelationships)
                .build();
        when(didResolverRegistry.resolve(did)).thenReturn(Result.success(didDocument));
    }

    /**
     * Claims that every self-issued ID token must have, and that the tests don't vary.
     */
    private JWTClaimsSet.Builder baseClaims() {
        return new JWTClaimsSet.Builder()
                .jwtID(UUID.randomUUID().toString())
                .issueTime(new Date());
    }
}
