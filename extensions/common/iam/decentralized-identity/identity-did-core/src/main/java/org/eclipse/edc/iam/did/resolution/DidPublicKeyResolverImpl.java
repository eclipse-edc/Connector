/*
 *  Copyright (c) 2021 Microsoft Corporation
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Microsoft Corporation - initial API and implementation
 *
 */

package org.eclipse.edc.iam.did.resolution;

import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKParameterNames;
import org.eclipse.edc.iam.did.spi.document.DidDocument;
import org.eclipse.edc.iam.did.spi.document.VerificationMethod;
import org.eclipse.edc.iam.did.spi.document.VerificationRelationship;
import org.eclipse.edc.iam.did.spi.resolution.DidPublicKeyResolver;
import org.eclipse.edc.iam.did.spi.resolution.DidResolverRegistry;
import org.eclipse.edc.keys.AbstractPublicKeyResolver;
import org.eclipse.edc.keys.spi.KeyParserRegistry;
import org.eclipse.edc.spi.result.Result;
import org.jetbrains.annotations.Nullable;

import java.security.PublicKey;
import java.text.ParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

import static java.lang.String.format;
import static java.util.Collections.emptyList;
import static org.eclipse.edc.iam.did.spi.document.DidConstants.ALLOWED_VERIFICATION_TYPES;

public class DidPublicKeyResolverImpl extends AbstractPublicKeyResolver implements DidPublicKeyResolver {

    /**
     * A DID, without the path, query and fragment a DID URL may add to it.
     */
    private static final Pattern PATTERN_DID = Pattern.compile("did:[a-z0-9]+:[^/?#]+");
    private final DidResolverRegistry resolverRegistry;

    public DidPublicKeyResolverImpl(KeyParserRegistry registry, DidResolverRegistry resolverRegistry) {
        super(registry);
        this.resolverRegistry = resolverRegistry;
    }

    @Override
    public Result<PublicKey> resolveKey(String id, VerificationRelationship relationship) {
        return parseKey(id, resolveInternal(id, Objects.requireNonNull(relationship, "relationship")));
    }

    @Override
    protected Result<String> resolveInternal(String id) {
        return resolveInternal(id, null);
    }

    private Result<String> resolveInternal(String id, @Nullable VerificationRelationship relationship) {
        if (id == null) {
            return Result.failure("The provided DID is null");
        }

        // the DID of a DID URL ends at the first '/', '?' or '#'
        var didEnd = IntStream.range(0, id.length()).filter(i -> "/?#".indexOf(id.charAt(i)) >= 0).findFirst().orElse(id.length());
        var did = id.substring(0, didEnd);
        if (!PATTERN_DID.matcher(did).matches()) {
            return Result.failure("The given ID must conform to 'did:method:identifier[#fragment]' but did not");
        }
        if (didEnd < id.length() && id.charAt(didEnd) != '#') {
            return Result.failure("DID URLs with a path or a query do not identify a verification method: " + id);
        }
        var key = didEnd < id.length() ? id.substring(didEnd + 1) : null;

        return resolveDidPublicKey(did, id, key, relationship);
    }

    private Result<String> resolveDidPublicKey(String didUrl, String verificationMethodUrl, @Nullable String keyId, @Nullable VerificationRelationship relationship) {
        var didResult = resolverRegistry.resolve(didUrl);
        if (didResult.failed()) {
            return didResult.mapFailure();
        }

        var didDocument = didResult.getContent();
        var verificationMethods = validVerificationMethods(didDocument);
        if (verificationMethods.isEmpty()) {
            return Result.failure(format("DID document with id %s does not contain any supported Verification Method", didDocument.getId()));
        }

        // without a key ID the DID itself must identify the key, which it does only if the DID document contains a single
        // verification method, of whatever type
        if (keyId == null && didDocument.getVerificationMethod().size() > 1) {
            return Result.failure("The key ID ('kid') is mandatory if DID contains >1 verification methods.");
        }

        // if there are more than 1 verification methods with the same ID
        if (verificationMethods.stream().map(vm -> absoluteId(didUrl, vm.getId())).distinct().count() != verificationMethods.size()) {
            return Result.failure("Every verification method must have a unique ID");
        }

        // the relationship is checked for the verification method that was selected, it does not take part in the selection
        var verificationMethod = selectVerificationMethod(verificationMethods, verificationMethodUrl, keyId)
                .compose(vm -> relationship == null || hasRelationship(didDocument, didUrl, vm, relationship) ? Result.success(vm) :
                        Result.failure("The verification method is not listed in the '%s' section of the DID document '%s'".formatted(relationship.property(), didUrl)));
        return verificationMethod.compose(vm -> {
            if (vm.getPublicKeyJwk() == null) {
                return Result.failure("The verification method '%s' has no 'publicKeyJwk', other key formats are not supported".formatted(vm.getId()));
            }
            var key = new HashMap<>(vm.getPublicKeyJwk());
            key.put(JWKParameterNames.KEY_ID, vm.getId());
            try {
                return Result.success(JWK.parse(key).toJSONString());
            } catch (ParseException e) {
                return Result.failure("Error parsing DID Verification Method: " + e);
            }

        });
    }

    private Result<VerificationMethod> selectVerificationMethod(List<VerificationMethod> verificationMethods, String verificationMethodUrl, @Nullable String keyId) {
        if (keyId == null) {
            return Result.success(verificationMethods.get(0));
        }
        // look up VerificationMethods by key ID or didUrl + key ID
        return verificationMethods.stream().filter(vm -> vm.getId().equals(keyId) || vm.getId().equals(verificationMethodUrl))
                .findFirst()
                .map(Result::success)
                .orElseGet(() -> Result.failure("No verification method found with key ID '%s'".formatted(keyId)));
    }

    private List<VerificationMethod> validVerificationMethods(DidDocument didDocument) {
        if (didDocument.getVerificationMethod() == null) {
            return emptyList();
        }
        return didDocument.getVerificationMethod().stream()
                .filter(vm -> ALLOWED_VERIFICATION_TYPES.contains(vm.getType()))
                .toList();
    }

    /**
     * A relationship lists verification methods by their ID. Both the ID of a verification method and its reference in
     * a relationship may be relative to the DID, so they are compared as absolute DID URLs.
     */
    private boolean hasRelationship(DidDocument didDocument, String didUrl, VerificationMethod verificationMethod, VerificationRelationship relationship) {
        var verificationMethodId = absoluteId(didUrl, verificationMethod.getId());
        return relationship.verificationMethodIds(didDocument).stream()
                .filter(Objects::nonNull)
                .anyMatch(reference -> absoluteId(didUrl, reference).equals(verificationMethodId));
    }

    // If the verification method id is relative uri we map it to didUrl + id
    private String absoluteId(String didUrl, String verificationMethodId) {
        return verificationMethodId.startsWith(didUrl) ? verificationMethodId : didUrl + verificationMethodId;
    }
}
