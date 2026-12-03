/*
 *  Copyright (c) 2025 Metaform Systems, Inc.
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

package org.eclipse.edc.participantcontext.spi.store;

import org.eclipse.edc.participantcontext.spi.types.ParticipantContext;
import org.eclipse.edc.spi.query.Criterion;
import org.eclipse.edc.spi.query.QuerySpec;
import org.eclipse.edc.spi.result.StoreFailure;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static java.util.stream.IntStream.range;
import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.edc.junit.assertions.AbstractResultAssert.assertThat;
import static org.eclipse.edc.spi.result.StoreFailure.Reason.ALREADY_EXISTS;
import static org.eclipse.edc.spi.result.StoreFailure.Reason.NOT_FOUND;

public abstract class ParticipantContextStoreTestBase {

    protected abstract ParticipantContextStore getStore();


    @Test
    void create() {
        var participantContext = createParticipantContext();
        var result = getStore().create(participantContext);
        assertThat(result).isSucceeded();
        var query = getStore().query(QuerySpec.none());
        assertThat(query).isSucceeded();
        assertThat(query.getContent()).usingRecursiveFieldByFieldElementComparator().containsExactly(participantContext);
    }

    @Test
    void create_whenExists_shouldReturnFailure() {
        var context = createParticipantContext();
        var result = getStore().create(context);
        assertThat(result).isSucceeded();
        var result2 = getStore().create(context);

        assertThat(result2).isFailed().detail().contains("already exists");
    }

    @Test
    void create_whenIdentityExists_shouldReturnFailure() {
        assertThat(getStore().create(createParticipantContext("id1", "identity"))).isSucceeded();

        var result = getStore().create(createParticipantContext("id2", "identity"));

        assertThat(result).isFailed().extracting(StoreFailure::getReason).isEqualTo(ALREADY_EXISTS);
        assertThat(getStore().findById("id2")).isFailed();
    }

    @Test
    void query_byId() {
        range(0, 5)
                .mapToObj(i -> createParticipantContext("id" + i))
                .forEach(getStore()::create);

        var result = getStore().findById("id2");

        assertThat(result).isSucceeded()
                .satisfies(str -> assertThat(str.getId()).isEqualTo("id2"));
    }

    @Test
    void findByIdForUpdate() {
        range(0, 5)
                .mapToObj(i -> createParticipantContext("id" + i))
                .forEach(getStore()::create);

        var result = getStore().findByIdForUpdate("id2");

        assertThat(result).isSucceeded()
                .satisfies(participantContext -> assertThat(participantContext.getId()).isEqualTo("id2"));
    }

    @Test
    void findByIdForUpdate_whenNotExists() {
        var result = getStore().findByIdForUpdate("not-exist");

        assertThat(result).isFailed().extracting(StoreFailure::getReason).isEqualTo(NOT_FOUND);
    }

    @Test
    void query_byIdentity() {
        range(0, 5)
                .mapToObj(i -> createParticipantContext("id" + i, "identity" + i))
                .forEach(getStore()::create);

        var query = QuerySpec.Builder.newInstance()
                .filter(Criterion.criterion("identity", "=", "identity2"))
                .build();

        assertThat(getStore().query(query))
                .isSucceeded()
                .satisfies(str -> {
                    assertThat(str).hasSize(1);
                    assertThat(str).allMatch(pc -> pc.getIdentity().equals("identity2"));
                });
    }

    @Test
    void query_noQuerySpec() {
        var resources = range(0, 5)
                .mapToObj(i -> createParticipantContext("id" + i))
                .toList();

        resources.forEach(getStore()::create);

        var res = getStore().query(QuerySpec.none());
        assertThat(res).isSucceeded();
        assertThat(res.getContent())
                .usingRecursiveFieldByFieldElementComparator()
                .containsExactlyInAnyOrder(resources.toArray(new ParticipantContext[0]));
    }

    @Test
    void query_whenNotFound() {
        var resources = range(0, 5)
                .mapToObj(i -> createParticipantContext("id" + i))
                .toList();

        resources.forEach(getStore()::create);

        var res = getStore().findById("id7");

        assertThat(res).isFailed().extracting(StoreFailure::getReason).isEqualTo(NOT_FOUND);
    }

    @Test
    void query_byInvalidField_shouldReturnEmptyList() {
        var resources = range(0, 5)
                .mapToObj(i -> createParticipantContext("id" + i))
                .toList();


        resources.forEach(getStore()::create);

        var query = QuerySpec.Builder.newInstance()
                .filter(new Criterion("invalidField", "=", "test-value"))
                .build();
        var res = getStore().query(query);
        assertThat(res).isSucceeded();
        assertThat(res.getContent()).isNotNull().isEmpty();
    }

    @Test
    void update() {
        var participantContext = createParticipantContext();
        var result = getStore().create(participantContext);
        assertThat(result).isSucceeded();

        var toUpdate = createParticipantContextBuilder(participantContext.getId(), participantContext.getIdentity())
                .properties(Map.of("new-key", "new-value"))
                .build();
        var updateRes = getStore().update(toUpdate);
        assertThat(updateRes).isSucceeded();

        var storeResult = getStore().findById(participantContext.getId());
        assertThat(storeResult).isSucceeded();

        assertThat(storeResult.getContent().getProperties()).containsEntry("new-key", "new-value");
    }

    @Test
    void update_whenIdentityUsedByAnother_shouldReturnFailure() {
        assertThat(getStore().create(createParticipantContext("id1", "identity1"))).isSucceeded();
        assertThat(getStore().create(createParticipantContext("id2", "identity2"))).isSucceeded();

        var result = getStore().update(createParticipantContext("id2", "identity1"));

        assertThat(result).isFailed().extracting(StoreFailure::getReason).isEqualTo(ALREADY_EXISTS);
        assertThat(getStore().findById("id2")).isSucceeded().extracting(ParticipantContext::getIdentity).isEqualTo("identity2");
    }

    @Test
    void update_whenNotExists() {
        var context = createParticipantContext("another-id");

        var updateRes = getStore().update(context);
        assertThat(updateRes).isFailed().detail().contains("with ID 'another-id' does not exist.");
    }

    @Test
    void delete() {
        var context = createParticipantContext();
        getStore().create(context);

        var deleteRes = getStore().deleteById(context.getId());
        assertThat(deleteRes).isSucceeded();
    }

    @Test
    void delete_whenNotExists() {
        assertThat(getStore().deleteById("not-exist")).isFailed()
                .detail().contains("with ID 'not-exist' does not exist.");
    }

    private ParticipantContext createParticipantContext(String id) {
        return createParticipantContextBuilder(id, id).build();
    }

    private ParticipantContext createParticipantContext(String id, String identifier) {
        return createParticipantContextBuilder(id, identifier).build();
    }

    private ParticipantContext createParticipantContext() {
        return createParticipantContext("test-participant", "did:example:123456789");
    }

    private ParticipantContext.Builder createParticipantContextBuilder(String id, String identifier) {
        return ParticipantContext.Builder.newInstance().id(id).identity(identifier);

    }

}
