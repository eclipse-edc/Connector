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

package org.eclipse.edc.iam.verifiablecredentials.revocation.statuslist2021;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.nimbusds.jose.shaded.gson.internal.LinkedTreeMap;
import dev.failsafe.RetryPolicy;
import okhttp3.OkHttpClient;
import org.eclipse.edc.http.client.EdcHttpClientImpl;
import org.eclipse.edc.iam.did.spi.resolution.DidPublicKeyResolver;
import org.eclipse.edc.iam.verifiablecredentials.TestData;
import org.eclipse.edc.iam.verifiablecredentials.spi.TestFunctions;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.CredentialStatus;
import org.eclipse.edc.keys.spi.PublicKeyResolver;
import org.eclipse.edc.spi.iam.ClaimToken;
import org.eclipse.edc.spi.result.Result;
import org.eclipse.edc.token.spi.TokenValidationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.ArgumentsProvider;
import org.junit.jupiter.params.provider.ArgumentsSource;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.ok;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static java.util.Collections.singleton;
import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.edc.iam.verifiablecredentials.TestData.StatusList2021.STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_INTERMEDIATE;
import static org.eclipse.edc.iam.verifiablecredentials.spi.model.revocation.statuslist2021.StatusList2021Status.STATUS_LIST_CREDENTIAL;
import static org.eclipse.edc.iam.verifiablecredentials.spi.model.revocation.statuslist2021.StatusList2021Status.STATUS_LIST_INDEX;
import static org.eclipse.edc.iam.verifiablecredentials.spi.model.revocation.statuslist2021.StatusList2021Status.STATUS_LIST_PURPOSE;
import static org.eclipse.edc.junit.assertions.AbstractResultAssert.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StatusList2021RevocationServiceTest {
    private static final int NOT_REVOKED_INDEX = 1;
    private static final int REVOKED_INDEX = 2;

    @RegisterExtension
    static WireMockExtension clientAndServer = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    private final ObjectMapper mapper = new ObjectMapper();

    private final TokenValidationService tokenValidationService = mock(TokenValidationService.class);
    private final DidPublicKeyResolver didPublicKeyResolver = mock(DidPublicKeyResolver.class);

    private final StatusList2021RevocationService revocationService = new StatusList2021RevocationService(mapper,
            5 * 60 * 1000, singleton("application/json"), new EdcHttpClientImpl(new OkHttpClient(), RetryPolicy.ofDefaults(), mock()),
            tokenValidationService, didPublicKeyResolver);

    @BeforeEach
    void setup() {
    }

    @ParameterizedTest
    @ArgumentsSource(ArraySubjectProvider.class)
    void checkRevocation_whenSubjectIsArray(String testData) {
        clientAndServer.stubFor(get("/credentials/status/3").willReturn(ok(testData)));

        var credential = new CredentialStatus("test-id", "StatusList2021",
                Map.of(STATUS_LIST_PURPOSE, "revocation",
                        STATUS_LIST_INDEX, NOT_REVOKED_INDEX,
                        STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(clientAndServer.getPort())));
        assertThat(revocationService.checkValidity(credential)).isSucceeded();
    }

    @Test
    void checkRevocation_whenNotCached_valid() {
        clientAndServer.stubFor(get("/credentials/status/3").willReturn(ok(STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_INTERMEDIATE)));

        var credential = new CredentialStatus("test-id", "StatusList2021",
                Map.of(STATUS_LIST_PURPOSE, "revocation",
                        STATUS_LIST_INDEX, NOT_REVOKED_INDEX,
                        STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(clientAndServer.getPort())));
        assertThat(revocationService.checkValidity(credential)).isSucceeded();
    }

    @Test
    void checkRevocation_whenNotCached_credentialPurposeMismatch() {
        clientAndServer.stubFor(get("/credentials/status/3").willReturn(ok(STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_INTERMEDIATE)));

        var credential = new CredentialStatus("test-id", "StatusList2021",
                Map.of(STATUS_LIST_PURPOSE, "suspension",
                        STATUS_LIST_INDEX, NOT_REVOKED_INDEX,
                        STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(clientAndServer.getPort())));
        assertThat(revocationService.checkValidity(credential)).isFailed()
                .detail().startsWith("Credential's statusPurpose value must match the status list's purpose:");
    }

    @Test
    void checkRevocation_whenNotCached_invalid() {
        clientAndServer.stubFor(get("/credentials/status/3").willReturn(ok(STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_INTERMEDIATE)));

        var credential = new CredentialStatus("test-id", "StatusList2021",
                Map.of(STATUS_LIST_PURPOSE, "revocation",
                        STATUS_LIST_INDEX, REVOKED_INDEX,
                        STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(clientAndServer.getPort())));
        assertThat(revocationService.checkValidity(credential)).isFailed()
                .detail().isEqualTo("Credential status is 'revocation', status at index %d is '1'".formatted(REVOKED_INDEX));
    }

    @Test
    void checkValidity_invalidStatusListIndex_shouldFail() {
        var credential = new CredentialStatus("test-id", "StatusList2021",
                Map.of(STATUS_LIST_PURPOSE, "revocation",
                        STATUS_LIST_INDEX, "not-a-number",
                        STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(clientAndServer.getPort())));

        var result = revocationService.checkValidity(credential);

        assertThat(result).isFailed().detail().startsWith("Invalid credentialStatus");
        assertThat(result.isRetryable()).isFalse();
    }

    @Test
    void checkValidity_statusListIndexOutsideList_shouldFail() {
        clientAndServer.stubFor(get("/credentials/status/3").willReturn(ok(STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_INTERMEDIATE)));

        var credential = new CredentialStatus("test-id", "StatusList2021",
                Map.of(STATUS_LIST_PURPOSE, "revocation",
                        STATUS_LIST_INDEX, Integer.MAX_VALUE,
                        STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(clientAndServer.getPort())));

        var result = revocationService.checkValidity(credential);

        assertThat(result).isFailed().detail().contains("outside the status list");
        assertThat(result.isRetryable()).isFalse();
    }

    @Test
    void checkRevocation_whenCached_valid() {
        clientAndServer.stubFor(get("/credentials/status/3").willReturn(ok(STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_INTERMEDIATE)));

        var credential = new CredentialStatus("test-id", "StatusList2021Entry",
                Map.of(STATUS_LIST_PURPOSE, "revocation",
                        STATUS_LIST_INDEX, NOT_REVOKED_INDEX,
                        STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(clientAndServer.getPort())));
        assertThat(revocationService.checkValidity(credential)).isSucceeded();
        assertThat(revocationService.checkValidity(credential)).isSucceeded();
        clientAndServer.verify(1, getRequestedFor(urlEqualTo("/credentials/status/3")));
    }

    @Test
    void checkValidity_wrongContentType_expect415() {
        clientAndServer.stubFor(get("/credentials/status/3").willReturn(aResponse().withStatus(415)));

        var credential = new CredentialStatus("test-id", "StatusList2021Entry",
                Map.of(STATUS_LIST_PURPOSE, "revocation",
                        STATUS_LIST_INDEX, NOT_REVOKED_INDEX,
                        STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(clientAndServer.getPort())));
        var result = revocationService.checkValidity(credential);
        assertThat(result.isRetryable()).isFalse();
        assertThat(result).isFailed()
                .detail()
                .matches("Failed to download status list credential .* 415 Unsupported Media Type");
    }

    @Test
    void checkValidity_serverErrorPersists_shouldFailWithRetryableFailure() {
        clientAndServer.stubFor(get("/credentials/status/3").willReturn(aResponse().withStatus(503)));
        var credential = new CredentialStatus("test-id", "StatusList2021Entry",
                Map.of(STATUS_LIST_PURPOSE, "revocation",
                        STATUS_LIST_INDEX, NOT_REVOKED_INDEX,
                        STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(clientAndServer.getPort())));

        var result = revocationService.checkValidity(credential);

        // the status list could not be obtained now, a later check may succeed
        assertThat(result).isFailed();
        assertThat(result.isRetryable()).isTrue();
    }

    @ParameterizedTest
    @ArgumentsSource(SingleSubjectProvider.class)
    void getStatusPurposes_whenSingleCredentialStatusRevoked(String testData) {
        clientAndServer.stubFor(get("/credentials/status/3").willReturn(ok(testData)));

        var credential = TestFunctions.createCredentialBuilder().credentialStatus(new CredentialStatus("test-id", "StatusList2021",
                        Map.of(STATUS_LIST_PURPOSE, "revocation",
                                STATUS_LIST_INDEX, REVOKED_INDEX,
                                STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(clientAndServer.getPort()))))
                .build();
        assertThat(revocationService.getStatusPurpose(credential)).isSucceeded()
                .isEqualTo("revocation");
    }

    @ParameterizedTest
    @ArgumentsSource(ArraySubjectProvider.class)
    void getStatusPurposes_whenMultipleCredentialStatusRevoked(String testData) {
        clientAndServer.stubFor(get("/credentials/status/3").willReturn(ok(testData)));

        var credential = TestFunctions.createCredentialBuilder().credentialStatus(new CredentialStatus("test-id", "StatusList2021",
                        Map.of(STATUS_LIST_PURPOSE, "revocation",
                                STATUS_LIST_INDEX, REVOKED_INDEX,
                                STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(clientAndServer.getPort()))))
                .build();
        assertThat(revocationService.getStatusPurpose(credential)).isSucceeded()
                .isEqualTo("revocation");
    }

    @ParameterizedTest
    @ArgumentsSource(SingleSubjectProvider.class)
    void getStatusPurpose_whenCredentialStatusNotActive(String testData) {
        clientAndServer.stubFor(get("/credentials/status/3").willReturn(ok(testData)));

        var credential = TestFunctions.createCredentialBuilder().credentialStatus(new CredentialStatus("test-id", "StatusList2021",
                        Map.of(STATUS_LIST_PURPOSE, "revocation",
                                STATUS_LIST_INDEX, NOT_REVOKED_INDEX,
                                STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(clientAndServer.getPort()))))
                .build();
        assertThat(revocationService.getStatusPurpose(credential)).isSucceeded()
                .isNull();
    }

    @ParameterizedTest
    @ArgumentsSource(SingleSubjectProvider.class)
    void getStatusPurpose_whenNoCredentialStatus(String testData) {
        clientAndServer.stubFor(get("/credentials/status/3").willReturn(ok(testData)));

        var credential = TestFunctions.createCredentialBuilder().build();
        assertThat(revocationService.getStatusPurpose(credential))
                .isNotNull()
                .isSucceeded();
    }

    @Nested
    public class StatusListCredentialAsJwt {

        private final StatusList2021RevocationService acceptJwtService = new StatusList2021RevocationService(mapper, 5 * 60 * 1000,
                singleton("application/vc+jwt"), new EdcHttpClientImpl(new OkHttpClient(), RetryPolicy.ofDefaults(), mock()),
                tokenValidationService, didPublicKeyResolver);

        @Test
        void downloadStatusListCredential_asJwt_successfulTokenValidation() throws Exception {
            var jwtCredential = "eyABCDE";
            clientAndServer.stubFor(get("/credentials/status/3").willReturn(ok(jwtCredential)));

            when(tokenValidationService.validate(eq(jwtCredential), any(PublicKeyResolver.class), any(List.class)))
                    .thenReturn(Result.success(ClaimToken.Builder.newInstance()
                            .claim("vc", mapper.readValue(STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_INTERMEDIATE, LinkedTreeMap.class))
                            .build()));

            var credential = new CredentialStatus("test-id", "StatusList2021",
                    Map.of(STATUS_LIST_PURPOSE, "revocation",
                            STATUS_LIST_INDEX, NOT_REVOKED_INDEX,
                            STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(clientAndServer.getPort())));

            assertThat(acceptJwtService.checkValidity(credential)).isSucceeded();
            verify(tokenValidationService, times(1)).validate(eq(jwtCredential), any(PublicKeyResolver.class), any(List.class));
        }

        @Test
        void downloadStatusListCredential_asJwt_failureInTokenValidation() throws Exception {
            var jwtCredential = "eyABCDE";
            clientAndServer.stubFor(get("/credentials/status/3").willReturn(ok(jwtCredential)));

            when(tokenValidationService.validate(eq(jwtCredential), any(PublicKeyResolver.class), any(List.class)))
                    .thenReturn(Result.failure("error validating JWT"));

            var credential = new CredentialStatus("test-id", "StatusList2021",
                    Map.of(STATUS_LIST_PURPOSE, "revocation",
                            STATUS_LIST_INDEX, NOT_REVOKED_INDEX,
                            STATUS_LIST_CREDENTIAL, "http://localhost:%d/credentials/status/3".formatted(clientAndServer.getPort())));

            assertThat(acceptJwtService.checkValidity(credential)).isFailed();
            verify(tokenValidationService, times(1)).validate(eq(jwtCredential), any(PublicKeyResolver.class), any(List.class));
        }
    }

    private static class SingleSubjectProvider implements ArgumentsProvider {
        @Override
        public Stream<? extends Arguments> provideArguments(ExtensionContext extensionContext) {
            return Stream.of(
                    Arguments.of(Named.of("VC (intermediate)", STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_INTERMEDIATE)),
                    Arguments.of(Named.of("VC 1.1", TestData.StatusList2021.STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_1_0)),
                    Arguments.of(Named.of("VC 2.0", TestData.StatusList2021.STATUS_LIST_CREDENTIAL_SINGLE_SUBJECT_2_0))

            );
        }
    }

    private static class ArraySubjectProvider implements ArgumentsProvider {
        @Override
        public Stream<? extends Arguments> provideArguments(ExtensionContext extensionContext) {
            return Stream.of(
                    Arguments.of(Named.of("VC 1.1", TestData.StatusList2021.STATUS_LIST_CREDENTIAL_SUBJECT_IS_ARRAY_1_0)),
                    Arguments.of(Named.of("VC (intermediate)", TestData.StatusList2021.STATUS_LIST_CREDENTIAL_SUBJECT_IS_ARRAY_INTERMEDIATE)),
                    Arguments.of(Named.of("VC 2.0", TestData.StatusList2021.STATUS_LIST_CREDENTIAL_SUBJECT_IS_ARRAY_2_0))

            );
        }
    }
}
