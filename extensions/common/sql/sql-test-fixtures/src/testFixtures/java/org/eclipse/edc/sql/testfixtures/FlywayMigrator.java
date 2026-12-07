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

package org.eclipse.edc.sql.testfixtures;

import org.eclipse.edc.junit.testfixtures.TestUtils;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;

import java.nio.file.Path;
import java.util.Locale;

/**
 * Applies the SQL migration scripts of a component to a database with Flyway, the same way the migration container does
 * in a deployment. Meant solely for tests, it is not part of any runtime distribution.
 * <p>
 * Flyway runs with its defaults: the scripts are applied in version order, and placeholder replacement is disabled, as
 * the scripts contain plain SQL only.
 * <p>
 * Several components can share one database. Each of them then needs its own history table, named with
 * {@link #historyTableOf(String)}, and a baseline below its first script, because Flyway refuses to migrate a schema that
 * has tables but not the history table it looks for. {@link #migrateComponents(String, String, String, String...)} does
 * both.
 */
public final class FlywayMigrator {

    /**
     * Name of the folder in the build root that contains the migration scripts, one sub-folder per component.
     */
    public static final String MIGRATIONS_FOLDER = "migrations";

    /**
     * Name of the history table Flyway uses by default.
     */
    public static final String DEFAULT_HISTORY_TABLE = "flyway_schema_history";

    /**
     * Version of the baseline that is set when migrating with an explicit history table, below the first script.
     */
    private static final String BASELINE_VERSION = "0";

    private FlywayMigrator() {
    }

    /**
     * Resolves the folder that contains the migration scripts of a component: {@code <build root>/migrations/<component>}.
     *
     * @param component the component, e.g. {@code controlplane}.
     * @return the folder of the migration scripts.
     */
    public static Path migrationsOf(String component) {
        return TestUtils.findBuildRoot().toPath().resolve(MIGRATIONS_FOLDER).resolve(component);
    }

    /**
     * Name of the history table of a component that shares its database with other components:
     * {@code flyway_schema_history_<component>}, in lower case, with every character that is not a letter, a digit or an
     * underscore replaced by an underscore.
     *
     * @param component the component, e.g. {@code controlplane}.
     * @return the name of the history table.
     */
    public static String historyTableOf(String component) {
        return DEFAULT_HISTORY_TABLE + "_" + component.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
    }

    /**
     * Applies the migration scripts of one or more components, found in {@code <build root>/migrations/<component>}, to
     * a database. A single component uses the default history table. Several components each get their own history table,
     * see {@link #historyTableOf(String)}, and are migrated in the given order.
     *
     * @param jdbcUrl    the JDBC URL of the database.
     * @param user       the database user.
     * @param password   the password of the database user.
     * @param components the components, e.g. {@code controlplane}.
     */
    public static void migrateComponents(String jdbcUrl, String user, String password, String... components) {
        if (components.length == 0) {
            throw new IllegalArgumentException("At least one component is required");
        }
        if (components.length == 1) {
            migrate(jdbcUrl, user, password, migrationsOf(components[0]));
            return;
        }
        for (var component : components) {
            migrate(jdbcUrl, user, password, migrationsOf(component), historyTableOf(component));
        }
    }

    /**
     * Applies all pending migration scripts found in a folder to a database, using the default history table.
     *
     * @param jdbcUrl  the JDBC URL of the database.
     * @param user     the database user.
     * @param password the password of the database user.
     * @param location the folder that contains the migration scripts.
     */
    public static void migrate(String jdbcUrl, String user, String password, Path location) {
        configure(jdbcUrl, user, password, location)
                .load()
                .migrate();
    }

    /**
     * Applies all pending migration scripts found in a folder to a database, recording them in the given history table.
     * This is meant for a database shared by several components: if the schema has tables but not this history table,
     * Flyway creates it with a baseline at version {@code 0}, so that all scripts of the folder are applied.
     *
     * @param jdbcUrl      the JDBC URL of the database.
     * @param user         the database user.
     * @param password     the password of the database user.
     * @param location     the folder that contains the migration scripts.
     * @param historyTable the name of the history table.
     */
    public static void migrate(String jdbcUrl, String user, String password, Path location, String historyTable) {
        configure(jdbcUrl, user, password, location)
                .table(historyTable)
                .baselineOnMigrate(true)
                .baselineVersion(BASELINE_VERSION)
                .load()
                .migrate();
    }

    private static FluentConfiguration configure(String jdbcUrl, String user, String password, Path location) {
        return Flyway.configure()
                .dataSource(jdbcUrl, user, password)
                .locations("filesystem:" + location.toAbsolutePath())
                .failOnMissingLocations(true)
                .placeholderReplacement(false);
    }
}
