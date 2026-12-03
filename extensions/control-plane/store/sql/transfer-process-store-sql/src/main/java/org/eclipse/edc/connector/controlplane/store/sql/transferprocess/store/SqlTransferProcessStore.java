/*
 *  Copyright (c) 2020 - 2022 Microsoft Corporation
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Microsoft Corporation - initial API and implementation
 *       Mercedes-Benz Tech Innovation GmbH - connector id removal
 *
 */

package org.eclipse.edc.connector.controlplane.store.sql.transferprocess.store;

import org.eclipse.edc.connector.controlplane.asset.spi.domain.DataplaneMetadata;
import org.eclipse.edc.connector.controlplane.store.sql.transferprocess.store.schema.TransferProcessStoreStatements;
import org.eclipse.edc.connector.controlplane.transfer.spi.store.TransferProcessStore;
import org.eclipse.edc.connector.controlplane.transfer.spi.types.TransferProcess;
import org.eclipse.edc.spi.entity.ProtocolMessages;
import org.eclipse.edc.spi.persistence.EdcPersistenceException;
import org.eclipse.edc.spi.query.Criterion;
import org.eclipse.edc.spi.query.QuerySpec;
import org.eclipse.edc.spi.result.StoreResult;
import org.eclipse.edc.sql.QueryExecutor;
import org.eclipse.edc.sql.lease.StatefulEntityWriteCheck;
import org.eclipse.edc.sql.store.AbstractSqlStore;
import org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry;
import org.eclipse.edc.transaction.spi.TransactionContext;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static java.lang.String.format;
import static java.util.stream.Collectors.toList;
import static org.eclipse.edc.spi.query.Criterion.criterion;

/**
 * Implementation of the {@link TransferProcessStore} based on SQL.
 * The lease is stored directly on the transfer process row, entities are fetched with {@code FOR UPDATE SKIP LOCKED}
 * so that concurrent runtimes never lease the same transfer process.
 */
public class SqlTransferProcessStore extends AbstractSqlStore implements TransferProcessStore {

    public static final Duration DEFAULT_LEASE_DURATION = Duration.ofSeconds(60);

    private final TransferProcessStoreStatements statements;
    private final String leaseHolder;
    private final Clock clock;
    private final Duration leaseDuration;
    private final StatefulEntityWriteCheck writeCheck;

    public SqlTransferProcessStore(DataSourceRegistry dataSourceRegistry, String datasourceName,
                                   TransactionContext transactionContext, Supplier<ObjectMapper> objectMapperSupplier,
                                   TransferProcessStoreStatements statements, QueryExecutor queryExecutor,
                                   String leaseHolder, Clock clock) {
        this(dataSourceRegistry, datasourceName, transactionContext, objectMapperSupplier, statements, queryExecutor, leaseHolder, clock, DEFAULT_LEASE_DURATION);
    }

    public SqlTransferProcessStore(DataSourceRegistry dataSourceRegistry, String datasourceName,
                                   TransactionContext transactionContext, Supplier<ObjectMapper> objectMapperSupplier,
                                   TransferProcessStoreStatements statements, QueryExecutor queryExecutor,
                                   String leaseHolder, Clock clock, Duration leaseDuration) {
        super(dataSourceRegistry, datasourceName, transactionContext, objectMapperSupplier, queryExecutor);
        this.statements = statements;
        this.leaseHolder = leaseHolder;
        this.clock = clock;
        this.leaseDuration = leaseDuration;
        this.writeCheck = new StatefulEntityWriteCheck(queryExecutor, statements, statements.getTransferProcessTableName(), leaseHolder, clock);
    }

    @Override
    public @Nullable TransferProcess findById(String id) {
        return transactionContext.execute(() -> {
            try (var connection = getConnection()) {
                return findByIdInternal(connection, id);
            } catch (SQLException e) {
                throw new EdcPersistenceException(e);
            }
        });
    }

    @Override
    public @NotNull List<TransferProcess> nextNotLeased(int max, Criterion... criteria) {
        return transactionContext.execute(() -> {
            var filter = Arrays.stream(criteria).collect(toList());
            var querySpec = QuerySpec.Builder.newInstance().filter(filter).sortField("stateTimestamp").limit(max).build();
            var statement = statements.createNextNotLeaseQuery(querySpec);
            try (
                    var connection = getConnection();
                    var stream = queryExecutor.query(connection, false, this::mapTransferProcess, statement.getQueryAsString(), statement.getParameters())
            ) {
                // rows are locked until the end of the transaction, so the lease can be safely acquired on them
                return stream.toList().stream()
                        .filter(tp -> acquireLease(connection, tp.getId()))
                        .collect(toList());
            } catch (SQLException e) {
                throw new EdcPersistenceException(e);
            }
        });
    }

    @Override
    public StoreResult<TransferProcess> findByIdAndLease(String id) {
        return transactionContext.execute(() -> {
            try (var connection = getConnection()) {
                // the lease is acquired before reading, so that the returned entity cannot be outdated by a concurrent save
                if (!acquireLease(connection, id)) {
                    if (findByIdInternal(connection, id) == null) {
                        return StoreResult.notFound(format("TransferProcess %s not found", id));
                    }
                    return StoreResult.alreadyLeased(format("TransferProcess %s is currently leased!", id));
                }
                return StoreResult.success(findByIdInternal(connection, id));
            } catch (SQLException e) {
                throw new EdcPersistenceException(e);
            }
        });
    }

    @Override
    public StoreResult<Void> save(TransferProcess entity) {
        Objects.requireNonNull(entity.getId(), "TransferProcesses must have an ID!");
        return transactionContext.execute(() -> {
            try (var conn = getConnection()) {
                var sql = statements.getUpsertStatement();
                var updated = queryExecutor.execute(conn, sql, entity.getId(),
                        entity.getState(),
                        entity.getStateCount(),
                        entity.getStateTimestamp(),
                        entity.getCreatedAt(),
                        entity.getUpdatedAt(),
                        toJson(entity.getTraceContext()),
                        entity.getErrorDetail(),
                        entity.getType().toString(),
                        toJson(entity.getPrivateProperties()),
                        toJson(entity.getCallbackAddresses()),
                        entity.isPending(),
                        entity.getTransferType(),
                        toJson(entity.getProtocolMessages()),
                        entity.getDataPlaneId(),
                        entity.getCorrelationId(),
                        entity.getCounterPartyAddress(),
                        entity.getProtocol(),
                        entity.getAssetId(),
                        entity.getContractId(),
                        entity.getParticipantContextId(),
                        toJson(entity.getDataplaneMetadata()),
                        entity.getDataAddressAlias(),
                        toJson(entity.getClaims()),
                        entity.isDataAddressOwner(),
                        // saving the entity breaks the lease, unless another holder owns it
                        null,
                        null,
                        null,
                        entity.getVersion() + 1,
                        // an existing entity is updated only if its version is the expected one
                        entity.getVersion(),
                        leaseHolder,
                        clock.millis());

                if (updated == 0) {
                    return writeCheck.explainNotWritten(conn, entity.getId(), entity.getVersion());
                }
                entity.setVersion(entity.getVersion() + 1);
                return StoreResult.success();
            } catch (SQLException e) {
                throw new EdcPersistenceException(e);
            }
        });
    }

    @Override
    public StoreResult<Void> breakLease(TransferProcess entity) {
        return transactionContext.execute(() -> {
            try (var connection = getConnection()) {
                var updated = queryExecutor.execute(connection, statements.getBreakLeaseTemplate(statements.getTransferProcessTableName()),
                        entity.getId(), leaseHolder, clock.millis());
                if (updated == 0 && findByIdInternal(connection, entity.getId()) != null) {
                    return StoreResult.alreadyLeased(format("TransferProcess %s is leased by another holder, cannot break the lease!", entity.getId()));
                }
                return StoreResult.success();
            } catch (SQLException e) {
                throw new EdcPersistenceException(e);
            }
        });
    }

    @Override
    public @Nullable TransferProcess findForCorrelationId(String correlationId) {
        return transactionContext.execute(() -> {
            var query = correlationIdQuerySpec(correlationId);
            try (var stream = findAll(query)) {
                return single(stream.collect(toList()));
            }
        });
    }

    @Override
    public StoreResult<Void> delete(String processId) {
        return transactionContext.execute(() -> {
            var existing = findById(processId);
            if (existing != null) {
                try (var conn = getConnection()) {
                    // attempt to acquire lease - should fail if the transfer process is currently leased
                    if (!acquireLease(conn, processId)) {
                        return StoreResult.alreadyLeased(format("TransferProcess %s is currently leased!", processId));
                    }

                    var stmt = statements.getDeleteTransferProcessTemplate();
                    queryExecutor.execute(conn, stmt, processId);
                    return StoreResult.success();
                } catch (SQLException e) {
                    throw new EdcPersistenceException(e);
                }
            }
            return StoreResult.success();
        });
    }

    @Override
    public Stream<TransferProcess> findAll(QuerySpec querySpec) {
        return transactionContext.execute(() -> {
            try (var conn = getConnection()) {
                return executeQuery(conn, querySpec);
            } catch (SQLException e) {
                throw new EdcPersistenceException(e);
            }
        });
    }

    private boolean acquireLease(Connection connection, String id) {
        var now = clock.millis();
        var sql = statements.getAcquireLeaseTemplate(statements.getTransferProcessTableName());
        return queryExecutor.execute(connection, sql, leaseHolder, now, leaseDuration.toMillis(), id, now) > 0;
    }

    private QuerySpec correlationIdQuerySpec(String correlationId) {
        var criterion = criterion("correlationId", "=", correlationId);
        // a limit of 2 is enough for single() to detect a duplicate
        return QuerySpec.Builder.newInstance().filter(criterion).limit(2).build();
    }

    private @Nullable TransferProcess findByIdInternal(Connection conn, String id) {
        return transactionContext.execute(() -> {
            var querySpec = QuerySpec.Builder.newInstance().filter(criterion("id", "=", id)).build();
            return single(executeQuery(conn, querySpec).collect(toList()));
        });
    }

    private Stream<TransferProcess> executeQuery(Connection connection, QuerySpec querySpec) {
        var statement = statements.createQuery(querySpec);
        return queryExecutor.query(connection, true, this::mapTransferProcess, statement.getQueryAsString(), statement.getParameters());
    }

    /**
     * Returns either a single element from the list, or null if empty. Throws an IllegalStateException if the list has
     * more than 1 element
     */
    @Nullable
    private <T> T single(List<T> list) {
        if (list.size() > 1) {
            throw new IllegalStateException(String.format("Expected to find %d items, but found %d", 1, list.size()));
        }
        return list.isEmpty() ? null : list.get(0);
    }

    private TransferProcess mapTransferProcess(ResultSet resultSet) throws SQLException {
        return TransferProcess.Builder.newInstance()
                .id(resultSet.getString(statements.getIdColumn()))
                .type(TransferProcess.Type.valueOf(resultSet.getString(statements.getTypeColumn())))
                .createdAt(resultSet.getLong(statements.getCreatedAtColumn()))
                .updatedAt(resultSet.getLong(statements.getUpdatedAtColumn()))
                .state(resultSet.getInt(statements.getStateColumn()))
                .stateTimestamp(resultSet.getLong(statements.getStateTimestampColumn()))
                .stateCount(resultSet.getInt(statements.getStateCountColumn()))
                .traceContext(fromJson(resultSet.getString(statements.getTraceContextColumn()), getTypeRef()))
                .errorDetail(resultSet.getString(statements.getErrorDetailColumn()))
                .correlationId(resultSet.getString(statements.getCorrelationIdColumn()))
                .assetId(resultSet.getString(statements.getAssetIdColumn()))
                .protocol(resultSet.getString(statements.getProtocolColumn()))
                .counterPartyAddress(resultSet.getString(statements.getCounterPartyAddressColumn()))
                .contractId(resultSet.getString(statements.getContractIdColumn()))
                .callbackAddresses(fromJson(resultSet.getString(statements.getCallbackAddressesColumn()), new TypeReference<>() {
                }))
                .privateProperties(fromJson(resultSet.getString(statements.getPrivatePropertiesColumn()), getTypeRef()))
                .pending(resultSet.getBoolean(statements.getPendingColumn()))
                .transferType(resultSet.getString(statements.getTransferTypeColumn()))
                .protocolMessages(fromJson(resultSet.getString(statements.getProtocolMessagesColumn()), ProtocolMessages.class))
                .dataPlaneId(resultSet.getString(statements.getDataPlaneIdColumn()))
                .participantContextId(resultSet.getString(statements.getParticipantContextIdColumn()))
                .dataplaneMetadata(fromJson(resultSet.getString(statements.getDataplaneMetadataColumn()), DataplaneMetadata.class))
                .dataAddressAlias(resultSet.getString(statements.getDataAddressAliasColumn()))
                .claims(fromJson(resultSet.getString(statements.getClaimsColumn()), getTypeRef()))
                .dataAddressOwner(resultSet.getBoolean(statements.getDataAddressOwnerColumn()))
                .version(resultSet.getLong(statements.getVersionColumn()))
                .build();
    }

}
