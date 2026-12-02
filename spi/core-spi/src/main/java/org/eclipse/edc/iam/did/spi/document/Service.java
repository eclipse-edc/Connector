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

package org.eclipse.edc.iam.did.spi.document;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;

import static com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility.ANY;
import static com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility.NONE;

/**
 * A service entry of a DID document. The {@code type} is a string or a set of strings, the {@code serviceEndpoint} a
 * string, a map, or a set of strings and maps. Both are kept, and serialized, in the form they were read.
 */
@JsonAutoDetect(fieldVisibility = ANY, getterVisibility = NONE, isGetterVisibility = NONE, setterVisibility = NONE)
public class Service {
    private String id;
    private Object type;
    private Object serviceEndpoint;

    public Service() {
        // needed for JSON Deserialization
    }

    public Service(String id, String type, String serviceEndpoint) {
        this.id = id;
        this.type = type;
        this.serviceEndpoint = serviceEndpoint;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    /**
     * Returns the type, or the first one if the entry has several. Use {@link #getTypes()} to match a type.
     */
    public @Nullable String getType() {
        return getTypes().stream().findFirst().orElse(null);
    }

    public void setType(String type) {
        this.type = type;
    }

    public List<String> getTypes() {
        return strings(type);
    }

    /**
     * Returns the endpoint if it is a string, or the first string if it is a set. Endpoints in map form are not
     * returned.
     */
    public @Nullable String getServiceEndpoint() {
        return strings(serviceEndpoint).stream().findFirst().orElse(null);
    }

    public void setServiceEndpoint(String serviceEndpoint) {
        this.serviceEndpoint = serviceEndpoint;
    }

    private List<String> strings(Object value) {
        var values = value instanceof Collection<?> collection ? collection.stream() : Stream.ofNullable(value);
        return values.filter(String.class::isInstance).map(String.class::cast).toList();
    }
}
