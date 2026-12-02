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

package org.eclipse.edc.iam.did.spi.resolution;

import org.eclipse.edc.iam.did.spi.document.VerificationRelationship;
import org.eclipse.edc.keys.spi.PublicKeyResolver;
import org.eclipse.edc.runtime.metamodel.annotation.ExtensionPoint;
import org.eclipse.edc.spi.result.Result;

import java.security.PublicKey;

/**
 * Specialized version of {@link PublicKeyResolver} which can be injected in the runtime
 * as dependency, and specific to public keys resolvable with did urls.
 */
@ExtensionPoint
public interface DidPublicKeyResolver extends PublicKeyResolver {

    /**
     * Resolves the public key of a verification method, if the DID document lists that method under the given
     * verification relationship. {@link #resolveKey(String)} does not look at the relationships, so it must not be used
     * to verify data that is bound to a purpose, e.g. a credential or a presentation.
     *
     * @param id           the DID URL of the verification method
     * @param relationship the relationship that the verification method must have
     * @return the key, a failure if it cannot be resolved or if the verification method does not have the relationship
     */
    Result<PublicKey> resolveKey(String id, VerificationRelationship relationship);
}
