/*
 *  Copyright (c) 2022 Microsoft Corporation
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Microsoft Corporation - initial API and implementation
 *       Metaform Systems, Inc. - apply the migration scripts with Flyway
 *
 */

package org.eclipse.edc.sql.testfixtures;

import org.eclipse.edc.sql.DriverManagerConnectionFactory;
import org.eclipse.edc.sql.QueryExecutor;
import org.eclipse.edc.sql.SqlQueryExecutor;
import org.eclipse.edc.sql.datasource.ConnectionFactoryDataSource;
import org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry;
import org.eclipse.edc.transaction.datasource.spi.DefaultDataSourceRegistry;
import org.eclipse.edc.transaction.spi.NoopTransactionContext;
import org.eclipse.edc.transaction.spi.TransactionContext;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolutionException;
import org.junit.jupiter.api.extension.ParameterResolver;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;

/**
 * Extension for running PostgreSQL store implementation tests. It starts a database container and provides all the base
 * data structure for a SQL store to run such as {@link DataSourceRegistry}, {@link TransactionContext} and data source
 * name which is automatically generated.
 * <p>
 * The schema is created by applying the migration scripts of one or more components with {@link #migrate(String...)},
 * typically in a {@code @BeforeEach} method of the test. In that case all tables except the Flyway history tables are
 * emptied after each test.
 */
public class PostgresqlStoreSetupExtension implements BeforeEachCallback, BeforeAllCallback, AfterEachCallback, AfterAllCallback, ParameterResolver {

    private static final String DEFAULT_IMAGE = "postgres:18.3";

    private final PostgreSQLContainer postgres;
    private final QueryExecutor queryExecutor = new SqlQueryExecutor();
    private final TransactionContext transactionContext = new NoopTransactionContext();
    private final DataSourceRegistry dataSourceRegistry = new DefaultDataSourceRegistry();
    private final String datasourceName = UUID.randomUUID().toString();
    private final Set<Path> appliedMigrations = new HashSet<>();

    public PostgresqlStoreSetupExtension() {
        this(DEFAULT_IMAGE);
    }

    public PostgresqlStoreSetupExtension(String dockerImageName) {
        postgres = new PostgreSQLContainer(dockerImageName);
    }

    @Override
    public void beforeAll(ExtensionContext context) {
        postgres.start();
    }

    @Override
    public void beforeEach(ExtensionContext context) {
        var properties = new Properties();
        properties.put("user", postgres.getUsername());
        properties.put("password", postgres.getPassword());
        var connectionFactory = new DriverManagerConnectionFactory();
        var jdbcUrl = postgres.getJdbcUrl() + postgres.getDatabaseName();
        var dataSource = new ConnectionFactoryDataSource(connectionFactory, jdbcUrl, properties);
        dataSourceRegistry.register(datasourceName, dataSource);
    }

    @Override
    public void afterEach(ExtensionContext context) {
        if (!appliedMigrations.isEmpty()) {
            truncateTables();
        }
    }

    @Override
    public void afterAll(ExtensionContext context) {
        appliedMigrations.clear();
        postgres.stop();
        postgres.close();
    }

    @Override
    public boolean supportsParameter(ParameterContext parameterContext, ExtensionContext extensionContext) throws ParameterResolutionException {
        var type = parameterContext.getParameter().getParameterizedType();
        return List.of(PostgresqlStoreSetupExtension.class, Connection.class, QueryExecutor.class).contains(type);
    }

    @Override
    public Object resolveParameter(ParameterContext parameterContext, ExtensionContext extensionContext) throws ParameterResolutionException {
        var type = parameterContext.getParameter().getParameterizedType();
        if (type.equals(PostgresqlStoreSetupExtension.class)) {
            return this;
        } else if (type.equals(Connection.class)) {
            return getConnection();
        } else if (type.equals(QueryExecutor.class)) {
            return queryExecutor;
        }
        return null;
    }

    /**
     * Applies the migration scripts of one or more components, found in {@code <build root>/migrations/<component>}, to
     * the database. A single component uses the default Flyway history table. Several components each get their own
     * history table, see {@link FlywayMigrator#historyTableOf(String)}, so all components that share the database must
     * be given in the same call. The scripts are applied only once, so this method can be called before each test.
     *
     * @param components the components, e.g. {@code controlplane}.
     */
    public void migrate(String... components) {
        if (components.length == 0) {
            throw new IllegalArgumentException("At least one component is required");
        }
        if (components.length == 1) {
            migrate(FlywayMigrator.migrationsOf(components[0]));
            return;
        }
        for (var component : components) {
            var location = FlywayMigrator.migrationsOf(component);
            if (appliedMigrations.add(location)) {
                FlywayMigrator.migrate(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword(), location,
                        FlywayMigrator.historyTableOf(component));
            }
        }
    }

    /**
     * Applies the migration scripts found in a folder to the database. The scripts are applied only once, so this method
     * can be called before each test.
     *
     * @param location the folder that contains the migration scripts.
     */
    public void migrate(Path location) {
        if (appliedMigrations.add(location)) {
            FlywayMigrator.migrate(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword(), location);
        }
    }

    public String getDatasourceName() {
        return datasourceName;
    }

    public Connection getConnection() {
        try {
            return dataSourceRegistry.resolve(datasourceName).getConnection();
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public int runQuery(String query) {
        return transactionContext.execute(() -> queryExecutor.execute(getConnection(), query));
    }

    public TransactionContext getTransactionContext() {
        return transactionContext;
    }

    public DataSourceRegistry getDataSourceRegistry() {
        return dataSourceRegistry;
    }

    private void truncateTables() {
        try (var connection = getConnection(); var statement = connection.createStatement()) {
            var tables = new ArrayList<String>();
            try (var resultSet = statement.executeQuery("SELECT tablename FROM pg_tables WHERE schemaname = current_schema()")) {
                while (resultSet.next()) {
                    tables.add(resultSet.getString(1));
                }
            }
            tables.removeIf(table -> table.startsWith(FlywayMigrator.DEFAULT_HISTORY_TABLE));
            if (!tables.isEmpty()) {
                statement.execute("TRUNCATE TABLE " + String.join(", ", tables) + " CASCADE");
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

}
