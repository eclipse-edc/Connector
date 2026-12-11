/*
 *  Copyright (c) 2023 Fraunhofer-Gesellschaft zur Förderung der angewandten Forschung e.V.
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Fraunhofer-Gesellschaft zur Förderung der angewandten Forschung e.V. - initial API and implementation
 *
 */

package org.eclipse.edc.protocol.dsp.http.dispatcher;

import dev.failsafe.RetryPolicy;
import okhttp3.MediaType;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.ResponseBody;
import org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequestMessage;
import org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolRemoteMessageDispatcher;
import org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolResponse;
import org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolResponseBodyExtractor;
import org.eclipse.edc.connector.controlplane.services.spi.protocol.RequestFactory;
import org.eclipse.edc.controlplane.ProtocolRemoteMessage;
import org.eclipse.edc.controlplane.iam.AudienceResolver;
import org.eclipse.edc.http.spi.EdcHttpClient;
import org.eclipse.edc.http.spi.EdcHttpClientException;
import org.eclipse.edc.participantcontext.spi.types.ParticipantContext;
import org.eclipse.edc.policy.context.request.spi.RequestScopeExtractorRegistry;
import org.eclipse.edc.policy.model.Policy;
import org.eclipse.edc.protocol.spi.RequestContext;
import org.eclipse.edc.spi.EdcException;
import org.eclipse.edc.spi.iam.IdentityService;
import org.eclipse.edc.spi.iam.TokenParameters;
import org.eclipse.edc.spi.iam.TokenRepresentation;
import org.eclipse.edc.spi.result.Result;
import org.eclipse.edc.token.spi.TokenDecorator;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static java.time.temporal.ChronoUnit.SECONDS;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static java.util.concurrent.CompletableFuture.failedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.edc.junit.assertions.AbstractResultAssert.assertThat;
import static org.eclipse.edc.spi.response.ResponseStatus.ERROR_RETRY;
import static org.eclipse.edc.spi.response.ResponseStatus.FATAL_ERROR;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class DspHttpRemoteMessageDispatcherImplTest {

    private static final String SCOPE_CLAIM = "scope";
    private static final String AUDIENCE_CLAIM = "aud";
    private static final String AUDIENCE_VALUE = "audValue";
    private final EdcHttpClient httpClient = mock();
    private final IdentityService identityService = mock();
    private final RequestScopeExtractorRegistry requestScopeExtractorRegistry = mock();
    private final TokenDecorator tokenDecorator = mock();
    private final RequestFactory<TestMessage, Request> requestFactory = mock();
    private final AudienceResolver audienceResolver = mock();
    private final Duration timeout = Duration.of(5, SECONDS);

    private final ParticipantContext participantContext = ParticipantContext.Builder.newInstance()
            .id("participantContextId")
            .identity("participantId")
            .build();

    private final RetryPolicy<okhttp3.Response> retryPolicy = RetryPolicy.<okhttp3.Response>builder().withMaxRetries(2).build();

    private final ProtocolRemoteMessageDispatcher dispatcher =
            new DspHttpRemoteMessageDispatcherImpl(withoutRetries(httpClient), retryPolicy, identityService, tokenDecorator, requestScopeExtractorRegistry, audienceResolver);

    /**
     * The client configured in the runtime, that returns the given client when its retries are disabled.
     */
    private static EdcHttpClient withoutRetries(EdcHttpClient client) {
        EdcHttpClient configured = mock();
        when(configured.withMaxRetries(0)).thenReturn(client);
        return configured;
    }

    private static okhttp3.Response dummyResponse(int code) {
        return dummyResponseBuilder(code)
                .build();
    }

    @NotNull
    private static okhttp3.Response.Builder dummyResponseBuilder(int code) {
        return new okhttp3.Response.Builder()
                .code(code)
                .message("any")
                .body(ResponseBody.create("", MediaType.get("application/json")))
                .protocol(Protocol.HTTP_1_1)
                .request(new Request.Builder().url("http://any").build());
    }

    @BeforeEach
    void setUp() {
        when(tokenDecorator.decorate(any())).thenAnswer(a -> a.getArgument(0));
    }

    @Test
    void dispatch_noScope() {
        var authToken = "token";
        Map<String, Object> additional = Map.of("foo", "bar");
        var policy = Policy.Builder.newInstance().build();
        when(audienceResolver.resolve(any())).thenReturn(Result.success(AUDIENCE_VALUE));
        when(tokenDecorator.decorate(any())).thenAnswer(a -> a.getArgument(0, TokenParameters.Builder.class).claims(additional));
        when(requestFactory.createRequest(any())).thenReturn(new Request.Builder().url("http://url").build());
        when(httpClient.executeAsync(any(), isA(List.class))).thenReturn(completedFuture(dummyResponse(200)));
        when(identityService.obtainClientCredentials(any(), any()))
                .thenReturn(Result.success(TokenRepresentation.Builder.newInstance().token(authToken).build()));

        when(requestScopeExtractorRegistry.extractScopes(eq(policy), any())).thenReturn(Result.success(Set.of()));

        dispatcher.registerMessage(TestMessage.class, requestFactory, mock());

        var message = new TestMessage(policy);
        var result = dispatcher.dispatch(participantContext.getId(), String.class, message);

        assertThat(result).succeedsWithin(timeout);

        var captor = ArgumentCaptor.forClass(TokenParameters.class);
        verify(identityService).obtainClientCredentials(any(), captor.capture());
        verify(httpClient).executeAsync(argThat(r -> authToken.equals(r.headers().get("Authorization"))), isA(List.class));
        verify(requestFactory).createRequest(message);
        assertThat(captor.getValue()).satisfies(tr -> {
            assertThat(tr.getStringClaim(SCOPE_CLAIM)).isNull();
            assertThat(tr.getStringClaim(AUDIENCE_CLAIM)).isEqualTo(AUDIENCE_VALUE);
            assertThat(tr.getClaims()).containsAllEntriesOf(additional);
        });

    }

    @Test
    void dispatch_ensureTokenDecoratorScope() {
        var authToken = "token";
        Map<String, Object> additional = Map.of("foo", "bar");
        var policy = Policy.Builder.newInstance().build();
        when(audienceResolver.resolve(any())).thenReturn(Result.success(AUDIENCE_VALUE));
        when(tokenDecorator.decorate(any())).thenAnswer(a -> a.getArgument(0, TokenParameters.Builder.class).claims(additional).claims(SCOPE_CLAIM, "test-scope"));
        when(requestFactory.createRequest(any())).thenReturn(new Request.Builder().url("http://url").build());
        when(httpClient.executeAsync(any(), isA(List.class))).thenReturn(completedFuture(dummyResponse(200)));
        when(identityService.obtainClientCredentials(any(), any()))
                .thenReturn(Result.success(TokenRepresentation.Builder.newInstance().token(authToken).build()));

        when(requestScopeExtractorRegistry.extractScopes(eq(policy), any())).thenReturn(Result.success(Set.of("policy-test-scope")));

        dispatcher.registerMessage(TestMessage.class, requestFactory, mock());

        var message = new TestMessage(policy);
        var result = dispatcher.dispatch(participantContext.getId(), String.class, message);

        assertThat(result).succeedsWithin(timeout);

        var captor = ArgumentCaptor.forClass(TokenParameters.class);
        verify(identityService).obtainClientCredentials(any(), captor.capture());
        verify(httpClient).executeAsync(argThat(r -> authToken.equals(r.headers().get("Authorization"))), isA(List.class));
        verify(requestFactory).createRequest(message);
        assertThat(captor.getValue()).satisfies(tr -> {
            assertThat(tr.getStringClaim(SCOPE_CLAIM)).isEqualTo("test-scope");
            assertThat(tr.getStringClaim(AUDIENCE_CLAIM)).isEqualTo(AUDIENCE_VALUE);
            assertThat(tr.getClaims()).containsAllEntriesOf(additional);
        });

    }

    @Test
    void dispatch_shouldSetExtractedScopeClaim() {
        var authToken = "token";
        Map<String, Object> additional = Map.of("foo", "bar");
        var policy = Policy.Builder.newInstance().build();
        when(audienceResolver.resolve(any())).thenReturn(Result.success(AUDIENCE_VALUE));
        when(tokenDecorator.decorate(any())).thenAnswer(a -> a.getArgument(0, TokenParameters.Builder.class).claims(additional));
        when(requestFactory.createRequest(any())).thenReturn(new Request.Builder().url("http://url").build());
        when(httpClient.executeAsync(any(), isA(List.class))).thenReturn(completedFuture(dummyResponse(200)));
        when(identityService.obtainClientCredentials(any(), any()))
                .thenReturn(Result.success(TokenRepresentation.Builder.newInstance().token(authToken).build()));

        when(requestScopeExtractorRegistry.extractScopes(eq(policy), any())).thenReturn(Result.success(Set.of("policy-test-scope")));

        dispatcher.registerMessage(TestMessage.class, requestFactory, mock());

        var message = new TestMessage(policy);
        var result = dispatcher.dispatch(participantContext.getId(), String.class, message);

        assertThat(result).succeedsWithin(timeout);

        var captor = ArgumentCaptor.forClass(TokenParameters.class);
        verify(identityService).obtainClientCredentials(any(), captor.capture());
        verify(httpClient).executeAsync(argThat(r -> authToken.equals(r.headers().get("Authorization"))), isA(List.class));
        verify(requestFactory).createRequest(message);
        verify(requestScopeExtractorRegistry).extractScopes(eq(policy), argThat(requestContext ->
                requestContext.getMessage().getClass().equals(TestMessage.class) && requestContext.getDirection().equals(RequestContext.Direction.Egress) &&
                        participantContext.getId().equals(requestContext.getParticipantContextId())));
        assertThat(captor.getValue()).satisfies(tr -> {
            assertThat(tr.getStringClaim(SCOPE_CLAIM)).isEqualTo("policy-test-scope");
            assertThat(tr.getStringClaim(AUDIENCE_CLAIM)).isEqualTo(AUDIENCE_VALUE);
            assertThat(tr.getClaims()).containsAllEntriesOf(additional);
        });

    }

    @Test
    void dispatch_messageNotRegistered_throwException() {
        assertThat(dispatcher.dispatch(participantContext.getId(), String.class, new TestMessage())).failsWithin(timeout)
                .withThrowableThat().withCauseInstanceOf(EdcException.class).withMessageContaining("found");

        verifyNoInteractions(httpClient);
    }

    @Test
    void dispatch_failedToObtainToken_throwException() {
        dispatcher.registerMessage(TestMessage.class, requestFactory, mock());
        when(audienceResolver.resolve(any())).thenReturn(Result.success(AUDIENCE_VALUE));
        when(requestFactory.createRequest(any())).thenReturn(new Request.Builder().url("http://url").build());
        when(identityService.obtainClientCredentials(any(), any())).thenReturn(Result.failure("error"));

        assertThat(dispatcher.dispatch(participantContext.getId(), String.class, new TestMessage())).failsWithin(timeout)
                .withThrowableThat().withCauseInstanceOf(EdcException.class).withMessageContaining("credentials");

        verifyNoInteractions(httpClient);
    }

    @Test
    void dispatch_shouldRetryWithNewToken_whenAttemptFails() {
        dispatcher.registerMessage(TestMessage.class, requestFactory, mock());
        when(audienceResolver.resolve(any())).thenReturn(Result.success(AUDIENCE_VALUE));
        when(requestFactory.createRequest(any())).thenReturn(new Request.Builder().url("http://url").build());
        when(identityService.obtainClientCredentials(any(), any())).thenReturn(
                Result.success(TokenRepresentation.Builder.newInstance().token("first").build()),
                Result.success(TokenRepresentation.Builder.newInstance().token("second").build()));
        when(httpClient.executeAsync(any(), isA(List.class))).thenReturn(
                failedFuture(new EdcHttpClientException("unavailable", 503, "")),
                completedFuture(dummyResponse(200)));

        var result = dispatcher.dispatch(participantContext.getId(), String.class, new TestMessage());

        assertThat(result).succeedsWithin(timeout);
        var captor = ArgumentCaptor.forClass(Request.class);
        verify(httpClient, times(2)).executeAsync(captor.capture(), isA(List.class));
        assertThat(captor.getAllValues()).extracting(r -> r.header("Authorization")).containsExactly("first", "second");
        var tokenParameters = ArgumentCaptor.forClass(TokenParameters.class);
        verify(identityService, times(2)).obtainClientCredentials(eq(participantContext.getId()), tokenParameters.capture());
        assertThat(tokenParameters.getAllValues()).allSatisfy(parameters -> assertThat(parameters.getStringClaim(AUDIENCE_CLAIM)).isEqualTo(AUDIENCE_VALUE));
    }

    @Test
    void dispatch_shouldFail_whenAttemptsAreExhausted() {
        dispatcher.registerMessage(TestMessage.class, requestFactory, mock());
        when(audienceResolver.resolve(any())).thenReturn(Result.success(AUDIENCE_VALUE));
        when(requestFactory.createRequest(any())).thenReturn(new Request.Builder().url("http://url").build());
        when(identityService.obtainClientCredentials(any(), any()))
                .thenReturn(Result.success(TokenRepresentation.Builder.newInstance().token("token").build()));
        when(httpClient.executeAsync(any(), isA(List.class))).thenReturn(failedFuture(new EdcHttpClientException("unavailable", 503, "")));

        var result = dispatcher.dispatch(participantContext.getId(), String.class, new TestMessage());

        assertThat(result).failsWithin(timeout).withThrowableThat().withCauseInstanceOf(EdcHttpClientException.class);
        verify(httpClient, times(3)).executeAsync(any(), isA(List.class));
        verify(identityService, times(3)).obtainClientCredentials(any(), any());
    }

    @Test
    void dispatch_shouldStopRetrying_whenNewTokenCannotBeObtained() {
        dispatcher.registerMessage(TestMessage.class, requestFactory, mock());
        when(audienceResolver.resolve(any())).thenReturn(Result.success(AUDIENCE_VALUE));
        when(requestFactory.createRequest(any())).thenReturn(new Request.Builder().url("http://url").build());
        when(identityService.obtainClientCredentials(any(), any())).thenReturn(
                Result.success(TokenRepresentation.Builder.newInstance().token("first").build()),
                Result.failure("error"));
        when(httpClient.executeAsync(any(), isA(List.class))).thenReturn(failedFuture(new EdcHttpClientException("unavailable", 503, "")));

        var result = dispatcher.dispatch(participantContext.getId(), String.class, new TestMessage());

        assertThat(result).failsWithin(timeout).withThrowableThat().withCauseInstanceOf(EdcException.class).withMessageContaining("credentials");
        verify(httpClient).executeAsync(any(), isA(List.class));
        verify(identityService, times(2)).obtainClientCredentials(any(), any());
    }

    @Test
    void dispatch_failedToResolveAudience_throwException() {
        dispatcher.registerMessage(TestMessage.class, requestFactory, mock());
        when(audienceResolver.resolve(any())).thenReturn(Result.failure("audience fetch failure"));
        when(requestFactory.createRequest(any())).thenReturn(new Request.Builder().url("http://url").build());

        assertThat(dispatcher.dispatch(participantContext.getId(), String.class, new TestMessage())).failsWithin(timeout)
                .withThrowableThat().withCauseInstanceOf(EdcException.class).withMessageContaining("audience fetch failure");

        verifyNoInteractions(httpClient);
    }

    @Test
    void dispatch_shouldNotExtractScopes_whenMessageHasNoPolicy() {
        when(audienceResolver.resolve(any())).thenReturn(Result.success(AUDIENCE_VALUE));
        when(requestFactory.createRequest(any())).thenReturn(new Request.Builder().url("http://url").build());
        when(httpClient.executeAsync(any(), isA(List.class))).thenReturn(completedFuture(dummyResponse(200)));
        when(identityService.obtainClientCredentials(any(), any()))
                .thenReturn(Result.success(TokenRepresentation.Builder.newInstance().token("any").build()));
        dispatcher.registerMessage(TestMessage.class, requestFactory, mock());

        var result = dispatcher.dispatch(participantContext.getId(), String.class, new TestMessage());

        assertThat(result).succeedsWithin(timeout);
        verifyNoInteractions(requestScopeExtractorRegistry);
    }

    @Test
    void dispatch_whenCatalogRequestMessage_shouldExtractScopes() {
        var authToken = "token";
        Map<String, Object> additional = Map.of("foo", "bar");
        RequestFactory<CatalogRequestMessage, Request> rqFactory = mock();
        when(audienceResolver.resolve(any())).thenReturn(Result.success(AUDIENCE_VALUE));
        when(tokenDecorator.decorate(any())).thenAnswer(a -> a.getArgument(0, TokenParameters.Builder.class).claims(additional));
        when(rqFactory.createRequest(any())).thenReturn(new Request.Builder().url("http://url").build());
        when(httpClient.executeAsync(any(), isA(List.class))).thenReturn(completedFuture(dummyResponse(200)));
        when(identityService.obtainClientCredentials(any(), any()))
                .thenReturn(Result.success(TokenRepresentation.Builder.newInstance().token(authToken).build()));

        when(requestScopeExtractorRegistry.extractScopes(any(), any())).thenReturn(Result.success(Set.of("policy-test-scope")));

        dispatcher.registerMessage(CatalogRequestMessage.class, rqFactory, mock());

        // the dispatcher sets only what the registry returns; additional scopes are contributed by a registered extractor
        var message = CatalogRequestMessage.Builder.newInstance().additionalScopes("scope1", "scope2").build();
        var result = dispatcher.dispatch(participantContext.getId(), String.class, message);

        assertThat(result).succeedsWithin(timeout);

        var captor = ArgumentCaptor.forClass(TokenParameters.class);
        verify(identityService).obtainClientCredentials(any(), captor.capture());
        verify(httpClient).executeAsync(argThat(r -> authToken.equals(r.headers().get("Authorization"))), isA(List.class));
        verify(rqFactory).createRequest(message);
        verify(requestScopeExtractorRegistry).extractScopes(any(), argThat(requestContext ->
                requestContext.getMessage().getClass().equals(CatalogRequestMessage.class) && requestContext.getDirection().equals(RequestContext.Direction.Egress) &&
                        participantContext.getId().equals(requestContext.getParticipantContextId())));
        assertThat(captor.getValue()).satisfies(tr -> {
            assertThat(tr.getStringClaim(SCOPE_CLAIM)).isEqualTo("policy-test-scope");
            assertThat(tr.getStringClaim(AUDIENCE_CLAIM)).isEqualTo(AUDIENCE_VALUE);
            assertThat(tr.getClaims()).containsAllEntriesOf(additional);
        });
    }

    @Test
    void dispatch_shouldExtractScopes() {
        var policy = Policy.Builder.newInstance().build();
        when(audienceResolver.resolve(any())).thenReturn(Result.success(AUDIENCE_VALUE));
        when(requestFactory.createRequest(any())).thenReturn(new Request.Builder().url("http://url").build());
        when(httpClient.executeAsync(any(), isA(List.class))).thenReturn(completedFuture(dummyResponse(200)));
        when(identityService.obtainClientCredentials(any(), any()))
                .thenReturn(Result.success(TokenRepresentation.Builder.newInstance().token("any").build()));
        when(requestScopeExtractorRegistry.extractScopes(eq(policy), isA(RequestContext.class)))
                .thenReturn(Result.success(Set.of("test-scope")));

        dispatcher.registerMessage(TestMessage.class, requestFactory, mock());

        var result = dispatcher.dispatch(participantContext.getId(), String.class, new TestMessage(policy));

        var captor = ArgumentCaptor.forClass(TokenParameters.class);
        verify(identityService).obtainClientCredentials(any(), captor.capture());
        assertThat(result).succeedsWithin(timeout);
        verify(requestScopeExtractorRegistry).extractScopes(eq(policy), isA(RequestContext.class));
        assertThat(captor.getValue()).satisfies(tr -> {
            assertThat(tr.getStringClaim(SCOPE_CLAIM)).isEqualTo("test-scope");
        });
    }

    static class TestMessage extends ProtocolRemoteMessage {

        private final Policy policy;

        TestMessage() {
            this(null);
        }

        TestMessage(Policy policy) {
            this.policy = policy;
        }

        @Override
        public Policy getPolicy() {
            return policy;
        }

        @Override
        public String getCounterPartyAddress() {
            return "http://connector";
        }

    }

    @Nested
    class Response {

        private final ProtocolResponseBodyExtractor<ResponseBody, Object> bodyExtractor = mock();

        @Test
        void shouldShouldReturnSuccess_whenResponseIsSuccessful() {
            respondWith(dummyResponse(200), bodyExtractor);
            when(bodyExtractor.extractBody(any(), any())).thenReturn("response");

            var future = dispatcher.dispatch(participantContext.getId(), String.class, new TestMessage());

            assertThat(future).succeedsWithin(timeout).satisfies(result -> {
                assertThat(result).isSucceeded().isEqualTo("response");
            });
        }

        @Test
        void shouldReturnBodyAndHeaders_whenResponseTypeIsProtocolResponse() {
            respondWith(dummyResponseBuilder(200)
                    .addHeader("Link", "<http://provider/next>; rel=\"next\"")
                    .addHeader("link", "<http://provider/prev>; rel=\"previous\"")
                    .build(), bodyExtractor);
            when(bodyExtractor.extractBody(any(), any())).thenReturn("response");

            var future = dispatcher.dispatch(participantContext.getId(), ProtocolResponse.class, new TestMessage());

            assertThat(future).succeedsWithin(timeout).satisfies(result -> {
                assertThat(result).isSucceeded().satisfies(response -> {
                    assertThat(response.body()).isEqualTo("response");
                    assertThat(response.headers("LINK")).containsExactly("<http://provider/next>; rel=\"next\"", "<http://provider/prev>; rel=\"previous\"");
                    assertThat(response.headers("Missing")).isEmpty();
                });
            });
        }

        @Test
        void shouldReturnFatalError_whenResponseIsClientError() {
            var responseBody = ResponseBody.create("expectedValue", MediaType.get("application/json"));
            respondWith(dummyResponseBuilder(400).body(responseBody).build(), bodyExtractor);

            var future = dispatcher.dispatch(participantContext.getId(), String.class, new TestMessage());

            assertThat(future).succeedsWithin(timeout).satisfies(result -> {
                assertThat(result).isFailed().satisfies(failure -> {
                    assertThat(failure.status()).isEqualTo(FATAL_ERROR);
                    assertThat(failure.getMessages()).anyMatch(it -> it.contains("expectedValue"));
                });
            });
            verify(bodyExtractor, never()).extractBody(any(), any());
        }

        @Test
        void shouldReturnRetryError_whenResponseIsServerError() {
            respondWith(dummyResponse(500), bodyExtractor);

            var future = dispatcher.dispatch(participantContext.getId(), String.class, new TestMessage());

            assertThat(future).succeedsWithin(timeout).satisfies(result -> {
                assertThat(result).isFailed().satisfies(failure -> {
                    assertThat(failure.status()).isEqualTo(ERROR_RETRY);
                });
            });
            verify(bodyExtractor, never()).extractBody(any(), any());
        }

        private void respondWith(okhttp3.Response response, ProtocolResponseBodyExtractor<ResponseBody, Object> bodyExtractor) {
            when(audienceResolver.resolve(any())).thenReturn(Result.success(AUDIENCE_VALUE));
            when(requestFactory.createRequest(any())).thenReturn(new Request.Builder().url("http://url").build());
            when(httpClient.executeAsync(any(), isA(List.class))).thenReturn(completedFuture(response));
            when(identityService.obtainClientCredentials(any(), any()))
                    .thenReturn(Result.success(TokenRepresentation.Builder.newInstance().token("token").build()));
            dispatcher.registerMessage(TestMessage.class, requestFactory, bodyExtractor);
        }
    }
}
