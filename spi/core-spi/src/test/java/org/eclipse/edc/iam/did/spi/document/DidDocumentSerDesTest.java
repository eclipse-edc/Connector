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

package org.eclipse.edc.iam.did.spi.document;

import org.junit.jupiter.api.Test;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DidDocumentSerDesTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void verifyDeserialization() throws JacksonException {
        var json = """
                {
                  "@context": ["https://www.w3.org/ns/did/v1"],
                  "id": "did:web:example.com",
                  "authentication": ["did:web:example.com#presentation-key"],
                  "capabilityInvocation": ["did:web:example.com#token-key"],
                  "assertionMethod": ["did:web:example.com#credential-key"]
                }
                """;

        var document = objectMapper.readValue(json, DidDocument.class);

        assertThat(document.getAuthentication()).containsExactly("did:web:example.com#presentation-key");
        assertThat(document.getCapabilityInvocation()).containsExactly("did:web:example.com#token-key");
        assertThat(document.getAssertionMethod()).containsExactly("did:web:example.com#credential-key");
    }

    @SuppressWarnings("unchecked")
    @Test
    void verifyDeserialization_withEmbeddedVerificationMethods() throws JacksonException {
        var json = """
                {
                  "id": "did:web:example.com",
                  "authentication": [{"id": "did:web:example.com#presentation-key", "type": "JsonWebKey2020"}],
                  "capabilityInvocation": ["did:web:example.com#token-key"],
                  "assertionMethod": [{"id": "did:web:example.com#credential-key", "type": "JsonWebKey2020"}]
                }
                """;

        var document = objectMapper.readValue(json, DidDocument.class);

        assertThat(document.getAuthentication()).containsExactly("did:web:example.com#presentation-key");
        assertThat(document.getCapabilityInvocation()).containsExactly("did:web:example.com#token-key");
        assertThat(document.getAssertionMethod()).containsExactly("did:web:example.com#credential-key");
    }

    @Test
    void verifyDeserialization_embeddedVerificationMethodWithoutId_shouldFail() {
        var json = """
                {
                  "id": "did:web:example.com",
                  "assertionMethod": [{"type": "JsonWebKey2020"}]
                }
                """;

        assertThatThrownBy(() -> objectMapper.readValue(json, DidDocument.class)).isInstanceOf(JacksonException.class);
    }

    @Test
    void verifySerialization() throws JacksonException {
        var document = DidDocument.Builder.newInstance()
                .id("did:web:example.com")
                .authentication(List.of("did:web:example.com#presentation-key"))
                .capabilityInvocation(List.of("did:web:example.com#token-key"))
                .assertionMethod(List.of("did:web:example.com#credential-key"))
                .build();

        var json = objectMapper.readValue(objectMapper.writeValueAsString(document), Map.class);

        assertThat(json)
                .containsEntry("authentication", List.of("did:web:example.com#presentation-key"))
                .containsEntry("capabilityInvocation", List.of("did:web:example.com#token-key"))
                .containsEntry("assertionMethod", List.of("did:web:example.com#credential-key"));
    }

    @Test
    void verifyDeserialization_serviceForms() throws JacksonException {
        var json = """
                {
                  "id": "did:web:example.com",
                  "service": [
                    {"id": "#string", "type": "CredentialService", "serviceEndpoint": "https://example.com/cs"},
                    {"id": "#map", "type": "CredentialService", "serviceEndpoint": {"uri": "https://example.com/cs"}},
                    {"id": "#set", "type": ["CredentialService", "IssuerService"], "serviceEndpoint": [{"uri": "https://example.com/a"}, "https://example.com/b", "https://example.com/c"]}
                  ]
                }
                """;

        var document = objectMapper.readValue(json, DidDocument.class);

        assertThat(document.getService()).hasSize(3);
        assertThat(document.getService().get(0)).satisfies(service -> {
            assertThat(service.getType()).isEqualTo("CredentialService");
            assertThat(service.getTypes()).containsExactly("CredentialService");
            assertThat(service.getServiceEndpoint()).isEqualTo("https://example.com/cs");
        });
        assertThat(document.getService().get(1).getServiceEndpoint()).isNull();
        assertThat(document.getService().get(2)).satisfies(service -> {
            assertThat(service.getType()).isEqualTo("CredentialService");
            assertThat(service.getTypes()).containsExactly("CredentialService", "IssuerService");
            assertThat(service.getServiceEndpoint()).isEqualTo("https://example.com/b");
        });
    }

    @Test
    void verifySerialization_serviceFormsAreKept() throws JacksonException {
        var json = """
                {
                  "id": "did:web:example.com",
                  "service": [
                    {"id": "#string", "type": "CredentialService", "serviceEndpoint": "https://example.com/cs"},
                    {"id": "#map", "type": "CredentialService", "serviceEndpoint": {"uri": "https://example.com/cs"}},
                    {"id": "#set", "type": ["CredentialService", "IssuerService"], "serviceEndpoint": [{"uri": "https://example.com/a"}, "https://example.com/b"]}
                  ]
                }
                """;

        var serialized = objectMapper.writeValueAsString(objectMapper.readValue(json, DidDocument.class));

        assertThat(objectMapper.readTree(serialized).get("service")).isEqualTo(objectMapper.readTree(json).get("service"));
    }

    @Test
    void verifySerialization_serviceCreatedFromStrings() throws JacksonException {
        var service = new Service("#cs", "CredentialService", "https://example.com/cs");

        var serialized = objectMapper.writeValueAsString(service);

        assertThat(objectMapper.readTree(serialized)).isEqualTo(objectMapper.readTree("""
                {"id": "#cs", "type": "CredentialService", "serviceEndpoint": "https://example.com/cs"}
                """));
    }

    @Test
    void verifyDeserialization_verificationMethodWithUnsupportedKeyFormat() throws JacksonException {
        var json = """
                {
                  "id": "did:web:example.com",
                  "verificationMethod": [
                    {"id": "#key1", "type": "Ed25519VerificationKey2018", "controller": "did:web:example.com", "publicKeyBase58": "H3C2AVvLMv6gmMNam3uVAjZpfkcJCwDwnZn6z3wXmqPV"}
                  ]
                }
                """;

        var document = objectMapper.readValue(json, DidDocument.class);

        assertThat(document.getVerificationMethod()).singleElement().satisfies(method -> {
            assertThat(method.getId()).isEqualTo("#key1");
            assertThat(method.getPublicKeyJwk()).isNull();
            assertThat(method.getPublicKeyMultibase()).isNull();
        });
    }

    @Test
    void verifySerialization_verificationMethodWithJwk_shouldOmitMultibase() throws JacksonException {
        var method = VerificationMethod.Builder.newInstance()
                .id("did:web:example.com#key1")
                .type("JsonWebKey2020")
                .controller("did:web:example.com")
                .publicKeyJwk(Map.of("kty", "OKP", "crv", "Ed25519", "x", "H3C2AVvLMv6gmMNam3uVAjZpfkcJCwDwnZn6z3wXmqPV"))
                .build();

        var json = objectMapper.readValue(objectMapper.writeValueAsString(method), Map.class);

        assertThat(json).containsOnlyKeys("id", "type", "controller", "publicKeyJwk");
    }

    @Test
    void verifySerialization_verificationMethodWithMultibase_shouldOmitJwk() throws JacksonException {
        var method = VerificationMethod.Builder.newInstance()
                .id("did:web:example.com#key1")
                .type("Multikey")
                .controller("did:web:example.com")
                .publicKeyMultibase("z6MkhaXgBZDvotDkL5257faiztiGiC2QtKLGpbnnEGta2doK")
                .build();

        var json = objectMapper.readValue(objectMapper.writeValueAsString(method), Map.class);

        assertThat(json).containsOnlyKeys("id", "type", "controller", "publicKeyMultibase");
    }
}
