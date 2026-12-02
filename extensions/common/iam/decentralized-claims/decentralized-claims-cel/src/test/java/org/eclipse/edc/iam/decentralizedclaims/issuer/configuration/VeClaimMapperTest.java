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

package org.eclipse.edc.iam.decentralizedclaims.issuer.configuration;

import org.eclipse.edc.iam.decentralizedclaims.cel.VcClaimMapper;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.CredentialSubject;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.DataModelVersion;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.Issuer;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.VerifiableCredential;
import org.eclipse.edc.json.JacksonTypeManager;
import org.eclipse.edc.participant.spi.ParticipantAgent;
import org.junit.jupiter.api.Test;
import tools.jackson.core.type.TypeReference;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.list;
import static org.eclipse.edc.iam.decentralizedclaims.cel.VcClaimMapper.VC_CLAIM;

public class VeClaimMapperTest {

    private final VcClaimMapper mapper = new VcClaimMapper();

    @Test
    void mapClaim() {
        var attributes = Map.of("key1", "value1", "key2", "value2");

        var credentials = credentials();
        Map<String, Object> claims = Map.of(
                "vc", credentials
        );
        var participantAgent = new ParticipantAgent("agent-id", claims, attributes);
        var result = mapper.mapClaim(participantAgent);

        var expectedList = List.of(
                Map.of(
                        "@context", List.of("https://www.w3.org/2018/credentials/v1", "https://www.w3.org/2018/credentials/examples/v1"),
                        "id", "http://example.edu/credentials/3732",
                        "type", List.of("VerifiableCredential", "AlumniCredential"),
                        "issuer", Map.of("id", "https://example.edu/issuers/14"),
                        "issuanceDate", credentials.get(0).getIssuanceDate().toString(),
                        "expirationDate", credentials.get(0).getExpirationDate().toString(),
                        "credentialSubject", List.of(Map.of(
                                "id", "did:web:subject",
                                "alumniOf", "Example University",
                                "degree", Map.of(
                                        "type", "BachelorDegree",
                                        "name", "Bachelor of Science and Arts"
                                )
                        ))
                )
        );

        assertThat(result.name()).isEqualTo(VC_CLAIM);
        assertThat(result.value()).isEqualTo(expectedList);
    }

    @Test
    void mapClaim_omitsExpirationDateWhenAbsent() {
        var vc = VerifiableCredential.Builder.newInstance()
                .id("credential-1")
                .types(List.of("VerifiableCredential"))
                .issuer(new Issuer("https://example.edu/issuers/14", Map.of()))
                .issuanceDate(Instant.now())
                .credentialSubject(CredentialSubject.Builder.newInstance().claim("alumniOf", "Example University").build())
                .build();
        var agent = new ParticipantAgent("agent-id", Map.of("vc", List.of(vc)), Map.of());

        var result = mapper.mapClaim(agent);

        assertThat(result.value()).asInstanceOf(list(Map.class))
                .singleElement()
                .satisfies(credential -> assertThat(credential).doesNotContainKey("expirationDate"));
    }

    @Test
    void mapClaim_omitsIssuanceDateWhenAbsent() {
        var vc = VerifiableCredential.Builder.newInstance()
                .dataModelVersion(DataModelVersion.V_2_0)
                .id("credential-1")
                .types(List.of("VerifiableCredential"))
                .issuer(new Issuer("https://example.edu/issuers/14", Map.of()))
                .credentialSubject(CredentialSubject.Builder.newInstance().id("did:web:subject").claim("alumniOf", "Example University").build())
                .build();
        Map<String, Object> claims = Map.of("vc", List.of(vc));
        var objectMapper = new JacksonTypeManager().getMapper();
        Map<String, Object> persistedClaims = objectMapper.readValue(objectMapper.writeValueAsString(claims), new TypeReference<>() { });

        var result = mapper.mapClaim(new ParticipantAgent("agent-id", claims, Map.of()));
        var persistedResult = mapper.mapClaim(new ParticipantAgent("agent-id", persistedClaims, Map.of()));

        assertThat(result.value()).asInstanceOf(list(Map.class))
                .singleElement()
                .satisfies(credential -> assertThat(credential).doesNotContainKey("issuanceDate"));
        assertThat(persistedResult.value()).isEqualTo(result.value());
    }

    @Test
    void mapClaim_retainsIssuerAdditionalProperties() {
        var vc = VerifiableCredential.Builder.newInstance()
                .id("credential-1")
                .types(List.of("VerifiableCredential"))
                .issuer(new Issuer("https://example.edu/issuers/14", Map.of("name", "Example University")))
                .issuanceDate(Instant.now())
                .credentialSubject(CredentialSubject.Builder.newInstance().claim("alumniOf", "Example University").build())
                .build();
        var agent = new ParticipantAgent("agent-id", Map.of("vc", List.of(vc)), Map.of());

        var result = mapper.mapClaim(agent);

        assertThat(result.value()).asInstanceOf(list(Map.class))
                .singleElement()
                .satisfies(credential -> {
                    assertThat(credential).containsEntry("issuer",
                            Map.of("id", "https://example.edu/issuers/14", "name", "Example University"));
                });
    }

    @Test
    void mapClaim_shouldMapPersistedCredentials_likeTheOriginalOnes() {
        var vc = VerifiableCredential.Builder.newInstance()
                .id("credential-1")
                .types(List.of("VerifiableCredential", "MembershipCredential"))
                .issuer(new Issuer("did:web:issuer", Map.of("name", "Issuer")))
                .issuanceDate(Instant.parse("2026-01-01T00:00:00Z"))
                .expirationDate(Instant.parse("2027-01-01T00:00:00Z"))
                .credentialSubject(CredentialSubject.Builder.newInstance().id("did:web:subject").claim("status", "active").build())
                .build();
        Map<String, Object> claims = Map.of("vc", List.of(vc));

        // claims are serialized as JSON when persisted, e.g. in a SQL store, and read back as plain maps
        var objectMapper = new JacksonTypeManager().getMapper();
        Map<String, Object> persistedClaims = objectMapper.readValue(objectMapper.writeValueAsString(claims), new TypeReference<>() { });

        var expected = mapper.mapClaim(new ParticipantAgent("agent-id", claims, Map.of()));
        var result = mapper.mapClaim(new ParticipantAgent("agent-id", persistedClaims, Map.of()));

        assertThat(result.value()).isEqualTo(expected.value());
    }

    @Test
    void mapClaim_shouldMapPersistedCredential_withPlainIssuerAndTimestamps() {
        Map<String, Object> credential = Map.of(
                "id", "credential-1",
                "type", List.of("VerifiableCredential"),
                "issuer", "did:web:issuer",
                "issuanceDate", 1767225600,
                "credentialSubject", List.of(Map.of("status", "active")));
        var agent = new ParticipantAgent("agent-id", Map.of("vc", List.of(credential)), Map.of());

        var result = mapper.mapClaim(agent);

        assertThat(result.value()).asInstanceOf(list(Map.class))
                .singleElement()
                .satisfies(mapped -> {
                    assertThat(mapped).containsEntry("issuer", Map.of("id", "did:web:issuer"));
                    assertThat(mapped).containsEntry("issuanceDate", "2026-01-01T00:00:00Z");
                    assertThat(mapped).doesNotContainKey("expirationDate");
                    assertThat(mapped).containsEntry("@context", List.of());
                });
    }

    @Test
    void mapClaim_vcNotFound() {
        var participantAgent = new ParticipantAgent("agent-id", Map.of(), Map.of());
        var result = mapper.mapClaim(participantAgent);

        assertThat(result.name()).isEqualTo(VC_CLAIM);
        assertThat(result.value()).isNull();
    }

    @SuppressWarnings("unchecked")
    private List<VerifiableCredential> credentials() {
        var vc = VerifiableCredential.Builder.newInstance()
                .contexts(List.of("https://www.w3.org/2018/credentials/v1", "https://www.w3.org/2018/credentials/examples/v1"))
                .id("http://example.edu/credentials/3732")
                .types(List.of("VerifiableCredential", "AlumniCredential"))
                .issuer(new Issuer("https://example.edu/issuers/14", Map.of()))
                .issuanceDate(Instant.now())
                .expirationDate(Instant.now().plusSeconds(3600))
                .credentialSubject(CredentialSubject.Builder.newInstance()
                        .id("did:web:subject")
                        .claim("alumniOf", "Example University")
                        .claim("degree", Map.of(
                                "type", "BachelorDegree",
                                "name", "Bachelor of Science and Arts"
                        ))
                        .build())
                .build();
        return List.of(vc);
    }
}
