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

package org.eclipse.edc.iam.decentralizedclaims.transform.to;

import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import jakarta.json.JsonObject;
import org.eclipse.edc.iam.decentralizedclaims.transform.TestData;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.CredentialSubject;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.DataModelVersion;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.Issuer;
import org.eclipse.edc.iam.verifiablecredentials.spi.model.VerifiableCredential;
import org.eclipse.edc.json.JsonMapperFactory;
import org.eclipse.edc.jsonld.spi.JsonLd;
import org.eclipse.edc.junit.testfixtures.TestUtils;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.result.Result;
import org.eclipse.edc.spi.types.TypeManager;
import org.eclipse.edc.transform.spi.TransformerContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.eclipse.edc.iam.decentralizedclaims.transform.TestData.EXAMPLE_JWT_VP;
import static org.eclipse.edc.iam.decentralizedclaims.transform.TestData.EXAMPLE_JWT_VP_EMPTY_CREDENTIALS_ARRAY;
import static org.eclipse.edc.iam.decentralizedclaims.transform.TestData.EXAMPLE_JWT_VP_SINGLE_VC;
import static org.eclipse.edc.iam.decentralizedclaims.transform.TestData.EXAMPLE_JWT_VP_WITH_LDP_VC;
import static org.eclipse.edc.iam.decentralizedclaims.transform.TestData.EXMPLE_JWT_VP_NO_VP_CLAIM;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JwtToVerifiablePresentationTransformerTest {

    private static final ObjectMapper MAPPER = JsonMapperFactory.defaultJsonMapper();
    private final TypeManager typeManager = mock();
    private final TransformerContext context = mock();
    private final Monitor monitor = mock();
    private final JwtToVerifiableCredentialTransformer credentialTransformer = new JwtToVerifiableCredentialTransformer(monitor);
    private final JsonLd jsonLd = mock();
    private final JwtToVerifiablePresentationTransformer transformer = new JwtToVerifiablePresentationTransformer(monitor, typeManager, "test", jsonLd);

    @BeforeEach
    void setup() {
        when(context.transform(isA(String.class), eq(VerifiableCredential.class)))
                .thenAnswer(a -> credentialTransformer.transform(a.getArgument(0), context));

        when(typeManager.getMapper("test")).thenReturn(MAPPER);
    }

    @Test
    void transform_success() {
        var vp = transformer.transform(EXAMPLE_JWT_VP, context);
        assertThat(vp).isNotNull();
        assertThat(vp.getTypes()).containsExactlyInAnyOrder("VerifiablePresentation", "CredentialManagerPresentation");
        assertThat(vp.getCredentials()).hasSize(1).allSatisfy(vc -> {
            assertThat(vc.getCredentialSubject()).isNotEmpty();
            assertThat(vc.getType()).isNotEmpty();
        });
    }

    @Test
    @DisplayName("VP has a single 'verifiableCredential' (not an array)")
    void transform_success_singleCredential() {
        var vp = transformer.transform(EXAMPLE_JWT_VP_SINGLE_VC, context);
        assertThat(vp).isNotNull();
        assertThat(vp.getTypes()).containsExactlyInAnyOrder("VerifiablePresentation", "CredentialManagerPresentation");
        assertThat(vp.getCredentials()).hasSize(1)
                .doesNotContainNull()
                .allSatisfy(vc -> {
                    assertThat(vc.getCredentialSubject()).isNotEmpty();
                    assertThat(vc.getType()).isNotEmpty();
                });
    }

    @Test
    @DisplayName("JWT does not contain a 'vp' claim")
    void transform_noVpClaim() {
        var vp = transformer.transform(EXMPLE_JWT_VP_NO_VP_CLAIM, context);
        assertThat(vp).isNull();
        verify(context).reportProblem(eq("Could not parse VerifiablePresentation from JWT."));
    }


    @Test
    @DisplayName("VP claim contains an empty 'verifiableCredentials' array")
    void transform_vpClaimWithoutCredentials() {
        var vp = transformer.transform(EXAMPLE_JWT_VP_EMPTY_CREDENTIALS_ARRAY, context);
        assertThat(vp).isNotNull();
        assertThat(vp.getTypes()).containsExactlyInAnyOrder("VerifiablePresentation", "CredentialManagerPresentation");
        assertThat(vp.getCredentials()).isEmpty();
    }

    @Test
    @DisplayName("VP claim contains a single LDP-VC")
    void transform_containsLdpVc() throws JacksonException {
        when(jsonLd.expand(any()))
                .thenReturn(Result.success(JsonMapperFactory.defaultJsonMapper()
                        .readValue(TestUtils.getResourceFileContentAsString("expanded_vc.json"), JsonObject.class)));

        when(context.transform(isA(JsonObject.class), eq(VerifiableCredential.class)))
                .thenAnswer(a -> VerifiableCredential.Builder.newInstance().type("VerifiableCredential")
                        .credentialSubject(CredentialSubject.Builder.newInstance().id("test-subj").claim("key", "val").build())
                        .issuer(new Issuer("test-issuer", Map.of()))
                        .issuanceDate(Instant.now())
                        .build());


        var vp = transformer.transform(EXAMPLE_JWT_VP_WITH_LDP_VC, context);
        assertThat(vp).isNotNull();
        assertThat(vp.getTypes()).containsExactlyInAnyOrder("VerifiablePresentation", "CredentialManagerPresentation");
        assertThat(vp.getCredentials()).hasSize(1)
                .doesNotContainNull()
                .allSatisfy(vc -> {
                    assertThat(vc.getCredentialSubject()).isNotEmpty();
                    assertThat(vc.getType()).isNotEmpty();
                });
        verify(context, never()).reportProblem(anyString());
    }

    @Test
    @DisplayName("String is not a valid JWT")
    void transform_inputIsNotValidJwt() {
        assertThat(transformer.transform("foobar", context)).isNull();
        verify(context).reportProblem("Could not parse VerifiablePresentation from JWT.");
    }

    @DisplayName("VP is an EnvelopedVerifiablePresentation")
    @Test
    void transform_envelopedPresentation_noHolder() {
        var vp = transformer.transform(TestData.EXAMPLE_ENVELOPED_PRESENTATION, context);
        assertThat(vp).isNotNull();
        assertThat(vp.getHolder()).isNull();
        assertThat(vp.getTypes()).containsExactlyInAnyOrder("VerifiablePresentation");
        assertThat(vp.getCredentials()).hasSize(2)
                .allSatisfy(vc -> {

                    assertThat(vc.getCredentialSubject()).isNotEmpty();
                    assertThat(vc.getType()).containsExactlyInAnyOrder("ExampleDegreeCredential", "ExamplePersonCredential", "VerifiableCredential");
                });
        verify(context, never()).reportProblem(anyString());
    }

    @DisplayName("VP is an EnvelopedVerifiablePresentation with a holder property")
    @Test
    void transform_envelopedPresentation_withHolder() {

        var vp = transformer.transform(TestData.EXAMPLE_ENVELOPED_PRESENTATION_WITH_HOLDER, context);
        assertThat(vp).isNotNull();
        assertThat(vp.getHolder()).isNotNull().isEqualTo("did:web:example:holder");
        assertThat(vp.getTypes()).containsExactlyInAnyOrder("VerifiablePresentation");
        assertThat(vp.getCredentials()).hasSize(2)
                .allSatisfy(vc -> {

                    assertThat(vc.getCredentialSubject()).isNotEmpty();
                    assertThat(vc.getType()).containsExactlyInAnyOrder("ExampleDegreeCredential", "ExamplePersonCredential", "VerifiableCredential");
                });
        verify(context, never()).reportProblem(anyString());
    }

    @DisplayName("VP is EnvelopedVerifiablePresentation, VC is not enveloped")
    @Test
    void transform_envelopedPresentation_vcNotEnveloped() {
        var vp = transformer.transform(TestData.EXAMPLE_ENVELOPED_PRESENTATION_VC_NOT_ENVELOPED, context);
        assertThat(vp).isNotNull();
        assertThat(vp.getTypes()).containsExactlyInAnyOrder("VerifiablePresentation");
        assertThat(vp.getCredentials()).isEmpty();
        verify(context, atLeastOnce()).reportProblem(eq("Credential object is not a valid EnvelopedVerifiableCredential"));
    }

    @DisplayName("VP is the VP JWT itself, not wrapped in an EnvelopedVerifiablePresentation")
    @Test
    void transform_plainPresentation() throws ParseException {
        var vp = transformer.transform(plainPresentation(), context);
        assertThat(vp).isNotNull();
        assertThat(vp.getHolder()).isEqualTo("did:web:example:holder");
        assertThat(vp.getDataModelVersion()).isEqualTo(DataModelVersion.V_2_0);
        assertThat(vp.getTypes()).containsExactlyInAnyOrder("VerifiablePresentation");
        assertThat(vp.getCredentials()).hasSize(2)
                .allSatisfy(vc -> {
                    assertThat(vc.getCredentialSubject()).isNotEmpty();
                    assertThat(vc.getType()).containsExactlyInAnyOrder("ExampleDegreeCredential", "ExamplePersonCredential", "VerifiableCredential");
                });
        verify(context, never()).reportProblem(anyString());
    }

    @DisplayName("VP is the VP JWT itself, and its type is a list")
    @Test
    void transform_plainPresentation_typeList() throws ParseException {
        var claims = new JWTClaimsSet.Builder(SignedJWT.parse(plainPresentation()).getJWTClaimsSet())
                .claim("type", List.of("VerifiablePresentation", "ExamplePresentation"))
                .build();

        var vp = transformer.transform(unsignedJwt(claims), context);
        assertThat(vp).isNotNull();
        assertThat(vp.getTypes()).containsExactlyInAnyOrder("VerifiablePresentation", "ExamplePresentation");
        assertThat(vp.getCredentials()).hasSize(2);
        verify(context, never()).reportProblem(anyString());
    }

    @DisplayName("VCDM 2.0 JWT with an enveloped VC without type or id")
    @ParameterizedTest
    @MethodSource("incompleteEnvelopedCredentials")
    void transform_plainPresentation_incompleteEnvelopedCredential(Map<String, Object> credential, String problem) throws ParseException {
        var claims = new JWTClaimsSet.Builder(SignedJWT.parse(plainPresentation()).getJWTClaimsSet())
                .claim("verifiableCredential", List.of(credential))
                .build();

        assertThatNoException().isThrownBy(() -> transformer.transform(unsignedJwt(claims), context));
        verify(context).reportProblem(contains(problem));
    }

    private static Stream<Arguments> incompleteEnvelopedCredentials() {
        return Stream.of(
                Arguments.of(Map.of("id", "data:application/vc+jwt,ey"), "'type' must be an EnvelopedVerifiableCredential"),
                Arguments.of(Map.of("type", "EnvelopedVerifiableCredential"), "must have their VC token encoded in the 'id' property"),
                Arguments.of(Map.of("type", "EnvelopedVerifiableCredential", "id", 42), "must have their VC token encoded in the 'id' property")
        );
    }

    @DisplayName("VCDM 1.1 JWT with a VC that is neither a JWT nor a JSON object")
    @Test
    void transform_vcdm11_credentialOfUnknownShape() throws ParseException {
        var claims = new JWTClaimsSet.Builder(SignedJWT.parse(EXAMPLE_JWT_VP).getJWTClaimsSet())
                .claim("vp", Map.of("type", List.of("VerifiablePresentation"), "verifiableCredential", List.of(42)))
                .build();

        assertThatNoException().isThrownBy(() -> transformer.transform(unsignedJwt(claims), context));
        verify(context).reportProblem(contains("neither a JWT nor a JSON object"));
    }

    @DisplayName("VCDM 2.0 JWT is neither a VerifiablePresentation nor an EnvelopedVerifiablePresentation")
    @Test
    void transform_vcdm20_unknownType() throws ParseException {
        var claims = new JWTClaimsSet.Builder(SignedJWT.parse(plainPresentation()).getJWTClaimsSet())
                .claim("type", "ExamplePresentation")
                .build();

        assertThat(transformer.transform(unsignedJwt(claims), context)).isNull();
        verify(context).reportProblem(contains("Presentations secured with JOSE MUST be of type"));
    }

    @DisplayName("VCDM 2.0 JWT also contains a 'vp' claim")
    @Test
    void transform_vcdm20_withVpClaim() throws ParseException {
        var claims = new JWTClaimsSet.Builder(SignedJWT.parse(plainPresentation()).getJWTClaimsSet())
                .claim("vp", Map.of("type", List.of("VerifiablePresentation")))
                .build();

        assertThat(transformer.transform(unsignedJwt(claims), context)).isNull();
        verify(context).reportProblem(contains("JWT is not a presentation of either VCDM 1.1"));
    }

    @DisplayName("VCDM 1.1 JWT also contains a 'vc' claim")
    @Test
    void transform_vcdm11_withVcClaim() throws ParseException {
        var claims = new JWTClaimsSet.Builder(SignedJWT.parse(EXAMPLE_JWT_VP).getJWTClaimsSet())
                .claim("vc", Map.of("type", List.of("VerifiableCredential")))
                .build();

        assertThat(transformer.transform(unsignedJwt(claims), context)).isNull();
        verify(context).reportProblem(contains("JWT is not a presentation of either VCDM 1.1"));
    }

    @DisplayName("EnvelopedVerifiablePresentation contains a VP token that is not a VCDM 2.0 presentation")
    @Test
    void transform_vcdm20_envelopedNotVcdm20Presentation() throws ParseException {
        var innerClaims = new JWTClaimsSet.Builder(SignedJWT.parse(plainPresentation()).getJWTClaimsSet())
                .claim("vp", Map.of("type", List.of("VerifiablePresentation")))
                .build();
        var envelope = new JWTClaimsSet.Builder(SignedJWT.parse(TestData.EXAMPLE_ENVELOPED_PRESENTATION_WITH_HOLDER).getJWTClaimsSet())
                .claim("id", "data:application/vp+jwt," + unsignedJwt(innerClaims))
                .build();

        assertThat(transformer.transform(unsignedJwt(envelope), context)).isNull();
        verify(context).reportProblem(contains("The VP token of an EnvelopedVerifiablePresentation must be a VCDM 2.0 presentation"));
    }

    private String plainPresentation() throws ParseException {
        var envelopeId = SignedJWT.parse(TestData.EXAMPLE_ENVELOPED_PRESENTATION_WITH_HOLDER).getJWTClaimsSet().getStringClaim("id");
        return envelopeId.substring("data:application/vp+jwt,".length());
    }

    private String unsignedJwt(JWTClaimsSet claims) {
        var encoder = Base64.getUrlEncoder().withoutPadding();
        return encoder.encodeToString("{\"alg\":\"ES256\"}".getBytes(StandardCharsets.UTF_8)) + "." +
                encoder.encodeToString(claims.toString().getBytes(StandardCharsets.UTF_8)) + ".AAAA";
    }
}