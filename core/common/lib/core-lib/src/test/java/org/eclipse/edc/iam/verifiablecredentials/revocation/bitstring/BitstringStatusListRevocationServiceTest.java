/*
 *  Copyright (c) 2024 Bayerische Motoren Werke Aktiengesellschaft (BMW AG)
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Bayerische Motoren Werke Aktiengesellschaft (BMW AG) - initial API and implementation
 *
 */

package org.eclipse.edc.iam.verifiablecredentials.revocation.bitstring;

import com.github.tomakehurst.wiremock.http.Fault;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import com.nimbusds.jose.shaded.gson.internal.LinkedTreeMap;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import dev.failsafe.RetryPolicy;
import okhttp3.OkHttpClient;
import org.eclipse.edc.http.client.EdcHttpClientImpl;
import org.eclipse.edc.iam.did.spi.resolution.DidPublicKeyResolver;
import org.eclipse.edc.iam.verifiablecredentials.TestData;
import org.eclipse.edc.iam.verifiablecredentials.spi.TestFunctions;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.CredentialStatus;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.revocation.BitString;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.revocation.bitstringstatuslist.BitstringStatusListStatus;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.revocation.bitstringstatuslist.StatusMessage;
import org.eclipse.edc.json.JacksonTypeManager;
import org.eclipse.edc.keys.spi.PublicKeyResolver;
import org.eclipse.edc.spi.iam.ClaimToken;
import org.eclipse.edc.spi.result.Result;
import org.eclipse.edc.token.TokenValidationServiceImpl;
import org.eclipse.edc.token.spi.TokenValidationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.ok;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static com.github.tomakehurst.wiremock.stubbing.Scenario.STARTED;
import static java.util.Collections.singleton;
import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.edc.iam.did.spi.document.VerificationRelationship.ASSERTION_METHOD;
import static org.eclipse.edc.iam.verifiablecredentials.TestData.BitstringStatusList.BITSTRING_STATUS_LIST_CREDENTIAL_ARRAY_SUBJECT_TEMPLATE;
import static org.eclipse.edc.iam.verifiablecredentials.TestData.BitstringStatusList.BITSTRING_STATUS_LIST_CREDENTIAL_PURPOSE_TEMPLATE;
import static org.eclipse.edc.iam.verifiablecredentials.spi.model.revocation.bitstringstatuslist.BitstringStatusListCredential.BITSTRING_STATUSLIST_CREDENTIAL;
import static org.eclipse.edc.iam.verifiablecredentials.spi.model.revocation.bitstringstatuslist.BitstringStatusListStatus.STATUS_LIST_CREDENTIAL;
import static org.eclipse.edc.iam.verifiablecredentials.spi.model.revocation.bitstringstatuslist.BitstringStatusListStatus.STATUS_LIST_INDEX;
import static org.eclipse.edc.iam.verifiablecredentials.spi.model.revocation.bitstringstatuslist.BitstringStatusListStatus.STATUS_LIST_MESSAGES;
import static org.eclipse.edc.iam.verifiablecredentials.spi.model.revocation.bitstringstatuslist.BitstringStatusListStatus.STATUS_LIST_PURPOSE;
import static org.eclipse.edc.iam.verifiablecredentials.spi.model.revocation.bitstringstatuslist.BitstringStatusListStatus.STATUS_LIST_SIZE;
import static org.eclipse.edc.junit.assertions.AbstractResultAssert.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BitstringStatusListRevocationServiceTest {

    private static final int REVOKED_INDEX = 10;
    private static final int NOT_REVOKED_INDEX = 15;
    private static final List<StatusMessage> TWO_BIT_MESSAGES = List.of(
            new StatusMessage("0x2", "suspended"), new StatusMessage("0x0", "accepted"),
            new StatusMessage("0x3", "rejected"), new StatusMessage("0x1", "pending"));
    private static final List<StatusMessage> THREE_BIT_MESSAGES = List.of(
            new StatusMessage("0x0", "zero"), new StatusMessage("0x1", "one"),
            new StatusMessage("0x2", "two"), new StatusMessage("0x3", "three"),
            new StatusMessage("0x4", "four"), new StatusMessage("0x5", "five"),
            new StatusMessage("0x6", "six"), new StatusMessage("0x7", "seven"));

    @RegisterExtension
    static WireMockExtension server = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    private final ObjectMapper mapper = new JacksonTypeManager().getMapper();
    private final TokenValidationService tokenValidationService = mock(TokenValidationService.class);
    private final DidPublicKeyResolver didPublicKeyResolver = mock(DidPublicKeyResolver.class);

    private final BitstringStatusListRevocationService revocationService = new BitstringStatusListRevocationService(mapper,
            5 * 60 * 1000, singleton("application/json"), new EdcHttpClientImpl(new OkHttpClient(), RetryPolicy.ofDefaults(), mock()),
            tokenValidationService, didPublicKeyResolver);

    @BeforeEach
    void setUp() {
    }

    private String generateBitstring() {
        return generateBitstring(0, 0);
    }

    private String generateBitstring(int index, long value) {
        return generateBitstring(16 * 1024 * 8, index, value);
    }

    private String generateBitstring(int size, int index, long value) {
        return value == 0 ? bitstringWithSetBits(size) : bitstringWithSetBits(size, index);
    }

    private String bitstringWithSetBits(int size, int... indices) {
        var bitstring = BitString.Builder.newInstance().size(size).build();
        for (var index : indices) {
            bitstring.set(index, true);
        }

        return BitString.Writer.newInstance().encoder(Base64.getUrlEncoder().withoutPadding()).writeMultibase(bitstring).getContent();
    }

    @Nested
    public class CheckValidity {
        @Test
        void checkValidity_compactKeys_multiBitWithoutStatusMessage_shouldFail() {
            // JWT credentials carry the properties with their compact names
            var credential = new CredentialStatus("test-id", BITSTRING_STATUSLIST_CREDENTIAL,
                    Map.of("statusPurpose", "revocation",
                            "statusListIndex", REVOKED_INDEX,
                            "statusSize", 2,
                            "statusListCredential", "http://localhost:%d/credentials/status/3".formatted(server.getPort())));

            var result = revocationService.checkValidity(credential);

            assertThat(result).isFailed().detail().contains("statusMessage must be present");
            server.verify(0, getRequestedFor(anyUrl()));
        }

        @Test
        void checkValidity_twoBitRevocation() {
            var bits = bitstringWithSetBits(2 * BitstringStatusListRevocationService.DEFAULT_MINIMUM_NUMBER_OF_ENTRIES, 2);
            var body = BITSTRING_STATUS_LIST_CREDENTIAL_PURPOSE_TEMPLATE.formatted("revocation", bits);
            server.stubFor(get("/credentials/status/3").willReturn(ok(body)));

            assertThat(revocationService.checkValidity(statusListEntry("revocation", 0, 2, TWO_BIT_MESSAGES))).isSucceeded();
            assertThat(revocationService.checkValidity(statusListEntry("revocation", 1, 2, TWO_BIT_MESSAGES))).isFailed()
                    .detail().contains("Credential status is 'revocation'");
        }

        @Test
        void checkValidity_threeBitEntries_ignoreIncompleteTrailingBits() {
            var service = new BitstringStatusListRevocationService(mapper, 5 * 60 * 1000, singleton("application/json"),
                    new EdcHttpClientImpl(new OkHttpClient(), RetryPolicy.ofDefaults(), mock()), tokenValidationService, didPublicKeyResolver, 5);
            var body = BITSTRING_STATUS_LIST_CREDENTIAL_PURPOSE_TEMPLATE.formatted("revocation", bitstringWithSetBits(16, 15));
            server.stubFor(get("/credentials/status/3").willReturn(ok(body)));

            assertThat(service.checkValidity(statusListEntry("revocation", 4, 3, THREE_BIT_MESSAGES))).isSucceeded();
            assertThat(service.checkValidity(statusListEntry("revocation", 5, 3, THREE_BIT_MESSAGES))).isFailed()
                    .detail().contains("outside the status list (size 5)");
            // Multiplying this index by three before checking bounds would wrap the offset to 2.
            assertThat(service.checkValidity(statusListEntry("revocation", 1_431_655_766, 3, THREE_BIT_MESSAGES))).isFailed()
                    .detail().contains("outside the status list");
        }

        @Test
        void checkValidity_invalidStatusListIndex_shouldFail() {
            var credential = new CredentialStatus("test-id", BITSTRING_STATUSLIST_CREDENTIAL,
                    Map.of(STATUS_LIST_PURPOSE, "revocation",
                            STATUS_LIST_INDEX, "not-a-number",
                            STATUS_LIST_SIZE, 1,
                            STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort())));

            var result = revocationService.checkValidity(credential);

            assertThat(result).isFailed().detail().startsWith("Invalid credentialStatus");
            assertThat(result.isRetryable()).isFalse();
            server.verify(0, getRequestedFor(anyUrl()));
        }

        @Test
        void checkValidity_statusListIndexOutsideList_shouldFail() {
            var bitstringCredential = TestData.BitstringStatusList.BITSTRING_STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_TEMPLATE.formatted(generateBitstring());
            server.stubFor(get("/credentials/status/3").willReturn(ok(bitstringCredential)));

            var result = revocationService.checkValidity(statusListEntry(16 * 1024 * 8));

            assertThat(result).isFailed().detail().contains("outside the status list");
            assertThat(result.isRetryable()).isFalse();
        }

        @Test
        void checkValidity_statusListShorterThanMinimum_shouldFail() {
            var bitstringCredential = TestData.BitstringStatusList.BITSTRING_STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_TEMPLATE
                    .formatted(generateBitstring(16 * 1024, 0, 0));
            server.stubFor(get("/credentials/status/3").willReturn(ok(bitstringCredential)));

            var result = revocationService.checkValidity(statusListEntry(0));

            assertThat(result).isFailed().detail().isEqualTo("The status list has 16384 entries, fewer than the minimum of 131072");
            assertThat(result.isRetryable()).isFalse();
        }

        @Test
        void checkValidity_statusListWithMinimumLength_shouldSucceed() {
            var bitstringCredential = TestData.BitstringStatusList.BITSTRING_STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_TEMPLATE
                    .formatted(generateBitstring(BitstringStatusListRevocationService.DEFAULT_MINIMUM_NUMBER_OF_ENTRIES, 0, 0));
            server.stubFor(get("/credentials/status/3").willReturn(ok(bitstringCredential)));

            assertThat(revocationService.checkValidity(statusListEntry(0))).isSucceeded();
        }

        @Test
        void checkValidity_statusListShorterThanDefault_withLowerMinimum_shouldSucceed() {
            var service = new BitstringStatusListRevocationService(mapper, 5 * 60 * 1000, singleton("application/json"),
                    new EdcHttpClientImpl(new OkHttpClient(), RetryPolicy.ofDefaults(), mock()), tokenValidationService, didPublicKeyResolver, 16 * 1024);
            var bitstringCredential = TestData.BitstringStatusList.BITSTRING_STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_TEMPLATE
                    .formatted(generateBitstring(16 * 1024, 0, 0));
            server.stubFor(get("/credentials/status/3").willReturn(ok(bitstringCredential)));

            assertThat(service.checkValidity(statusListEntry(0))).isSucceeded();
        }

        @Test
        void checkValidity_revoked_notCached() {
            var bitstring = generateBitstring(REVOKED_INDEX, (byte) 0x2);
            var bitstringCredential = TestData.BitstringStatusList.BITSTRING_STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_TEMPLATE.formatted(bitstring);

            server.stubFor(get("/credentials/status/3").willReturn(ok(bitstringCredential)));

            var credential = new CredentialStatus("test-id", BITSTRING_STATUSLIST_CREDENTIAL,
                    Map.of(STATUS_LIST_PURPOSE, "revocation",
                            STATUS_LIST_INDEX, REVOKED_INDEX,
                            STATUS_LIST_SIZE, 1,
                            STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort())));
            var result = revocationService.checkValidity(credential);
            // a definite outcome, retrying would not change it
            assertThat(result.isRetryable()).isFalse();
            assertThat(result).isFailed()
                    .detail().isEqualTo("Credential status is 'revocation', status at index 10 is '1'");
        }

        @Test
        void checkValidity_revoked_whenCached() {
            var bitstring = generateBitstring(REVOKED_INDEX, 1);
            var bitstringCredential = TestData.BitstringStatusList.BITSTRING_STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_TEMPLATE.formatted(bitstring);

            server.stubFor(get("/credentials/status/3").willReturn(ok(bitstringCredential)));


            var credential = new CredentialStatus("test-id", BITSTRING_STATUSLIST_CREDENTIAL,
                    Map.of(STATUS_LIST_PURPOSE, "revocation",
                            STATUS_LIST_INDEX, REVOKED_INDEX,
                            STATUS_LIST_SIZE, 1,
                            STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort())));
            assertThat(revocationService.checkValidity(credential)).isFailed()
                    .detail().isEqualTo("Credential status is 'revocation', status at index 10 is '1'");
            server.verify(getRequestedFor(urlEqualTo("/credentials/status/3")));
        }

        @Test
        void checkValidity_notRevoked_notCached() {
            var bitstring = generateBitstring();
            var bitstringCredential = TestData.BitstringStatusList.BITSTRING_STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_TEMPLATE.formatted(bitstring);
            server.stubFor(get("/credentials/status/3").willReturn(ok(bitstringCredential)));

            var credential = new CredentialStatus("test-id", BITSTRING_STATUSLIST_CREDENTIAL,
                    Map.of(STATUS_LIST_PURPOSE, "revocation",
                            STATUS_LIST_INDEX, NOT_REVOKED_INDEX,
                            STATUS_LIST_SIZE, 1,
                            STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort())));
            assertThat(revocationService.checkValidity(credential)).isSucceeded();
        }

        @Test
        void checkValidity_notRevoked_whenCached() {
            var bitstring = generateBitstring();
            var bitstringCredential = TestData.BitstringStatusList.BITSTRING_STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_TEMPLATE.formatted(bitstring);
            server.stubFor(get("/credentials/status/3").willReturn(ok(bitstringCredential)));

            var credential = new CredentialStatus("test-id", BITSTRING_STATUSLIST_CREDENTIAL,
                    Map.of(STATUS_LIST_PURPOSE, "revocation",
                            STATUS_LIST_INDEX, NOT_REVOKED_INDEX,
                            STATUS_LIST_SIZE, 1,
                            STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort())));
            assertThat(revocationService.checkValidity(credential)).isSucceeded();
            server.verify(getRequestedFor(urlEqualTo("/credentials/status/3")));
        }

        @Test
        void checkValidity_credentialPurposeMismatch_notCached() {
            var bitstring = generateBitstring();
            var bitstringCredential = TestData.BitstringStatusList.BITSTRING_STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_TEMPLATE.formatted(bitstring);
            server.stubFor(get("/credentials/status/3").willReturn(ok(bitstringCredential)));

            var credential = new CredentialStatus("test-id", BITSTRING_STATUSLIST_CREDENTIAL,
                    Map.of(STATUS_LIST_PURPOSE, "suspension",
                            STATUS_LIST_INDEX, NOT_REVOKED_INDEX,
                            STATUS_LIST_SIZE, 1,
                            STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort())));
            assertThat(revocationService.checkValidity(credential)).isFailed()
                    .detail().startsWith("Credential's statusPurpose value must match the statusPurpose of the Bitstring Credential:");
        }

        @Test
        void checkValidity_whenSubjectIsArray_notRevoked() {
            var bitstring = generateBitstring();
            var testData = BITSTRING_STATUS_LIST_CREDENTIAL_ARRAY_SUBJECT_TEMPLATE.formatted(bitstring);
            server.stubFor(get("/credentials/status/3").willReturn(ok(testData)));


            var credential = new CredentialStatus("test-id", BITSTRING_STATUSLIST_CREDENTIAL,
                    Map.of(STATUS_LIST_PURPOSE, "revocation",
                            STATUS_LIST_INDEX, NOT_REVOKED_INDEX,
                            STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort())));
            assertThat(revocationService.checkValidity(credential)).isSucceeded();
        }

        @Test
        void checkValidity_whenSubjectIsArray_revoked() {
            var bitstring = generateBitstring(REVOKED_INDEX, 1);
            var testData = BITSTRING_STATUS_LIST_CREDENTIAL_ARRAY_SUBJECT_TEMPLATE.formatted(bitstring);
            server.stubFor(get("/credentials/status/3").willReturn(ok(testData)));

            var credential = new CredentialStatus("test-id", BITSTRING_STATUSLIST_CREDENTIAL,
                    Map.of(STATUS_LIST_PURPOSE, "revocation",
                            STATUS_LIST_INDEX, REVOKED_INDEX,
                            STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort())));
            assertThat(revocationService.checkValidity(credential)).isFailed()
                    .detail().isEqualTo("Credential status is 'revocation', status at index 10 is '1'");
        }

        @Test
        void checkValidity_wrongContentType_expect415() {
            server.stubFor(get("/credentials/status/3").willReturn(aResponse().withStatus(415)));
            var credential = new CredentialStatus("test-id", BITSTRING_STATUSLIST_CREDENTIAL,
                    Map.of(STATUS_LIST_PURPOSE, "revocation",
                            STATUS_LIST_INDEX, REVOKED_INDEX,
                            STATUS_LIST_SIZE, 1,
                            STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort())));
            var result = revocationService.checkValidity(credential);
            // a definite outcome, retrying would not change it
            assertThat(result.isRetryable()).isFalse();
            assertThat(result).isFailed()
                    .detail()
                    .matches("Failed to download status list credential .* 415 Unsupported Media Type");
            // a client error is not retried
            server.verify(1, getRequestedFor(urlEqualTo("/credentials/status/3")));
        }

        @Test
        void checkValidity_serverErrorThenSuccess_shouldRetry() {
            var bitstring = generateBitstring();
            var bitstringCredential = TestData.BitstringStatusList.BITSTRING_STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_TEMPLATE.formatted(bitstring);
            // the status list service is briefly unavailable, e.g. because it restarts
            server.stubFor(get("/credentials/status/3").inScenario("restart")
                    .whenScenarioStateIs(STARTED)
                    .willReturn(aResponse().withStatus(503))
                    .willSetStateTo("available"));
            server.stubFor(get("/credentials/status/3").inScenario("restart")
                    .whenScenarioStateIs("available")
                    .willReturn(ok(bitstringCredential)));

            var credential = new CredentialStatus("test-id", BITSTRING_STATUSLIST_CREDENTIAL,
                    Map.of(STATUS_LIST_PURPOSE, "revocation",
                            STATUS_LIST_INDEX, NOT_REVOKED_INDEX,
                            STATUS_LIST_SIZE, 1,
                            STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort())));
            assertThat(revocationService.checkValidity(credential)).isSucceeded();
            server.verify(2, getRequestedFor(urlEqualTo("/credentials/status/3")));
        }

        @ParameterizedTest
        @ValueSource(ints = { 500, 502, 503, 504 })
        void checkValidity_serverErrorPersists_shouldFailAfterRetries(int status) {
            server.stubFor(get("/credentials/status/3").willReturn(aResponse().withStatus(status)));

            var credential = new CredentialStatus("test-id", BITSTRING_STATUSLIST_CREDENTIAL,
                    Map.of(STATUS_LIST_PURPOSE, "revocation",
                            STATUS_LIST_INDEX, NOT_REVOKED_INDEX,
                            STATUS_LIST_SIZE, 1,
                            STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort())));
            var result = revocationService.checkValidity(credential);
            // the status list could not be obtained now, a later check may succeed
            assertThat(result.isRetryable()).isTrue();
            assertThat(result).isFailed()
                    .detail()
                    .matches("Failed to download status list credential from .*: " + status);
            // the initial attempt, plus the two retries of the default retry policy
            server.verify(3, getRequestedFor(urlEqualTo("/credentials/status/3")));
        }

        @ParameterizedTest
        @ValueSource(ints = { 400, 401, 403, 404 })
        void checkValidity_clientError_shouldFailWithoutRetry(int status) {
            server.stubFor(get("/credentials/status/3").willReturn(aResponse().withStatus(status)));

            var credential = new CredentialStatus("test-id", BITSTRING_STATUSLIST_CREDENTIAL,
                    Map.of(STATUS_LIST_PURPOSE, "revocation",
                            STATUS_LIST_INDEX, NOT_REVOKED_INDEX,
                            STATUS_LIST_SIZE, 1,
                            STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort())));
            var result = revocationService.checkValidity(credential);
            // a definite outcome, retrying would not change it
            assertThat(result.isRetryable()).isFalse();
            assertThat(result).isFailed()
                    .detail()
                    .matches("Failed to download status list credential from .*: " + status + " .*");
            server.verify(1, getRequestedFor(urlEqualTo("/credentials/status/3")));
        }

        @Test
        void checkValidity_connectionFailurePersists_shouldFailAfterRetries() {
            server.stubFor(get("/credentials/status/3").willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));

            var credential = new CredentialStatus("test-id", BITSTRING_STATUSLIST_CREDENTIAL,
                    Map.of(STATUS_LIST_PURPOSE, "revocation",
                            STATUS_LIST_INDEX, NOT_REVOKED_INDEX,
                            STATUS_LIST_SIZE, 1,
                            STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort())));
            var result = revocationService.checkValidity(credential);
            // the status list could not be obtained now, a later check may succeed
            assertThat(result.isRetryable()).isTrue();
            assertThat(result).isFailed()
                    .detail()
                    .startsWith("Failed to download status list credential");
        }

        @Test
        void checkValidity_responseIsNoStatusListCredential_shouldFail() {
            // e.g. a proxy in front of the status list service answers with an HTML page
            server.stubFor(get("/credentials/status/3").willReturn(ok("<html>not a credential</html>")));

            var credential = new CredentialStatus("test-id", BITSTRING_STATUSLIST_CREDENTIAL,
                    Map.of(STATUS_LIST_PURPOSE, "revocation",
                            STATUS_LIST_INDEX, NOT_REVOKED_INDEX,
                            STATUS_LIST_SIZE, 1,
                            STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort())));
            var result = revocationService.checkValidity(credential);
            // a definite outcome, retrying would not change it
            assertThat(result.isRetryable()).isFalse();
            assertThat(result).isFailed()
                    .detail()
                    .startsWith("Failed to read status list credential from http://localhost:%d/credentials/status/3".formatted(server.getPort()));
            server.verify(1, getRequestedFor(urlEqualTo("/credentials/status/3")));
        }

        @Test
        void checkValidity_malformedCredential_shouldFail() {
            var bitstringCredential = TestData.BitstringStatusList.BITSTRING_STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_TEMPLATE.formatted(generateBitstring())
                    .replace("\"validFrom\": \"2021-04-05T14:27:40Z\"", "\"validFrom\": \"not a date\"");
            server.stubFor(get("/credentials/status/3").willReturn(ok(bitstringCredential)));

            var result = revocationService.checkValidity(statusListEntry(NOT_REVOKED_INDEX));
            // a definite outcome, retrying would not change it
            assertThat(result.isRetryable()).isFalse();
            assertThat(result).isFailed()
                    .detail()
                    .startsWith("Failed to read status list credential from http://localhost:%d/credentials/status/3".formatted(server.getPort()));
        }

        @ParameterizedTest
        @ValueSource(strings = { "{}", "null" })
        void checkValidity_responseContainsNoCredential_shouldFail(String body) {
            server.stubFor(get("/credentials/status/3").willReturn(ok(body)));

            var result = revocationService.checkValidity(statusListEntry(NOT_REVOKED_INDEX));
            // a definite outcome, retrying would not change it
            assertThat(result.isRetryable()).isFalse();
            assertThat(result).isFailed()
                    .detail()
                    .isEqualTo("Failed to read status list credential from http://localhost:%d/credentials/status/3: it contains no credentialSubject".formatted(server.getPort()));
        }

        @Test
        void checkValidity_encodedListMissing_shouldFail() {
            var bitstringCredential = TestData.BitstringStatusList.BITSTRING_STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_TEMPLATE
                    .replace("\"encodedList\": \"%s\"", "\"ttl\": 300000");
            server.stubFor(get("/credentials/status/3").willReturn(ok(bitstringCredential)));

            assertThat(revocationService.checkValidity(statusListEntry(NOT_REVOKED_INDEX))).isFailed()
                    .detail().isEqualTo("The encoded list is missing.");
        }
    }

    @Nested
    public class GetStatusPurpose {

        @Test
        void getStatusPurpose_responseIsNoStatusListCredential_shouldFail() {
            server.stubFor(get("/credentials/status/3").willReturn(ok("<html>not a credential</html>")));

            var credential = TestFunctions.createCredentialBuilder()
                    .credentialStatus(new CredentialStatus("test-id", BitstringStatusListStatus.TYPE,
                            Map.of(STATUS_LIST_PURPOSE, "revocation",
                                    STATUS_LIST_INDEX, NOT_REVOKED_INDEX,
                                    STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort()))))
                    .build();
            assertThat(revocationService.getStatusPurpose(credential)).isFailed()
                    .detail()
                    .startsWith("Failed to read status list credential");
        }

        @Test
        void getStatusPurpose_invalidStatusListIndex_shouldFail() {
            var credential = TestFunctions.createCredentialBuilder()
                    .credentialStatus(new CredentialStatus("test-id", BitstringStatusListStatus.TYPE,
                            Map.of(STATUS_LIST_PURPOSE, "revocation",
                                    STATUS_LIST_INDEX, "not-a-number",
                                    STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort()))))
                    .build();

            assertThat(revocationService.getStatusPurpose(credential)).isFailed()
                    .detail().startsWith("Invalid credentialStatus");
        }

        @Test
        void getStatusPurpose_statusListIndexOutsideList_shouldFail() {
            var body = BITSTRING_STATUS_LIST_CREDENTIAL_PURPOSE_TEMPLATE.formatted("revocation", generateBitstring());
            server.stubFor(get("/credentials/status/3").willReturn(ok(body)));

            var credential = TestFunctions.createCredentialBuilder()
                    .credentialStatus(statusListEntry(-1))
                    .build();

            assertThat(revocationService.getStatusPurpose(credential)).isFailed()
                    .detail().contains("outside the status list");
        }

        @Test
        void getStatusPurpose_statusListShorterThanMinimum_shouldFail() {
            var body = BITSTRING_STATUS_LIST_CREDENTIAL_PURPOSE_TEMPLATE.formatted("revocation", generateBitstring(16 * 1024, 0, 0));
            server.stubFor(get("/credentials/status/3").willReturn(ok(body)));

            var credential = TestFunctions.createCredentialBuilder()
                    .credentialStatus(statusListEntry(0))
                    .build();

            assertThat(revocationService.getStatusPurpose(credential)).isFailed()
                    .detail().contains("fewer than the minimum");
        }

        @Test
        void getStatusPurpose_singleStatusSet() {

            var body = BITSTRING_STATUS_LIST_CREDENTIAL_PURPOSE_TEMPLATE.formatted("revocation", generateBitstring(REVOKED_INDEX, 1));
            server.stubFor(get("/credentials/status/3").willReturn(ok(body)));

            var credential = TestFunctions.createCredentialBuilder()
                    .credentialStatus(new CredentialStatus("test-id", BitstringStatusListStatus.TYPE,
                            Map.of(STATUS_LIST_PURPOSE, "revocation",
                                    STATUS_LIST_INDEX, REVOKED_INDEX,
                                    STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort()))))
                    .build();
            assertThat(revocationService.getStatusPurpose(credential)).isSucceeded()
                    .isEqualTo("revocation");
        }

        @Test
        void getStatusPurpose_multiBitWithoutStatusMessage_shouldFail() {
            var credential = TestFunctions.createCredentialBuilder()
                    .credentialStatus(new CredentialStatus("test-id", BitstringStatusListStatus.TYPE,
                            Map.of("statusPurpose", "revocation",
                                    "statusListIndex", NOT_REVOKED_INDEX,
                                    "statusSize", 2,
                                    "statusListCredential", "http://localhost:%d/credentials/status/3".formatted(server.getPort()))))
                    .build();

            assertThat(revocationService.getStatusPurpose(credential)).isFailed()
                    .detail().contains("statusMessage must be present");
            server.verify(0, getRequestedFor(anyUrl()));
        }

        @ParameterizedTest
        @CsvSource({ "0, accepted", "1, pending", "2, suspended", "3, rejected" })
        void getStatusPurpose_twoBitMessage_matchesByCode(int index, String expected) {
            // The first four entries are 00, 01, 10, 11.
            var bits = bitstringWithSetBits(2 * BitstringStatusListRevocationService.DEFAULT_MINIMUM_NUMBER_OF_ENTRIES, 3, 4, 6, 7);
            var body = BITSTRING_STATUS_LIST_CREDENTIAL_PURPOSE_TEMPLATE.formatted("message", bits);
            server.stubFor(get("/credentials/status/3").willReturn(ok(body)));
            var credential = TestFunctions.createCredentialBuilder()
                    .credentialStatus(statusListEntry("message", index, 2, TWO_BIT_MESSAGES))
                    .build();

            assertThat(revocationService.getStatusPurpose(credential)).isSucceeded().isEqualTo(expected);
        }

        @Test
        void getStatusPurpose_threeBitMessage_spansBytes() {
            var bits = bitstringWithSetBits(3 * BitstringStatusListRevocationService.DEFAULT_MINIMUM_NUMBER_OF_ENTRIES, 6, 7);
            var body = BITSTRING_STATUS_LIST_CREDENTIAL_PURPOSE_TEMPLATE.formatted("message", bits);
            server.stubFor(get("/credentials/status/3").willReturn(ok(body)));
            var credential = TestFunctions.createCredentialBuilder()
                    .credentialStatus(statusListEntry("message", 2, 3, THREE_BIT_MESSAGES))
                    .build();

            assertThat(revocationService.getStatusPurpose(credential)).isSucceeded().isEqualTo("six");
        }

        @Test
        void getStatusPurpose_singleStatusSet_message_compactKeys() {
            var body = BITSTRING_STATUS_LIST_CREDENTIAL_PURPOSE_TEMPLATE.formatted("message", generateBitstring(REVOKED_INDEX, 1));
            server.stubFor(get("/credentials/status/3").willReturn(ok(body)));

            // JWT credentials carry the properties with their compact names, and the status messages as JSON objects
            var credential = TestFunctions.createCredentialBuilder()
                    .credentialStatus(new CredentialStatus("test-id", BitstringStatusListStatus.TYPE,
                            Map.of("statusPurpose", "message",
                                    "statusListIndex", REVOKED_INDEX,
                                    "statusSize", 1,
                                    "statusMessage", List.of(Map.of("status", "0x0", "message", "accepted"), Map.of("status", "0x1", "message", "rejected")),
                                    "statusListCredential", "http://localhost:%d/credentials/status/3".formatted(server.getPort()))))
                    .build();

            assertThat(revocationService.getStatusPurpose(credential)).isSucceeded()
                    .isEqualTo("rejected");
        }

        @Test
        void getStatusPurpose_singleStatusSet_message() {
            var body = BITSTRING_STATUS_LIST_CREDENTIAL_PURPOSE_TEMPLATE.formatted("message", generateBitstring(REVOKED_INDEX, 1));
            server.stubFor(get("/credentials/status/3").willReturn(ok(body)));

            var credential = TestFunctions.createCredentialBuilder()
                    .credentialStatus(new CredentialStatus("test-id", BitstringStatusListStatus.TYPE,
                            Map.of(STATUS_LIST_PURPOSE, "message",
                                    STATUS_LIST_INDEX, REVOKED_INDEX,
                                    STATUS_LIST_SIZE, 1,
                                    STATUS_LIST_MESSAGES, List.of(new StatusMessage("0x0", "accepted"), new StatusMessage("0x1", "rejected")),
                                    STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort()))))
                    .build();
            assertThat(revocationService.getStatusPurpose(credential)).isSucceeded()
                    .isEqualTo("rejected");
        }

        @Test
        void getStatusPurpose_singleStatusNotSet_message() {
            var body = BITSTRING_STATUS_LIST_CREDENTIAL_PURPOSE_TEMPLATE.formatted("message", generateBitstring());
            server.stubFor(get("/credentials/status/3").willReturn(ok(body)));

            var credential = TestFunctions.createCredentialBuilder()
                    .credentialStatus(new CredentialStatus("test-id", BitstringStatusListStatus.TYPE,
                            Map.of(STATUS_LIST_PURPOSE, "message",
                                    STATUS_LIST_INDEX, 69,
                                    STATUS_LIST_SIZE, 1,
                                    STATUS_LIST_MESSAGES, List.of(new StatusMessage("0x0", "accepted"), new StatusMessage("0x1", "rejected")),
                                    STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort()))))
                    .build();
            assertThat(revocationService.getStatusPurpose(credential)).isSucceeded()
                    .isEqualTo("accepted");
        }


        @Test
        void getStatusPurpose_singleStatus_notSet() {
            var body = BITSTRING_STATUS_LIST_CREDENTIAL_PURPOSE_TEMPLATE.formatted("revocation", generateBitstring(REVOKED_INDEX, 1));
            server.stubFor(get("/credentials/status/3").willReturn(ok(body)));

            var credential = TestFunctions.createCredentialBuilder()
                    .credentialStatus(new CredentialStatus("test-id", BitstringStatusListStatus.TYPE,
                            Map.of(STATUS_LIST_PURPOSE, "revocation",
                                    STATUS_LIST_INDEX, NOT_REVOKED_INDEX,
                                    STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort()))))
                    .build();
            assertThat(revocationService.getStatusPurpose(credential)).isSucceeded()
                    .isNull();
        }

        @Test
        void getStatusPurpose_multipleStatus_onlyOneSet() {

            var first = BITSTRING_STATUS_LIST_CREDENTIAL_PURPOSE_TEMPLATE.formatted("revocation", generateBitstring(REVOKED_INDEX, 1));
            var second = BITSTRING_STATUS_LIST_CREDENTIAL_PURPOSE_TEMPLATE.formatted("suspension", generateBitstring());

            server.stubFor(get("/credentials/status/3").willReturn(ok(first)));
            server.stubFor(get("/credentials/status/4").willReturn(ok(second)));

            var credential = TestFunctions.createCredentialBuilder()
                    .credentialStatus(new CredentialStatus("test-id", BitstringStatusListStatus.TYPE,
                            Map.of(STATUS_LIST_PURPOSE, "revocation",
                                    STATUS_LIST_INDEX, REVOKED_INDEX,
                                    STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort()))))
                    .credentialStatus(new CredentialStatus("test-id", BitstringStatusListStatus.TYPE,
                            Map.of(STATUS_LIST_PURPOSE, "suspension",
                                    STATUS_LIST_INDEX, NOT_REVOKED_INDEX,
                                    STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/4".formatted(server.getPort()))))
                    .build();
            assertThat(revocationService.getStatusPurpose(credential)).isSucceeded()
                    .isEqualTo("revocation");
        }

        @Test
        void getStatusPurpose_multipleCredentialStatus() {

            var first = BITSTRING_STATUS_LIST_CREDENTIAL_PURPOSE_TEMPLATE.formatted("revocation", generateBitstring(42, 1));
            var second = BITSTRING_STATUS_LIST_CREDENTIAL_PURPOSE_TEMPLATE.formatted("suspension", generateBitstring(69, 1));

            server.stubFor(get("/credentials/status/3").willReturn(ok(first)));
            server.stubFor(get("/credentials/status/4").willReturn(ok(second)));

            var credential = TestFunctions.createCredentialBuilder()
                    .credentialStatus(new CredentialStatus("test-id", BitstringStatusListStatus.TYPE,
                            Map.of(STATUS_LIST_PURPOSE, "revocation",
                                    STATUS_LIST_INDEX, 42,
                                    STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort()))))
                    .credentialStatus(new CredentialStatus("test-id", BitstringStatusListStatus.TYPE,
                            Map.of(STATUS_LIST_PURPOSE, "suspension",
                                    STATUS_LIST_INDEX, 69,
                                    STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/4".formatted(server.getPort()))))
                    .build();
            assertThat(revocationService.getStatusPurpose(credential)).isSucceeded()
                    .isEqualTo("revocation, suspension");
        }
    }

    @Nested
    public class StatusListCredentialAsJwt {

        private final BitstringStatusListRevocationService acceptJwtService = new BitstringStatusListRevocationService(mapper, 5 * 60 * 1000,
                singleton("application/vc+jwt"), new EdcHttpClientImpl(new OkHttpClient(), RetryPolicy.ofDefaults(), mock()),
                tokenValidationService, didPublicKeyResolver);

        @Test
        void downloadStatusListCredential_asJwt_successfulTokenValidation() throws Exception {
            var jwtCredential = "eyABCDE";
            server.stubFor(get("/credentials/status/3").willReturn(ok(jwtCredential)));

            var bitstring = generateBitstring();
            var bitstringCredential = TestData.BitstringStatusList.BITSTRING_STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_TEMPLATE.formatted(bitstring);
            when(tokenValidationService.validate(eq(jwtCredential), any(PublicKeyResolver.class), any(List.class)))
                    .thenReturn(Result.success(ClaimToken.Builder.newInstance()
                            .claim("vc", mapper.readValue(bitstringCredential, LinkedTreeMap.class))
                            .build()));

            var credential = new CredentialStatus("test-id", BITSTRING_STATUSLIST_CREDENTIAL,
                    Map.of(STATUS_LIST_PURPOSE, "revocation",
                            STATUS_LIST_INDEX, NOT_REVOKED_INDEX,
                            STATUS_LIST_SIZE, 1,
                            STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort())));

            assertThat(acceptJwtService.checkValidity(credential)).isSucceeded();
            verify(tokenValidationService, times(1)).validate(eq(jwtCredential), any(PublicKeyResolver.class), any(List.class));
        }

        @Test
        void downloadStatusListCredential_asJwt_failureInTokenValidation() throws Exception {
            var jwtCredential = "eyABCDE";
            server.stubFor(get("/credentials/status/3").willReturn(ok(jwtCredential)));

            var bitstring = generateBitstring();
            var bitstringCredential = TestData.BitstringStatusList.BITSTRING_STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_TEMPLATE.formatted(bitstring);
            when(tokenValidationService.validate(eq(jwtCredential), any(PublicKeyResolver.class), any(List.class)))
                    .thenReturn(Result.failure("error validating JWT"));

            var credential = new CredentialStatus("test-id", BITSTRING_STATUSLIST_CREDENTIAL,
                    Map.of(STATUS_LIST_PURPOSE, "revocation",
                            STATUS_LIST_INDEX, NOT_REVOKED_INDEX,
                            STATUS_LIST_SIZE, 1,
                            STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort())));

            assertThat(acceptJwtService.checkValidity(credential)).isFailed();
            verify(tokenValidationService, times(1)).validate(eq(jwtCredential), any(PublicKeyResolver.class), any(List.class));
        }

        @Test
        void downloadStatusListCredential_asJwtWithoutCredential_shouldFail() {
            var jwtCredential = "eyABCDE";
            server.stubFor(get("/credentials/status/3").willReturn(ok(jwtCredential)));
            when(tokenValidationService.validate(eq(jwtCredential), any(PublicKeyResolver.class), any(List.class)))
                    .thenReturn(Result.success(ClaimToken.Builder.newInstance()
                            .claim("iss", "did:example:12345")
                            .claim("jti", "test-jti")
                            .claim("exp", Date.from(Instant.now().plus(1, ChronoUnit.HOURS)))
                            .build()));

            assertThat(acceptJwtService.checkValidity(statusListEntry(NOT_REVOKED_INDEX))).isFailed()
                    .detail().isEqualTo("Failed to read status list credential from http://localhost:%d/credentials/status/3: it contains no credentialSubject".formatted(server.getPort()));
        }
    }

    /**
     * Status list credentials, that are signed and validated for real, so that the claims have the types of a parsed JWT.
     */
    @Nested
    public class SignedStatusListCredential {

        private static final String KEY_ID = "did:example:12345#key-1";
        private final BitstringStatusListRevocationService acceptJwtService = new BitstringStatusListRevocationService(mapper, 5 * 60 * 1000,
                singleton("application/vc+jwt"), new EdcHttpClientImpl(new OkHttpClient(), RetryPolicy.ofDefaults(), mock()),
                new TokenValidationServiceImpl(), didPublicKeyResolver);
        private ECKey signingKey;

        @BeforeEach
        void setUp() throws JOSEException {
            signingKey = new ECKeyGenerator(Curve.P_256).keyID(KEY_ID).generate();
            when(didPublicKeyResolver.resolveKey(KEY_ID, ASSERTION_METHOD)).thenReturn(Result.success(signingKey.toPublicKey()));
        }

        @Test
        void checkValidity_notSignedWithAssertionKey() throws Exception {
            when(didPublicKeyResolver.resolveKey(KEY_ID)).thenReturn(Result.success(signingKey.toPublicKey()));
            when(didPublicKeyResolver.resolveKey(KEY_ID, ASSERTION_METHOD)).thenReturn(Result.failure("not an assertion key"));
            var credential = TestData.BitstringStatusList.BITSTRING_STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_TEMPLATE.formatted(generateBitstring(REVOKED_INDEX, 1));
            server.stubFor(get("/credentials/status/3").willReturn(ok(signVcdm20Jose(credential))));

            assertThat(acceptJwtService.checkValidity(statusListEntry(NOT_REVOKED_INDEX))).isFailed()
                    .detail().contains("Validation of status list credential JWT failed");
        }

        @Test
        void checkValidity_vcdm20Jose_revoked() throws Exception {
            var credential = TestData.BitstringStatusList.BITSTRING_STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_TEMPLATE.formatted(generateBitstring(REVOKED_INDEX, 1));
            server.stubFor(get("/credentials/status/3").willReturn(ok(signVcdm20Jose(credential))));

            assertThat(acceptJwtService.checkValidity(statusListEntry(REVOKED_INDEX))).isFailed()
                    .detail().isEqualTo("Credential status is 'revocation', status at index 10 is '1'");
        }

        @Test
        void checkValidity_vcdm20Jose_notRevoked() throws Exception {
            var credential = TestData.BitstringStatusList.BITSTRING_STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_TEMPLATE.formatted(generateBitstring(REVOKED_INDEX, 1));
            server.stubFor(get("/credentials/status/3").willReturn(ok(signVcdm20Jose(credential))));

            assertThat(acceptJwtService.checkValidity(statusListEntry(NOT_REVOKED_INDEX))).isSucceeded();
        }

        @Test
        void checkValidity_vcdm20Jose_subjectIsArray_revoked() throws Exception {
            var credential = BITSTRING_STATUS_LIST_CREDENTIAL_ARRAY_SUBJECT_TEMPLATE.formatted(generateBitstring(REVOKED_INDEX, 1));
            server.stubFor(get("/credentials/status/3").willReturn(ok(signVcdm20Jose(credential))));

            assertThat(acceptJwtService.checkValidity(statusListEntry(REVOKED_INDEX))).isFailed()
                    .detail().isEqualTo("Credential status is 'revocation', status at index 10 is '1'");
        }

        @Test
        void getStatusPurpose_vcdm20Jose_revoked() throws Exception {
            var credential = BITSTRING_STATUS_LIST_CREDENTIAL_PURPOSE_TEMPLATE.formatted("revocation", generateBitstring(REVOKED_INDEX, 1));
            server.stubFor(get("/credentials/status/3").willReturn(ok(signVcdm20Jose(credential))));

            var verifiableCredential = TestFunctions.createCredentialBuilder()
                    .credentialStatus(statusListEntry(REVOKED_INDEX))
                    .build();
            assertThat(acceptJwtService.getStatusPurpose(verifiableCredential)).isSucceeded()
                    .isEqualTo("revocation");
        }

        @Test
        void checkValidity_vc11Jwt_revoked() throws Exception {
            var credential = TestData.BitstringStatusList.BITSTRING_STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_TEMPLATE.formatted(generateBitstring(REVOKED_INDEX, 1));
            server.stubFor(get("/credentials/status/3").willReturn(ok(signVc11Jwt(credential))));

            assertThat(acceptJwtService.checkValidity(statusListEntry(REVOKED_INDEX))).isFailed()
                    .detail().isEqualTo("Credential status is 'revocation', status at index 10 is '1'");
        }

        @Test
        void checkValidity_withoutCredential_shouldFail() throws Exception {
            var claims = new JWTClaimsSet.Builder()
                    .issuer("did:example:12345")
                    .jwtID("test-jti")
                    .issueTime(new Date())
                    .expirationTime(Date.from(Instant.now().plus(1, ChronoUnit.HOURS)))
                    .build();
            server.stubFor(get("/credentials/status/3").willReturn(ok(sign(claims))));

            assertThat(acceptJwtService.checkValidity(statusListEntry(NOT_REVOKED_INDEX))).isFailed()
                    .detail().isEqualTo("Failed to read status list credential from http://localhost:%d/credentials/status/3: it contains no credentialSubject".formatted(server.getPort()));
        }

        @Test
        void checkValidity_malformedCredential_shouldFail() throws Exception {
            var credential = TestData.BitstringStatusList.BITSTRING_STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_TEMPLATE.formatted(generateBitstring())
                    .replace("\"validFrom\": \"2021-04-05T14:27:40Z\"", "\"validFrom\": \"not a date\"");
            server.stubFor(get("/credentials/status/3").willReturn(ok(signVcdm20Jose(credential))));

            assertThat(acceptJwtService.checkValidity(statusListEntry(NOT_REVOKED_INDEX))).isFailed()
                    .detail().startsWith("Failed to read status list credential from http://localhost:%d/credentials/status/3".formatted(server.getPort()));
        }

        /**
         * Secures the credential like VC-JOSE-COSE does: the credential is the payload, in addition to registered claims.
         */
        private String signVcdm20Jose(String credential) throws Exception {
            var claims = new JWTClaimsSet.Builder(JWTClaimsSet.parse(mapper.readValue(credential, Map.class)))
                    .issueTime(new Date())
                    .expirationTime(Date.from(Instant.now().plus(1, ChronoUnit.HOURS)))
                    .build();
            return sign(claims);
        }

        /**
         * Secures the credential like a VC 1.1 JWT: the credential is the "vc" claim.
         */
        private String signVc11Jwt(String credential) throws Exception {
            var claims = new JWTClaimsSet.Builder()
                    .issuer("did:example:12345")
                    .issueTime(new Date())
                    .expirationTime(Date.from(Instant.now().plus(1, ChronoUnit.HOURS)))
                    .claim("vc", mapper.readValue(credential, Map.class))
                    .build();
            return sign(claims);
        }

        private String sign(JWTClaimsSet claims) throws JOSEException {
            var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.ES256).keyID(KEY_ID).build(), claims);
            jwt.sign(new ECDSASigner(signingKey));
            return jwt.serialize();
        }
    }

    private CredentialStatus statusListEntry(String purpose, int index, int size, List<StatusMessage> messages) {
        return new CredentialStatus("test-id", BitstringStatusListStatus.TYPE,
                Map.of(STATUS_LIST_PURPOSE, purpose,
                        STATUS_LIST_INDEX, index,
                        STATUS_LIST_SIZE, size,
                        STATUS_LIST_MESSAGES, messages,
                        STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort())));
    }

    private CredentialStatus statusListEntry(int index) {
        return new CredentialStatus("test-id", BITSTRING_STATUSLIST_CREDENTIAL,
                Map.of(STATUS_LIST_PURPOSE, "revocation",
                        STATUS_LIST_INDEX, index,
                        STATUS_LIST_SIZE, 1,
                        STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(server.getPort())));
    }
}
