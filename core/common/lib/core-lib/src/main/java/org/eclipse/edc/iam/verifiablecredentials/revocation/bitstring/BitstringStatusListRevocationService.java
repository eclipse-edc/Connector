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

import org.eclipse.edc.http.spi.EdcHttpClient;
import org.eclipse.edc.iam.did.spi.resolution.DidPublicKeyResolver;
import org.eclipse.edc.iam.verifiablecredentials.revocation.BaseRevocationListService;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.CredentialStatus;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.revocation.BitString;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.revocation.bitstringstatuslist.BitstringStatusListCredential;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.revocation.bitstringstatuslist.BitstringStatusListStatus;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.revocation.bitstringstatuslist.StatusMessage;
import org.eclipse.edc.spi.result.Result;
import org.eclipse.edc.token.spi.TokenValidationService;
import tools.jackson.databind.ObjectMapper;

import java.util.Collection;

import static org.eclipse.edc.spi.result.Result.success;

/**
 * StatusList revocation service implementing the <a href="https://www.w3.org/TR/vc-bitstring-status-list/">BitStringStatusList</a>
 * specification.
 */
public class BitstringStatusListRevocationService extends BaseRevocationListService<BitstringStatusListCredential, BitstringStatusListStatus> {

    /**
     * The minimum number of entries of a status list required by the specification, unless an ecosystem specification
     * sets a different lower bound.
     */
    public static final int DEFAULT_MINIMUM_NUMBER_OF_ENTRIES = 131_072;

    private final int minimumNumberOfEntries;

    public BitstringStatusListRevocationService(ObjectMapper mapper, long cacheValidity, Collection<String> acceptedContentTypes,
                                                EdcHttpClient httpClient, TokenValidationService tokenValidationService,
                                                DidPublicKeyResolver didPublicKeyResolver) {
        this(mapper, cacheValidity, acceptedContentTypes, httpClient, tokenValidationService, didPublicKeyResolver, DEFAULT_MINIMUM_NUMBER_OF_ENTRIES);
    }

    public BitstringStatusListRevocationService(ObjectMapper mapper, long cacheValidity, Collection<String> acceptedContentTypes,
                                                EdcHttpClient httpClient, TokenValidationService tokenValidationService,
                                                DidPublicKeyResolver didPublicKeyResolver, int minimumNumberOfEntries) {
        super(mapper, cacheValidity, acceptedContentTypes, httpClient, tokenValidationService, didPublicKeyResolver, BitstringStatusListCredential.class);
        this.minimumNumberOfEntries = minimumNumberOfEntries;
    }

    @Override
    protected Result<Void> preliminaryChecks(BitstringStatusListStatus credentialStatus) {
        if (credentialStatus.getStatusSize() > 1 && credentialStatus.getStatusMessage().isEmpty()) {
            return Result.failure("If statusSize is > 1, statusMessage must be present.");
        }
        return success();
    }

    @Override
    protected Result<String> getStatusEntryValue(BitstringStatusListStatus credentialStatus) {
        var bitStringCredentialResult = getCredential(credentialStatus.getStatusListCredential());
        if (bitStringCredentialResult.failed()) {
            return bitStringCredentialResult.mapEmpty();
        }
        var bitStringCredential = bitStringCredentialResult.getContent();

        var bitString = bitStringCredential.encodedList();

        var compressedBitstring = BitString.Parser.newInstance().parse(bitString);
        if (compressedBitstring.failed()) {
            return compressedBitstring.mapEmpty();
        }
        var bitstring = compressedBitstring.getContent();

        // the specification requires a minimum number of entries, so that a credential's status can't be told apart easily
        var statusSize = credentialStatus.getStatusSize();
        var numberOfEntries = bitstring.length() / statusSize;
        if (numberOfEntries < minimumNumberOfEntries) {
            return Result.failure("The status list has %d entries, fewer than the minimum of %d".formatted(numberOfEntries, minimumNumberOfEntries));
        }

        var index = credentialStatus.getStatusListIndex();
        if (index < 0 || index >= numberOfEntries) {
            return Result.failure("The status list index %d is outside the status list (size %d)".formatted(index, numberOfEntries));
        }

        var offset = index * statusSize;
        var value = 0;
        for (var i = 0; i < statusSize; i++) {
            value = (value << 1) | (bitstring.get(offset + i) ? 1 : 0);
        }

        var statusPurpose = credentialStatus.getStatusListPurpose();
        if (statusPurpose.equalsIgnoreCase("message")) {
            var statusCode = "0x" + Integer.toHexString(value);
            return success(credentialStatus.getStatusMessage().stream()
                    .filter(sm -> sm.status().equalsIgnoreCase(statusCode))
                    .findFirst()
                    .map(StatusMessage::message)
                    .orElse(statusPurpose));
        }

        return success(value == 0 ? null : statusPurpose);
    }

    @Override
    protected Result<Void> validateStatusPurpose(BitstringStatusListStatus credentialStatus) {
        var statusPurpose = credentialStatus.getStatusListPurpose();

        var credentialUrl = credentialStatus.getStatusListCredential();
        var statusListCredential = getCredential(credentialUrl);
        if (statusListCredential.failed()) {
            return statusListCredential.mapEmpty();
        }
        var credentialStatusPurpose = statusListCredential.getContent().statusPurpose();

        if (!statusPurpose.equalsIgnoreCase(credentialStatusPurpose)) {
            return Result.failure("Credential's statusPurpose value must match the statusPurpose of the Bitstring Credential: '%s' != '%s'".formatted(statusPurpose, credentialStatusPurpose));
        }

        return success();
    }

    @Override
    protected int getStatusIndex(BitstringStatusListStatus credentialStatus) {
        return credentialStatus.getStatusListIndex();
    }

    @Override
    protected BitstringStatusListStatus getCredentialStatus(CredentialStatus credentialStatus) {
        return BitstringStatusListStatus.from(credentialStatus);
    }

}
