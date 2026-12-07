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

package org.eclipse.edc.connector.controlplane.store.sql.dataspaceprofile;

import org.eclipse.edc.connector.controlplane.store.sql.dataspaceprofile.store.SqlDataspaceProfileStore;
import org.eclipse.edc.connector.controlplane.store.sql.dataspaceprofile.store.schema.postgres.PostgresDialectStatements;
import org.eclipse.edc.json.JacksonTypeManager;
import org.eclipse.edc.junit.annotations.ComponentTest;
import org.eclipse.edc.protocol.spi.store.DataspaceProfileStore;
import org.eclipse.edc.protocol.spi.store.DataspaceProfileStoreTestBase;
import org.eclipse.edc.sql.QueryExecutor;
import org.eclipse.edc.sql.testfixtures.PostgresqlStoreSetupExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.IOException;

@ComponentTest
@ExtendWith(PostgresqlStoreSetupExtension.class)
class PostgresDataspaceProfileStoreTest extends DataspaceProfileStoreTestBase {

    private final PostgresDialectStatements statements = new PostgresDialectStatements();
    private SqlDataspaceProfileStore store;

    @BeforeEach
    void setUp(PostgresqlStoreSetupExtension extension, QueryExecutor queryExecutor) throws IOException {
        var typeManager = new JacksonTypeManager();

        store = new SqlDataspaceProfileStore(extension.getDataSourceRegistry(), extension.getDatasourceName(),
                extension.getTransactionContext(), typeManager::getMapper, statements, queryExecutor);

        extension.migrate("controlplane");
    }

    @Override
    protected DataspaceProfileStore getStore() {
        return store;
    }
}
