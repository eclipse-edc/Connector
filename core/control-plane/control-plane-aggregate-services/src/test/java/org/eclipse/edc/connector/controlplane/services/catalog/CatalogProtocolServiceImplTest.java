/*
 *  Copyright (c) 2022 Bayerische Motoren Werke Aktiengesellschaft (BMW AG)
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Bayerische Motoren Werke Aktiengesellschaft (BMW AG) - initial API and implementation
 *       Cofinity-X - add participantId to DataspaceProfileContext
 *       Schaeffler AG - GetDspRequest refactor
 *
 */

package org.eclipse.edc.connector.controlplane.services.catalog;

import org.eclipse.edc.connector.controlplane.catalog.spi.CatalogRequestMessage;
import org.eclipse.edc.connector.controlplane.catalog.spi.DataService;
import org.eclipse.edc.connector.controlplane.catalog.spi.DataServiceRegistry;
import org.eclipse.edc.connector.controlplane.catalog.spi.Dataset;
import org.eclipse.edc.connector.controlplane.catalog.spi.DatasetRequestMessage;
import org.eclipse.edc.connector.controlplane.catalog.spi.DatasetResolver;
import org.eclipse.edc.connector.controlplane.catalog.spi.Distribution;
import org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolTokenValidator;
import org.eclipse.edc.participant.spi.ParticipantAgent;
import org.eclipse.edc.participantcontext.spi.identity.ParticipantIdentityResolver;
import org.eclipse.edc.participantcontext.spi.types.ParticipantContext;
import org.eclipse.edc.policy.model.Policy;
import org.eclipse.edc.spi.iam.TokenRepresentation;
import org.eclipse.edc.spi.query.Criterion;
import org.eclipse.edc.spi.query.QuerySpec;
import org.eclipse.edc.spi.result.ServiceFailure;
import org.eclipse.edc.spi.result.ServiceResult;
import org.eclipse.edc.transaction.spi.NoopTransactionContext;
import org.eclipse.edc.transaction.spi.TransactionContext;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static java.util.Collections.emptyMap;
import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.edc.junit.assertions.AbstractResultAssert.assertThat;
import static org.eclipse.edc.spi.query.Criterion.criterion;
import static org.eclipse.edc.spi.result.ServiceFailure.Reason.BAD_REQUEST;
import static org.eclipse.edc.spi.result.ServiceFailure.Reason.NOT_FOUND;
import static org.eclipse.edc.spi.result.ServiceFailure.Reason.UNAUTHORIZED;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CatalogProtocolServiceImplTest {

    private final DatasetResolver datasetResolver = mock();
    private final DataServiceRegistry dataServiceRegistry = mock();
    private final ProtocolTokenValidator protocolTokenValidator = mock();
    private final ParticipantIdentityResolver identityResolver = mock();
    private final TransactionContext transactionContext = spy(new NoopTransactionContext());
    private final ParticipantContext participantContext = ParticipantContext.Builder.newInstance()
            .id("participantContextId")
            .identity("participantId")
            .build();

    private final CatalogProtocolServiceImpl service = new CatalogProtocolServiceImpl(datasetResolver,
            dataServiceRegistry, protocolTokenValidator, identityResolver, transactionContext);

    private ParticipantAgent createParticipantAgent() {
        return new ParticipantAgent("identity", emptyMap(), emptyMap());
    }

    private Dataset createDataset() {
        var dataService = DataService.Builder.newInstance().build();
        var distribution = Distribution.Builder.newInstance().dataService(dataService).format("any").build();
        return Dataset.Builder.newInstance()
                .offer(UUID.randomUUID().toString(), Policy.Builder.newInstance().build())
                .distribution(distribution)
                .build();
    }

    private TokenRepresentation createTokenRepresentation() {
        return TokenRepresentation.Builder.newInstance().build();
    }

    @Nested
    class GetCatalog {

        @Test
        void shouldReturnCatalogWithConnectorDataServiceAndItsDataset() {
            var querySpec = QuerySpec.none();
            var message = CatalogRequestMessage.Builder.newInstance().protocol("protocol").querySpec(querySpec).build();
            var tokenRepresentation = createTokenRepresentation();
            var participantAgent = createParticipantAgent();
            var dataService = DataService.Builder.newInstance().build();
            var participantId = "participantId";

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), eq(message))).thenReturn(ServiceResult.success(participantAgent));
            when(dataServiceRegistry.getDataServices(any(), any())).thenReturn(List.of(dataService));
            when(datasetResolver.query(eq(participantContext), any(), any(), any())).thenReturn(Stream.of(createDataset()));
            when(identityResolver.getParticipantId(any(), any())).thenReturn(participantId);

            var result = service.getCatalog(participantContext, message, tokenRepresentation);

            assertThat(result).isSucceeded().satisfies(catalog -> {
                assertThat(catalog.getDataServices()).hasSize(1).first().isSameAs(dataService);
                assertThat(catalog.getDatasets()).hasSize(1);
                assertThat(catalog.getParticipantId()).isEqualTo(participantId);
            });
            verify(datasetResolver).query(eq(participantContext), eq(participantAgent), eq(querySpec), eq("protocol"));
            var inOrder = inOrder(protocolTokenValidator, transactionContext);
            inOrder.verify(protocolTokenValidator).verify(participantContext, tokenRepresentation, message);
            inOrder.verify(transactionContext).execute(any(TransactionContext.ResultTransactionBlock.class));
        }

        @Test
        void shouldFail_whenTokenValidationFails() {
            var querySpec = QuerySpec.none();
            var message = CatalogRequestMessage.Builder.newInstance().protocol("protocol").querySpec(querySpec).build();
            var tokenRepresentation = createTokenRepresentation();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), eq(message))).thenReturn(ServiceResult.unauthorized("unauthorized"));

            var result = service.getCatalog(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(UNAUTHORIZED);
            verify(transactionContext, never()).execute(any(TransactionContext.ResultTransactionBlock.class));
            verify(datasetResolver, never()).query(any(), any(), any(), any());
        }

        @Test
        void shouldQueryTheAssetIdAndThePublicProperties() {
            var querySpec = QuerySpec.Builder.newInstance()
                    .filter(List.of(
                            criterion("id", "=", "asset-id"),
                            criterion("https://w3id.org/edc/v0.0.1/ns/id", "=", "asset-id"),
                            criterion("region", "=", "eu"),
                            criterion("https://w3id.org/edc/v0.0.1/ns/region", "=", "eu"),
                            criterion("'https://w3id.org/edc/v0.0.1/ns/region'", "=", "eu"),
                            criterion("properties.'https://w3id.org/edc/v0.0.1/ns/region'", "=", "eu"),
                            criterion("properties.region", "=", "eu")))
                    .sortField("region")
                    .offset(5).limit(10)
                    .build();
            var message = CatalogRequestMessage.Builder.newInstance().protocol("protocol").querySpec(querySpec).build();
            var tokenRepresentation = createTokenRepresentation();
            when(protocolTokenValidator.verify(any(), any(), any())).thenReturn(ServiceResult.success(createParticipantAgent()));
            when(datasetResolver.query(any(), any(), any(), any())).thenReturn(Stream.empty());

            var result = service.getCatalog(participantContext, message, tokenRepresentation);

            assertThat(result).isSucceeded();
            verify(datasetResolver).query(eq(participantContext), any(), argThat(query -> {
                assertThat(query.getFilterExpression()).extracting(Criterion::getOperandLeft).containsExactly(
                        "id",
                        "https://w3id.org/edc/v0.0.1/ns/id",
                        "properties.'region'",
                        "properties.'https://w3id.org/edc/v0.0.1/ns/region'",
                        "properties.'https://w3id.org/edc/v0.0.1/ns/region'",
                        "properties.'https://w3id.org/edc/v0.0.1/ns/region'",
                        "properties.region");
                assertThat(query.getFilterExpression()).extracting(Criterion::getOperandRight).containsExactly("asset-id", "asset-id", "eu", "eu", "eu", "eu", "eu");
                assertThat(query.getSortField()).isEqualTo("properties.'region'");
                assertThat(query.getOffset()).isEqualTo(5);
                assertThat(query.getLimit()).isEqualTo(10);
                return true;
            }), eq("protocol"));
        }

        @ParameterizedTest
        @ValueSource(strings = {
                "privateProperties.'https://w3id.org/edc/v0.0.1/ns/key'",
                "dataAddress.'https://w3id.org/edc/v0.0.1/ns/baseUrl'",
                "dataAddress.properties.'https://w3id.org/edc/v0.0.1/ns/baseUrl'",
                "dataplaneMetadata",
                "participantContextId",
                "createdAt"
        })
        void shouldFail_whenTheFilterIsOnFieldsThatAreNotPartOfTheDataset(String field) {
            var querySpec = QuerySpec.Builder.newInstance().filter(criterion(field, "=", "any")).build();
            var message = CatalogRequestMessage.Builder.newInstance().protocol("protocol").querySpec(querySpec).build();

            var result = service.getCatalog(participantContext, message, createTokenRepresentation());

            assertThat(result).isFailed().satisfies(failure -> {
                assertThat(failure.getReason()).isEqualTo(BAD_REQUEST);
                assertThat(failure.getFailureDetail()).contains(field);
            });
            verify(protocolTokenValidator, never()).verify(any(), any(), any());
            verify(datasetResolver, never()).query(any(), any(), any(), any());
        }

        @ParameterizedTest
        @ValueSource(strings = {"privateProperties.'https://w3id.org/edc/v0.0.1/ns/key'", "createdAt"})
        void shouldSortByThePublicProperties(String sortField) {
            var querySpec = QuerySpec.Builder.newInstance().sortField(sortField).build();
            var message = CatalogRequestMessage.Builder.newInstance().protocol("protocol").querySpec(querySpec).build();
            when(protocolTokenValidator.verify(any(), any(), any())).thenReturn(ServiceResult.success(createParticipantAgent()));
            when(datasetResolver.query(any(), any(), any(), any())).thenReturn(Stream.empty());

            var result = service.getCatalog(participantContext, message, createTokenRepresentation());

            assertThat(result).isSucceeded();
            verify(datasetResolver).query(any(), any(), argThat(query -> query.getSortField().startsWith("properties.")), any());
        }
    }

    @Nested
    class GetDataset {

        @Test
        void shouldReturnDataset() {
            var tokenRepresentation = createTokenRepresentation();
            var participantAgent = createParticipantAgent();
            var dataset = createDataset();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any())).thenReturn(ServiceResult.success(participantAgent));
            when(datasetResolver.getById(eq(participantContext), any(), any(), any())).thenReturn(dataset);
            var message = DatasetRequestMessage.Builder.newInstance().datasetId("datasetId").protocol("protocol").build();

            var result = service.getDataset(participantContext, message, tokenRepresentation);

            assertThat(result).isSucceeded().isEqualTo(dataset);
            verify(datasetResolver).getById(participantContext, participantAgent, "datasetId", "protocol");
            var inOrder = inOrder(protocolTokenValidator, transactionContext);
            inOrder.verify(protocolTokenValidator).verify(participantContext, tokenRepresentation, message);
            inOrder.verify(transactionContext).execute(any(TransactionContext.ResultTransactionBlock.class));
        }

        @Test
        void shouldFail_whenDatasetIsNull() {
            var participantAgent = createParticipantAgent();
            var tokenRepresentation = createTokenRepresentation();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any())).thenReturn(ServiceResult.success(participantAgent));
            when(datasetResolver.getById(eq(participantContext), any(), any(), any())).thenReturn(null);
            var message = DatasetRequestMessage.Builder.newInstance().datasetId("datasetId").protocol("protocol").build();

            var result = service.getDataset(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(NOT_FOUND);
        }

        @Test
        void shouldFail_whenTokenValidationFails() {
            var tokenRepresentation = createTokenRepresentation();

            when(protocolTokenValidator.verify(eq(participantContext), eq(tokenRepresentation), any())).thenReturn(ServiceResult.unauthorized("unauthorized"));

            var message = DatasetRequestMessage.Builder.newInstance().datasetId("datasetId").protocol("protocol").build();

            var result = service.getDataset(participantContext, message, tokenRepresentation);

            assertThat(result).isFailed().extracting(ServiceFailure::getReason).isEqualTo(UNAUTHORIZED);
            verify(transactionContext, never()).execute(any(TransactionContext.ResultTransactionBlock.class));
            verify(datasetResolver, never()).getById(any(), any(), any(), any());
        }
    }
}
