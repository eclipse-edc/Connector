/*
 *  Copyright (c) 2023 Bayerische Motoren Werke Aktiengesellschaft (BMW AG)
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Bayerische Motoren Werke Aktiengesellschaft (BMW AG) - initial API and implementation
 *       Cofinity-X - updates for VCDM 2.0
 *
 */

package org.eclipse.edc.iam.decentralizedclaims.core.defaults;

import jakarta.json.JsonBuilderFactory;
import jakarta.json.JsonObject;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import org.eclipse.edc.http.client.ResponseBodies;
import org.eclipse.edc.http.spi.EdcHttpClient;
import org.eclipse.edc.iam.decentralizedclaims.spi.CredentialServiceClient;
import org.eclipse.edc.iam.decentralizedclaims.spi.model.PresentationQueryMessage;
import org.eclipse.edc.iam.decentralizedclaims.spi.model.PresentationResponseMessage;
import org.eclipse.edc.iam.verifiablecredentials.spi.VcConstants;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.CredentialFormat;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.DataModelVersion;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.VerifiablePresentation;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.VerifiablePresentationContainer;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.presentationdefinition.PresentationDefinition;
import org.eclipse.edc.jsonld.spi.JsonLd;
import org.eclipse.edc.jsonld.spi.JsonLdKeywords;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.result.AbstractResult;
import org.eclipse.edc.spi.result.Result;
import org.eclipse.edc.spi.types.TypeManager;
import org.eclipse.edc.transform.spi.TypeTransformerRegistry;
import org.jetbrains.annotations.NotNull;
import tools.jackson.core.JacksonException;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.eclipse.edc.spi.result.Result.failure;
import static org.eclipse.edc.spi.result.Result.retryableFailure;
import static org.eclipse.edc.spi.result.Result.success;

public class DefaultCredentialServiceClient implements CredentialServiceClient {
    public static final String PRESENTATION_ENDPOINT = "/presentations/query";
    public static final String DEFAULT_CALL_TIMEOUT = "PT10S";
    public static final int DEFAULT_MAX_RETRIES = 0;
    public static final long DEFAULT_MAX_RESPONSE_BYTES = 10 * 1024 * 1024;
    private final EdcHttpClient httpClient;
    private final JsonBuilderFactory jsonFactory;
    private final TypeManager typeManager;
    private final String typeContext;
    private final TypeTransformerRegistry transformerRegistry;
    private final JsonLd jsonLd;
    private final Monitor monitor;
    private final String dcpContextUrl;
    private final long maxResponseBytes;

    public DefaultCredentialServiceClient(EdcHttpClient httpClient, JsonBuilderFactory jsonFactory, TypeManager typeManager, String typeContext, TypeTransformerRegistry transformerRegistry,
                                          JsonLd jsonLd, Monitor monitor, String dcpContextUrl) {
        this(httpClient, jsonFactory, typeManager, typeContext, transformerRegistry, jsonLd, monitor, dcpContextUrl, DEFAULT_MAX_RESPONSE_BYTES);
    }

    /**
     * Creates the client.
     *
     * @param httpClient       the http client, its timeouts and retries apply to the presentation queries.
     * @param maxResponseBytes the maximum size of a presentation response, in bytes.
     */
    public DefaultCredentialServiceClient(EdcHttpClient httpClient, JsonBuilderFactory jsonFactory, TypeManager typeManager, String typeContext, TypeTransformerRegistry transformerRegistry,
                                          JsonLd jsonLd, Monitor monitor, String dcpContextUrl, long maxResponseBytes) {
        this.maxResponseBytes = maxResponseBytes;
        this.httpClient = httpClient;
        this.jsonFactory = jsonFactory;
        this.typeManager = typeManager;
        this.typeContext = typeContext;
        this.transformerRegistry = transformerRegistry;
        this.jsonLd = jsonLd;
        this.monitor = monitor;
        this.dcpContextUrl = dcpContextUrl;
    }

    @Override
    public Result<List<VerifiablePresentationContainer>> requestPresentation(String credentialServiceBaseUrl, String selfIssuedTokenJwt, List<String> scopes) {
        var query = createPresentationQuery(scopes);
        return sendRequest(credentialServiceBaseUrl, selfIssuedTokenJwt, query);
    }

    @Override
    public Result<List<VerifiablePresentationContainer>> requestPresentation(String credentialServiceUrl, String selfIssuedTokenJwt, PresentationDefinition presentationDefinition) {
        var query = createPresentationQuery(presentationDefinition);
        return sendRequest(credentialServiceUrl, selfIssuedTokenJwt, query);
    }

    private Result<List<VerifiablePresentationContainer>> sendRequest(String credentialServiceBaseUrl, String selfIssuedTokenJwt, JsonObject query) {
        var url = credentialServiceBaseUrl + PRESENTATION_ENDPOINT;
        try (var response = httpClient.execute(createRequest(selfIssuedTokenJwt, query, url))) {

            var bodyResult = ResponseBodies.readUtf8(response.body(), maxResponseBytes);
            if (bodyResult.failed()) {
                return failure("Presentation Query failed: %s".formatted(bodyResult.getFailureDetail()));
            }
            var body = bodyResult.getContent();

            if (response.isSuccessful()) {
                var presentationResponse = typeManager.getMapper(typeContext).readValue(body, JsonObject.class);
                return parseResponse(presentationResponse);
            }
            var message = "Presentation Query failed: HTTP %s, message: %s".formatted(response.code(), body);
            // A server error or a connection failure means the presentation could not be obtained now, which the
            // caller can tell apart from a rejected query. The request is deliberately not retried here: the
            // presentation is requested while the counter-party's message is being processed, which can retry it.
            return response.code() >= 500 ? retryableFailure(message) : failure(message);

        } catch (IOException e) {
            monitor.warning("Error requesting VP", e);
            return retryableFailure("Error requesting VP: %s".formatted(e.getMessage()));
        } catch (JacksonException e) {
            return failure("Presentation Query failed: the response is not a valid presentation response: %s".formatted(e.getOriginalMessage()));
        }
    }

    private @NotNull Request createRequest(String selfIssuedTokenJwt, JsonObject query, String url) throws JacksonException {
        var requestJson = typeManager.getMapper(typeContext).writeValueAsString(query);
        return new Request.Builder()
                .post(RequestBody.create(requestJson, MediaType.parse("application/json")))
                .url(url)
                .addHeader("Authorization", "Bearer %s".formatted(selfIssuedTokenJwt))
                .build();
    }

    private Result<List<VerifiablePresentationContainer>> parseResponse(JsonObject presentationResponseMessage) throws IOException {

        var presentationResponse = jsonLd.expand(presentationResponseMessage)
                .compose((expanded) -> transformerRegistry.transform(expanded, PresentationResponseMessage.class));

        if (presentationResponse.failed()) {
            return failure("Failed to deserialize presentation response. Details: %s".formatted(presentationResponse.getFailureDetail()));
        }

        var presentations = presentationResponse.getContent().getPresentation();
        if (presentations == null) {
            return success(List.of());
        }
        var vpResults = presentations.stream()
                .map(this::parseVpToken)
                .toList();

        if (vpResults.stream().anyMatch(AbstractResult::failed)) {
            return failure("One or more VP tokens could not be parsed. Details: %s".formatted(vpResults.stream().filter(Result::failed).map(AbstractResult::getFailureDetail).collect(Collectors.joining(","))));
        }

        return success(vpResults.stream().map(AbstractResult::getContent).toList());
    }

    private Result<VerifiablePresentationContainer> parseVpToken(Object vpObj) {
        if (vpObj == null) {
            return failure("The presentation response contains a null presentation");
        } else if (vpObj instanceof String) { // JWT VP
            return parseJwtVp(vpObj.toString());
        } else if (vpObj instanceof Map) { // LDP VP
            return parseLdpVp(vpObj);
        } else {
            return failure("Unknown VP format: " + vpObj.getClass());
        }
    }

    private Result<VerifiablePresentationContainer> parseLdpVp(Object vpObj) {
        var jsonObj = typeManager.getMapper(typeContext).convertValue(vpObj, JsonObject.class);
        var rawStr = jsonObj.toString();

        return jsonLd.expand(jsonObj)
                .compose(expanded -> transformerRegistry.transform(expanded, VerifiablePresentation.class))
                .map(vp -> new VerifiablePresentationContainer(rawStr, CredentialFormat.VC1_0_LD, vp));
    }

    private Result<VerifiablePresentationContainer> parseJwtVp(String rawJwt) {
        return transformerRegistry.transform(rawJwt, VerifiablePresentation.class)
                .map(pres -> {
                    var format = pres.getDataModelVersion() == DataModelVersion.V_2_0 ? CredentialFormat.VC2_0_JOSE : CredentialFormat.VC1_0_JWT;
                    return new VerifiablePresentationContainer(rawJwt, format, pres);
                });

    }

    private JsonObject createPresentationQuery(List<String> scopes) {
        var scopeArray = jsonFactory.createArrayBuilder();
        scopes.forEach(scopeArray::add);
        return jsonFactory.createObjectBuilder()
                .add(JsonLdKeywords.CONTEXT, jsonFactory.createArrayBuilder()
                        .add(VcConstants.PRESENTATION_EXCHANGE_URL)
                        .add(dcpContextUrl))
                .add("type", PresentationQueryMessage.PRESENTATION_QUERY_MESSAGE_TERM)
                .add("scope", scopeArray.build())
                .build();
    }

    private JsonObject createPresentationQuery(PresentationDefinition presentationDefinition) {
        var presentationObject = typeManager.getMapper(typeContext).convertValue(presentationDefinition, JsonObject.class);
        return jsonFactory.createObjectBuilder()
                .add(JsonLdKeywords.CONTEXT, jsonFactory.createArrayBuilder()
                        .add(dcpContextUrl))
                .add("type", PresentationQueryMessage.PRESENTATION_QUERY_MESSAGE_TERM)
                .add("presentationDefinition", presentationObject)
                .build();
    }

}
