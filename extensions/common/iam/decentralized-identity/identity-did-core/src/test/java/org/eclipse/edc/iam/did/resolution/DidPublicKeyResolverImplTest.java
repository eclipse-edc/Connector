/*
 *  Copyright (c) 2022 Bayerische Motoren Werke Aktiengesellschaft (BMW AG)
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Bayerische Motoren Werke Aktiengesellschaft (BMW AG) - Initial implementation
 *
 */

package org.eclipse.edc.iam.did.resolution;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import org.eclipse.edc.iam.did.spi.document.DidConstants;
import org.eclipse.edc.iam.did.spi.document.DidDocument;
import org.eclipse.edc.iam.did.spi.document.Service;
import org.eclipse.edc.iam.did.spi.document.VerificationMethod;
import org.eclipse.edc.iam.did.spi.document.VerificationRelationship;
import org.eclipse.edc.iam.did.spi.resolution.DidResolverRegistry;
import org.eclipse.edc.keys.spi.KeyParserRegistry;
import org.eclipse.edc.spi.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Scanner;

import static java.lang.String.format;
import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.edc.iam.did.spi.document.VerificationRelationship.ASSERTION_METHOD;
import static org.eclipse.edc.iam.did.spi.document.VerificationRelationship.AUTHENTICATION;
import static org.eclipse.edc.junit.assertions.AbstractResultAssert.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class DidPublicKeyResolverImplTest {

    public static final String KEYID = "my-key1";
    private static final String DID_URL = "did:web:example.com";
    private final DidResolverRegistry resolverRegistry = mock();
    private final KeyParserRegistry keyParserRegistry = mock();
    private final DidPublicKeyResolverImpl resolver = new DidPublicKeyResolverImpl(keyParserRegistry, resolverRegistry);

    public static String readFile(String filename) throws IOException {
        try (var is = Thread.currentThread().getContextClassLoader().getResourceAsStream(filename)) {
            var s = new Scanner(Objects.requireNonNull(is)).useDelimiter("\\A");
            return s.hasNext() ? s.next() : "";
        }
    }

    @BeforeEach
    public void setUp() throws JOSEException {

        when(keyParserRegistry.parse(anyString())).thenReturn(Result.success(new ECKeyGenerator(Curve.P_256).generate().toPublicKey()));
    }

    private DidDocument createDidDocument(String verificationMethodId) {
        return createDidDocumentBuilder(verificationMethodId).build();
    }

    private DidDocument createDidDocument() {
        return createDidDocumentBuilder(KEYID).build();
    }

    private VerificationMethod createVerificationMethod(String verificationMethodId, ECKey eckey) {
        return VerificationMethod.Builder.newInstance()
                .id(verificationMethodId)
                .type(DidConstants.ECDSA_SECP_256_K_1_VERIFICATION_KEY_2019)
                .publicKeyJwk(eckey.toPublicJWK().toJSONObject())
                .build();
    }

    private VerificationMethod createVerificationMethod(String verificationMethodId) {
        try {
            var eckey = (ECKey) ECKey.parseFromPEMEncodedObjects(readFile("public_secp256k1.pem"));
            return createVerificationMethod(verificationMethodId, eckey);
        } catch (JOSEException | IOException e) {
            throw new RuntimeException(e);
        }

    }

    private DidDocument.Builder addRelationship(DidDocument.Builder builder, VerificationRelationship relationship, String reference) {
        return switch (relationship) {
            case AUTHENTICATION -> builder.authentication(List.of(reference));
            case ASSERTION_METHOD -> builder.assertionMethod(List.of(reference));
            case CAPABILITY_INVOCATION -> builder.capabilityInvocation(List.of(reference));
        };
    }

    private DidDocument.Builder createDidDocumentBuilder(String verificationMethodId) {
        var vm = createVerificationMethod(verificationMethodId);
        return DidDocument.Builder.newInstance()
                .verificationMethod(List.of(vm))
                .service(Collections.singletonList(new Service("#my-service1", "MyService", "http://doesnotexi.st")));
    }

    @Test
    void resolve() {
        var didDocument = createDidDocument();
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.success(didDocument));

        var result = resolver.resolveKey(DID_URL + "#" + KEYID);

        assertThat(result).isSucceeded().isNotNull();
        verify(resolverRegistry).resolve(DID_URL);
    }

    @Test
    void resolve_noValidVerificationMethod() {
        var didDocument = DidDocument.Builder.newInstance()
                .verificationMethod(List.of(VerificationMethod.Builder.newInstance()
                        .type("unknown")
                        .publicKeyJwk(Map.of())
                        .build()))
                .build();
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.success(didDocument));

        var result = resolver.resolveKey(DID_URL + "#" + KEYID);

        assertThat(result).isFailed().isNotNull()
                .detail().contains(format("DID document with id %s does not contain any supported Verification Method", didDocument.getId()));
        verify(resolverRegistry).resolve(DID_URL);
    }

    @Test
    void resolve_withVerificationMethodUrlAsId() {
        var didDocument = createDidDocument(DID_URL + "#" + KEYID);
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.success(didDocument));

        var result = resolver.resolveKey(DID_URL + "#" + KEYID);

        assertThat(result).isSucceeded().isNotNull();
        verify(resolverRegistry).resolve(DID_URL);
    }

    @Test
    void resolve_didNotFound() {
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.failure("Not found"));

        var result = resolver.resolveKey(DID_URL + "#" + KEYID);

        assertThat(result).isFailed();
        verify(resolverRegistry).resolve(DID_URL);
    }

    @Test
    void resolve_shouldBeRetryable_whenDidCouldNotBeResolved() {
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.retryableFailure("DID document not reachable"));

        var result = resolver.resolveKey(DID_URL + "#" + KEYID);

        assertThat(result).isFailed();
        assertThat(result.isRetryable()).isTrue();
    }

    @Test
    void resolve_shouldNotBeRetryable_whenDidNotFound() {
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.failure("Not found"));

        var result = resolver.resolveKey(DID_URL + "#" + KEYID);

        assertThat(result.isRetryable()).isFalse();
    }

    @Test
    void resolve_didDoesNotContainPublicKey() {
        var didDocument = createDidDocument();
        didDocument.getVerificationMethod().clear();
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.success(didDocument));

        var result = resolver.resolveKey(DID_URL + "#" + KEYID);

        assertThat(result).isFailed();
        verify(resolverRegistry).resolve(DID_URL);
    }

    @Test
    void resolve_didContainsMultipleKeysWithSameKeyId() {
        var vm = createVerificationMethod(KEYID);
        var vm1 = createVerificationMethod(KEYID);
        var didDocument = createDidDocumentBuilder(KEYID).verificationMethod(List.of(vm, vm1)).build();
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.success(didDocument));

        var result = resolver.resolveKey(DID_URL + "#" + KEYID);

        assertThat(result).isFailed()
                .detail().contains("Every verification method must have a unique ID");
        verify(resolverRegistry).resolve(DID_URL);
    }

    @Test
    void resolve_didContainsMultipleKeysWithSameKeyId_withRelativeAndFullUrl() {
        var vm = createVerificationMethod(DID_URL + "#" + KEYID);
        var vm1 = createVerificationMethod(KEYID);

        var didDocument = createDidDocumentBuilder(KEYID).verificationMethod(List.of(vm, vm1)).build();
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.success(didDocument));

        var result = resolver.resolveKey(DID_URL + "#" + KEYID);

        assertThat(result).isFailed()
                .detail().contains("Every verification method must have a unique ID");
        verify(resolverRegistry).resolve(DID_URL);
    }

    @Test
    void resolve_publicKeyNotInPemFormat() {
        var secondKeyId = "#second-key";
        var vm = VerificationMethod.Builder.newInstance().id(secondKeyId).type(DidConstants.ECDSA_SECP_256_K_1_VERIFICATION_KEY_2019).controller("")
                .publicKeyJwk(Map.of("kty", "EC"))
                .build();
        var vm1 = createVerificationMethod(KEYID);

        var didDocument = createDidDocumentBuilder(KEYID).verificationMethod(List.of(vm, vm1)).build();

        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.success(didDocument));

        var result = resolver.resolveKey(DID_URL + secondKeyId);

        assertThat(result).isFailed();
        verify(resolverRegistry).resolve(DID_URL);
    }

    @Test
    void resolve_keyIdNullMultipleKeys() throws JOSEException, IOException {
        var didDocument = createDidDocument();
        var publicKey = (ECKey) ECKey.parseFromPEMEncodedObjects(readFile("public_secp256k1.pem"));
        var vm = VerificationMethod.Builder.newInstance().id("#my-key2").type(DidConstants.JSON_WEB_KEY_2020).controller("")
                .publicKeyJwk(publicKey.toJSONObject())
                .build();
        didDocument.getVerificationMethod().add(vm);
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.success(didDocument));

        var result = resolver.resolveKey(DID_URL);
        assertThat(result).isFailed()
                .detail().contains("The key ID ('kid') is mandatory if DID contains >1 verification methods.");
    }

    @Test
    void resolve_keyIdNull_secondVerificationMethodOfUnsupportedType() {
        var unsupported = VerificationMethod.Builder.newInstance().id("#my-key2").type("SomeOtherKeyType2030").controller("")
                .publicKeyJwk(Map.of("kty", "EC"))
                .build();
        var didDocument = createDidDocumentBuilder(KEYID).build();
        didDocument.getVerificationMethod().add(unsupported);
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.success(didDocument));

        var result = resolver.resolveKey(DID_URL);

        assertThat(result).isFailed().detail().contains("The key ID ('kid') is mandatory if DID contains >1 verification methods.");
    }

    @Test
    void resolve_keyIdGiven_secondVerificationMethodOfUnsupportedType() {
        var unsupported = VerificationMethod.Builder.newInstance().id("#my-key2").type("SomeOtherKeyType2030").controller("")
                .publicKeyJwk(Map.of("kty", "EC"))
                .build();
        var didDocument = createDidDocumentBuilder(KEYID).build();
        didDocument.getVerificationMethod().add(unsupported);
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.success(didDocument));

        assertThat(resolver.resolveKey(DID_URL + "#" + KEYID)).isSucceeded();
    }

    @Test
    void resolveWithRelationship_keyIdNull_secondVerificationMethodOfUnsupportedType() {
        var unsupported = VerificationMethod.Builder.newInstance().id("#my-key2").type("SomeOtherKeyType2030").controller("")
                .publicKeyJwk(Map.of("kty", "EC"))
                .build();
        var didDocument = addRelationship(createDidDocumentBuilder(KEYID), AUTHENTICATION, DID_URL + "#" + KEYID).build();
        didDocument.getVerificationMethod().add(unsupported);
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.success(didDocument));

        var result = resolver.resolveKey(DID_URL, AUTHENTICATION);

        assertThat(result).isFailed().detail().contains("The key ID ('kid') is mandatory if DID contains >1 verification methods.");
    }

    @Test
    void resolve_keyIdIsNull_onlyOneVerificationMethod() {
        var didDocument = createDidDocument();
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.success(didDocument));

        var result = resolver.resolveKey(DID_URL);

        assertThat(result).isSucceeded().isNotNull();
        verify(resolverRegistry).resolve(DID_URL);
    }

    @ParameterizedTest
    @EnumSource(VerificationRelationship.class)
    void resolveWithRelationship(VerificationRelationship relationship) {
        var keyId = DID_URL + "#" + KEYID;
        var didDocument = addRelationship(createDidDocumentBuilder(keyId), relationship, keyId).build();
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.success(didDocument));

        var result = resolver.resolveKey(keyId, relationship);

        assertThat(result).isSucceeded().isNotNull();
        verify(resolverRegistry).resolve(DID_URL);
    }

    @ParameterizedTest
    @EnumSource(VerificationRelationship.class)
    void resolveWithRelationship_listedUnderOtherRelationshipsOnly(VerificationRelationship relationship) {
        var keyId = DID_URL + "#" + KEYID;
        var builder = createDidDocumentBuilder(keyId);
        Arrays.stream(VerificationRelationship.values())
                .filter(other -> other != relationship)
                .forEach(other -> addRelationship(builder, other, keyId));
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.success(builder.build()));

        var result = resolver.resolveKey(keyId, relationship);

        assertThat(result).isFailed()
                .detail().contains("The verification method is not listed in the '%s' section of the DID document '%s'".formatted(relationship.property(), DID_URL));
        assertThat(result.isRetryable()).isFalse();
    }

    @ParameterizedTest
    @EnumSource(VerificationRelationship.class)
    void resolveWithRelationship_noRelationships(VerificationRelationship relationship) {
        var keyId = DID_URL + "#" + KEYID;
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.success(createDidDocument(keyId)));

        assertThat(resolver.resolveKey(keyId, relationship)).isFailed()
                .detail().contains("is not listed in the '%s' section".formatted(relationship.property()));
        // the lookup without a relationship still finds the key
        assertThat(resolver.resolveKey(keyId)).isSucceeded();
    }

    @Test
    void resolveWithRelationship_otherVerificationMethodListed() {
        var keyId = DID_URL + "#" + KEYID;
        var otherKeyId = DID_URL + "#other-key";
        var didDocument = createDidDocumentBuilder(keyId)
                .verificationMethod(List.of(createVerificationMethod(otherKeyId)))
                .assertionMethod(List.of(otherKeyId))
                .build();
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.success(didDocument));

        assertThat(resolver.resolveKey(keyId, ASSERTION_METHOD)).isFailed()
                .detail().contains("is not listed in the 'assertionMethod' section");
        assertThat(resolver.resolveKey(otherKeyId, ASSERTION_METHOD)).isSucceeded();
    }

    @Test
    void resolveWithRelationship_relativeReference() {
        var keyId = DID_URL + "#" + KEYID;
        var didDocument = createDidDocumentBuilder(keyId).assertionMethod(List.of("#" + KEYID)).build();
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.success(didDocument));

        var result = resolver.resolveKey(keyId, ASSERTION_METHOD);

        assertThat(result).isSucceeded();
    }

    @Test
    void resolveWithRelationship_referenceEqualsVerificationMethodId() {
        var didDocument = createDidDocumentBuilder(KEYID).authentication(List.of(KEYID)).build();
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.success(didDocument));

        var result = resolver.resolveKey(DID_URL + "#" + KEYID, AUTHENTICATION);

        assertThat(result).isSucceeded();
    }

    @Test
    void resolveWithRelationship_referenceToOtherDid() {
        var keyId = DID_URL + "#" + KEYID;
        var didDocument = createDidDocumentBuilder(keyId).assertionMethod(List.of("did:web:other.example.com#" + KEYID)).build();
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.success(didDocument));

        var result = resolver.resolveKey(keyId, ASSERTION_METHOD);

        assertThat(result).isFailed().detail().contains("is not listed in the 'assertionMethod' section");
    }

    @Test
    void resolveWithRelationship_keyIdIsNull_onlyOneVerificationMethod() {
        var didDocument = createDidDocumentBuilder(KEYID).authentication(List.of(KEYID)).build();
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.success(didDocument));

        assertThat(resolver.resolveKey(DID_URL, AUTHENTICATION)).isSucceeded();
        assertThat(resolver.resolveKey(DID_URL, ASSERTION_METHOD)).isFailed()
                .detail().contains("is not listed in the 'assertionMethod' section");
    }

    @Test
    void resolveWithRelationship_verificationMethodNotFound() {
        var keyId = DID_URL + "#" + KEYID;
        var didDocument = createDidDocumentBuilder(keyId).assertionMethod(List.of(DID_URL + "#unknown-key")).build();
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.success(didDocument));

        var result = resolver.resolveKey(DID_URL + "#unknown-key", ASSERTION_METHOD);

        assertThat(result).isFailed().detail().contains("No verification method found with key ID 'unknown-key'");
    }

    @Test
    void resolveWithRelationship_shouldBeRetryable_whenDidCouldNotBeResolved() {
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.retryableFailure("DID document not reachable"));

        var result = resolver.resolveKey(DID_URL + "#" + KEYID, ASSERTION_METHOD);

        assertThat(result).isFailed();
        assertThat(result.isRetryable()).isTrue();
    }

    @Test
    void resolve_fragmentContainsColon() {
        var keyId = DID_URL + "#key:1";
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.success(createDidDocument(keyId)));

        var result = resolver.resolveKey(keyId);

        assertThat(result).isSucceeded();
        verify(resolverRegistry).resolve(DID_URL);
    }

    @ParameterizedTest
    @ValueSource(strings = { DID_URL + "?versionId=1#" + KEYID, DID_URL + "/some/path#" + KEYID, DID_URL + "/some/path", DID_URL + "?service=files" })
    void resolve_didUrlWithPathOrQuery_shouldNotResolveDid(String didUrl) {
        var result = resolver.resolveKey(didUrl);

        assertThat(result).isFailed().detail().contains("DID URLs with a path or a query do not identify a verification method");
        verifyNoInteractions(resolverRegistry);
    }

    @ParameterizedTest
    @ValueSource(strings = { "did:web", "did::example.com", "web:example.com#" + KEYID, "#" + KEYID })
    void resolve_notDid_shouldNotResolveDid(String id) {
        var result = resolver.resolveKey(id);

        assertThat(result).isFailed().detail().contains("must conform to 'did:method:identifier[#fragment]'");
        verifyNoInteractions(resolverRegistry);
    }

    @Test
    void resolve_verificationMethodWithoutPublicKeyJwk() {
        var multibase = VerificationMethod.Builder.newInstance().id(DID_URL + "#multibase-key").type(DidConstants.JSON_WEB_KEY_2020)
                .controller(DID_URL).publicKeyMultibase("z6MkhaXgBZDvotDkL5257faiztiGiC2QtKLGpbnnEGta2doK").build();
        var noKeyMaterial = VerificationMethod.Builder.newInstance().id(DID_URL + "#other-format-key").type(DidConstants.ED_25519_VERIFICATION_KEY_2018)
                .controller(DID_URL).build();
        var didDocument = createDidDocumentBuilder(DID_URL + "#" + KEYID)
                .verificationMethod(List.of(multibase, noKeyMaterial))
                .build();
        when(resolverRegistry.resolve(DID_URL)).thenReturn(Result.success(didDocument));

        assertThat(resolver.resolveKey(DID_URL + "#" + KEYID)).isSucceeded();
        assertThat(resolver.resolveKey(DID_URL + "#multibase-key")).isFailed()
                .detail().contains("has no 'publicKeyJwk'");
        assertThat(resolver.resolveKey(DID_URL + "#other-format-key")).isFailed()
                .detail().contains("has no 'publicKeyJwk'");
    }
}
