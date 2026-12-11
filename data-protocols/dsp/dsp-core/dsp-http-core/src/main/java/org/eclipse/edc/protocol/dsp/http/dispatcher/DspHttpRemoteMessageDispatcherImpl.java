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

import dev.failsafe.Failsafe;
import dev.failsafe.RetryPolicy;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolRemoteMessageDispatcher;
import org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolResponse;
import org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolResponseBodyExtractor;
import org.eclipse.edc.connector.controlplane.services.spi.protocol.RequestFactory;
import org.eclipse.edc.controlplane.ProtocolRemoteMessage;
import org.eclipse.edc.controlplane.iam.AudienceResolver;
import org.eclipse.edc.http.spi.EdcHttpClient;
import org.eclipse.edc.policy.context.request.spi.RequestScopeExtractorRegistry;
import org.eclipse.edc.protocol.spi.RequestContext;
import org.eclipse.edc.spi.EdcException;
import org.eclipse.edc.spi.iam.IdentityService;
import org.eclipse.edc.spi.iam.TokenParameters;
import org.eclipse.edc.spi.iam.TokenRepresentation;
import org.eclipse.edc.spi.response.StatusResult;
import org.eclipse.edc.token.spi.TokenDecorator;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static java.lang.String.format;
import static java.util.concurrent.CompletableFuture.failedFuture;
import static org.eclipse.edc.http.spi.FallbackFactories.retryWhenStatusNot2xxOr4xx;
import static org.eclipse.edc.spi.response.ResponseStatus.ERROR_RETRY;
import static org.eclipse.edc.spi.response.ResponseStatus.FATAL_ERROR;

/**
 * Dispatches remote messages using the dataspace protocol.
 */
public class DspHttpRemoteMessageDispatcherImpl implements ProtocolRemoteMessageDispatcher {

    private static final String AUDIENCE_CLAIM = "aud";
    private static final String SCOPE_CLAIM = "scope";
    private final Map<Class<? extends ProtocolRemoteMessage>, MessageHandler<?, ?>> handlers = new HashMap<>();
    private final EdcHttpClient httpClient;
    private final RetryPolicy<Response> retryPolicy;
    private final IdentityService identityService;
    private final RequestScopeExtractorRegistry requestScopeExtractorRegistry;
    private final TokenDecorator tokenDecorator;
    private final AudienceResolver audienceResolver;

    /**
     * The requests are retried with the given policy, each attempt with a new token: the counter-party may have stored
     * the id of the token of a previous attempt, which it verified before failing (e.g. with a 503 because the process
     * is leased), and would then reject the same token. The HTTP client does not retry by itself, for the same reason.
     */
    public DspHttpRemoteMessageDispatcherImpl(EdcHttpClient httpClient,
                                              RetryPolicy<Response> retryPolicy,
                                              IdentityService identityService,
                                              TokenDecorator decorator,
                                              RequestScopeExtractorRegistry requestScopeExtractorRegistry,
                                              AudienceResolver audienceResolver) {
        this.httpClient = httpClient.withMaxRetries(0);
        // a token that cannot be obtained ends the dispatch, as for the first attempt
        this.retryPolicy = RetryPolicy.builder(retryPolicy.getConfig()).abortOn(CredentialsUnavailableException.class).build();
        this.identityService = identityService;
        this.requestScopeExtractorRegistry = requestScopeExtractorRegistry;
        this.tokenDecorator = decorator;
        this.audienceResolver = audienceResolver;
    }

    @Override
    public <T, M extends ProtocolRemoteMessage> CompletableFuture<StatusResult<T>> dispatch(String participantContextId, Class<T> responseType, M message) {
        var handler = (MessageHandler<M, T>) this.handlers.get(message.getClass());
        if (handler == null) {
            return failedFuture(new EdcException(format("No DSP message dispatcher found for message type %s", message.getClass())));
        }

        var request = handler.requestFactory.createRequest(message);

        var tokenParametersBuilder = TokenParameters.Builder.newInstance();

        var policy = message.getPolicy();
        if (policy != null) {
            var requestContext = RequestContext.Builder.newInstance()
                    .message(message)
                    .direction(RequestContext.Direction.Egress)
                    .participantContextId(participantContextId)
                    .build();

            var extractedScopes = requestScopeExtractorRegistry.extractScopes(policy, requestContext);
            if (extractedScopes.failed()) {
                return failedFuture(new EdcException(format("Unable to extract scopes: %s", extractedScopes.getFailureDetail())));
            }

            var scopes = extractedScopes.getContent();

            if (!scopes.isEmpty()) {
                tokenParametersBuilder.claims(SCOPE_CLAIM, String.join(" ", scopes));
            }
        }

        var tokenParameters = audienceResolver.resolve(message)
                .map(audience -> tokenDecorator.decorate(tokenParametersBuilder).claims(AUDIENCE_CLAIM, audience).build()); // enforce the audience, ignore anything a decorator might have set
        if (tokenParameters.failed()) {
            return failedFuture(new EdcException(format("Unable to obtain credentials: %s", tokenParameters.getFailureDetail())));
        }

        var firstToken = identityService.obtainClientCredentials(participantContextId, tokenParameters.getContent());
        if (firstToken.failed()) {
            return failedFuture(new EdcException(format("Unable to obtain credentials: %s", firstToken.getFailureDetail())));
        }

        return Failsafe.with(retryPolicy)
                .getStageAsync(context -> context.isFirstAttempt()
                        ? send(request, firstToken.getContent())
                        : sendWithNewToken(participantContextId, request, tokenParameters.getContent()))
                .thenApply(response -> handleResponse(response, message.getProtocol(), responseType, handler.bodyExtractor));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <M extends ProtocolRemoteMessage, RSP, REQ, RB> void registerMessage(Class<M> clazz, RequestFactory<M, REQ> requestFactory,
                                                                                ProtocolResponseBodyExtractor<RB, RSP> bodyExtractor) {
        handlers.put(clazz, new MessageHandler<>((RequestFactory<M, Request>) requestFactory,
                (ProtocolResponseBodyExtractor<ResponseBody, RSP>) bodyExtractor));
    }

    private CompletableFuture<Response> sendWithNewToken(String participantContextId, Request request, TokenParameters tokenParameters) {
        return identityService.obtainClientCredentials(participantContextId, tokenParameters)
                .map(token -> send(request, token))
                .orElse(failure -> failedFuture(new CredentialsUnavailableException(format("Unable to obtain credentials: %s", failure.getFailureDetail()))));
    }

    private CompletableFuture<Response> send(Request request, TokenRepresentation token) {
        var requestWithAuth = request.newBuilder()
                .header("Authorization", token.getToken())
                .build();

        return httpClient.executeAsync(requestWithAuth, List.of(retryWhenStatusNot2xxOr4xx()));
    }

    @NotNull
    private <T> StatusResult<T> handleResponse(Response response, String protocol, Class<T> responseType, ProtocolResponseBodyExtractor<ResponseBody, T> bodyExtractor) {
        try (var responseBody = response.body()) {
            if (response.isSuccessful()) {
                var responsePayload = bodyExtractor.extractBody(responseBody, protocol);
                if (responseType == ProtocolResponse.class) {
                    return StatusResult.success(responseType.cast(new ProtocolResponse<>(responsePayload, response.headers().toMultimap())));
                }

                return StatusResult.success(responseType.cast(responsePayload));
            } else {
                var status = response.code() >= 400 && response.code() < 500 ? FATAL_ERROR : ERROR_RETRY;

                return StatusResult.failure(status, "Counter Party responded with %s. Body: %s."
                        .formatted(response, asString(responseBody)));
            }
        }
    }

    private String asString(ResponseBody it) {
        try {
            return it.string();
        } catch (IOException e) {
            return "Cannot read response body: " + e.getMessage();
        }
    }

    private record MessageHandler<M extends ProtocolRemoteMessage, R>(
            RequestFactory<M, Request> requestFactory,
            ProtocolResponseBodyExtractor<ResponseBody, R> bodyExtractor) {
    }

    private static class CredentialsUnavailableException extends EdcException {
        CredentialsUnavailableException(String message) {
            super(message);
        }
    }
}
