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

package org.eclipse.edc.participantcontext.config.service;

import org.eclipse.edc.encryption.EncryptionAlgorithmRegistry;
import org.eclipse.edc.participantcontext.config.validation.ParticipantContextConfigValidatorRegistryImpl;
import org.eclipse.edc.participantcontext.spi.config.model.ParticipantContextConfiguration;
import org.eclipse.edc.participantcontext.spi.config.service.ParticipantContextConfigService;
import org.eclipse.edc.participantcontext.spi.config.store.ParticipantContextConfigStore;
import org.eclipse.edc.participantcontext.spi.config.validation.ParticipantConfigEntry;
import org.eclipse.edc.participantcontext.spi.config.validation.ParticipantContextConfigValidatorRegistry;
import org.eclipse.edc.participantcontext.spi.store.ParticipantContextStore;
import org.eclipse.edc.participantcontext.spi.types.ParticipantContext;
import org.eclipse.edc.spi.result.Result;
import org.eclipse.edc.spi.result.ServiceFailure;
import org.eclipse.edc.spi.result.StoreResult;
import org.eclipse.edc.transaction.spi.NoopTransactionContext;
import org.eclipse.edc.validator.spi.ValidationResult;
import org.eclipse.edc.validator.spi.Violation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.edc.junit.assertions.AbstractResultAssert.assertThat;
import static org.eclipse.edc.participantcontext.spi.config.validation.ParticipantConfigValidators.httpUrl;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

public class ParticipantContextConfigServiceImplTest {

    private final ParticipantContextConfigStore store = mock();

    private final EncryptionAlgorithmRegistry registry = mock();

    private final Clock clock = Clock.fixed(Instant.ofEpochMilli(5000), ZoneId.systemDefault());

    private final ParticipantContextConfigValidatorRegistry validatorRegistry = new ParticipantContextConfigValidatorRegistryImpl(false);

    private final ParticipantContextStore participantContextStore = mock();

    private final ParticipantContextConfigService service = new ParticipantContextConfigServiceImpl(registry, "any", store, participantContextStore, new NoopTransactionContext(), clock, validatorRegistry);

    @BeforeEach
    void setUp() {
        when(participantContextStore.findByIdForUpdate(anyString())).thenAnswer(a -> StoreResult.success(ParticipantContext.Builder.newInstance()
                .id(a.getArgument(0))
                .identity("identity")
                .build()));
    }


    @Test
    void save() {

        when(registry.encrypt(anyString(), anyString())).then(a -> Result.success(a.getArgument(1)));

        var cfg = ParticipantContextConfiguration.Builder.newInstance()
                .participantContextId("participantContext")
                .entries(Map.of("key", "value"))
                .privateEntries(Map.of("key", "private"))
                .build();

        var result = service.save(cfg);
        assertThat(result).isSucceeded();

        verify(store).save(argThat(saved ->
                saved.getParticipantContextId().equals(cfg.getParticipantContextId()) &&
                        saved.getEntries().equals(cfg.getEntries()) &&
                        saved.getPrivateEntries().equals(cfg.getPrivateEntries())));
        verify(registry).encrypt(anyString(), anyString());
    }

    @Test
    void merge_shouldDelegateEncryptedPatchToStore() {
        when(registry.encrypt(anyString(), anyString())).then(a -> Result.success("enc(" + a.getArgument(1) + ")"));

        var patch = ParticipantContextConfiguration.Builder.newInstance()
                .participantContextId("participantContext")
                .entries(Map.of("key", "updated", "new", "added"))
                .privateEntries(Map.of("newSecret", "plain"))
                .build();

        var result = service.merge(patch);
        assertThat(result).isSucceeded();

        // the patch must reach the store unmerged: applying it is the store's job, so that it can do so atomically
        verify(store).merge(argThat(applied ->
                applied.getParticipantContextId().equals("participantContext") &&
                        applied.getCreatedAt() == 5000 &&
                        applied.getLastModified() == 5000 &&
                        applied.getEntries().equals(Map.of("key", "updated", "new", "added")) &&
                        applied.getPrivateEntries().equals(Map.of("newSecret", "enc(plain)"))));
        verify(registry).encrypt(anyString(), anyString());
    }

    @Test
    void merge_shouldNotWriteBackTheStoredConfiguration() {
        when(registry.encrypt(anyString(), anyString())).then(a -> Result.success("enc(" + a.getArgument(1) + ")"));
        when(store.get("participantContext")).thenReturn(ParticipantContextConfiguration.Builder.newInstance()
                .participantContextId("participantContext")
                .entries(Map.of("existing", "value"))
                .build());

        var patch = ParticipantContextConfiguration.Builder.newInstance()
                .participantContextId("participantContext")
                .entries(Map.of("key", "value"))
                .build();

        assertThat(service.merge(patch)).isSucceeded();

        // a read-modify-write here would race with concurrent merges and lose entries
        verify(store).merge(argThat(applied -> applied.getEntries().equals(Map.of("key", "value"))));
        verify(store, never()).save(any());
    }

    @Test
    void merge_shouldNotEncryptNullValues() {
        when(registry.encrypt(anyString(), anyString())).then(a -> Result.success("enc(" + a.getArgument(1) + ")"));

        var entries = new HashMap<String, String>();
        entries.put("key", null);
        var privateEntries = new HashMap<String, String>();
        privateEntries.put("secret", null);
        var patch = ParticipantContextConfiguration.Builder.newInstance()
                .participantContextId("participantContext")
                .entries(entries)
                .privateEntries(privateEntries)
                .build();

        var result = service.merge(patch);
        assertThat(result).isSucceeded();

        // null values are removal signals and must reach the store verbatim, never encrypted
        verify(store).merge(argThat(applied ->
                applied.getEntries().containsKey("key") && applied.getEntries().get("key") == null &&
                        applied.getPrivateEntries().containsKey("secret") && applied.getPrivateEntries().get("secret") == null));
        verify(registry, never()).encrypt(anyString(), any());
    }

    @Test
    void merge_shouldFail_whenEncryptionFails() {
        when(registry.encrypt(anyString(), anyString())).thenReturn(Result.failure("boom"));

        var patch = ParticipantContextConfiguration.Builder.newInstance()
                .participantContextId("participantContext")
                .privateEntries(Map.of("secret", "plain"))
                .build();

        assertThat(service.merge(patch)).isFailed().detail().contains("Failed to encrypt entries");
        verify(store, never()).merge(any());
    }

    @Test
    void merge_shouldReturnNotFound_whenParticipantContextDoesNotExist() {
        when(participantContextStore.findByIdForUpdate("participantContext")).thenReturn(StoreResult.notFound("not found"));

        var patch = ParticipantContextConfiguration.Builder.newInstance()
                .participantContextId("participantContext")
                .entries(Map.of("key", "value"))
                .build();

        // a late patch, e.g. after the participant context was deleted, must not create an orphaned configuration
        assertThat(service.merge(patch)).isFailed()
                .satisfies(f -> assertThat(f.getReason()).isEqualTo(ServiceFailure.Reason.NOT_FOUND));
        verify(store, never()).merge(any());
    }

    @Test
    void merge_shouldLockParticipantContext() {
        var patch = ParticipantContextConfiguration.Builder.newInstance()
                .participantContextId("participantContext")
                .entries(Map.of("key", "value"))
                .build();

        assertThat(service.merge(patch)).isSucceeded();

        verify(participantContextStore).findByIdForUpdate("participantContext");
    }

    @Test
    void save_shouldReturnNotFound_whenParticipantContextDoesNotExist() {
        when(participantContextStore.findByIdForUpdate("participantContext")).thenReturn(StoreResult.notFound("not found"));

        var config = ParticipantContextConfiguration.Builder.newInstance()
                .participantContextId("participantContext")
                .entries(Map.of("key", "value"))
                .build();

        assertThat(service.save(config)).isFailed()
                .satisfies(f -> assertThat(f.getReason()).isEqualTo(ServiceFailure.Reason.NOT_FOUND));
        verify(store, never()).save(any());
    }

    @Test
    void save_shouldReturnBadRequest_whenNullValue() {
        var entries = new HashMap<String, String>();
        entries.put("key", null);
        var config = ParticipantContextConfiguration.Builder.newInstance()
                .participantContextId("participantContext")
                .entries(entries)
                .build();

        var result = service.save(config);

        assertThat(result).isFailed().detail().contains("Null values are not allowed");
        verify(store, never()).save(any());
    }

    @Nested
    class Validation {

        @Test
        void save_shouldReturnBadRequest_whenInvalid() {
            validatorRegistry.register(ParticipantConfigEntry.Builder.newInstance("url").validator(httpUrl()).build());
            validatorRegistry.register(ParticipantConfigEntry.Builder.newInstance("required").required().build());
            var config = ParticipantContextConfiguration.Builder.newInstance()
                    .participantContextId("participantContext")
                    .entries(Map.of("url", "not-an-url"))
                    .build();

            var result = service.save(config);

            assertThat(result).isFailed().messages()
                    .containsExactlyInAnyOrder("'url' must be an absolute http(s) URL", "'required' is required");
            verify(store, never()).save(any());
            verify(registry, never()).encrypt(anyString(), anyString());
        }

        @Test
        void save_shouldValidatePlainTextPrivateEntries() {
            when(registry.encrypt(anyString(), anyString())).then(a -> Result.success("enc(" + a.getArgument(1) + ")"));
            validatorRegistry.register(ParticipantConfigEntry.Builder.newInstance("secret").sensitive()
                    .validator(value -> value.equals("plain") ? ValidationResult.success() :
                            ValidationResult.failure(Violation.violation("invalid", null)))
                    .build());
            var config = ParticipantContextConfiguration.Builder.newInstance()
                    .participantContextId("participantContext")
                    .privateEntries(Map.of("secret", "plain"))
                    .build();

            assertThat(service.save(config)).isSucceeded();
            verify(store).save(argThat(saved -> saved.getPrivateEntries().equals(Map.of("secret", "enc(plain)"))));
        }

        @Test
        void merge_shouldReturnBadRequest_whenInvalid() {
            validatorRegistry.register(ParticipantConfigEntry.Builder.newInstance("url").validator(httpUrl()).build());
            var patch = ParticipantContextConfiguration.Builder.newInstance()
                    .participantContextId("participantContext")
                    .entries(Map.of("url", "not-an-url"))
                    .build();

            assertThat(service.merge(patch)).isFailed().messages().containsExactly("'url' must be an absolute http(s) URL");
            verify(store, never()).merge(any());
        }

        @Test
        void merge_shouldNotCheckRequiredKeys() {
            validatorRegistry.register(ParticipantConfigEntry.Builder.newInstance("required").required().build());
            validatorRegistry.register(ParticipantConfigEntry.Builder.newInstance("type").build());
            validatorRegistry.register(ParticipantConfigEntry.Builder.newInstance("url")
                    .requiredWhen(view -> view.getEntry("type").filter("remote"::equals).isPresent())
                    .build());
            var patch = ParticipantContextConfiguration.Builder.newInstance()
                    .participantContextId("participantContext")
                    .entries(Map.of("type", "remote"))
                    .build();

            // the configuration may be completed by other writers, in any order
            assertThat(service.merge(patch)).isSucceeded();
            verify(store).merge(any());
        }

        @Test
        void merge_shouldAllowRemovingRequiredKey() {
            validatorRegistry.register(ParticipantConfigEntry.Builder.newInstance("required").required().build());
            var entries = new HashMap<String, String>();
            entries.put("required", null);
            var patch = ParticipantContextConfiguration.Builder.newInstance()
                    .participantContextId("participantContext")
                    .entries(entries)
                    .build();

            assertThat(service.merge(patch)).isSucceeded();
            verify(store).merge(any());
        }

        @Test
        void validate_shouldReturnViolations() {
            validatorRegistry.register(ParticipantConfigEntry.Builder.newInstance("required").required().build());
            validatorRegistry.register(ParticipantConfigEntry.Builder.newInstance("url").validator(httpUrl()).build());
            when(store.get("participantContext")).thenReturn(ParticipantContextConfiguration.Builder.newInstance()
                    .participantContextId("participantContext")
                    .entries(Map.of("url", "invalid"))
                    .build());

            var result = service.validate("participantContext");

            assertThat(result).isSucceeded().satisfies(validation -> {
                assertThat(validation.participantContextId()).isEqualTo("participantContext");
                assertThat(validation.isValid()).isFalse();
                assertThat(validation.violations()).extracting(Violation::path).containsExactlyInAnyOrder("required", "url");
            });
        }

        @Test
        void validate_shouldReturnEmpty_whenValid() {
            when(store.get("participantContext")).thenReturn(ParticipantContextConfiguration.Builder.newInstance()
                    .participantContextId("participantContext")
                    .entries(Map.of("any", "value"))
                    .build());

            assertThat(service.validate("participantContext")).isSucceeded().satisfies(validation -> assertThat(validation.isValid()).isTrue());
        }

        @Test
        void validate_shouldReturnNotFound() {
            assertThat(service.validate("participantContext")).isFailed().detail().contains("No configuration found");
        }
    }

    @Test
    void get() {
        var cfg = ParticipantContextConfiguration.Builder.newInstance()
                .participantContextId("participantContext")
                .build();
        when(store.get("participantContext")).thenReturn(cfg);
        var result = service.get("participantContext");
        assertThat(result).isSucceeded()
                .isEqualTo(cfg);
    }

    @Test
    void get_whenNotFound() {
        var result = service.get("participantContext");
        assertThat(result).isFailed().detail().contains("No configuration found for participant context");
    }

    @Test
    void delete_shouldNotRequireTheParticipantContext() {
        when(store.delete("participantContext")).thenReturn(StoreResult.success());

        assertThat(service.delete("participantContext")).isSucceeded();

        verify(store).delete("participantContext");
        verifyNoInteractions(participantContextStore);
    }

    @Test
    void delete_whenNotFound() {
        when(store.delete("participantContext")).thenReturn(StoreResult.notFound("not found"));

        assertThat(service.delete("participantContext")).isFailed()
                .satisfies(f -> assertThat(f.getReason()).isEqualTo(ServiceFailure.Reason.NOT_FOUND));
    }
}
