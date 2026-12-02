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

package org.eclipse.edc.iam.did.web.resolution;

import java.net.MalformedURLException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Objects;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

@SuppressWarnings("HttpUrlsUsage")
class WebDidUrlResolver implements UnaryOperator<String> {
    private static final String DID_SCHEME = "did";
    private static final String DID_METHOD_PREFIX = "web:";
    private static final String DID_DOCUMENT = "did.json";
    private static final String WELL_KNOWN = "/.well-known";
    private static final Pattern ENCODED_PORT_SEPARATOR = Pattern.compile("%3A", Pattern.CASE_INSENSITIVE);
    /**
     * The characters of a method-specific identifier: idchar ({@code ALPHA / DIGIT / "." / "-" / "_" / pct-encoded}) and
     * the colon that separates its segments.
     */
    private static final Pattern IDENTIFIER_CHARACTERS = Pattern.compile("[A-Za-z0-9._:%-]+");
    private static final Pattern INCOMPLETE_PERCENT_ENCODING = Pattern.compile("%(?![0-9A-Fa-f]{2})");

    private final String scheme;

    /**
     * Constructor for {@link WebDidUrlResolver}.
     *
     * @param useHttpsSchema if true then use {@code https} as url scheme, otherwise uses {@code http} scheme.
     */
    WebDidUrlResolver(boolean useHttpsSchema) {
        scheme = useHttpsSchema ? "https" : "http";
    }

    /**
     * Converts a Web DID to a URL according to the Web DID specification.
     * <p>
     * To follow the specification, the {@code useHttpsScheme} parameter must be set to {@code true}.
     * The {@code false} value can be used for integration testing.
     *
     * @param did Decentralized identifier in {@code "did:web:..."} format
     * @return DID Document URL corresponding to {@code did}
     * @throws IllegalArgumentException if {@code did} has invalid format
     * @throws NullPointerException     if {@code did} is {@code null}
     * @see <a href="https://w3c-ccg.github.io/did-method-web/#read-resolve">did:web Method Specification: Read (Resolve)</a>
     */
    @Override
    public String apply(String did) {
        Objects.requireNonNull(did, "did");
        try {
            var identifier = extractIdentifier(did);
            var separator = identifier.indexOf(':');
            // only the port colon of the domain is percent-decoded, path segments are used as they are
            var domain = ENCODED_PORT_SEPARATOR.matcher(separator < 0 ? identifier : identifier.substring(0, separator)).replaceAll(":");
            var path = separator < 0 ? WELL_KNOWN : "/" + identifier.substring(separator + 1).replace(':', '/');
            var url = scheme + "://" + domain + path + "/" + DID_DOCUMENT;
            new URI(url).toURL();
            return url;
        } catch (MalformedURLException | URISyntaxException e) {
            throw new IllegalArgumentException(e);
        }
    }

    private boolean isValid(String identifier) {
        return IDENTIFIER_CHARACTERS.matcher(identifier).matches() &&
                !INCOMPLETE_PERCENT_ENCODING.matcher(identifier).find() &&
                !identifier.startsWith(":") && !identifier.endsWith(":") && !identifier.contains("::");
    }

    private String extractIdentifier(String did) throws URISyntaxException {
        var uri = new URI(did);
        if (!DID_SCHEME.equalsIgnoreCase(uri.getScheme())) {
            throw new IllegalArgumentException("Invalid DID scheme: " + uri.getScheme());
        }

        var part = uri.getRawSchemeSpecificPart();
        if (!part.startsWith(DID_METHOD_PREFIX)) {
            throw new IllegalArgumentException("Invalid DID format, the URN must specify the 'web' DID Method: " + did);
        } else if (part.endsWith(":")) {
            throw new IllegalArgumentException("Invalid DID format, the URN must not end with ':': " + did);
        }

        var identifier = part.substring(DID_METHOD_PREFIX.length());
        if (uri.getRawFragment() != null || !isValid(identifier)) {
            throw new IllegalArgumentException("Invalid DID format, the identifier contains characters that are not allowed in a DID: " + did);
        }
        return identifier;
    }
}
