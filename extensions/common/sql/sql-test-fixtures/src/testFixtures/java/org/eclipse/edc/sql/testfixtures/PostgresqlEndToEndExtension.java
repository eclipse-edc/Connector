/*
 *  Copyright (c) 2025 Cofinity-X
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Cofinity-X - initial API and implementation
 *       Metaform Systems, Inc. - apply the migration scripts with Flyway
 *
 */

package org.eclipse.edc.sql.testfixtures;

import org.eclipse.edc.spi.system.configuration.Config;
import org.eclipse.edc.spi.system.configuration.ConfigFactory;
import org.eclipse.edc.sql.SqlPersistenceFeature;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.testcontainers.containers.PostgreSQLContainer;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Map;

import static org.testcontainers.containers.PostgreSQLContainer.POSTGRESQL_PORT;

/**
 * Extension to be used in end-to-end tests with Postgresql persistence.
 * <p>
 * When migrations are configured with {@link #withMigrations(String...)}, the schema is created by applying the
 * migration scripts of those components to the default database when the extension starts, and to every database
 * created with {@link #createDatabase(String)}. A database created with {@link #createDatabase(String, String...)} gets
 * the migration scripts of the components given there instead.
 * <p>
 * A database migrated with a single component uses the default Flyway history table. A database migrated with several
 * components gets one history table per component, see {@link FlywayMigrator#historyTableOf(String)}.
 */
public class PostgresqlEndToEndExtension implements BeforeAllCallback, AfterAllCallback {

    private static final String DEFAULT_IMAGE = "postgres:17.3";

    private final PostgreSQLContainer<?> postgres;
    private Path migrations;
    private String[] components = new String[0];

    public PostgresqlEndToEndExtension() {
        this(DEFAULT_IMAGE);
    }

    public PostgresqlEndToEndExtension(String dockerImageName) {
        this(new PostgreSQLContainer<>(dockerImageName));
    }

    public PostgresqlEndToEndExtension(PostgreSQLContainer<?> container) {
        postgres = container;
    }

    /**
     * Applies the migration scripts of one or more components, found in {@code <build root>/migrations/<component>}, to
     * the default database and to every database created with {@link #createDatabase(String)}. Replaces any migrations
     * configured before.
     *
     * @param components the components, e.g. {@code controlplane}.
     * @return the extension.
     */
    public PostgresqlEndToEndExtension withMigrations(String... components) {
        if (components.length == 0) {
            throw new IllegalArgumentException("At least one component is required");
        }
        this.components = components.clone();
        this.migrations = null;
        return this;
    }

    /**
     * Applies the migration scripts found in a folder, with the default Flyway history table, to the default database
     * and to every database created with {@link #createDatabase(String)}. Replaces any migrations configured before.
     *
     * @param location the folder that contains the migration scripts.
     * @return the extension.
     */
    public PostgresqlEndToEndExtension withMigrations(Path location) {
        this.migrations = location;
        this.components = new String[0];
        return this;
    }

    @Override
    public void beforeAll(ExtensionContext context) {
        postgres.start();
        migrate(postgres.getDatabaseName());
    }

    @Override
    public void afterAll(ExtensionContext context) {
        postgres.stop();
        postgres.close();
    }

    /**
     * Return config suitable for EDC runtime for default database.
     *
     * @return the config.
     */
    public Config config() {
        return configFor(postgres.getDatabaseName());
    }

    /**
     * Return config suitable for EDC runtime giving the database name.
     *
     * @param databaseName the database name;
     * @return the config.
     */
    public Config configFor(String databaseName) {
        var settings = Map.of(
                SqlPersistenceFeature.FEATURE_KEY, SqlPersistenceFeature.POSTGRES,
                "edc.datasource.default.url", "jdbc:postgresql://%s:%d/%s"
                        .formatted(postgres.getHost(), postgres.getMappedPort(POSTGRESQL_PORT), databaseName),
                "edc.datasource.default.user", postgres.getUsername(),
                "edc.datasource.default.password", postgres.getPassword()
        );

        return ConfigFactory.fromMap(settings);
    }

    public String getJdbcUrl(String databaseName) {
        return "jdbc:postgresql://%s:%d/%s".formatted(postgres.getHost(), postgres.getMappedPort(POSTGRESQL_PORT), databaseName);
    }

    public String getUsername() {
        return postgres.getUsername();
    }

    public String getPassword() {
        return postgres.getPassword();
    }

    public void execute(String database, String sql) {
        var jdbcUrl = getJdbcUrl(database);
        try (var connection = DriverManager.getConnection(jdbcUrl, postgres.getUsername(), postgres.getPassword())) {
            connection.createStatement().execute(sql);
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Creates a database, dropping any existing one with the same name, and applies the migrations configured with
     * {@code withMigrations} to it.
     *
     * @param name the database name.
     */
    public void createDatabase(String name) {
        dropAndCreate(name);
        migrate(name);
    }

    /**
     * Creates a database, dropping any existing one with the same name, and applies the migration scripts of exactly the
     * given components to it, regardless of the migrations configured with {@code withMigrations}.
     *
     * @param name       the database name.
     * @param components the components, e.g. {@code controlplane}.
     */
    public void createDatabase(String name, String... components) {
        if (components.length == 0) {
            throw new IllegalArgumentException("At least one component is required");
        }
        dropAndCreate(name);
        FlywayMigrator.migrateComponents(getJdbcUrl(name), postgres.getUsername(), postgres.getPassword(), components);
    }

    /**
     * Applies the configured migration scripts to a database. Does nothing when no migrations are configured.
     *
     * @param databaseName the database name.
     */
    public void migrate(String databaseName) {
        if (migrations != null) {
            FlywayMigrator.migrate(getJdbcUrl(databaseName), postgres.getUsername(), postgres.getPassword(), migrations);
        } else if (components.length > 0) {
            FlywayMigrator.migrateComponents(getJdbcUrl(databaseName), postgres.getUsername(), postgres.getPassword(), components);
        }
    }

    private void dropAndCreate(String name) {
        var jdbcUrl = postgres.getJdbcUrl() + postgres.getDatabaseName();
        try (var connection = DriverManager.getConnection(jdbcUrl, postgres.getUsername(), postgres.getPassword())) {
            connection.createStatement().execute("drop database if exists %s; create database %s;".formatted(name, name));
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

}
