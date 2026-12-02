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

package org.eclipse.edc.iam.did.spi.document;

import java.util.List;
import java.util.function.Function;

/**
 * The verification relationships of a {@link DidDocument}, each with the name of its DID document property. A relationship
 * states the purpose that the verification methods listed under it may be used for.
 */
public enum VerificationRelationship {

    AUTHENTICATION("authentication", DidDocument::getAuthentication),
    ASSERTION_METHOD("assertionMethod", DidDocument::getAssertionMethod),
    CAPABILITY_INVOCATION("capabilityInvocation", DidDocument::getCapabilityInvocation);

    private final String property;
    private final Function<DidDocument, List<String>> verificationMethodIds;

    VerificationRelationship(String property, Function<DidDocument, List<String>> verificationMethodIds) {
        this.property = property;
        this.verificationMethodIds = verificationMethodIds;
    }

    public String property() {
        return property;
    }

    /**
     * Returns the IDs of the verification methods that the DID document lists under this relationship.
     */
    public List<String> verificationMethodIds(DidDocument document) {
        return verificationMethodIds.apply(document);
    }
}
