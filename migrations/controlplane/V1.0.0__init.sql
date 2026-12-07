--
--  Copyright (c) 2026 Contributors to the Eclipse Foundation
--
--  This program and the accompanying materials are made available under the
--  terms of the Apache License, Version 2.0 which is available at
--  https://www.apache.org/licenses/LICENSE-2.0
--
--  SPDX-License-Identifier: Apache-2.0
--

-- Initial schema of the EDC Control Plane: the consolidated schemas of all its SQL stores.
-- Statements are designed for and tested with Postgres only!
--
-- A released migration script is NEVER modified. Schema changes go into the script of the version under development.


-- ---------------------------------------------------------------------------------------------------------------------
-- participantcontext-store-sql (participant-context-schema.sql)
-- ---------------------------------------------------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS participant_context
(
    participant_context_id VARCHAR PRIMARY KEY NOT NULL, -- ID of the ParticipantContext
    identity               VARCHAR UNIQUE NOT NULL,      -- identity of the Participant
    created_date           BIGINT              NOT NULL, -- POSIX timestamp of the creation of the PC
    last_modified_date     BIGINT,                       -- POSIX timestamp of the last modified date
    state                  INTEGER             NOT NULL, -- 0 = CREATED, 1 = ACTIVE, 2 = DEACTIVATED
    properties             JSON DEFAULT '{}'             -- JSON object containing additional information, such as OAuth2 client secret aliases
);


-- ---------------------------------------------------------------------------------------------------------------------
-- participantcontext-config-store-sql (participant-context-config-schema.sql)
-- ---------------------------------------------------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS edc_participant_context_config
(
    participant_context_id VARCHAR PRIMARY KEY NOT NULL, -- ID of the ParticipantContext
    created_date           BIGINT              NOT NULL, -- POSIX creation timestamp of the PC
    last_modified_date     BIGINT,                       -- POSIX timestamp of the last modified date
    entries                JSON DEFAULT '{}',            -- JSON object containing the configuration data
    private_entries        JSON DEFAULT '{}'             -- JSON object containing sensitive configuration data
);


-- ---------------------------------------------------------------------------------------------------------------------
-- asset-index-sql (asset-index-schema.sql)
-- ---------------------------------------------------------------------------------------------------------------------

-- table: edc_asset
CREATE TABLE IF NOT EXISTS edc_asset
(
    asset_id                VARCHAR NOT NULL,
    created_at              BIGINT  NOT NULL,
    properties              JSON    DEFAULT '{}',
    private_properties      JSON    DEFAULT '{}',
    data_address            JSON    DEFAULT '{}',
    participant_context_id  VARCHAR NOT NULL,
    dataplane_metadata      JSON,
    PRIMARY KEY (participant_context_id, asset_id)
);

COMMENT ON COLUMN edc_asset.properties IS 'Asset properties serialized as JSON';
COMMENT ON COLUMN edc_asset.private_properties IS 'Asset private properties serialized as JSON';
COMMENT ON COLUMN edc_asset.data_address IS 'Asset DataAddress serialized as JSON';
COMMENT ON COLUMN edc_asset.dataplane_metadata IS 'Asset Dataplane Metadata serialized as JSON';


-- ---------------------------------------------------------------------------------------------------------------------
-- policy-definition-store-sql (policy-definition-schema.sql)
-- ---------------------------------------------------------------------------------------------------------------------

-- table: edc_policydefinitions
CREATE TABLE IF NOT EXISTS edc_policydefinitions
(
    policy_id             VARCHAR NOT NULL,
    created_at            BIGINT  NOT NULL,
    permissions           JSON,
    prohibitions          JSON,
    duties                JSON,
    profiles              JSON,
    inherits_from         VARCHAR,
    assigner              VARCHAR,
    assignee              VARCHAR,
    target                VARCHAR,
    policy_type           VARCHAR NOT NULL,
    private_properties    JSON,
    participant_context_id VARCHAR NOT NULL,
    PRIMARY KEY (participant_context_id, policy_id)
);

COMMENT ON COLUMN edc_policydefinitions.permissions IS 'Java List<Permission> serialized as JSON';
COMMENT ON COLUMN edc_policydefinitions.prohibitions IS 'Java List<Prohibition> serialized as JSON';
COMMENT ON COLUMN edc_policydefinitions.duties IS 'Java List<Duty> serialized as JSON';
COMMENT ON COLUMN edc_policydefinitions.profiles IS 'Java List<String> serialized as JSON';
COMMENT ON COLUMN edc_policydefinitions.policy_type IS 'Java PolicyType serialized as JSON';


-- ---------------------------------------------------------------------------------------------------------------------
-- contract-definition-store-sql (contract-definition-schema.sql)
-- ---------------------------------------------------------------------------------------------------------------------

-- table: edc_contract_definitions
CREATE TABLE IF NOT EXISTS edc_contract_definitions
(
    created_at             BIGINT  NOT NULL,
    contract_definition_id VARCHAR NOT NULL,
    access_policy_id       VARCHAR NOT NULL,
    contract_policy_id     VARCHAR NOT NULL,
    assets_selector        JSON    NOT NULL,
    private_properties     JSON,
    participant_context_id VARCHAR NOT NULL,
    PRIMARY KEY (participant_context_id, contract_definition_id)
);

-- Supports the lookup of contract definitions referencing a policy (e.g. check before policy deletion)
CREATE INDEX IF NOT EXISTS contract_definitions_access_policy_index
    ON edc_contract_definitions (participant_context_id, access_policy_id);

CREATE INDEX IF NOT EXISTS contract_definitions_contract_policy_index
    ON edc_contract_definitions (participant_context_id, contract_policy_id);


-- ---------------------------------------------------------------------------------------------------------------------
-- contract-negotiation-store-sql (contract-negotiation-schema.sql)
-- ---------------------------------------------------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS edc_contract_agreement
(
    agr_id            VARCHAR NOT NULL
        CONSTRAINT contract_agreement_pk
            PRIMARY KEY,
    provider_agent_id VARCHAR,
    consumer_agent_id VARCHAR,
    signing_date      BIGINT,
    start_date        BIGINT,
    end_date          INTEGER,
    asset_id          VARCHAR NOT NULL,
    policy            JSON,
    agr_participant_context_id VARCHAR NOT NULL,
    agr_agreement_id VARCHAR NOT NULL,
    claims            JSON,
    retired           BOOLEAN DEFAULT FALSE NOT NULL,
    retirement_reason VARCHAR,
    retirement_date   BIGINT  DEFAULT 0 NOT NULL,
    UNIQUE (agr_agreement_id, agr_participant_context_id)
);

CREATE TABLE IF NOT EXISTS edc_contract_negotiation
(
    id                   VARCHAR           NOT NULL
        CONSTRAINT contract_negotiation_pk
            PRIMARY KEY,
    created_at           BIGINT            NOT NULL,
    updated_at           BIGINT            NOT NULL,
    correlation_id       VARCHAR,
    counterparty_id      VARCHAR           NOT NULL,
    counterparty_address VARCHAR           NOT NULL,
    protocol             VARCHAR           NOT NULL,
    type                 VARCHAR           NOT NULL,
    state                INTEGER DEFAULT 0 NOT NULL,
    state_count          INTEGER DEFAULT 0,
    state_timestamp      BIGINT,
    error_detail         VARCHAR,
    agreement_id         VARCHAR
        CONSTRAINT contract_negotiation_contract_agreement_id_fk
            REFERENCES edc_contract_agreement,
    contract_offers      JSON,
    callback_addresses   JSON,
    trace_context        JSON,
    pending              BOOLEAN DEFAULT FALSE,
    protocol_messages    JSON,
    participant_context_id VARCHAR NOT NULL,
    negotiation_claims   JSON,
    leased_by            VARCHAR,
    leased_at            BIGINT,
    lease_duration       INTEGER,
    version              BIGINT  DEFAULT 0 NOT NULL
);

COMMENT ON COLUMN edc_contract_negotiation.agreement_id IS 'ContractAgreement serialized as JSON';
COMMENT ON COLUMN edc_contract_negotiation.contract_offers IS 'List<ContractOffer> serialized as JSON';
COMMENT ON COLUMN edc_contract_negotiation.trace_context IS 'Map<String,String> serialized as JSON';
COMMENT ON COLUMN edc_contract_negotiation.negotiation_claims IS 'Claims of the counter-party (Map<String,Object>) serialized as JSON';
COMMENT ON COLUMN edc_contract_negotiation.leased_at IS 'posix timestamp of lease';
COMMENT ON COLUMN edc_contract_negotiation.lease_duration IS 'duration of lease in milliseconds';
COMMENT ON COLUMN edc_contract_negotiation.version IS 'version of the entity, incremented on every save, used for optimistic locking';

CREATE INDEX IF NOT EXISTS contract_negotiation_correlationid_index
    ON edc_contract_negotiation (correlation_id);

CREATE INDEX IF NOT EXISTS contract_negotiation_agreement_id_index
    ON edc_contract_negotiation (agreement_id);

-- This will help to identify states that need to be transitioned without a table scan when the entries grow
CREATE INDEX IF NOT EXISTS contract_negotiation_state ON edc_contract_negotiation (state,state_timestamp);

-- Supports participant-scoped queries (e.g. management API listing), optionally sorted by creation date
CREATE INDEX IF NOT EXISTS contract_negotiation_participant_context_id_created_at_index
    ON edc_contract_negotiation (participant_context_id, created_at);

-- Supports participant-scoped agreement queries (e.g. management API listing)
CREATE INDEX IF NOT EXISTS contract_agreement_participant_context_id_index
    ON edc_contract_agreement (agr_participant_context_id, signing_date);

-- Supports the lookup of agreements by asset (e.g. check before asset deletion)
CREATE INDEX IF NOT EXISTS contract_agreement_asset_id_index
    ON edc_contract_agreement (asset_id);


-- ---------------------------------------------------------------------------------------------------------------------
-- transfer-process-store-sql (transfer-process-schema.sql)
-- ---------------------------------------------------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS edc_transfer_process
(
    transferprocess_id         VARCHAR           PRIMARY KEY,
    type                       VARCHAR           NOT NULL,
    state                      INTEGER           NOT NULL,
    state_count                INTEGER DEFAULT 0 NOT NULL,
    state_time_stamp           BIGINT,
    created_at                 BIGINT            NOT NULL,
    updated_at                 BIGINT            NOT NULL,
    trace_context              JSON,
    error_detail               VARCHAR,
    private_properties         JSON,
    callback_addresses         JSON,
    pending                    BOOLEAN  DEFAULT FALSE,
    transfer_type              VARCHAR,
    protocol_messages          JSON,
    data_plane_id              VARCHAR,
    correlation_id             VARCHAR,
    counter_party_address      VARCHAR,
    protocol                   VARCHAR,
    asset_id                   VARCHAR,
    contract_id                VARCHAR,
    participant_context_id     VARCHAR NOT NULL,
    dataplane_metadata         JSON,
    data_address_alias         TEXT,
    claims                     JSON,
    data_address_owner         BOOLEAN DEFAULT FALSE,
    leased_by                  VARCHAR,
    leased_at                  BIGINT,
    lease_duration             INTEGER,
    version                    BIGINT  DEFAULT 0 NOT NULL
);

COMMENT ON COLUMN edc_transfer_process.trace_context IS 'Java Map serialized as JSON';
COMMENT ON COLUMN edc_transfer_process.dataplane_metadata IS 'Dataplane Metadata serialized as JSON';
COMMENT ON COLUMN edc_transfer_process.leased_at IS 'posix timestamp of lease';
COMMENT ON COLUMN edc_transfer_process.lease_duration IS 'duration of lease in milliseconds';
COMMENT ON COLUMN edc_transfer_process.version IS 'version of the entity, incremented on every save, used for optimistic locking';

-- This will help to identify states that need to be transitioned without a table scan when the entries grow
CREATE INDEX IF NOT EXISTS transfer_process_state ON edc_transfer_process (state,state_time_stamp);

-- Supports participant-scoped queries (e.g. management API listing), optionally sorted by creation date
CREATE INDEX IF NOT EXISTS transfer_process_participant_context_id_created_at_index
    ON edc_transfer_process (participant_context_id, created_at);

-- Supports the lookup of a transfer process by correlation id (e.g. on incoming protocol messages)
CREATE INDEX IF NOT EXISTS transfer_process_correlation_id_index
    ON edc_transfer_process (correlation_id, participant_context_id);


-- ---------------------------------------------------------------------------------------------------------------------
-- data-plane-instance-store-sql (dataplane-instance-schema.sql)
-- ---------------------------------------------------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS edc_data_plane_instance
(
    id                          VARCHAR NOT NULL,
    state                       INTEGER NOT NULL,
    state_time_stamp            BIGINT,
    created_at                  BIGINT  NOT NULL,
    updated_at                  BIGINT  NOT NULL,
    url                         VARCHAR NOT NULL,
    last_active                 BIGINT,
    participant_context_id      VARCHAR NOT NULL,
    allowed_source_types        JSON DEFAULT '[]',
    allowed_transfer_types      JSON DEFAULT '[]',
    destination_provision_types JSON DEFAULT '[]',
    labels                      JSON DEFAULT '[]',
    properties                  JSON DEFAULT '{}',
    authorization_profile       JSON,
    PRIMARY KEY (participant_context_id, id)
);

COMMENT ON COLUMN edc_data_plane_instance.allowed_source_types IS 'Java Set<String> serialized as JSON array';
COMMENT ON COLUMN edc_data_plane_instance.allowed_transfer_types IS 'Java Set<String> serialized as JSON array';
COMMENT ON COLUMN edc_data_plane_instance.destination_provision_types IS 'Java Set<String> serialized as JSON array';
COMMENT ON COLUMN edc_data_plane_instance.labels IS 'Java Set<String> serialized as JSON array';
COMMENT ON COLUMN edc_data_plane_instance.properties IS 'Java Map<String, Object> serialized as JSON';
COMMENT ON COLUMN edc_data_plane_instance.authorization_profile IS 'AuthorizationProfile serialized as JSON';

CREATE INDEX IF NOT EXISTS data_plane_instance_state ON edc_data_plane_instance (state);


-- ---------------------------------------------------------------------------------------------------------------------
-- policy-monitor-store-sql (policy-monitor-schema.sql)
-- ---------------------------------------------------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS edc_policy_monitor
(
    entry_id             VARCHAR NOT NULL PRIMARY KEY,
    state                INTEGER NOT NULL            ,
    created_at           BIGINT  NOT NULL            ,
    updated_at           BIGINT  NOT NULL            ,
    state_count          INTEGER DEFAULT 0 NOT NULL,
    state_time_stamp     BIGINT,
    trace_context        JSON,
    error_detail         VARCHAR,
    properties           JSON,
    contract_id          VARCHAR,
    leased_by            VARCHAR,
    leased_at            BIGINT,
    lease_duration       INTEGER
);

COMMENT ON COLUMN edc_policy_monitor.leased_at IS 'posix timestamp of lease';
COMMENT ON COLUMN edc_policy_monitor.lease_duration IS 'duration of lease in milliseconds';

-- This will help to identify states that need to be transitioned without a table scan when the entries grow
CREATE INDEX IF NOT EXISTS policy_monitor_state ON edc_policy_monitor (state,state_time_stamp);


-- ---------------------------------------------------------------------------------------------------------------------
-- partner-store-sql (partner-schema.sql)
-- ---------------------------------------------------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS edc_partner_group
(
    participant_context_id VARCHAR NOT NULL,        -- ID of the owning ParticipantContext
    id                     VARCHAR NOT NULL,        -- ID of the group, unique within the participant context
    name                   VARCHAR NOT NULL,
    description            VARCHAR,
    properties             JSON DEFAULT '{}',       -- Java Map<String,Object> serialized as JSON
    created_at             BIGINT  NOT NULL,        -- POSIX timestamp of the creation
    PRIMARY KEY (participant_context_id, id)
);

CREATE TABLE IF NOT EXISTS edc_partner
(
    participant_context_id VARCHAR NOT NULL,        -- ID of the owning ParticipantContext
    id                     VARCHAR NOT NULL,        -- ID of the partner, unique within the participant context
    identity               VARCHAR NOT NULL,        -- counterparty identity (e.g. DID), unique within the participant context
    name                   VARCHAR,
    properties             JSON DEFAULT '{}',       -- Java Map<String,Object> serialized as JSON
    group_ids              JSON DEFAULT '[]',       -- Java Set<String> of PartnerGroup ids serialized as JSON array
    created_at             BIGINT  NOT NULL,        -- POSIX timestamp of the creation
    PRIMARY KEY (participant_context_id, id),
    CONSTRAINT edc_partner_identity_uq UNIQUE (participant_context_id, identity)
);


-- ---------------------------------------------------------------------------------------------------------------------
-- dataspace-profile-store-sql (dataspace-profile-schema.sql)
-- ---------------------------------------------------------------------------------------------------------------------

-- table: edc_dataspace_profiles
CREATE TABLE IF NOT EXISTS edc_dataspace_profiles
(
    name                VARCHAR NOT NULL,
    protocol_version    VARCHAR,
    path                VARCHAR,
    binding             VARCHAR,
    namespace           VARCHAR,
    jsonld_contexts_url JSON,
    created_at          BIGINT  NOT NULL,
    trusted_issuers     JSON DEFAULT '[]',
    PRIMARY KEY (name)
);

COMMENT ON COLUMN edc_dataspace_profiles.jsonld_contexts_url IS 'Java List<String> serialized as JSON';


-- ---------------------------------------------------------------------------------------------------------------------
-- decentralized-claims-store-sql (dcp-scope-schema.sql)
-- ---------------------------------------------------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS edc_dcp_scope
(
    id             VARCHAR NOT NULL PRIMARY KEY,
    type           VARCHAR NOT NULL,
    value          VARCHAR NOT NULL,
    profile        VARCHAR NOT NULL,
    prefix_mapping VARCHAR
);

COMMENT ON COLUMN edc_dcp_scope.type IS 'DcpScope type (DEFAULT or POLICY)';
COMMENT ON COLUMN edc_dcp_scope.value IS 'The value identifying the actual scope';
COMMENT ON COLUMN edc_dcp_scope.prefix_mapping IS 'Optional prefix mapping, required for POLICY type';


-- ---------------------------------------------------------------------------------------------------------------------
-- cel-store-sql (cel-expression-schema.sql)
-- ---------------------------------------------------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS edc_cel_expression
(
    id VARCHAR PRIMARY KEY NOT NULL, -- ID
    scopes                 JSON DEFAULT '[]',
    left_operand           TEXT NOT NULL,
    expression             TEXT NOT NULL,
    description            TEXT NOT NULL,
    actions                JSON DEFAULT '[]',
    supported_operators    JSON DEFAULT '[]',
    created_date           BIGINT              NOT NULL, -- POSIX timestamp of the creation of the PC
    last_modified_date     BIGINT              NOT NULL       -- POSIX timestamp of the last modified date
);

-- Supports the lookup of expressions by left operand during policy evaluation
CREATE INDEX IF NOT EXISTS cel_expression_left_operand_index
    ON edc_cel_expression (left_operand);


-- ---------------------------------------------------------------------------------------------------------------------
-- document-cache-store-sql (document-cache-schema.sql)
-- ---------------------------------------------------------------------------------------------------------------------

-- table: edc_cached_document
CREATE TABLE IF NOT EXISTS edc_cached_document
(
    id            VARCHAR NOT NULL,
    url           VARCHAR NOT NULL,
    content       JSON,
    document_type VARCHAR NOT NULL,
    pull_strategy VARCHAR NOT NULL,
    created_at    BIGINT  NOT NULL,
    updated_at    BIGINT  NOT NULL,
    PRIMARY KEY (id)
);

COMMENT ON COLUMN edc_cached_document.content IS 'The cached document (a JSON-LD context or a JSON schema), serialized as JSON';

COMMENT ON COLUMN edc_cached_document.document_type IS 'The kind of cached document: JSON_LD or JSON_SCHEMA';

CREATE UNIQUE INDEX IF NOT EXISTS edc_cached_document_url_uindex
    ON edc_cached_document (url);


-- ---------------------------------------------------------------------------------------------------------------------
-- schema-validation-store-sql (schema-validation-schema.sql)
-- ---------------------------------------------------------------------------------------------------------------------

-- table: edc_schema_validator_registration
CREATE TABLE IF NOT EXISTS edc_schema_validator_registration
(
    id             VARCHAR NOT NULL,
    version        VARCHAR NOT NULL,
    validated_type VARCHAR NOT NULL,
    schema_id      VARCHAR NOT NULL,
    profiles       JSON,
    created_at     BIGINT  NOT NULL,
    updated_at     BIGINT  NOT NULL,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS edc_schema_validator_registration_version_type_index
    ON edc_schema_validator_registration (version, validated_type);


-- ---------------------------------------------------------------------------------------------------------------------
-- task-store-sql (task-schema.sql)
-- ---------------------------------------------------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS edc_tasks
(
    id                      VARCHAR PRIMARY KEY NOT NULL,
    name                    VARCHAR             NOT NULL,
    task_group              VARCHAR             NOT NULL,
    payload                 JSON DEFAULT '{}',
    retry_count             INT                 NOT NULL,
    timestamp               BIGINT              NOT NULL
);


-- ---------------------------------------------------------------------------------------------------------------------
-- jti-validation-store-sql (jti-validation-schema.sql)
-- ---------------------------------------------------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS edc_jti_validation
(
    token_id   VARCHAR NOT NULL PRIMARY KEY,
    expires_at BIGINT -- expiry time in epoch millis
);

-- Supports the periodic deletion of expired entries
CREATE INDEX IF NOT EXISTS jti_validation_expires_at_index
    ON edc_jti_validation (expires_at);


-- ---------------------------------------------------------------------------------------------------------------------
-- federated-catalog-cache-sql (cache-schema.sql)
-- ---------------------------------------------------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS edc_federated_catalog
(
    id                     VARCHAR NOT NULL,
    participant_context_id VARCHAR NOT NULL,
    catalog                JSON,
    marked                 BOOLEAN DEFAULT FALSE,
    PRIMARY KEY (participant_context_id, id)
);


-- ---------------------------------------------------------------------------------------------------------------------
-- target-node-directory-sql (target-node-directory-schema.sql)
-- ---------------------------------------------------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS edc_target_node_directory
(
    id                      VARCHAR NOT NULL,
    counter_party_id        VARCHAR,
    participant_context_id  VARCHAR NOT NULL,
    name                    VARCHAR NOT NULL,
    target_url              VARCHAR NOT NULL,
    supported_protocols     JSON,
    PRIMARY KEY (participant_context_id, id)
);

COMMENT ON COLUMN edc_target_node_directory.supported_protocols IS 'List<String> serialized as JSON';
