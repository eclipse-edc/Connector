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
 *
 */

package org.eclipse.edc.iam.decentralizedclaims.transform.to;

import jakarta.json.JsonObject;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.Issuer;
import org.eclipse.edc.json.JsonMapperFactory;
import org.eclipse.edc.jsonld.spi.JsonLd;
import org.eclipse.edc.spi.types.TypeManager;
import org.eclipse.edc.transform.TransformerContextImpl;
import org.eclipse.edc.transform.TypeTransformerRegistryImpl;
import org.eclipse.edc.transform.spi.TransformerContext;
import org.eclipse.edc.transform.transformer.edc.to.JsonValueToGenericTypeTransformer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.net.URISyntaxException;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.edc.iam.decentralizedclaims.transform.TestData.EXAMPLE_VC_JSONLD;
import static org.eclipse.edc.iam.decentralizedclaims.transform.TestData.EXAMPLE_VC_JSONLD_ISSUER_IS_URL;
import static org.eclipse.edc.iam.decentralizedclaims.transform.TestData.EXAMPLE_VC_JSONLD_WITH_SCHEMA;
import static org.eclipse.edc.iam.decentralizedclaims.transform.TestData.EXAMPLE_VC_SUB_IS_ARRAY_JSONLD;
import static org.eclipse.edc.iam.verifiablecredentials.spi.VcConstants.VC_PREFIX;
import static org.eclipse.edc.jsonld.test.TestJsonLd.expand;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JsonObjectToVerifiableCredentialTransformerTest {
    public static final ObjectMapper OBJECT_MAPPER = JsonMapperFactory.defaultJsonMapper();
    private final TypeManager typeManager = mock();
    private TransformerContext context;
    private JsonObjectToVerifiableCredentialTransformer transformer;

    @BeforeEach
    void setUp() {
        transformer = new JsonObjectToVerifiableCredentialTransformer();
        var registry = new TypeTransformerRegistryImpl(mock());
        registry.register(new JsonObjectToCredentialSubjectTransformer());
        registry.register(new JsonObjectToCredentialStatusTransformer());
        registry.register(new JsonValueToGenericTypeTransformer(typeManager, "test"));
        registry.register(new JsonObjectToIssuerTransformer());
        registry.register(new JsonObjectToCredentialSchemaTransformer());
        registry.register(transformer);

        context = spy(new TransformerContextImpl(registry));
        when(typeManager.getMapper("test")).thenReturn(OBJECT_MAPPER);
    }

    @Test
    void transform() throws JacksonException {

        var jsonObj = OBJECT_MAPPER.readValue(EXAMPLE_VC_JSONLD, JsonObject.class);
        var vc = transformer.transform(expand(jsonObj, withCredentialsV2()), context);

        assertThat(vc).isNotNull();
        assertThat(vc.getCredentialSubject()).isNotNull().hasSize(1);
        assertThat(vc.getType()).hasSize(2).contains(VC_PREFIX + "VerifiableCredential");
        assertThat(vc.getDescription()).isNotNull();
        assertThat(vc.getName()).isNotNull();
        assertThat(vc.getCredentialStatus()).isNotNull();
        assertThat(vc.getIssuer()).isNotNull().extracting(Issuer::id).isEqualTo("https://university.example/issuers/565049");
        assertThat(vc.getIssuanceDate().isBefore(vc.getExpirationDate())).isTrue();
        verify(context, never()).reportProblem(anyString());
    }

    @Test
    void transform_credentialSubjectIsArray() throws JacksonException {

        var jsonObj = OBJECT_MAPPER.readValue(EXAMPLE_VC_SUB_IS_ARRAY_JSONLD, JsonObject.class);
        var vc = transformer.transform(expand(jsonObj, withCredentialsV2()), context);

        assertThat(vc).isNotNull();
        assertThat(vc.getCredentialSubject()).isNotNull().hasSize(2);
        assertThat(vc.getCredentialStatus()).hasSize(2);
        assertThat(vc.getType()).hasSize(2);
        assertThat(vc.getDescription()).isNotNull();
        assertThat(vc.getName()).isNotNull();
        assertThat(vc.getCredentialStatus()).isNotNull();
        assertThat(vc.getIssuer()).isNotNull().extracting(Issuer::id).isEqualTo("https://university.example/issuers/565049");
        verify(context, never()).reportProblem(anyString());
    }

    @Test
    void transform_issuerIsUrl() throws JacksonException {

        var jsonObj = OBJECT_MAPPER.readValue(EXAMPLE_VC_JSONLD_ISSUER_IS_URL, JsonObject.class);
        var vc = transformer.transform(expand(jsonObj, withCredentialsV2()), context);

        assertThat(vc).isNotNull();
        assertThat(vc.getCredentialSubject()).isNotNull().hasSize(1);
        assertThat(vc.getType()).hasSize(2);
        assertThat(vc.getDescription()).isNotNull();
        assertThat(vc.getName()).isNotNull();
        assertThat(vc.getCredentialStatus()).isNotNull();
        assertThat(vc.getIssuer()).isNotNull().extracting(Issuer::id).isEqualTo("https://university.example/issuers/565049");
        verify(context, never()).reportProblem(anyString());
    }

    @Test
    void transform_withCredentialSchema() throws JacksonException {
        var jsonObj = OBJECT_MAPPER.readValue(EXAMPLE_VC_JSONLD_WITH_SCHEMA, JsonObject.class);
        var vc = transformer.transform(expand(jsonObj, withCredentialsV2()), context);

        assertThat(vc).isNotNull();
        assertThat(vc.getCredentialSchema()).isNotNull().hasSize(2);
        verify(context, never()).reportProblem(anyString());
    }

    private static Consumer<JsonLd> withCredentialsV2() {
        return jsonLd -> {
            try {
                jsonLd.registerCachedDocument("https://www.w3.org/2018/credentials/v2",
                        Thread.currentThread().getContextClassLoader().getResource("document/credentials.v2.jsonld").toURI());
            } catch (URISyntaxException e) {
                throw new RuntimeException(e);
            }
        };
    }
}
