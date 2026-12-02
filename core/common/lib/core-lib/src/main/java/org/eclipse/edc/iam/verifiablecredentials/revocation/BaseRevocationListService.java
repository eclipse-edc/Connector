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

package org.eclipse.edc.iam.verifiablecredentials.revocation;

import jakarta.ws.rs.core.MediaType;
import okhttp3.Request;
import okhttp3.Response;
import org.eclipse.edc.http.spi.EdcHttpClient;
import org.eclipse.edc.http.spi.EdcHttpClientException;
import org.eclipse.edc.iam.did.spi.resolution.DidPublicKeyResolver;
import org.eclipse.edc.iam.verifiablecredentials.spi.RevocationListService;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.CredentialStatus;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.VerifiableCredential;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.revocation.BitString;
import org.eclipse.edc.spi.EdcException;
import org.eclipse.edc.spi.result.AbstractResult;
import org.eclipse.edc.spi.result.Result;
import org.eclipse.edc.token.spi.TokenValidationService;
import org.eclipse.edc.util.collection.Cache;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import static org.eclipse.edc.http.spi.FallbackFactories.retryWhenStatusNot2xxOr4xx;
import static org.eclipse.edc.iam.did.spi.document.VerificationRelationship.ASSERTION_METHOD;

/**
 * Service to check if a particular {@link VerifiableCredential} is "valid", where "validity" is defined as not revoked and not suspended nor having
 * any other status. Credentials that don't have a {@code credentialStatus} object are deemed "valid" as well.
 * <p>
 * To achieve that, the {@link VerifiableCredential#getCredentialStatus()} object is inspected and checked against the status list credential referenced therein.
 * <p>
 * To limit traffic on the actual StatusList credential, it is cached in a thread-safe {@link Map}, and only re-downloaded if the cache is expired.
 * <p>
 * Currently, StatusList2021 and BitStringStatusList are supported.
 */
public abstract class BaseRevocationListService<C extends VerifiableCredential, S> implements RevocationListService {
    private static final String VC_CLAIM = "vc";
    private final Cache<String, C> statusListCredentialCache;
    private final Collection<String> acceptedContentTypes;
    private final EdcHttpClient httpClient;
    private final Class<C> credentialClass;
    private final ObjectMapper objectMapper;
    private TokenValidationService tokenValidationService;
    private DidPublicKeyResolver didPublicKeyResolver;

    protected BaseRevocationListService(ObjectMapper mapper, long cacheValidity, Collection<String> acceptedContentTypes,
                                        EdcHttpClient httpClient, TokenValidationService tokenValidationService,
                                        DidPublicKeyResolver didPublicKeyResolver, Class<C> credentialClass) {
        this.objectMapper = mapper.rebuild()
                                    .enable(DeserializationFeature.ACCEPT_SINGLE_VALUE_AS_ARRAY) // technically, credential subjects and credential status can be objects AND Arrays
                                    .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES) // let's make sure this is disabled, because the "@context" would cause problems
                                    .build();
        statusListCredentialCache = new Cache<>(this::downloadStatusListCredential, cacheValidity);
        this.acceptedContentTypes = acceptedContentTypes;
        this.httpClient = httpClient;
        this.tokenValidationService = tokenValidationService;
        this.didPublicKeyResolver = didPublicKeyResolver;
        this.credentialClass = credentialClass;
    }

    @Override
    public Result<Void> checkValidity(CredentialStatus credential) {
        return parseCredentialStatus(credential).compose(this::checkStatus);
    }

    @Override
    public Result<String> getStatusPurpose(VerifiableCredential credential) {
        if (credential.getCredentialStatus().isEmpty()) {
            return Result.success(null);
        }

        var res = credential.getCredentialStatus().stream()
                          .map(this::parseCredentialStatus)
                          .map(parsed -> parsed.compose(status -> preliminaryChecks(status).compose(v -> getStatusEntryValue(status))))
                          .collect(Collectors.groupingBy(AbstractResult::succeeded));

        if (res.containsKey(false)) { //if any failed
            return Result.failure(res.get(false).stream().map(AbstractResult::getFailureDetail).toList());
        }

        var list = res.get(true).stream()
                           .filter(r -> r.getContent() != null)
                           .map(AbstractResult::getContent).toList();

        return list.isEmpty() ? Result.success(null) : Result.success(String.join(", ", list));
    }

    private Result<Void> checkStatus(S credentialStatus) {
        return preliminaryChecks(credentialStatus)
                       .compose(v -> validateStatusPurpose(credentialStatus))
                       .compose(v -> getStatusEntryValue(credentialStatus))
                       .compose(status -> status != null ?
                                                  Result.failure("Credential status is '%s', status at index %d is '1'".formatted(status, getStatusIndex(credentialStatus))) :
                                                  Result.success());
    }

    /**
     * Converts the credentialStatus object of the VC, reporting an invalid one as a failure.
     */
    private Result<S> parseCredentialStatus(CredentialStatus credentialStatus) {
        try {
            return Result.success(getCredentialStatus(credentialStatus));
        } catch (IllegalArgumentException ex) {
            return Result.failure("Invalid credentialStatus: %s".formatted(ex.getMessage()));
        }
    }

    /**
     * Checks that the status list contains the given index.
     *
     * @param bitString the status list
     * @param index     the statusListIndex of the VC's credentialStatus object
     * @return A failure if the index is outside the list
     */
    protected Result<Void> checkIndex(BitString bitString, int index) {
        if (index < 0 || index >= bitString.length()) {
            return Result.failure("The status list index %d is outside the status list (size %d)".formatted(index, bitString.length()));
        }
        return Result.success();
    }

    /**
     * Hook to perform some preliminary checks before the actual status list validation is performed. Use this method to
     * perform length checks, shape validation, etc.
     *
     * @param credentialStatus the credentialStatus object of the VC (not the StatusList credential!)
     * @return A {@link Result} indicating the outcome of the preliminary checks.
     */
    protected Result<Void> preliminaryChecks(S credentialStatus) {
        return Result.success();
    }

    /**
     * Gets a statuslist credential from the cache, of if it's not there yet, downloads it.
     *
     * @param credentialUrl the URL from where to download the cred
     * @return the VerifiableCredential, or a failure if it could not be downloaded or read
     */
    protected Result<C> getCredential(String credentialUrl) {
        try {
            var credential = statusListCredentialCache.get(credentialUrl);
            // credential is cached, but expired -> download again
            if (credential != null && credential.getExpirationDate() != null && credential.getExpirationDate().isBefore(Instant.now())) {
                statusListCredentialCache.evict(credentialUrl);
            }
            return Result.success(statusListCredentialCache.get(credentialUrl));
        } catch (StatusListUnavailableException ex) {
            // the status list could not be obtained now: the status is undetermined, and a later check may succeed
            return Result.retryableFailure(ex.getMessage());
        } catch (IllegalArgumentException | EdcException ex) {
            // reported as a failure rather than thrown, so that callers can treat the status as undetermined
            return Result.failure(ex.getMessage());
        }
    }

    /**
     * Obtains the status purpose for a particular credentialStatus entry if it is set, otherwise returns a successful result with a {@code null} content.
     * So, a successful result with a non-null content indicates, that the respective credentialStatus is set.
     *
     * @param credentialStatus the credentialStatus object of the VC (not the StatusList credential!)
     */
    protected abstract Result<String> getStatusEntryValue(S credentialStatus);

    /**
     * Validates, that the statusPurpose of the credentialStatus is equal to the one found in the StatusList Credential
     *
     * @param credentialStatus the credentialStatus object of the VC (not the StatusList credential!)
     */
    protected abstract Result<Void> validateStatusPurpose(S credentialStatus);

    /**
     * Gets the {@code statusIndex} entry of the VC's credentialStatus object.
     *
     * @param credentialStatus the credentialStatus object of the VC (not the StatusList credential!)
     * @return the statusIndex entry
     */
    protected abstract int getStatusIndex(S credentialStatus);


    /**
     * Converts the generic {@link CredentialStatus} into a specific credentialStatus that is used by the concrete status list
     * implementation.
     *
     * @param credentialStatus The generic {@link CredentialStatus}
     * @return A specific credential status object
     */
    protected abstract S getCredentialStatus(CredentialStatus credentialStatus);

    private C downloadStatusListCredential(String credentialUrl) {
        var acceptHeader = String.join(",", acceptedContentTypes);
        var request = new Request.Builder()
                              .url(credentialUrl)
                              .header("Accept", acceptHeader)
                              .get()
                              .build();
        // only transient failures are retried according to the retry policy: server errors (5xx) and connection failures,
        // e.g. while the status list service restarts. Client errors (4xx, e.g. 400 or 404) are returned right away, as
        // retrying would not change the outcome
        try (var response = httpClient.execute(request, List.of(retryWhenStatusNot2xxOr4xx()))) {
            if (response.isSuccessful()) {
                var credential = parseStatusListCredentialResponse(response, acceptHeader);
                if (credential == null || credential.getCredentialSubject().isEmpty()) {
                    // e.g. a JWT that is valid, but contains no credential
                    throw new IllegalArgumentException("Failed to read status list credential from " + credentialUrl + ": it contains no credentialSubject");
                }
                return credential;
            }
            throw new IllegalArgumentException("Failed to download status list credential from " + credentialUrl + ": " + response.code() + " " + response.message());
        } catch (EdcHttpClientException e) {
            // all retries are exhausted (server error, or no response at all). The exception message would carry the
            // entire response body, so only the status code is reported, if there was a response at all
            var reason = e.getStatusCode() > 0 ? String.valueOf(e.getStatusCode()) : e.getMessage();
            throw new StatusListUnavailableException("Failed to download status list credential from " + credentialUrl + ": " + reason);
        } catch (JacksonException e) {
            // the response body is not a status list credential, or a value of it is malformed
            throw new EdcException("Failed to read status list credential from " + credentialUrl + ": " + e.getMessage(), e);
        } catch (IOException e) {
            // the connection failed, or the response body could not be read
            throw new StatusListUnavailableException("Failed to download status list credential from " + credentialUrl + ": " + e.getMessage());
        }
    }

    private C parseStatusListCredentialResponse(Response response, String acceptHeader) throws IOException {
        if (acceptHeader.equals(MediaType.APPLICATION_JSON)) {
            return objectMapper.readValue(response.body().byteStream(), credentialClass);
        }

        // a status list credential is a credential, so it must be signed with an assertion key of its issuer
        var result = tokenValidationService.validate(response.body().string(), keyId -> didPublicKeyResolver.resolveKey(keyId, ASSERTION_METHOD), List.of());
        if (result.failed()) {
            throw new IllegalArgumentException("Validation of status list credential JWT failed.");
        }

        // a VC 1.1 JWT contains the credential in its "vc" claim, whereas the payload of a VCDM 2.0 credential that is
        // secured with JOSE (VC-JOSE-COSE) is the credential itself
        var claims = result.getContent();
        var vc = Optional.ofNullable(claims.getClaim(VC_CLAIM)).orElseGet(claims::getClaims);
        return objectMapper.convertValue(vc, credentialClass);
    }

    /**
     * The status list credential could not be obtained now, e.g. because its host is not reachable or answers with a
     * server error. Unlike a status list that is not found or malformed, a later attempt may succeed.
     */
    private static class StatusListUnavailableException extends EdcException {
        StatusListUnavailableException(String message) {
            super(message);
        }
    }
}
