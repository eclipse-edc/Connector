/*
 *  Copyright (c) 2024 Cofinity-X
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Cofinity-X - Initial build file
 *       Metaform Systems, Inc. - apply the migration scripts with Flyway
 *
 */

plugins {
    `java-library`
    `java-test-fixtures`
}

dependencies {
    testFixturesImplementation(project(":spi:core-spi"))
    testFixturesImplementation(project(":core:common:junit"))
    testFixturesImplementation(project(":core:common:lib:core-lib"))
    testFixturesImplementation(project(":extensions:common:sql:sql-lease"))

    testFixturesImplementation(libs.postgres)
    testFixturesImplementation(libs.flyway.core)
    testFixturesRuntimeOnly(libs.flyway.database.postgresql)
    testFixturesImplementation(libs.testcontainers.junit)
    testFixturesImplementation(libs.testcontainers.postgres)
}


