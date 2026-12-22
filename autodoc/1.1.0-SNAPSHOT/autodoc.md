Module `aes-encryption`
-----------------------
**Artifact:** org.eclipse.edc:aes-encryption:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.encryption.aes.AesEncryptionExtension`
**Name:** "AES Encryption Extension"

**Overview:** No overview provided.


### Configuration

| Key                            | Required | Type     | Default | Pattern | Min | Max | Description                                                     |
| ------------------------------ | -------- | -------- | ------- | ------- | --- | --- | --------------------------------------------------------------- |
| `edc.encryption.aes.key.alias` |          | `string` | ``      |         |     |     | The AES encryption key used for encrypting and decrypting data. |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.spi.security.Vault` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)
- `org.eclipse.edc.encryption.EncryptionAlgorithmRegistry` (required)

Module `api-core`
-----------------
**Artifact:** org.eclipse.edc:api-core:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.api.ApiCoreDefaultServicesExtension`
**Name:** "ApiCoreDefaultServicesExtension"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
- `org.eclipse.edc.api.auth.spi.registry.ApiAuthenticationRegistry`
- `org.eclipse.edc.api.auth.spi.registry.ApiAuthenticationProviderRegistry`

#### Referenced (injected) services
_None_

#### Class: `org.eclipse.edc.api.ApiCoreExtension`
**Name:** "API Core"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.spi.query.CriterionOperatorRegistry` (required)

Module `api-observability`
--------------------------
**Artifact:** org.eclipse.edc:api-observability:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.api.observability.ObservabilityApiExtension`
**Name:** "Observability API"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.spi.system.health.HealthCheckService` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.spi.system.apiversion.ApiVersionService` (required)

Module `asset-api`
------------------
**Artifact:** org.eclipse.edc:asset-api:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.api.management.asset.AssetApiExtension`
**Name:** "Management API: Asset"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.asset.AssetService` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.participantcontext.single.spi.SingleParticipantContextSupplier` (required)

Module `asset-api-v5`
---------------------
**Artifact:** org.eclipse.edc:asset-api-v5:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.api.management.asset.AssetApiV5Extension`
**Name:** "Management API: Asset V5"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.asset.AssetService` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.api.auth.spi.AuthorizationService` (required)

Module `asset-index-sql`
------------------------
**Artifact:** org.eclipse.edc:asset-index-sql:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
  - `org.eclipse.edc.connector.controlplane.store.sql.assetindex.schema.AssetStatements`

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.store.sql.assetindex.SqlAssetIndexServiceExtension`
**Name:** "SQL asset index"

**Overview:** No overview provided.


**Feature:** `edc.feature.persistence=postgres`

### Configuration

| Key                              | Required | Type     | Default   | Pattern | Min | Max | Description               |
| -------------------------------- | -------- | -------- | --------- | ------- | --- | --- | ------------------------- |
| `edc.sql.store.asset.datasource` | `*`      | `string` | `default` |         |     |     | The datasource to be used |

#### Provided services
- `org.eclipse.edc.connector.controlplane.asset.spi.index.AssetIndex`
- `org.eclipse.edc.connector.controlplane.asset.spi.index.DataAddressResolver`

#### Referenced (injected) services
- `org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.connector.controlplane.store.sql.assetindex.schema.AssetStatements` (optional)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.sql.QueryExecutor` (required)

Module `auth-configuration`
---------------------------
**Artifact:** org.eclipse.edc:auth-configuration:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.api.auth.configuration.ApiAuthenticationConfigurationExtension`
**Name:** "Api Authentication Configuration Extension"

**Overview:** No overview provided.


### Configuration

| Key                          | Required | Type     | Default | Pattern | Min | Max | Description |
| ---------------------------- | -------- | -------- | ------- | ------- | --- | --- | ----------- |
| `web.http.<alias>.auth.type` |          | `string` | ``      |         |     |     |             |
| `web.http.<alias>.auth`      | `*`      | `string` | ``      |         |     |     |             |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.api.auth.spi.registry.ApiAuthenticationProviderRegistry` (required)
- `org.eclipse.edc.api.auth.spi.registry.ApiAuthenticationRegistry` (required)
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)

Module `auth-delegated`
-----------------------
**Artifact:** org.eclipse.edc:auth-delegated:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.api.auth.delegated.DelegatedAuthenticationExtension`
**Name:** "Delegating Authentication Service Extension"

**Overview:**  Extension that registers an AuthenticationService that delegates authentication and authorization to a third-party IdP
 and register an {@link ApiAuthenticationProvider} under the type called delegated



### Configuration

| Key                                          | Required | Type     | Default     | Pattern | Min | Max | Description                                                                                |
| -------------------------------------------- | -------- | -------- | ----------- | ------- | --- | --- | ------------------------------------------------------------------------------------------ |
| `web.http.<context>.auth.dac.key.url`        | `*`      | `string` | ``          |         |     |     | URL where the third-party IdP's public key(s) can be resolved for the configured <context> |
| `web.http.<context>.auth.dac.cache.validity` | `*`      | `string` | `300000`    |         |     |     | Duration (in ms) that the internal key cache is valid for the configured <context>         |
| `edc.participant.id`                         | `*`      | `string` | `anonymous` |         |     |     | Configures the participant id this runtime is operating on behalf of                       |
| `edc.api.auth.dac.validation.tolerance`      | `*`      | `string` | `5000`      |         |     |     | Default token validation time tolerance (in ms), e.g. for nbf or exp claims                |
| `web.http.management.auth.dac.audience`      |          | `string` | ``          |         |     |     | Expected audience in the token received by the api management                              |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.api.auth.spi.registry.ApiAuthenticationProviderRegistry` (required)
- `org.eclipse.edc.token.spi.TokenValidationRulesRegistry` (required)
- `org.eclipse.edc.keys.spi.KeyParserRegistry` (required)
- `org.eclipse.edc.token.spi.TokenValidationService` (required)
- `java.time.Clock` (required)

Module `auth-tokenbased`
------------------------
**Artifact:** org.eclipse.edc:auth-tokenbased:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.api.auth.token.TokenBasedAuthenticationExtension`
**Name:** "Static token API Authentication"

**Overview:**  Extension that registers an AuthenticationService that uses API Keys and register
 an {@link ApiAuthenticationProvider} under the type called tokenbased



### Configuration

| Key                                 | Required | Type     | Default | Pattern | Min | Max | Description                                      |
| ----------------------------------- | -------- | -------- | ------- | ------- | --- | --- | ------------------------------------------------ |
| `web.http.<context>.auth.key`       | `*`      | `string` | ``      |         |     |     | The api key to use for the <context>             |
| `web.http.<context>.auth.key.alias` | `*`      | `string` | ``      |         |     |     | The vault api key alias to use for the <context> |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.spi.security.Vault` (required)
- `org.eclipse.edc.api.auth.spi.registry.ApiAuthenticationProviderRegistry` (required)

Module `callback-event-dispatcher`
----------------------------------
**Artifact:** org.eclipse.edc:callback-event-dispatcher:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.callback.dispatcher.CallbackEventDispatcherExtension`
**Name:** "Callback event dispatcher"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.spi.event.EventRouter` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.callback.CallbackRegistry` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.callback.CallbackClient` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.callback.ParticipantCallbackResolver` (required)

#### Class: `org.eclipse.edc.connector.controlplane.callback.dispatcher.CallbackEventDispatcherDefaultExtension`
**Name:** "Callback event dispatcher default services"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
- `org.eclipse.edc.connector.controlplane.services.spi.callback.CallbackClient`
- `org.eclipse.edc.connector.controlplane.services.spi.callback.ParticipantCallbackResolver`

#### Referenced (injected) services
- `org.eclipse.edc.http.spi.EdcHttpClient` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.spi.security.Vault` (required)
- `org.eclipse.edc.participantcontext.spi.config.ParticipantContextConfig` (optional)
- `org.eclipse.edc.participantcontext.spi.config.validation.ParticipantContextConfigValidatorRegistry` (optional)
- `org.eclipse.edc.spi.monitor.Monitor` (required)

Module `callback-static-endpoint`
---------------------------------
**Artifact:** org.eclipse.edc:callback-static-endpoint:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.callback.staticendpoint.CallbackStaticEndpointExtension`
**Name:** "Static callbacks extension"

**Overview:**  Extension for configuring the static endpoints for callbacks



### Configuration

| Key                                  | Required | Type     | Default | Pattern | Min | Max | Description                                                                                                             |
| ------------------------------------ | -------- | -------- | ------- | ------- | --- | --- | ----------------------------------------------------------------------------------------------------------------------- |
| `edc.callback.<alias>.uri`           | `*`      | `string` | ``      |         |     |     | URI of the callback endpoint.                                                                                           |
| `edc.callback.<alias>.events`        | `*`      | `string` | ``      |         |     |     | Comma separated list of events to trigger the callback. If not provided, the callback will be triggered for all events. |
| `edc.callback.<alias>.transactional` | `*`      | `string` | `false` |         |     |     | Whether the callback should be invoked in a transactional context. Default is false.                                    |
| `edc.callback.<alias>.auth.key`      |          | `string` | ``      |         |     |     | Authentication key to use for the callback. If not provided, no authentication will be used.                            |
| `edc.callback.<alias>.auth.codeid`   |          | `string` | ``      |         |     |     | Vault Alias of the authentication token to use for the callback. If not provided, no authentication will be used.       |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.connector.controlplane.services.spi.callback.CallbackRegistry` (required)

Module `catalog-api`
--------------------
**Artifact:** org.eclipse.edc:catalog-api:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.api.management.catalog.CatalogApiExtension`
**Name:** "Management API: Catalog"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.catalog.CatalogService` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.spi.query.CriterionOperatorRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.participantcontext.single.spi.SingleParticipantContextSupplier` (required)

Module `catalog-api-v5`
-----------------------
**Artifact:** org.eclipse.edc:catalog-api-v5:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.api.management.catalog.CatalogApiV5Extension`
**Name:** "Management API: Catalog"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.catalog.CatalogService` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.api.auth.spi.AuthorizationService` (required)
- `org.eclipse.edc.participantcontext.spi.service.ParticipantContextService` (required)
- `org.eclipse.edc.protocol.spi.ParticipantProfileService` (required)

Module `catalog-crawler-core`
-----------------------------
**Artifact:** org.eclipse.edc:catalog-crawler-core:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.catalog.crawler.CatalogCrawlerCoreExtension`
**Name:** "Catalog Crawler Core"

**Overview:** No overview provided.


### Configuration

| Key                                          | Required | Type     | Default | Pattern | Min | Max | Description                                                                                                                                                                                            |
| -------------------------------------------- | -------- | -------- | ------- | ------- | --- | --- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `edc.catalog.cache.execution.enabled`        | `*`      | `string` | `true`  |         |     |     | Determines whether catalog crawling is globally enabled or disabled                                                                                                                                    |
| `edc.catalog.cache.partition.num.crawlers`   | `*`      | `string` | `2`     |         |     |     | The number of crawlers (execution threads) that should be used. The engine will re-use crawlers when necessary.                                                                                        |
| `edc.catalog.cache.execution.period.seconds` | `*`      | `string` | `60`    |         |     |     | The time to elapse between two crawl runs                                                                                                                                                              |
| `edc.catalog.cache.execution.delay.seconds`  |          | `string` | `0`     |         |     |     | The initial delay for the cache crawler engine                                                                                                                                                         |
| `edc.catalog.cache.retry.retries.max`        | `*`      | `string` | `5`     |         |     |     | How many retries will be executed in case of crawler failure                                                                                                                                           |
| `edc.catalog.cache.retry.delay.seconds`      | `*`      | `string` | `10`    |         |     |     | How many seconds the crawler will await after a failure before retry                                                                                                                                   |
| `edc.catalog.cache.crawl.depth.max`          | `*`      | `string` | `2`     |         |     |     | How deep the sub-catalogs of a node's catalog are fetched: 1 fetches the sub-catalogs of the node's catalog, 2 their sub-catalogs too, and so on. Deeper sub-catalogs are not fetched, which is logged |
| `edc.catalog.cache.crawl.catalogs.max`       | `*`      | `string` | `100`   |         |     |     | The maximum number of catalogs, the node's catalog and its sub-catalogs, fetched when crawling a node. Further sub-catalogs are not fetched, which is logged                                           |
| `edc.catalog.cache.crawl.pages.max`          | `*`      | `string` | `1000`  |         |     |     | The maximum number of pages fetched for one catalog. Further pages are not fetched, which is logged                                                                                                    |
| `edc.catalog.cache.crawl.timeout.seconds`    | `*`      | `string` | `600`   |         |     |     | The maximum time, in seconds, of the crawl of a node, sub-catalogs and pages included. A crawl that takes longer fails, and is retried as any failed crawl                                             |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.catalog.spi.FederatedCatalogCache` (required)
- `org.eclipse.edc.crawler.spi.TargetNodeDirectory` (required)
- `org.eclipse.edc.participantcontext.spi.store.ParticipantContextStore` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolRemoteMessageDispatcher` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.event.EventRouter` (required)
- `org.eclipse.edc.crawler.spi.TargetNodeFilter` (optional)
- `org.eclipse.edc.spi.system.health.HealthCheckService` (optional)

#### Class: `org.eclipse.edc.catalog.crawler.CatalogCrawlerDefaultServicesExtension`
**Name:** "CatalogCrawlerDefaultServicesExtension"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
- `org.eclipse.edc.catalog.spi.FederatedCatalogCache`
- `org.eclipse.edc.crawler.spi.TargetNodeDirectory`
- `org.eclipse.edc.catalog.spi.QueryService`

#### Referenced (injected) services
- `org.eclipse.edc.catalog.spi.FederatedCatalogCache` (required)

Module `cel-api-v5`
-------------------
**Artifact:** org.eclipse.edc:cel-api-v5:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.api.management.cel.CelExpressionManagementApiExtension`
**Name:** "CEL management API Extension"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.policy.cel.service.CelPolicyExpressionService` (required)

Module `cel-core`
-----------------
**Artifact:** org.eclipse.edc:cel-core:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.policy.cel.CelPolicyDefaultServicesExtension`
**Name:** "Common Expression Language Policy Core Extension"

**Overview:**  Loads the CEL expressions declared in the configuration under {@code edc.policy.cel.expressions.<alias>.*} into the
 {@link CelPolicyExpressionService} at start-up. CEL expressions are global to the runtime, so a dataspace profile can
 ship its policy expressions together with the rest of its configuration.
 <p>
 The configuration is the source of truth for the ids it declares: an expression is created when it does not exist,
 and updated when its stored definition differs from the configured one. Expressions with other ids, e.g. the ones
 created through the Management API, are left untouched, and an expression removed from the configuration is not
 deleted. An expression that cannot be loaded, e.g. because it does not compile, makes the start-up fail.



### Configuration_None_

#### Provided services
- `org.eclipse.edc.policy.cel.store.CelExpressionStore`

#### Referenced (injected) services
- `org.eclipse.edc.spi.query.CriterionOperatorRegistry` (required)

#### Class: `org.eclipse.edc.policy.cel.CelExpressionConfigurationExtension`
**Name:** "CEL Expression Configuration Extension"

**Overview:**  Loads the CEL expressions declared in the configuration under {@code edc.policy.cel.expressions.<alias>.*} into the
 {@link CelPolicyExpressionService} at start-up. CEL expressions are global to the runtime, so a dataspace profile can
 ship its policy expressions together with the rest of its configuration.
 <p>
 The configuration is the source of truth for the ids it declares: an expression is created when it does not exist,
 and updated when its stored definition differs from the configured one. Expressions with other ids, e.g. the ones
 created through the Management API, are left untouched, and an expression removed from the configuration is not
 deleted. An expression that cannot be loaded, e.g. because it does not compile, makes the start-up fail.



### Configuration

| Key                                                      | Required | Type     | Default | Pattern | Min | Max | Description                                                                                                 |
| -------------------------------------------------------- | -------- | -------- | ------- | ------- | --- | --- | ----------------------------------------------------------------------------------------------------------- |
| `edc.policy.cel.expressions.<alias>.id`                  | `*`      | `string` | ``      |         |     |     | ID of the CEL expression. Expressions with this ID are created or updated at start-up.                      |
| `edc.policy.cel.expressions.<alias>.left.operand`        | `*`      | `string` | ``      |         |     |     | The left operand of the policy constraints the expression evaluates.                                        |
| `edc.policy.cel.expressions.<alias>.expression`          | `*`      | `string` | ``      |         |     |     | The CEL expression.                                                                                         |
| `edc.policy.cel.expressions.<alias>.description`         | `*`      | `string` | ``      |         |     |     | Description of the CEL expression.                                                                          |
| `edc.policy.cel.expressions.<alias>.scopes`              |          | `string` | ``      |         |     |     | Comma-separated list of the policy scopes the expression applies to. All scopes if not set.                 |
| `edc.policy.cel.expressions.<alias>.actions`             |          | `string` | ``      |         |     |     | Comma-separated list of actions: the expression is also bound to the constraints of these actions.          |
| `edc.policy.cel.expressions.<alias>.supported.operators` |          | `string` | ``      |         |     |     | Comma-separated list of the operators the expression supports, e.g. EQ,IS_ANY_OF. All operators if not set. |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.policy.cel.service.CelPolicyExpressionService` (required)
- `java.time.Clock` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)

#### Class: `org.eclipse.edc.policy.cel.CelPolicyCoreExtension`
**Name:** "Common Expression Language Policy Core Extension"

**Overview:**  Loads the CEL expressions declared in the configuration under {@code edc.policy.cel.expressions.<alias>.*} into the
 {@link CelPolicyExpressionService} at start-up. CEL expressions are global to the runtime, so a dataspace profile can
 ship its policy expressions together with the rest of its configuration.
 <p>
 The configuration is the source of truth for the ids it declares: an expression is created when it does not exist,
 and updated when its stored definition differs from the configured one. Expressions with other ids, e.g. the ones
 created through the Management API, are left untouched, and an expression removed from the configuration is not
 deleted. An expression that cannot be loaded, e.g. because it does not compile, makes the start-up fail.



### Configuration

| Key                           | Required | Type     | Default | Pattern | Min | Max | Description                                                                                                                                                                                                                                                                           |
| ----------------------------- | -------- | -------- | ------- | ------- | --- | --- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `edc.policy.cel.cache.ttl.ms` | `*`      | `string` | `5000`  |         |     |     | How long (in milliseconds) the registered CEL expressions are kept in memory before they are read from the store again. Changes made through this runtime apply immediately, changes made by other replicas within this time. 0 reads them from the store on every policy evaluation. |

#### Provided services
- `org.eclipse.edc.policy.cel.engine.CelExpressionEngine`
- `org.eclipse.edc.policy.cel.service.CelPolicyExpressionService`
- `org.eclipse.edc.policy.cel.function.context.CelParticipantAgentClaimMapperRegistry`
- `org.eclipse.edc.policy.cel.function.CelFunctionRegistry`

#### Referenced (injected) services
- `java.time.Clock` (required)
- `org.eclipse.edc.policy.engine.spi.PolicyEngine` (required)
- `org.eclipse.edc.policy.cel.store.CelExpressionStore` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)

Module `cel-store-sql`
----------------------
**Artifact:** org.eclipse.edc:cel-store-sql:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.policy.cel.store.sql.SqlCelExpressionStoreExtension`
**Name:** "Cel Expressions SQL Store Extension"

**Overview:** No overview provided.


**Feature:** `edc.feature.persistence=postgres`

### Configuration

| Key                            | Required | Type     | Default   | Pattern | Min | Max | Description               |
| ------------------------------ | -------- | -------- | --------- | ------- | --- | --- | ------------------------- |
| `edc.sql.store.cel.datasource` | `*`      | `string` | `default` |         |     |     | The datasource to be used |

#### Provided services
- `org.eclipse.edc.policy.cel.store.CelExpressionStore`

#### Referenced (injected) services
- `org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.sql.QueryExecutor` (required)
- `org.eclipse.edc.policy.cel.store.sql.CelExpressionStoreStatements` (optional)

Module `configuration-filesystem`
---------------------------------
**Artifact:** org.eclipse.edc:configuration-filesystem:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.configuration.filesystem.FsConfigurationExtension`
**Name:** "FS Configuration"

**Overview:**  Sources configuration values from a properties file.



### Configuration

| Key             | Required | Type     | Default | Pattern | Min | Max | Description |
| --------------- | -------- | -------- | ------- | ------- | --- | --- | ----------- |
| `edc.fs.config` | `*`      | `string` | ``      |         |     |     |             |

#### Provided services
_None_

#### Referenced (injected) services
_None_

Module `connector-core`
-----------------------
**Artifact:** org.eclipse.edc:connector-core:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.core.discovery.DiscoveryServicesExtension`
**Name:** "Discovery Services"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.protocol.spi.discovery.DiscoveryService` (required)

#### Class: `org.eclipse.edc.connector.core.CoreServicesExtension`
**Name:** "Core Services"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
- `org.eclipse.edc.participant.spi.ParticipantAgentService`
- `org.eclipse.edc.policy.engine.spi.PolicyEngine`
- `org.eclipse.edc.policy.context.request.spi.RequestScopeExtractorRegistry`

#### Referenced (injected) services
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.policy.engine.spi.RuleBindingRegistry` (required)

#### Class: `org.eclipse.edc.connector.core.discovery.DiscoveryDefaultServicesExtension`
**Name:** "Discovery Default Services"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
- `org.eclipse.edc.protocol.spi.discovery.DiscoveryService`

#### Referenced (injected) services
- `org.eclipse.edc.http.spi.EdcHttpClient` (required)
- `org.eclipse.edc.protocol.spi.ParticipantProfileService` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)

#### Class: `org.eclipse.edc.connector.core.CoreDefaultServicesExtension`
**Name:** "CoreDefaultServicesExtension"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
- `org.eclipse.edc.participant.spi.ParticipantIdMapper`
- `org.eclipse.edc.protocol.spi.DataspaceProfileContextRegistry`
- `org.eclipse.edc.policy.engine.spi.RuleBindingRegistry`

#### Referenced (injected) services
_None_

Module `connector-runtime`
--------------------------
**Artifact:** org.eclipse.edc:connector-runtime:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.federatedcatalog.end2end.DataplaneInstanceRegistrationExtension`
**Name:** "DataplaneInstanceRegistrationExtension"

### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.connector.controlplane.dataplane.spi.store.DataPlaneInstanceStore` (required)
- `org.eclipse.edc.participantcontext.single.spi.SingleParticipantContextSupplier` (required)

Module `console-monitor`
------------------------
**Artifact:** org.eclipse.edc:console-monitor:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.monitor.console.ConsoleMonitorExtension`
**Name:** "Console Monitor Extension"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
_None_

Module `contract-agreement-api`
-------------------------------
**Artifact:** org.eclipse.edc:contract-agreement-api:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.api.management.contractagreement.ContractAgreementApiExtension`
**Name:** "Management API: Contract Agreement"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.contractagreement.ContractAgreementService` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)

Module `contract-agreement-api-v5`
----------------------------------
**Artifact:** org.eclipse.edc:contract-agreement-api-v5:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.api.management.contractagreement.ContractAgreementApiV5Extension`
**Name:** "Management API: Contract Agreement"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.contractagreement.ContractAgreementService` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.api.auth.spi.AuthorizationService` (required)

Module `contract-definition-api`
--------------------------------
**Artifact:** org.eclipse.edc:contract-definition-api:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.api.management.contractdefinition.ContractDefinitionApiExtension`
**Name:** "Management API: Contract Definition"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.contractdefinition.ContractDefinitionService` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.spi.query.CriterionOperatorRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.participantcontext.single.spi.SingleParticipantContextSupplier` (required)

Module `contract-definition-api-v5`
-----------------------------------
**Artifact:** org.eclipse.edc:contract-definition-api-v5:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.api.management.contractdefinition.ContractDefinitionApiV5Extension`
**Name:** "Management API: Contract Definition"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.contractdefinition.ContractDefinitionService` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.api.auth.spi.AuthorizationService` (required)

Module `contract-definition-store-sql`
--------------------------------------
**Artifact:** org.eclipse.edc:contract-definition-store-sql:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.store.sql.contractdefinition.SqlContractDefinitionStoreExtension`
**Name:** "SQL contract definition store"

**Overview:** No overview provided.


**Feature:** `edc.feature.persistence=postgres`

### Configuration

| Key                                           | Required | Type     | Default   | Pattern | Min | Max | Description               |
| --------------------------------------------- | -------- | -------- | --------- | ------- | --- | --- | ------------------------- |
| `edc.sql.store.contractdefinition.datasource` | `*`      | `string` | `default` |         |     |     | The datasource to be used |

#### Provided services
- `org.eclipse.edc.connector.controlplane.contract.spi.offer.store.ContractDefinitionStore`

#### Referenced (injected) services
- `org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.connector.controlplane.store.sql.contractdefinition.schema.ContractDefinitionStatements` (optional)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.sql.QueryExecutor` (required)

Module `contract-negotiation-api`
---------------------------------
**Artifact:** org.eclipse.edc:contract-negotiation-api:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.api.management.contractnegotiation.ContractNegotiationApiExtension`
**Name:** "Management API: Contract Negotiation"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.contractnegotiation.ContractNegotiationService` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.participantcontext.single.spi.SingleParticipantContextSupplier` (required)

Module `contract-negotiation-api-v5`
------------------------------------
**Artifact:** org.eclipse.edc:contract-negotiation-api-v5:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.api.management.contractnegotiation.ContractNegotiationApiV5Extension`
**Name:** "Management API: Contract Negotiation"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.contractnegotiation.ContractNegotiationService` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.api.auth.spi.AuthorizationService` (required)
- `org.eclipse.edc.participantcontext.spi.service.ParticipantContextService` (required)
- `org.eclipse.edc.protocol.spi.ParticipantProfileService` (required)

Module `contract-negotiation-store-sql`
---------------------------------------
**Artifact:** org.eclipse.edc:contract-negotiation-store-sql:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.store.sql.contractnegotiation.SqlContractNegotiationStoreExtension`
**Name:** "SQL contract negotiation store"

**Overview:** No overview provided.


**Feature:** `edc.feature.persistence=postgres`

### Configuration

| Key                                            | Required | Type     | Default   | Pattern | Min | Max | Description                                                                                                                                                                                                                                                                                                                               |
| ---------------------------------------------- | -------- | -------- | --------- | ------- | --- | --- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `edc.sql.store.contractnegotiation.datasource` | `*`      | `string` | `default` |         |     |     | The datasource to be used                                                                                                                                                                                                                                                                                                                 |
| `edc.negotiation.state-machine.lease-duration` | `*`      | `string` | `PT60S`   |         |     |     | How long a runtime keeps the lease on a contract negotiation while processing it, in ISO-8601 duration format. It must be longer than the slowest processing step, e.g. a protocol message dispatch including HTTP timeouts and retries, otherwise the contract negotiation can be processed again, by another runtime or by the same one |

#### Provided services
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.store.ContractNegotiationStore`

#### Referenced (injected) services
- `org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `java.time.Clock` (required)
- `org.eclipse.edc.connector.controlplane.store.sql.contractnegotiation.store.schema.ContractNegotiationStatements` (optional)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.sql.QueryExecutor` (required)

Module `control-plane-aggregate-services`
-----------------------------------------
**Artifact:** org.eclipse.edc:control-plane-aggregate-services:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.services.ControlPlaneDataPlaneServicesExtension`
**Name:** "Control Plane Data Plane Services"

**Overview:** No overview provided.


### Configuration

| Key                                      | Required | Type     | Default  | Pattern | Min | Max | Description                                                                                              |
| ---------------------------------------- | -------- | -------- | -------- | ------- | --- | --- | -------------------------------------------------------------------------------------------------------- |
| `edc.dataplane.client.selector.strategy` | `*`      | `string` | `random` |         |     |     | Defines strategy for Data Plane instance selection in case Data Plane is not embedded in current runtime |

#### Provided services
- `org.eclipse.edc.connector.controlplane.dataplane.spi.DataPlaneSelectorService`

#### Referenced (injected) services
- `org.eclipse.edc.connector.controlplane.dataplane.spi.store.DataPlaneInstanceStore` (required)
- `org.eclipse.edc.connector.controlplane.dataplane.spi.strategy.SelectionStrategyRegistry` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.participantcontext.spi.check.ParticipantResourceCheckRegistry` (required)

#### Class: `org.eclipse.edc.connector.controlplane.services.ControlPlaneServicesExtension`
**Name:** "Control Plane Services"

**Overview:** No overview provided.


### Configuration

| Key                             | Required | Type     | Default | Pattern | Min | Max | Description                                                                         |
| ------------------------------- | -------- | -------- | ------- | ------- | --- | --- | ----------------------------------------------------------------------------------- |
| `edc.policy.validation.enabled` | `*`      | `string` | `true`  |         |     |     | If true enables the policy validation when creating and updating policy definitions |

#### Provided services
- `org.eclipse.edc.connector.controlplane.services.spi.asset.AssetService`
- `org.eclipse.edc.connector.spi.service.SecretService`
- `org.eclipse.edc.connector.controlplane.services.spi.catalog.CatalogService`
- `org.eclipse.edc.connector.controlplane.services.spi.catalog.CatalogProtocolService`
- `org.eclipse.edc.connector.controlplane.services.spi.contractagreement.ContractAgreementService`
- `org.eclipse.edc.connector.controlplane.services.spi.contractdefinition.ContractDefinitionService`
- `org.eclipse.edc.connector.controlplane.services.spi.contractnegotiation.ContractNegotiationService`
- `org.eclipse.edc.connector.controlplane.services.spi.contractnegotiation.ContractNegotiationProtocolService`
- `org.eclipse.edc.connector.controlplane.services.spi.policydefinition.PolicyDefinitionService`
- `org.eclipse.edc.connector.controlplane.services.spi.partner.PartnerService`
- `org.eclipse.edc.connector.controlplane.services.spi.partner.PartnerGroupService`
- `org.eclipse.edc.connector.controlplane.services.spi.transferprocess.TransferProcessService`
- `org.eclipse.edc.connector.controlplane.services.spi.transferprocess.TransferProcessProtocolService`
- `org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolTokenValidator`
- `org.eclipse.edc.connector.controlplane.services.spi.protocol.VersionProtocolService`

#### Referenced (injected) services
- `java.time.Clock` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)
- `org.eclipse.edc.spi.event.EventRouter` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolRemoteMessageDispatcher` (required)
- `org.eclipse.edc.connector.controlplane.asset.spi.index.AssetIndex` (required)
- `org.eclipse.edc.spi.security.Vault` (required)
- `org.eclipse.edc.connector.controlplane.contract.spi.offer.store.ContractDefinitionStore` (required)
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.store.ContractNegotiationStore` (required)
- `org.eclipse.edc.connector.controlplane.policy.spi.store.PolicyDefinitionStore` (required)
- `org.eclipse.edc.connector.controlplane.transfer.spi.store.TransferProcessStore` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.connector.controlplane.contract.spi.validation.ContractValidationService` (required)
- `org.eclipse.edc.connector.controlplane.contract.spi.offer.ConsumerOfferResolver` (required)
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.observe.ContractNegotiationObservable` (required)
- `org.eclipse.edc.connector.controlplane.transfer.spi.observe.TransferProcessObservable` (required)
- `org.eclipse.edc.spi.telemetry.Telemetry` (required)
- `org.eclipse.edc.participant.spi.ParticipantAgentService` (required)
- `org.eclipse.edc.connector.controlplane.catalog.spi.DataServiceRegistry` (required)
- `org.eclipse.edc.connector.controlplane.catalog.spi.DatasetResolver` (required)
- `org.eclipse.edc.spi.command.CommandHandlerRegistry` (required)
- `org.eclipse.edc.spi.iam.IdentityService` (required)
- `org.eclipse.edc.policy.engine.spi.PolicyEngine` (required)
- `org.eclipse.edc.policy.context.request.spi.RequestScopeExtractorRegistry` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolTokenValidator` (optional)
- `org.eclipse.edc.protocol.spi.DataspaceProfileContextRegistry` (required)
- `org.eclipse.edc.participantcontext.spi.identity.ParticipantIdentityResolver` (required)
- `org.eclipse.edc.connector.controlplane.transfer.spi.flow.DataFlowController` (required)
- `org.eclipse.edc.connector.controlplane.transfer.spi.types.DataAddressStore` (required)
- `org.eclipse.edc.connector.controlplane.partner.spi.store.PartnerStore` (required)
- `org.eclipse.edc.connector.controlplane.partner.spi.store.PartnerGroupStore` (required)
- `org.eclipse.edc.participantcontext.spi.check.ParticipantResourceCheckRegistry` (required)

Module `control-plane-catalog`
------------------------------
**Artifact:** org.eclipse.edc:control-plane-catalog:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.catalog.CatalogCoreExtension`
**Name:** "Catalog Core"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
- `org.eclipse.edc.connector.controlplane.catalog.spi.DatasetResolver`

#### Referenced (injected) services
- `org.eclipse.edc.connector.controlplane.asset.spi.index.AssetIndex` (required)
- `org.eclipse.edc.connector.controlplane.policy.spi.store.PolicyDefinitionStore` (required)
- `org.eclipse.edc.connector.controlplane.catalog.spi.DistributionResolver` (required)
- `org.eclipse.edc.spi.query.CriterionOperatorRegistry` (required)
- `org.eclipse.edc.connector.controlplane.contract.spi.offer.store.ContractDefinitionStore` (required)
- `org.eclipse.edc.policy.engine.spi.PolicyEngine` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)

#### Class: `org.eclipse.edc.connector.controlplane.catalog.CatalogDefaultServicesExtension`
**Name:** "Catalog Default Services"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
- `org.eclipse.edc.connector.controlplane.catalog.spi.DataServiceRegistry`
- `org.eclipse.edc.connector.controlplane.catalog.spi.DistributionResolver`

#### Referenced (injected) services
- `org.eclipse.edc.connector.controlplane.transfer.spi.flow.DataFlowController` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)

Module `control-plane-contract`
-------------------------------
**Artifact:** org.eclipse.edc:control-plane-contract:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.contract.ContractCoreExtension`
**Name:** "Contract Core"

**Overview:** No overview provided.


### Configuration

| Key                                                   | Required | Type     | Default | Pattern | Min | Max | Description                                                                 |
| ----------------------------------------------------- | -------- | -------- | ------- | ------- | --- | --- | --------------------------------------------------------------------------- |
| `edc.negotiation.state-machine.iteration-wait-millis` | `*`      | `string` | `1000`  |         |     |     | The iteration wait time in milliseconds in the state machine.               |
| `edc.negotiation.state-machine.batch-size`            | `*`      | `string` | `20`    |         |     |     | The number of entities to be processed on every iteration.                  |
| `edc.negotiation.send.retry.limit`                    | `*`      | `string` | `7`     |         |     |     | How many times a specific operation must be tried before failing with error |
| `edc.negotiation.send.retry.base-delay.ms`            | `*`      | `string` | `1000`  |         |     |     | The base delay for the consumer negotiation retry mechanism in millisecond  |

#### Provided services
- `org.eclipse.edc.connector.controlplane.contract.spi.validation.ContractValidationService`
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.ContractNegotiationPendingGuardRegistry`
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.NegotiationProcessors`

#### Referenced (injected) services
- `org.eclipse.edc.connector.controlplane.asset.spi.index.AssetIndex` (required)
- `org.eclipse.edc.policy.engine.spi.PolicyEngine` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)
- `java.time.Clock` (required)
- `org.eclipse.edc.spi.event.EventRouter` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.observe.ContractNegotiationObservable` (required)
- `org.eclipse.edc.protocol.spi.ProtocolWebhookResolver` (required)
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.store.ContractNegotiationStore` (required)
- `org.eclipse.edc.connector.controlplane.contract.spi.offer.store.ContractDefinitionStore` (required)
- `org.eclipse.edc.participantcontext.spi.identity.ParticipantIdentityResolver` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolRemoteMessageDispatcher` (required)

#### Class: `org.eclipse.edc.connector.controlplane.contract.ContractNegotiationDefaultServicesExtension`
**Name:** "Contract Negotiation Default Services"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
- `org.eclipse.edc.connector.controlplane.contract.spi.offer.ConsumerOfferResolver`
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.observe.ContractNegotiationObservable`
- `org.eclipse.edc.connector.controlplane.policy.spi.store.PolicyArchive`
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.ContractNegotiationPendingGuard`

#### Referenced (injected) services
- `org.eclipse.edc.connector.controlplane.contract.spi.offer.store.ContractDefinitionStore` (required)
- `org.eclipse.edc.connector.controlplane.policy.spi.store.PolicyDefinitionStore` (required)
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.store.ContractNegotiationStore` (required)

#### Class: `org.eclipse.edc.connector.controlplane.contract.ContractNegotiationCommandExtension`
**Name:** "Contract Negotiation command handlers"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.store.ContractNegotiationStore` (required)
- `org.eclipse.edc.spi.command.CommandHandlerRegistry` (required)
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.observe.ContractNegotiationObservable` (required)
- `org.eclipse.edc.spi.telemetry.Telemetry` (required)

Module `control-plane-contract-manager`
---------------------------------------
**Artifact:** org.eclipse.edc:control-plane-contract-manager:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.contract.ContractManagerExtension`
**Name:** "Contract Manager"

**Overview:** No overview provided.


**Feature:** `edc.feature.statemachine=polling` _(loaded as default if `edc.feature.statemachine` is not configured)_

### Configuration

| Key                                                   | Required | Type     | Default | Pattern | Min | Max | Description                                                                 |
| ----------------------------------------------------- | -------- | -------- | ------- | ------- | --- | --- | --------------------------------------------------------------------------- |
| `edc.negotiation.state-machine.iteration-wait-millis` | `*`      | `string` | `1000`  |         |     |     | The iteration wait time in milliseconds in the state machine.               |
| `edc.negotiation.state-machine.batch-size`            | `*`      | `string` | `20`    |         |     |     | The number of entities to be processed on every iteration.                  |
| `edc.negotiation.send.retry.limit`                    | `*`      | `string` | `7`     |         |     |     | How many times a specific operation must be tried before failing with error |
| `edc.negotiation.send.retry.base-delay.ms`            | `*`      | `string` | `1000`  |         |     |     | The base delay for the consumer negotiation retry mechanism in millisecond  |

#### Provided services
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.ConsumerContractNegotiationManager`
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.ProviderContractNegotiationManager`

#### Referenced (injected) services
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.store.ContractNegotiationStore` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)
- `org.eclipse.edc.spi.telemetry.Telemetry` (required)
- `java.time.Clock` (required)
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.ContractNegotiationPendingGuard` (required)
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.ContractNegotiationPendingGuardRegistry` (required)
- `org.eclipse.edc.spi.system.ExecutorInstrumentation` (required)
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.NegotiationProcessors` (required)
- `org.eclipse.edc.spi.system.health.HealthCheckService` (required)

Module `control-plane-contract-task-executor`
---------------------------------------------
**Artifact:** org.eclipse.edc:control-plane-contract-task-executor:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.controlplane.contract.negotiation.tasks.ContractNegotiationTaskExtension`
**Name:** "Contract Negotiation Task Extension"

**Overview:** No overview provided.


**Feature:** `edc.feature.statemachine=task`

### Configuration_None_

#### Provided services
- `org.eclipse.edc.controlplane.contract.spi.negotiation.ContractNegotiationTaskExecutor`

#### Referenced (injected) services
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.store.ContractNegotiationStore` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.ContractNegotiationPendingGuard` (required)
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.ContractNegotiationPendingGuardRegistry` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)
- `org.eclipse.edc.controlplane.tasks.TaskService` (required)
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.NegotiationProcessors` (required)
- `java.time.Clock` (required)
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.observe.ContractNegotiationObservable` (required)
- `org.eclipse.edc.spi.telemetry.Telemetry` (required)

Module `control-plane-core`
---------------------------
**Artifact:** org.eclipse.edc:control-plane-core:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.ControlPlaneDefaultServicesExtension`
**Name:** "Control Plane Default Services"

**Overview:**  Provides default service implementations for fallback



### Configuration

| Key                                            | Required | Type     | Default | Pattern | Min | Max | Description                                                                                                                                                                                                                                                                                                                               |
| ---------------------------------------------- | -------- | -------- | ------- | ------- | --- | --- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `edc.transfer.state-machine.lease-duration`    | `*`      | `string` | `PT60S` |         |     |     | How long a runtime keeps the lease on a transfer process while processing it, in ISO-8601 duration format. It must be longer than the slowest processing step, e.g. a protocol message dispatch including HTTP timeouts and retries, otherwise the transfer process can be processed again, by another runtime or by the same one         |
| `edc.negotiation.state-machine.lease-duration` | `*`      | `string` | `PT60S` |         |     |     | How long a runtime keeps the lease on a contract negotiation while processing it, in ISO-8601 duration format. It must be longer than the slowest processing step, e.g. a protocol message dispatch including HTTP timeouts and retries, otherwise the contract negotiation can be processed again, by another runtime or by the same one |

#### Provided services
- `org.eclipse.edc.connector.controlplane.asset.spi.index.AssetIndex`
- `org.eclipse.edc.connector.controlplane.asset.spi.index.DataAddressResolver`
- `org.eclipse.edc.connector.controlplane.contract.spi.offer.store.ContractDefinitionStore`
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.store.ContractNegotiationStore`
- `org.eclipse.edc.connector.controlplane.transfer.spi.store.TransferProcessStore`
- `org.eclipse.edc.connector.controlplane.policy.spi.store.PolicyDefinitionStore`
- `org.eclipse.edc.protocol.spi.store.DataspaceProfileStore`
- `org.eclipse.edc.connector.controlplane.partner.spi.store.PartnerStore`
- `org.eclipse.edc.connector.controlplane.partner.spi.store.PartnerGroupStore`
- `org.eclipse.edc.connector.controlplane.services.spi.callback.CallbackRegistry`
- `org.eclipse.edc.connector.controlplane.dataplane.spi.store.DataPlaneInstanceStore`
- `org.eclipse.edc.connector.controlplane.dataplane.spi.strategy.SelectionStrategyRegistry`

#### Referenced (injected) services
- `java.time.Clock` (required)
- `org.eclipse.edc.spi.query.CriterionOperatorRegistry` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)

Module `control-plane-spi`
--------------------------
**Name:** Control Plane SPI
**Artifact:** org.eclipse.edc:control-plane-spi:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
  - `org.eclipse.edc.participant.spi.ParticipantIdMapper`
  - `org.eclipse.edc.catalog.spi.FederatedCatalogCache`
  - `org.eclipse.edc.participantcontext.spi.config.validation.ParticipantContextConfigValidatorRegistry`
  - `org.eclipse.edc.participantcontext.single.spi.SingleParticipantContextSupplier`
  - `org.eclipse.edc.spi.iam.IdentityService`
  - `org.eclipse.edc.policy.cel.function.CelFunctionRegistry`
  - `org.eclipse.edc.policy.cel.function.context.CelParticipantAgentClaimMapperRegistry`
  - `org.eclipse.edc.policy.engine.spi.RuleBindingRegistry`
  - `org.eclipse.edc.policy.engine.spi.PolicyEngine`
  - `org.eclipse.edc.policy.context.request.spi.RequestScopeExtractorRegistry`
  - `org.eclipse.edc.crawler.spi.TargetNodeDirectory`
  - `org.eclipse.edc.crawler.spi.TargetNodeFilter`
  - `org.eclipse.edc.controlplane.contract.spi.negotiation.ContractNegotiationTaskExecutor`
  - `org.eclipse.edc.controlplane.tasks.TaskObservable`
  - `org.eclipse.edc.controlplane.iam.AudienceResolver`
  - `org.eclipse.edc.controlplane.transfer.spi.TransferProcessTaskExecutor`
  - `org.eclipse.edc.connector.controlplane.services.spi.policydefinition.PolicyDefinitionService`
  - `org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolTokenValidator`
  - `org.eclipse.edc.connector.controlplane.services.spi.callback.ParticipantCallbackResolver`
  - `org.eclipse.edc.connector.controlplane.services.spi.callback.CallbackRegistry`
  - `org.eclipse.edc.connector.controlplane.catalog.spi.ContractDefinitionResolver`
  - `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.ProviderContractNegotiationManager`
  - `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.ContractNegotiationPendingGuard`
  - `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.NegotiationWaitStrategy`
  - `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.ConsumerContractNegotiationManager`
  - `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.store.ContractNegotiationStore`
  - `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.observe.ContractNegotiationObservable`
  - `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.ContractNegotiationPendingGuardRegistry`
  - `org.eclipse.edc.connector.controlplane.contract.spi.validation.ContractValidationService`
  - `org.eclipse.edc.connector.controlplane.contract.spi.offer.store.ContractDefinitionStore`
  - `org.eclipse.edc.connector.controlplane.dataplane.spi.DataPlaneSelectorService`
  - `org.eclipse.edc.connector.controlplane.policy.spi.store.PolicyArchive`
  - `org.eclipse.edc.connector.controlplane.policy.spi.store.PolicyDefinitionStore`
  - `org.eclipse.edc.connector.controlplane.partner.spi.store.PartnerStore`
  - `org.eclipse.edc.connector.controlplane.partner.spi.store.PartnerGroupStore`
  - `org.eclipse.edc.connector.controlplane.transfer.spi.TransferProcessManager`
  - `org.eclipse.edc.connector.controlplane.transfer.spi.TransferProcessPendingGuard`
  - `org.eclipse.edc.connector.controlplane.transfer.spi.store.TransferProcessStore`
  - `org.eclipse.edc.connector.controlplane.transfer.spi.observe.TransferProcessObservable`
  - `org.eclipse.edc.connector.controlplane.asset.spi.index.AssetIndex`
  - `org.eclipse.edc.connector.controlplane.asset.spi.index.DataAddressResolver`
  - `org.eclipse.edc.protocol.spi.ProtocolWebhookResolver`
  - `org.eclipse.edc.protocol.spi.ParticipantProfileService`
  - `org.eclipse.edc.protocol.spi.ParticipantIdExtractionFunction`
  - `org.eclipse.edc.protocol.spi.DefaultParticipantIdExtractionFunction`
  - `org.eclipse.edc.protocol.spi.service.DataspaceProfileService`
  - `org.eclipse.edc.protocol.spi.store.DataspaceProfileStore`
  - `org.eclipse.edc.protocol.spi.discovery.DiscoveryService`

### Extensions
Module `control-plane-transfer`
-------------------------------
**Artifact:** org.eclipse.edc:control-plane-transfer:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.transfer.TransferCoreExtension`
**Name:** "Transfer Core"

**Overview:** No overview provided.


### Configuration

| Key                                                | Required | Type     | Default | Pattern | Min | Max | Description                                                                 |
| -------------------------------------------------- | -------- | -------- | ------- | ------- | --- | --- | --------------------------------------------------------------------------- |
| `edc.transfer.state-machine.iteration-wait-millis` | `*`      | `string` | `1000`  |         |     |     | The iteration wait time in milliseconds in the state machine.               |
| `edc.transfer.state-machine.batch-size`            | `*`      | `string` | `20`    |         |     |     | The number of entities to be processed on every iteration.                  |
| `edc.transfer.send.retry.limit`                    | `*`      | `string` | `7`     |         |     |     | How many times a specific operation must be tried before failing with error |
| `edc.transfer.send.retry.base-delay.ms`            | `*`      | `string` | `1000`  |         |     |     | The base delay for the consumer negotiation retry mechanism in millisecond  |

#### Provided services
- `org.eclipse.edc.connector.controlplane.transfer.spi.TransferProcessors`

#### Referenced (injected) services
- `org.eclipse.edc.connector.controlplane.transfer.spi.observe.TransferProcessObservable` (required)
- `org.eclipse.edc.spi.event.EventRouter` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.connector.controlplane.policy.spi.store.PolicyArchive` (required)
- `org.eclipse.edc.connector.controlplane.transfer.spi.flow.DataFlowController` (required)
- `org.eclipse.edc.connector.controlplane.transfer.spi.types.DataAddressStore` (required)
- `org.eclipse.edc.connector.controlplane.transfer.spi.store.TransferProcessStore` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)
- `org.eclipse.edc.connector.controlplane.asset.spi.index.DataAddressResolver` (required)
- `org.eclipse.edc.protocol.spi.ProtocolWebhookResolver` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolRemoteMessageDispatcher` (required)
- `java.time.Clock` (required)

#### Class: `org.eclipse.edc.connector.controlplane.transfer.TransferProcessCommandExtension`
**Name:** "TransferProcessCommandExtension"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.connector.controlplane.transfer.spi.store.TransferProcessStore` (required)
- `org.eclipse.edc.connector.controlplane.transfer.spi.observe.TransferProcessObservable` (required)
- `org.eclipse.edc.connector.controlplane.transfer.spi.types.DataAddressStore` (required)
- `java.time.Clock` (required)
- `org.eclipse.edc.spi.telemetry.Telemetry` (required)
- `org.eclipse.edc.spi.command.CommandHandlerRegistry` (required)
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.store.ContractNegotiationStore` (required)

#### Class: `org.eclipse.edc.connector.controlplane.transfer.TransferProcessDefaultServicesExtension`
**Name:** "Transfer Process Default Services"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
- `org.eclipse.edc.connector.controlplane.transfer.spi.observe.TransferProcessObservable`
- `org.eclipse.edc.connector.controlplane.transfer.spi.TransferProcessPendingGuard`
- `org.eclipse.edc.connector.controlplane.transfer.spi.types.DataAddressStore`

#### Referenced (injected) services
- `org.eclipse.edc.spi.security.Vault` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)

Module `control-plane-transfer-manager`
---------------------------------------
**Artifact:** org.eclipse.edc:control-plane-transfer-manager:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.transfer.TransferManagerExtension`
**Name:** "Transfer Manager"

**Overview:**  Provides transfer manager service to the system.



**Feature:** `edc.feature.statemachine=polling` _(loaded as default if `edc.feature.statemachine` is not configured)_

### Configuration

| Key                                                | Required | Type     | Default | Pattern | Min | Max | Description                                                                 |
| -------------------------------------------------- | -------- | -------- | ------- | ------- | --- | --- | --------------------------------------------------------------------------- |
| `edc.transfer.state-machine.iteration-wait-millis` | `*`      | `string` | `1000`  |         |     |     | The iteration wait time in milliseconds in the state machine.               |
| `edc.transfer.state-machine.batch-size`            | `*`      | `string` | `20`    |         |     |     | The number of entities to be processed on every iteration.                  |
| `edc.transfer.send.retry.limit`                    | `*`      | `string` | `7`     |         |     |     | How many times a specific operation must be tried before failing with error |
| `edc.transfer.send.retry.base-delay.ms`            | `*`      | `string` | `1000`  |         |     |     | The base delay for the consumer negotiation retry mechanism in millisecond  |

#### Provided services
- `org.eclipse.edc.connector.controlplane.transfer.spi.TransferProcessManager`

#### Referenced (injected) services
- `org.eclipse.edc.connector.controlplane.transfer.spi.store.TransferProcessStore` (required)
- `java.time.Clock` (required)
- `org.eclipse.edc.spi.telemetry.Telemetry` (required)
- `org.eclipse.edc.connector.controlplane.transfer.spi.TransferProcessPendingGuard` (required)
- `org.eclipse.edc.spi.system.ExecutorInstrumentation` (required)
- `org.eclipse.edc.connector.controlplane.transfer.spi.TransferProcessors` (required)
- `org.eclipse.edc.spi.system.health.HealthCheckService` (required)

Module `control-plane-transfer-task-executor`
---------------------------------------------
**Artifact:** org.eclipse.edc:control-plane-transfer-task-executor:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.controlplane.transfer.process.tasks.TransferProcessTaskExtension`
**Name:** "Transfer Task Extension"

**Overview:** No overview provided.


**Feature:** `edc.feature.statemachine=task`

### Configuration_None_

#### Provided services
- `org.eclipse.edc.controlplane.transfer.spi.TransferProcessTaskExecutor`

#### Referenced (injected) services
- `org.eclipse.edc.connector.controlplane.transfer.spi.store.TransferProcessStore` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.connector.controlplane.transfer.spi.TransferProcessPendingGuard` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)
- `org.eclipse.edc.controlplane.tasks.TaskService` (required)
- `org.eclipse.edc.connector.controlplane.transfer.spi.TransferProcessors` (required)
- `java.time.Clock` (required)
- `org.eclipse.edc.connector.controlplane.transfer.spi.observe.TransferProcessObservable` (required)
- `org.eclipse.edc.spi.telemetry.Telemetry` (required)

Module `core-spi`
-----------------
**Name:** Core services
**Artifact:** org.eclipse.edc:core-spi:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
  - `org.eclipse.edc.jwt.spi.signer.JwsSignerProvider`
  - `org.eclipse.edc.jwt.validation.jti.JtiValidationStore`
  - `org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry`
  - `org.eclipse.edc.transaction.spi.TransactionContext`
  - `org.eclipse.edc.document.cache.spi.store.CachedDocumentStore`
  - `org.eclipse.edc.document.cache.spi.CachedDocumentService`
  - `org.eclipse.edc.document.cache.spi.resolver.DocumentResolver`
  - `org.eclipse.edc.participantcontext.spi.check.ParticipantResourceCheckRegistry`
  - `org.eclipse.edc.validator.registration.spi.SchemaValidatorRegistrationService`
  - `org.eclipse.edc.validator.registration.spi.SchemaValidatorFactory`
  - `org.eclipse.edc.validator.registration.spi.store.SchemaValidatorRegistrationStore`
  - `org.eclipse.edc.spi.event.EventRouter`
  - `org.eclipse.edc.spi.command.CommandHandlerRegistry`
  - `org.eclipse.edc.spi.security.SignatureService`
  - `org.eclipse.edc.spi.security.Vault`
  - `org.eclipse.edc.spi.system.ExecutorInstrumentation`
  - `org.eclipse.edc.spi.system.health.HealthCheckService`
  - `org.eclipse.edc.web.spi.WebService`
  - `org.eclipse.edc.web.spi.validation.InterceptorFunctionRegistry`
  - `org.eclipse.edc.web.spi.WebServer`
  - `org.eclipse.edc.iam.did.spi.resolution.DidPublicKeyResolver`
  - `org.eclipse.edc.iam.did.spi.resolution.DidResolverRegistry`
  - `org.eclipse.edc.iam.did.spi.store.DidStore`
  - `org.eclipse.edc.iam.did.spi.credentials.CredentialsVerifier`
  - `org.eclipse.edc.iam.oauth2.spi.client.Oauth2Client`
  - `org.eclipse.edc.vault.hashicorp.spi.auth.HashicorpVaultTokenProvider`
  - `org.eclipse.edc.vault.hashicorp.spi.auth.HashicorpVaultTokenProviderFactory`
  - `org.eclipse.edc.api.auth.spi.AuthenticationService`
  - `org.eclipse.edc.api.auth.spi.ApiAuthenticationProvider`
  - `org.eclipse.edc.api.auth.spi.registry.ApiAuthenticationProviderRegistry`
  - `org.eclipse.edc.keys.spi.LocalPublicKeyService`
  - `org.eclipse.edc.keys.spi.PrivateKeyResolver`
  - `org.eclipse.edc.encryption.EncryptionAlgorithmRegistry`

### Extensions
Module `data-plane-instance-store-sql`
--------------------------------------
**Artifact:** org.eclipse.edc:data-plane-instance-store-sql:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.dataplane.selector.store.sql.SqlDataPlaneInstanceStoreExtension`
**Name:** "Sql Data Plane Instance Store"

**Overview:**  Extensions that expose an implementation of {@link DataPlaneInstanceStore} that uses SQL as backend storage



**Feature:** `edc.feature.persistence=postgres`

### Configuration

| Key                                          | Required | Type     | Default   | Pattern | Min | Max | Description               |
| -------------------------------------------- | -------- | -------- | --------- | ------- | --- | --- | ------------------------- |
| `edc.sql.store.dataplaneinstance.datasource` | `*`      | `string` | `default` |         |     |     | The datasource to be used |

#### Provided services
- `org.eclipse.edc.connector.controlplane.dataplane.spi.store.DataPlaneInstanceStore`

#### Referenced (injected) services
- `org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.connector.dataplane.selector.store.sql.schema.DataPlaneInstanceStatements` (optional)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.sql.QueryExecutor` (required)

Module `data-plane-selector-api`
--------------------------------
**Artifact:** org.eclipse.edc:data-plane-selector-api:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.dataplane.selector.DataPlaneSelectorApiExtension`
**Name:** "DataPlane selector API"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.connector.controlplane.dataplane.spi.DataPlaneSelectorService` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.participantcontext.single.spi.SingleParticipantContextSupplier` (required)

Module `data-plane-selector-api-v5`
-----------------------------------
**Artifact:** org.eclipse.edc:data-plane-selector-api-v5:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.dataplane.selector.DataPlaneSelectorApiV5Extension`
**Name:** "Management API: Dataplane Selector V5"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.connector.controlplane.dataplane.spi.DataPlaneSelectorService` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.api.auth.spi.AuthorizationService` (required)

Module `data-plane-signaling-core`
----------------------------------
**Artifact:** org.eclipse.edc:data-plane-signaling-core:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.signaling.DataPlaneSignalingFlowControllerExtension`
**Name:** "Data Plane Signaling Api"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
- `org.eclipse.edc.connector.controlplane.transfer.spi.flow.DataFlowController`

#### Referenced (injected) services
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.signaling.port.ClientFactory` (required)
- `org.eclipse.edc.connector.controlplane.dataplane.spi.DataPlaneSelectorService` (required)
- `org.eclipse.edc.connector.controlplane.transfer.spi.types.DataAddressStore` (required)
- `org.eclipse.edc.connector.controlplane.asset.spi.index.AssetIndex` (required)

#### Class: `org.eclipse.edc.signaling.DataPlaneSignalingExtension`
**Name:** "Data Plane Signaling"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
- `org.eclipse.edc.signaling.spi.authorization.SignalingAuthorizationRegistry`
- `org.eclipse.edc.signaling.port.ClientFactory`

#### Referenced (injected) services
- `org.eclipse.edc.http.spi.EdcHttpClient` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)

#### Class: `org.eclipse.edc.signaling.DataPlaneSignalingApiExtension`
**Name:** "Data Plane Signaling Api"

**Overview:** No overview provided.


### Configuration

| Key                       | Required | Type     | Default          | Pattern | Min | Max | Description                    |
| ------------------------- | -------- | -------- | ---------------- | ------- | --- | --- | ------------------------------ |
| `web.http.signaling.port` | `*`      | `string` | `8182`           |         |     |     | Port for signaling api context |
| `web.http.signaling.path` | `*`      | `string` | `/api/signaling` |         |     |     | Path for signaling api context |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.configuration.PortMappingRegistry` (required)
- `org.eclipse.edc.connector.controlplane.dataplane.spi.DataPlaneSelectorService` (required)
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.transferprocess.TransferProcessService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.spi.system.apiversion.ApiVersionService` (required)
- `org.eclipse.edc.signaling.spi.authorization.SignalingAuthorizationRegistry` (required)
- `org.eclipse.edc.participantcontext.single.spi.SingleParticipantContextSupplier` (optional)
- `org.eclipse.edc.api.auth.spi.AuthorizationService` (optional)

Module `data-plane-signaling-oauth2`
------------------------------------
**Artifact:** org.eclipse.edc:data-plane-signaling-oauth2:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.signaling.oauth2.DataPlaneSignalingOauth2Extension`
**Name:** "DataPlaneSignalingOauth2Extension"

### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.signaling.spi.authorization.SignalingAuthorizationRegistry` (required)
- `org.eclipse.edc.iam.oauth2.spi.client.Oauth2Client` (required)
- `org.eclipse.edc.token.spi.TokenValidationService` (required)
- `org.eclipse.edc.token.spi.TokenValidationRulesRegistry` (required)
- `java.time.Clock` (required)
- `org.eclipse.edc.jwt.validation.jti.JtiValidationStore` (required)
- `org.eclipse.edc.keys.spi.KeyParserRegistry` (required)
- `org.eclipse.edc.spi.security.Vault` (required)

Module `data-plane-signaling-oauth2-token-exchange`
---------------------------------------------------
**Artifact:** org.eclipse.edc:data-plane-signaling-oauth2-token-exchange:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.signaling.oauth2.tokenexchange.DataPlaneSignalingOauth2TokenExchangeExtension`
**Name:** "Data Plane Signaling OAuth2 Token Exchange"

**Overview:**  Registers the {@code oauth2_token_exchange} Data Plane Signaling authorization profile.



### Configuration

| Key                                             | Required | Type     | Default                                               | Pattern | Min | Max | Description                                                                                                                                                                                                                                                                                      |
| ----------------------------------------------- | -------- | -------- | ----------------------------------------------------- | ------- | --- | --- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `edc.dps.oauth2.tokenexchange.subjecttokenpath` | `*`      | `string` | `/var/run/secrets/kubernetes.io/serviceaccount/token` |         |     |     | Path to the file holding the workload credential (e.g. a projected Kubernetes ServiceAccount token) presented to the token exchange broker as the subject token                                                                                                                                  |
| `edc.dps.oauth2.tokenexchange.scope`            |          | `string` | ``                                                    |         |     |     | The scope requested for the exchanged token, used when the authorization profile does not carry one                                                                                                                                                                                              |
| `edc.dps.oauth2.tokenexchange.audience`         | `*`      | `string` | `edcv`                                                |         |     |     | The audience requested for the exchanged token. Must match the token-exchange service's configured audience.                                                                                                                                                                                     |
| `edc.dps.oauth2.tokenexchange.broker.enforce`   | `*`      | `string` | `true`                                                |         |     |     | If true, the token exchange broker and the requested resource are taken from this runtime's configuration, and data plane registrations must name the same broker. If false, they are taken from the data plane registrations: only use this when data planes are registered by trusted parties. |
| `edc.dps.oauth2.tokenexchange.endpoint`         |          | `string` | ``                                                    |         |     |     | The RFC 8693 token exchange endpoint of the broker to which the workload credential is sent                                                                                                                                                                                                      |
| `edc.dps.oauth2.tokenexchange.issuer`           |          | `string` | ``                                                    |         |     |     | The expected 'iss' claim of the tokens minted by the token exchange broker                                                                                                                                                                                                                       |
| `edc.dps.oauth2.tokenexchange.jwksuri`          |          | `string` | ``                                                    |         |     |     | The JWKS endpoint of the token exchange broker                                                                                                                                                                                                                                                   |
| `edc.dps.oauth2.tokenexchange.resource`         | `*`      | `string` | `{participantContextId}`                              |         |     |     | The resource requested from the token exchange broker for a data plane. Must contain the placeholder {participantContextId}, replaced by the participant context id of the data plane.                                                                                                           |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.signaling.spi.authorization.SignalingAuthorizationRegistry` (required)
- `org.eclipse.edc.iam.oauth2.spi.client.Oauth2Client` (required)
- `org.eclipse.edc.token.spi.TokenValidationService` (required)
- `org.eclipse.edc.token.spi.TokenValidationRulesRegistry` (required)
- `org.eclipse.edc.keys.spi.KeyParserRegistry` (required)
- `org.eclipse.edc.jwt.validation.jti.JtiValidationStore` (required)
- `java.time.Clock` (required)

Module `dataspace-profile-context-api-v5`
-----------------------------------------
**Artifact:** org.eclipse.edc:dataspace-profile-context-api-v5:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.api.management.participantcontext.profile.DataspaceProfileContextManagementApiExtension`
**Name:** "ParticipantContext config management API Extension"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.protocol.spi.ParticipantProfileService` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)
- `org.eclipse.edc.api.auth.spi.AuthorizationService` (required)
- `org.eclipse.edc.protocol.spi.service.DataspaceProfileService` (required)

Module `dataspace-profile-store-sql`
------------------------------------
**Artifact:** org.eclipse.edc:dataspace-profile-store-sql:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
  - `org.eclipse.edc.connector.controlplane.store.sql.dataspaceprofile.store.schema.DataspaceProfileStoreStatements`

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.store.sql.dataspaceprofile.SqlDataspaceProfileStoreExtension`
**Name:** "SQL dataspace profile store"

**Overview:** No overview provided.


**Feature:** `edc.feature.persistence=postgres`

### Configuration

| Key                                         | Required | Type     | Default   | Pattern | Min | Max | Description               |
| ------------------------------------------- | -------- | -------- | --------- | ------- | --- | --- | ------------------------- |
| `edc.sql.store.dataspaceprofile.datasource` | `*`      | `string` | `default` |         |     |     | The datasource to be used |

#### Provided services
- `org.eclipse.edc.protocol.spi.store.DataspaceProfileStore`

#### Referenced (injected) services
- `org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.connector.controlplane.store.sql.dataspaceprofile.store.schema.DataspaceProfileStoreStatements` (optional)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.sql.QueryExecutor` (required)

Module `dcp-scope-api-v5`
-------------------------
**Artifact:** org.eclipse.edc:dcp-scope-api-v5:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.api.management.dcpscope.DcpScopeApiV5Extension`
**Name:** "DcpScope Management API Extension"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.iam.decentralizedclaims.spi.scope.DcpScopeRegistry` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)

Module `decentralized-claims-cel`
---------------------------------
**Artifact:** org.eclipse.edc:decentralized-claims-cel:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.iam.decentralizedclaims.cel.DcpCelExtension`
**Name:** "DCP Common Expression Language Extensions"

**Overview:**  Common Expression Language extensions for decentralized claims processing.



### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.policy.cel.function.context.CelParticipantAgentClaimMapperRegistry` (required)
- `org.eclipse.edc.policy.cel.function.CelFunctionRegistry` (required)
- `java.time.Clock` (required)

Module `decentralized-claims-core`
----------------------------------
**Artifact:** org.eclipse.edc:decentralized-claims-core:1.1.0-SNAPSHOT

**Categories:** _iam, transform, jsonld, iam, transform, jsonld_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.iam.decentralizedclaims.core.DynamicDcpScopeExtension`
**Name:** "DCP Dynamic Scope Extension"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
- `org.eclipse.edc.iam.decentralizedclaims.spi.scope.DcpScopeRegistry`

#### Referenced (injected) services
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.iam.decentralizedclaims.spi.scope.store.DcpScopeStore` (required)
- `org.eclipse.edc.iam.decentralizedclaims.spi.scope.ScopeExtractorRegistry` (required)

#### Class: `org.eclipse.edc.iam.decentralizedclaims.core.DynamicDcpScopeConfigurationExtension`
**Name:** "DCP Dynamic Scope Configuration Extension"

**Overview:** No overview provided.


### Configuration

| Key                                         | Required | Type     | Default | Pattern | Min | Max | Description                                                                                 |
| ------------------------------------------- | -------- | -------- | ------- | ------- | --- | --- | ------------------------------------------------------------------------------------------- |
| `edc.iam.dcp.scopes.<alias>.id`             | `*`      | `string` | ``      |         |     |     | ID of the scope.                                                                            |
| `edc.iam.dcp.scopes.<alias>.type`           | `*`      | `string` | ``      |         |     |     | The type of the scope. Supported values are 'DEFAULT' and 'POLICY'.                         |
| `edc.iam.dcp.scopes.<alias>.value`          | `*`      | `string` | ``      |         |     |     | The value of the scope.                                                                     |
| `edc.iam.dcp.scopes.<alias>.prefix.mapping` |          | `string` | ``      |         |     |     | The prefix mapping for the left operand for applying the scope. Required if type is 'POLICY |
| `edc.iam.dcp.scopes.<alias>.profile`        | `*`      | `string` | `*`     |         |     |     | The profile this scope applies to. Use '*' to apply to all profiles.                        |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.iam.decentralizedclaims.spi.scope.DcpScopeRegistry` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)

#### Class: `org.eclipse.edc.iam.decentralizedclaims.core.DcpCoreExtension`
**Name:** "DCP Core Extension"

**Overview:** No overview provided.


### Configuration

| Key                                            | Required | Type     | Default | Pattern | Min | Max | Description                                                                                                                                                                                                                                                                     |
| ---------------------------------------------- | -------- | -------- | ------- | ------- | --- | --- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `edc.participant.did`                          |          | `string` | ``      |         |     |     | DID of the participant, only needed if different from the value in edc.participant.id                                                                                                                                                                                           |
| `edc.sql.store.jti.cleanup.period`             | `*`      | `string` | `60`    |         |     |     | The period of the JTI entry reaper thread in seconds                                                                                                                                                                                                                            |
| `edc.iam.accesstoken.jti.validation`           | `*`      | `string` | `true`  |         |     |     | Activate or deactivate JTI validation                                                                                                                                                                                                                                           |
| `edc.iam.accesstoken.claims.required`          | `*`      | `string` | `true`  |         |     |     | If true (default), self-issued ID tokens without a 'jti' or 'iat' claim are rejected, as required by the DCP specification. Set to false to accept them from counter-parties whose token issuer does not set these claims.                                                      |
| `edc.iam.presentation.binding.required`        | `*`      | `string` | `false` |         |     |     | Rejects Verifiable Presentations that are not bound to an audience and an expiry: JWT presentations without 'exp' and VCDM 2.0 presentations without 'aud', Linked-Data presentations without a proof 'domain' and 'expires'. If disabled, these are only checked when present. |
| `edc.iam.vc.validation.schema.subject-only`    | `*`      | `string` | `false` |         |     |     | When set to true, the JSON schema referenced in a VC will be validated only against the credential subjects instead of the credential itself.                                                                                                                                   |
| `edc.iam.vc.validation.issuer.types.match-any` | `*`      | `string` | `false` |         |     |     | If true, a credential is accepted when any of its types is supported by its trusted issuer. If false (default), the trusted issuer must support every type of the credential, except the base 'VerifiableCredential' type.                                                      |

#### Provided services
- `org.eclipse.edc.spi.iam.IdentityService`
- `org.eclipse.edc.iam.verifiablecredentials.spi.validation.PresentationVerifier`

#### Referenced (injected) services
- `org.eclipse.edc.iam.decentralizedclaims.spi.SecureTokenService` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.iam.decentralizedclaims.spi.verification.CredentialVerifierRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `java.time.Clock` (required)
- `org.eclipse.edc.iam.did.spi.resolution.DidResolverRegistry` (required)
- `org.eclipse.edc.token.spi.TokenValidationService` (required)
- `org.eclipse.edc.token.spi.TokenValidationRulesRegistry` (required)
- `org.eclipse.edc.iam.did.spi.resolution.DidPublicKeyResolver` (required)
- `org.eclipse.edc.iam.decentralizedclaims.spi.ClaimTokenCreatorFunction` (required)
- `org.eclipse.edc.participant.spi.ParticipantAgentService` (required)
- `org.eclipse.edc.iam.decentralizedclaims.spi.DcpParticipantAgentServiceExtension` (optional)
- `org.eclipse.edc.iam.verifiablecredentials.spi.model.RevocationServiceRegistry` (required)
- `org.eclipse.edc.participantcontext.spi.config.ParticipantContextConfig` (required)
- `org.eclipse.edc.participantcontext.spi.config.validation.ParticipantContextConfigValidatorRegistry` (required)
- `org.eclipse.edc.jwt.validation.jti.JtiValidationStore` (required)
- `org.eclipse.edc.spi.system.ExecutorInstrumentation` (required)
- `org.eclipse.edc.iam.decentralizedclaims.spi.PresentationRequestService` (required)
- `org.eclipse.edc.protocol.spi.discovery.DiscoveryService` (required)

#### Class: `org.eclipse.edc.iam.decentralizedclaims.core.DcpPresentationRequestExtension`
**Name:** "DCP Presentation Request Extension"

**Overview:** No overview provided.


### Configuration

| Key                                           | Required | Type     | Default    | Pattern | Min | Max | Description                                                                                                                                  |
| --------------------------------------------- | -------- | -------- | ---------- | ------- | --- | --- | -------------------------------------------------------------------------------------------------------------------------------------------- |
| `edc.iam.credentialservice.timeout.call`      | `*`      | `string` | `PT10S`    |         |     |     | Maximum duration of a presentation query to a Credential Service, including connecting and reading the response, in ISO-8601 duration format |
| `edc.iam.credentialservice.retries.max`       | `*`      | `string` | `0`        |         |     |     | Maximum number of retries of a presentation query that could not be sent (connection failure)                                                |
| `edc.iam.credentialservice.response.size.max` | `*`      | `string` | `10485760` |         |     |     | Maximum size of a presentation query response, in bytes                                                                                      |

#### Provided services
- `org.eclipse.edc.iam.decentralizedclaims.spi.PresentationRequestService`
- `org.eclipse.edc.iam.decentralizedclaims.spi.CredentialServiceClient`

#### Referenced (injected) services
- `org.eclipse.edc.iam.decentralizedclaims.spi.SecureTokenService` (required)
- `org.eclipse.edc.iam.did.spi.resolution.DidResolverRegistry` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.http.spi.EdcHttpClient` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)

#### Class: `org.eclipse.edc.iam.decentralizedclaims.core.DcpTransformExtension`
**Name:** "DCP Transform Extension"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)

#### Class: `org.eclipse.edc.iam.decentralizedclaims.core.DcpScopeExtractorExtension`
**Name:** "DCP scope extractor extension"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.iam.decentralizedclaims.spi.scope.ScopeExtractorRegistry` (required)
- `org.eclipse.edc.policy.context.request.spi.RequestScopeExtractorRegistry` (required)
- `org.eclipse.edc.iam.decentralizedclaims.spi.scope.DcpScopeRegistry` (required)

#### Class: `org.eclipse.edc.iam.decentralizedclaims.core.DcpDefaultServicesExtension`
**Name:** "DCP Extension to register default services"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
- `org.eclipse.edc.iam.decentralizedclaims.spi.verification.SignatureSuiteRegistry`
- `org.eclipse.edc.iam.decentralizedclaims.spi.verification.CredentialVerifierRegistry`
- `org.eclipse.edc.protocol.spi.DefaultParticipantIdExtractionFunction`
- `org.eclipse.edc.iam.decentralizedclaims.spi.scope.ScopeExtractorRegistry`
- `org.eclipse.edc.controlplane.iam.AudienceResolver`
- `org.eclipse.edc.iam.decentralizedclaims.spi.ClaimTokenCreatorFunction`
- `org.eclipse.edc.iam.decentralizedclaims.spi.scope.store.DcpScopeStore`

#### Referenced (injected) services
- `org.eclipse.edc.spi.query.CriterionOperatorRegistry` (required)

Module `decentralized-claims-ldp`
---------------------------------
**Artifact:** org.eclipse.edc:decentralized-claims-ldp:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.iam.decentralizedclaims.ldp.DcpLdpVerifierExtension`
**Name:** "DCP Linked-Data Verifier Extension"

**Overview:**  Adds the verification of Linked-Data (LDP) presentations and credentials to DCP.
 <p>
 LDP credentials are not supported by default, only JWT credentials are: runtimes that need to accept LDP
 presentations have to add this extension explicitly.



### Configuration

| Key                                     | Required | Type     | Default | Pattern | Min | Max | Description                                                                                                                 |
| --------------------------------------- | -------- | -------- | ------- | ------- | --- | --- | --------------------------------------------------------------------------------------------------------------------------- |
| `edc.iam.presentation.binding.required` | `*`      | `string` | `false` |         |     |     | Rejects Linked-Data presentations without a proof 'domain' and 'expires'. If disabled, these are only checked when present. |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.iam.decentralizedclaims.spi.verification.CredentialVerifierRegistry` (required)
- `org.eclipse.edc.iam.decentralizedclaims.spi.verification.SignatureSuiteRegistry` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.iam.did.spi.resolution.DidResolverRegistry` (required)
- `java.time.Clock` (required)

Module `decentralized-claims-store-sql`
---------------------------------------
**Artifact:** org.eclipse.edc:decentralized-claims-store-sql:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.iam.decentralizedclaims.store.sql.SqlDcpScopeStoreExtension`
**Name:** "Sql DCP Scope Store"

**Overview:**  Provides an SQL-backed implementation of {@link DcpScopeStore}.



**Feature:** `edc.feature.persistence=postgres`

### Configuration

| Key                                 | Required | Type     | Default   | Pattern | Min | Max | Description               |
| ----------------------------------- | -------- | -------- | --------- | ------- | --- | --- | ------------------------- |
| `edc.sql.store.dcpscope.datasource` | `*`      | `string` | `default` |         |     |     | The datasource to be used |

#### Provided services
- `org.eclipse.edc.iam.decentralizedclaims.spi.scope.store.DcpScopeStore`

#### Referenced (injected) services
- `org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.iam.decentralizedclaims.store.sql.schema.DcpScopeStatements` (optional)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.sql.QueryExecutor` (required)

Module `decentralized-claims-sts-registry`
------------------------------------------
**Artifact:** org.eclipse.edc:decentralized-claims-sts-registry:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.iam.decentralizedclaims.sts.registry.SecureTokenServiceRegistryExtension`
**Name:** "Secure Token Service Registry Extension"

**Overview:**  Provides a {@link SecureTokenServiceRegistry} and a dispatching {@link SecureTokenService} that resolves the concrete
 implementation to use per participant context from the registry, based on the {@code edc.iam.sts} property.



### Configuration

| Key                        | Required | Type     | Default | Pattern | Min | Max | Description                                                                                   |
| -------------------------- | -------- | -------- | ------- | ------- | --- | --- | --------------------------------------------------------------------------------------------- |
| `edc.iam.sts.default.type` | `*`      | `string` | `oauth` |         |     |     | Default STS type to use when the 'edc.iam.sts' property is not set on the participant context |

#### Provided services
- `org.eclipse.edc.iam.decentralizedclaims.spi.SecureTokenServiceRegistry`
- `org.eclipse.edc.iam.decentralizedclaims.spi.SecureTokenService`

#### Referenced (injected) services
- `org.eclipse.edc.participantcontext.spi.config.ParticipantContextConfig` (required)
- `org.eclipse.edc.participantcontext.spi.config.validation.ParticipantContextConfigValidatorRegistry` (required)

Module `decentralized-claims-sts-remote-client`
-----------------------------------------------
**Artifact:** org.eclipse.edc:decentralized-claims-sts-remote-client:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.iam.decentralizedclaims.sts.remote.client.StsRemoteClientExtension`
**Name:** "Sts remote client extension"

**Overview:**  Configuration Extension for the STS OAuth2 client



### Configuration

| Key                                     | Required | Type     | Default | Pattern | Min | Max | Description                                |
| --------------------------------------- | -------- | -------- | ------- | ------- | --- | --- | ------------------------------------------ |
| `edc.iam.sts.oauth.token.url`           | `*`      | `string` | ``      |         |     |     | STS OAuth2 endpoint for requesting a token |
| `edc.iam.sts.oauth.client.id`           | `*`      | `string` | ``      |         |     |     | STS OAuth2 client id                       |
| `edc.iam.sts.oauth.client.secret.alias` | `*`      | `string` | ``      |         |     |     | Vault alias of STS OAuth2 client secret    |

#### Provided services
- `org.eclipse.edc.iam.decentralizedclaims.spi.SecureTokenService`

#### Referenced (injected) services
- `org.eclipse.edc.iam.oauth2.spi.client.Oauth2Client` (required)
- `org.eclipse.edc.participantcontext.spi.config.ParticipantContextConfig` (required)
- `org.eclipse.edc.spi.security.Vault` (required)

Module `decentralized-claims-sts-remote-registrar`
--------------------------------------------------
**Artifact:** org.eclipse.edc:decentralized-claims-sts-remote-registrar:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.iam.decentralizedclaims.sts.remote.registrar.StsRemoteRegistrarExtension`
**Name:** "Sts remote registrar extension"

**Overview:**  Registers the remote (OAuth2) {@link RemoteSecureTokenService} into the {@link SecureTokenServiceRegistry} bound to
 the {@code "oauth"} type, so it can be selected dynamically per participant context.



### Configuration

| Key                                     | Required | Type     | Default | Pattern | Min | Max | Description                                |
| --------------------------------------- | -------- | -------- | ------- | ------- | --- | --- | ------------------------------------------ |
| `edc.iam.sts.oauth.token.url`           | `*`      | `string` | ``      |         |     |     | STS OAuth2 endpoint for requesting a token |
| `edc.iam.sts.oauth.client.id`           | `*`      | `string` | ``      |         |     |     | STS OAuth2 client id                       |
| `edc.iam.sts.oauth.client.secret.alias` | `*`      | `string` | ``      |         |     |     | Vault alias of STS OAuth2 client secret    |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.iam.decentralizedclaims.spi.SecureTokenServiceRegistry` (required)
- `org.eclipse.edc.iam.oauth2.spi.client.Oauth2Client` (required)
- `org.eclipse.edc.participantcontext.spi.config.ParticipantContextConfig` (required)
- `org.eclipse.edc.spi.security.Vault` (required)
- `org.eclipse.edc.participantcontext.spi.config.validation.ParticipantContextConfigValidatorRegistry` (required)

Module `decentralized-claims-sts-signature-registrar`
-----------------------------------------------------
**Artifact:** org.eclipse.edc:decentralized-claims-sts-signature-registrar:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.iam.decentralizedclaims.sts.signature.StsSignatureRegistrarExtension`
**Name:** "Sts signature registrar extension"

**Overview:**  Registers a {@link SignatureSecureTokenService} into the {@link SecureTokenServiceRegistry} bound to the
 {@code "signature"} type. The {@link SignatureSecureTokenService} signs Self-Issued tokens using a
 {@link SignatureService} (the key never leaves the signing service), via a {@link SignatureServiceJwsSignerProvider}.



### Configuration

| Key                                      | Required | Type     | Default | Pattern | Min | Max | Description                                                                           |
| ---------------------------------------- | -------- | -------- | ------- | ------- | --- | --- | ------------------------------------------------------------------------------------- |
| `edc.iam.sts.signature.token.expiration` | `*`      | `string` | `600`   |         |     |     | Validity (in seconds) of the Self-Issued tokens generated by the signature-backed STS |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.iam.decentralizedclaims.spi.SecureTokenServiceRegistry` (required)
- `org.eclipse.edc.spi.security.SignatureService` (optional)
- `org.eclipse.edc.participantcontext.spi.config.ParticipantContextConfig` (required)
- `java.time.Clock` (required)
- `org.eclipse.edc.participantcontext.spi.config.validation.ParticipantContextConfigValidatorRegistry` (required)

Module `discovery-api-v5`
-------------------------
**Artifact:** org.eclipse.edc:discovery-api-v5:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.api.management.discovery.DiscoveryApiV5Extension`
**Name:** "Discovery Management API Extension"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.protocol.spi.discovery.DiscoveryService` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)
- `org.eclipse.edc.api.auth.spi.AuthorizationService` (required)

Module `document-cache-api`
---------------------------
**Artifact:** org.eclipse.edc:document-cache-api:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.document.cache.api.CachedDocumentApiExtension`
**Name:** "Management API: Document Cache"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.document.cache.spi.CachedDocumentService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)

Module `document-cache-core`
----------------------------
**Artifact:** org.eclipse.edc:document-cache-core:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.document.cache.DocumentCacheDefaultServicesExtension`
**Name:** "Document Cache Default Services"

**Overview:**  Provides the {@link CachedDocumentService}, synchronizes the persisted cache into the {@link JsonLd}
 service at boot, and periodically refreshes refreshable entries.



### Configuration_None_

#### Provided services
- `org.eclipse.edc.document.cache.spi.store.CachedDocumentStore`
- `org.eclipse.edc.document.cache.spi.resolver.DocumentResolver`

#### Referenced (injected) services
- `org.eclipse.edc.spi.query.CriterionOperatorRegistry` (required)
- `org.eclipse.edc.http.spi.EdcHttpClient` (required)

#### Class: `org.eclipse.edc.document.cache.DocumentCacheExtension`
**Name:** "Document Cache"

**Overview:**  Provides the {@link CachedDocumentService}, synchronizes the persisted cache into the {@link JsonLd}
 service at boot, and periodically refreshes refreshable entries.



### Configuration

| Key                                      | Required | Type     | Default   | Pattern | Min | Max | Description                                                                                              |
| ---------------------------------------- | -------- | -------- | --------- | ------- | --- | --- | -------------------------------------------------------------------------------------------------------- |
| `edc.document.cache.refresh.enabled`     | `*`      | `string` | `true`    |         |     |     | Enables the background refresh of cached documents                                                       |
| `edc.document.cache.refresh.interval.ms` | `*`      | `string` | `3600000` |         |     |     | Interval (in milliseconds) between background refreshes of cached documents with pull strategy 'always'. |

#### Provided services
- `org.eclipse.edc.document.cache.spi.CachedDocumentService`

#### Referenced (injected) services
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.document.cache.spi.store.CachedDocumentStore` (required)
- `org.eclipse.edc.document.cache.spi.resolver.DocumentResolver` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.spi.system.ExecutorInstrumentation` (required)
- `java.time.Clock` (required)

Module `document-cache-store-sql`
---------------------------------
**Artifact:** org.eclipse.edc:document-cache-store-sql:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
  - `org.eclipse.edc.document.cache.store.sql.schema.CachedDocumentStoreStatements`

### Extensions
#### Class: `org.eclipse.edc.document.cache.store.sql.SqlCachedDocumentStoreExtension`
**Name:** "SQL cached document store"

**Overview:** No overview provided.


**Feature:** `edc.feature.persistence=postgres`

### Configuration

| Key                                      | Required | Type     | Default   | Pattern | Min | Max | Description               |
| ---------------------------------------- | -------- | -------- | --------- | ------- | --- | --- | ------------------------- |
| `edc.sql.store.documentcache.datasource` | `*`      | `string` | `default` |         |     |     | The datasource to be used |

#### Provided services
- `org.eclipse.edc.document.cache.spi.store.CachedDocumentStore`

#### Referenced (injected) services
- `org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.document.cache.store.sql.schema.CachedDocumentStoreStatements` (optional)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.sql.QueryExecutor` (required)

Module `dps-tck-connector-under-test`
-------------------------------------
**Artifact:** org.eclipse.edc:dps-tck-connector-under-test:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.tck.dps.signaling.DpsTckExtension`
**Name:** "DPS TCK Signaling Trigger"

**Overview:**  Registers a webhook endpoint on the "tck" context that the TCK uses to trigger
 DataFlowPrepareMessage dispatching via a real TransferProcess.



### Configuration

| Key                          | Required | Type     | Default                | Pattern | Min | Max | Description                                                                      |
| ---------------------------- | -------- | -------- | ---------------------- | ------- | --- | --- | -------------------------------------------------------------------------------- |
| `web.http.tck.port`          | `*`      | `string` | `8687`                 |         |     |     | Port for tck api context                                                         |
| `web.http.tck.path`          | `*`      | `string` | `/tck`                 |         |     |     | Path for tck api context                                                         |
| `edc.participant.context.id` | `*`      | `string` | `participantContextId` |         |     |     | Configures the participant context id for the tck suite runtime                  |
| `edc.tck.dataplane.url`      | `*`      | `string` | ``                     |         |     |     | Base URL of the TCK acting as data plane, equal to dataspacetck.callback.address |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.configuration.PortMappingRegistry` (required)
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.transferprocess.TransferProcessService` (required)
- `org.eclipse.edc.connector.controlplane.dataplane.spi.DataPlaneSelectorService` (required)
- `org.eclipse.edc.participantcontext.single.spi.SingleParticipantContextSupplier` (required)
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.store.ContractNegotiationStore` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.asset.AssetService` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)

Module `dps-tck-virtual-connector-under-test`
---------------------------------------------
**Artifact:** org.eclipse.edc:dps-tck-virtual-connector-under-test:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.tck.dps.virtual.VirtualDpsTckExtension`
**Name:** "Virtual DPS TCK Setup"

**Overview:**  Sets up the virtual runtime for the DPS TCK: creates the participant context, registers the TCK as data plane, seeds
 the asset and the contract agreement used by the TCK, and registers the webhook the TCK uses to trigger transfers.



### Configuration

| Key                          | Required | Type     | Default                | Pattern | Min | Max | Description                                                                      |
| ---------------------------- | -------- | -------- | ---------------------- | ------- | --- | --- | -------------------------------------------------------------------------------- |
| `web.http.tck.port`          | `*`      | `string` | `8687`                 |         |     |     | Port for tck api context                                                         |
| `web.http.tck.path`          | `*`      | `string` | `/tck`                 |         |     |     | Path for tck api context                                                         |
| `edc.participant.context.id` | `*`      | `string` | `participantContextId` |         |     |     | Configures the participant context id for the tck suite runtime                  |
| `edc.tck.dataplane.url`      | `*`      | `string` | ``                     |         |     |     | Base URL of the TCK acting as data plane, equal to dataspacetck.callback.address |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.configuration.PortMappingRegistry` (required)
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.transferprocess.TransferProcessService` (required)
- `org.eclipse.edc.connector.controlplane.dataplane.spi.DataPlaneSelectorService` (required)
- `org.eclipse.edc.participantcontext.spi.service.ParticipantContextService` (required)
- `org.eclipse.edc.participantcontext.spi.config.service.ParticipantContextConfigService` (required)
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.store.ContractNegotiationStore` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.asset.AssetService` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)

Module `dsp-catalog-http-api-2025`
----------------------------------
**Artifact:** org.eclipse.edc:dsp-catalog-http-api-2025:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.protocol.dsp.catalog.http.api.v2025.DspCatalogApi2025Extension`
**Name:** "Dataspace Protocol 2025/1 API Catalog Extension"

**Overview:**  Creates and registers the controller for dataspace protocol v2025/1 catalog requests.



### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.catalog.CatalogProtocolService` (required)
- `org.eclipse.edc.connector.controlplane.catalog.spi.DataServiceRegistry` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.protocol.dsp.http.spi.message.DspRequestHandler` (required)
- `org.eclipse.edc.spi.query.CriterionOperatorRegistry` (required)
- `org.eclipse.edc.protocol.spi.DataspaceProfileContextRegistry` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.participantcontext.single.spi.SingleParticipantContextSupplier` (required)
- `org.eclipse.edc.protocol.spi.ProtocolWebhookResolver` (required)

Module `dsp-catalog-http-api-2025-virtual`
------------------------------------------
**Artifact:** org.eclipse.edc:dsp-catalog-http-api-2025-virtual:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.protocol.dsp.catalog.http.api.v2025.virtual.DspVirtualCatalogApi2025Extension`
**Name:** "Dataspace Protocol 2025/1 API Catalog Extension"

**Overview:**  Creates and registers the controller for dataspace protocol v2025/1 catalog requests.



### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.connector.controlplane.services.spi.catalog.CatalogProtocolService` (required)
- `org.eclipse.edc.connector.controlplane.catalog.spi.DataServiceRegistry` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.protocol.dsp.http.spi.message.DspRequestHandler` (required)
- `org.eclipse.edc.spi.query.CriterionOperatorRegistry` (required)
- `org.eclipse.edc.protocol.spi.ProtocolWebhookResolver` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.participantcontext.spi.service.ParticipantContextService` (required)
- `org.eclipse.edc.protocol.spi.ParticipantProfileService` (required)
- `org.eclipse.edc.protocol.spi.DataspaceProfileContextRegistry` (required)
- `org.eclipse.edc.protocol.dsp.spi.http.DspVirtualSubResourceLocator` (required)

Module `dsp-catalog-http-dispatcher`
------------------------------------
**Artifact:** org.eclipse.edc:dsp-catalog-http-dispatcher:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.protocol.dsp.catalog.http.dispatcher.DspCatalogHttpDispatcherExtension`
**Name:** "Dataspace Protocol Catalog HTTP Dispatcher Extension"

**Overview:**  Creates and registers the HTTP dispatcher delegate for sending a catalog request as defined in
 the dataspace protocol specification.



### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolRemoteMessageDispatcher` (required)
- `org.eclipse.edc.protocol.dsp.http.spi.serialization.JsonLdRemoteMessageSerializer` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.protocol.RequestBasePathProvider` (required)

Module `dsp-catalog-transform-2025`
-----------------------------------
**Artifact:** org.eclipse.edc:dsp-catalog-transform-2025:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.protocol.dsp.catalog.transform.v2025.DspCatalogTransformV2025Extension`
**Name:** "Dataspace Protocol 2025/1 Catalog Transform Extension"

**Overview:**  Provides the transformers for DSP v2025/1 catalog message types via the {@link TypeTransformerRegistry}.



### Configuration

| Key                         | Required | Type     | Default | Pattern | Min | Max | Description                                                                                                                                                                                                                                                                                                                                                                                       |
| --------------------------- | -------- | -------- | ------- | ------- | --- | --- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `edc.dsp.catalog.limit.max` |          | `string` | ``      |         |     |     | Maximum number of datasets in a page of the DSP catalog. A catalog request with a greater limit gets this many datasets, and a next link to the following ones. Consumers that page by offset and stop at the first page that is not full (e.g. the catalog crawler before it followed the next links) get only part of the catalog when this is lower than their page size. Not set: no maximum. |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.participant.spi.ParticipantIdMapper` (required)
- `org.eclipse.edc.spi.query.CriterionOperatorRegistry` (required)

Module `dsp-http-api-base-configuration`
----------------------------------------
**Artifact:** org.eclipse.edc:dsp-http-api-base-configuration:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.protocol.dsp.http.api.configuration.DspApiBaseConfigurationExtension`
**Name:** "Dataspace Protocol API Base Configuration Extension"

**Overview:** No overview provided.


### Configuration

| Key                           | Required | Type     | Default         | Pattern | Min | Max | Description                                                                                                                                                    |
| ----------------------------- | -------- | -------- | --------------- | ------- | --- | --- | -------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `web.http.protocol.port`      | `*`      | `string` | `8282`          |         |     |     | Port for protocol api context                                                                                                                                  |
| `web.http.protocol.path`      | `*`      | `string` | `/api/protocol` |         |     |     | Path for protocol api context                                                                                                                                  |
| `edc.dsp.callback.virtual`    |          | `string` | ``              |         |     |     | Append the participant context placeholder to the default protocol callback address (default false). Only used when edc.dsp.callback.address is not configured |
| ~~web.http.protocol.virtual~~ |          | `string` | ``              |         |     |     | Deprecated, use edc.dsp.callback.virtual                                                                                                                       |
| `edc.dsp.callback.address`    |          | `string` | ``              |         |     |     | Configures endpoint for reaching the Protocol API in the form "<hostname:protocol.port/protocol.path>"                                                         |

#### Provided services
- `org.eclipse.edc.protocol.dsp.http.spi.api.DspBaseWebhookAddress`

#### Referenced (injected) services
- `org.eclipse.edc.spi.system.Hostname` (required)
- `org.eclipse.edc.web.spi.configuration.PortMappingRegistry` (required)
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)

Module `dsp-http-api-configuration-2025`
----------------------------------------
**Artifact:** org.eclipse.edc:dsp-http-api-configuration-2025:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.protocol.dsp.http.api.configuration.v2025.DspApiConfigurationV2025Extension`
**Name:** "Dataspace Protocol 2025/1 API Configuration Extension"

**Overview:**  Registers protocol webhook, API transformers and namespaces for DSP v2025/1.



### Configuration

| Key                                            | Required | Type     | Default | Pattern | Min | Max | Description                                                            |
| ---------------------------------------------- | -------- | -------- | ------- | ------- | --- | --- | ---------------------------------------------------------------------- |
| `edc.iam.trustedissuer.<alias>.id`             | `*`      | `string` | ``      |         |     |     | ID of the issuer.                                                      |
| `edc.iam.trustedissuer.<alias>.supportedtypes` | `*`      | `string` | `["*"]` |         |     |     | Supported credential types for this issuer, as a JSON serialized list. |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.participant.spi.ParticipantIdMapper` (required)
- `org.eclipse.edc.protocol.dsp.http.spi.api.DspBaseWebhookAddress` (required)
- `org.eclipse.edc.protocol.spi.DataspaceProfileContextRegistry` (required)
- `org.eclipse.edc.protocol.spi.DefaultParticipantIdExtractionFunction` (required)
- `org.eclipse.edc.spi.query.CriterionOperatorRegistry` (required)

Module `dsp-http-api-configuration-2025-virtual`
------------------------------------------------
**Artifact:** org.eclipse.edc:dsp-http-api-configuration-2025-virtual:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.protocol.dsp.http.api.configuration.v2025.virtual.DspVirtualApiConfigurationV2025Extension`
**Name:** "Dataspace Protocol 2025/1 API Virtual Configuration Extension"

**Overview:**  Registers protocol webhook, API transformers and namespaces for DSP v2025/1 in virtual connector mode.



### Configuration

| Key                                            | Required | Type     | Default | Pattern | Min | Max | Description                                                            |
| ---------------------------------------------- | -------- | -------- | ------- | ------- | --- | --- | ---------------------------------------------------------------------- |
| `edc.iam.trustedissuer.<alias>.id`             | `*`      | `string` | ``      |         |     |     | ID of the issuer.                                                      |
| `edc.iam.trustedissuer.<alias>.supportedtypes` | `*`      | `string` | `["*"]` |         |     |     | Supported credential types for this issuer, as a JSON serialized list. |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.participant.spi.ParticipantIdMapper` (required)
- `org.eclipse.edc.protocol.dsp.http.spi.api.DspBaseWebhookAddress` (required)
- `org.eclipse.edc.protocol.spi.DataspaceProfileContextRegistry` (required)
- `org.eclipse.edc.protocol.spi.DefaultParticipantIdExtractionFunction` (required)
- `org.eclipse.edc.spi.query.CriterionOperatorRegistry` (required)

Module `dsp-http-core`
----------------------
**Artifact:** org.eclipse.edc:dsp-http-core:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.protocol.dsp.http.DspHttpCoreExtension`
**Name:** "Dataspace Protocol Core Extension"

**Overview:**  Provides an implementation of {@link ProtocolRemoteMessageDispatcher} to support sending dataspace
 protocol messages. The dispatcher can then be used by other extensions to add support for
 specific message types.



### Configuration_None_

#### Provided services
- `org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolRemoteMessageDispatcher`
- `org.eclipse.edc.protocol.dsp.http.spi.message.DspRequestHandler`
- `org.eclipse.edc.protocol.dsp.http.spi.serialization.JsonLdRemoteMessageSerializer`
- `org.eclipse.edc.protocol.dsp.spi.transform.DspProtocolTypeTransformerRegistry`
- `org.eclipse.edc.connector.controlplane.services.spi.protocol.RequestBasePathProvider`

#### Referenced (injected) services
- `org.eclipse.edc.http.spi.EdcHttpClient` (required)
- `dev.failsafe.RetryPolicy<okhttp3.Response>` (required)
- `org.eclipse.edc.spi.iam.IdentityService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.token.spi.TokenDecorator` (optional)
- `org.eclipse.edc.policy.context.request.spi.RequestScopeExtractorRegistry` (required)
- `org.eclipse.edc.controlplane.iam.AudienceResolver` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.protocol.spi.DataspaceProfileContextRegistry` (required)

Module `dsp-http-core-virtual`
------------------------------
**Artifact:** org.eclipse.edc:dsp-http-core-virtual:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.protocol.dsp.http.profile.DataspaceProfileConfigurationExtension`
**Name:** "Dataspace Profile Configuration Extension"

**Overview:** No overview provided.


### Configuration

| Key                                                  | Required | Type     | Default | Pattern | Min | Max | Description                                                                   |
| ---------------------------------------------------- | -------- | -------- | ------- | ------- | --- | --- | ----------------------------------------------------------------------------- |
| `edc.dataspace.profiles.<alias>.name`                | `*`      | `string` | ``      |         |     |     | The name of the dataspace profile.                                            |
| `edc.dataspace.profiles.<alias>.protocol.version`    | `*`      | `string` | ``      |         |     |     | The version of the DSP protocol this profile binds to.                        |
| `edc.dataspace.profiles.<alias>.protocol.binding`    | `*`      | `string` | ``      |         |     |     | The protocol binding (e.g. 'http') of the DSP protocol this profile binds to. |
| `edc.dataspace.profiles.<alias>.protocol.namespace`  | `*`      | `string` | ``      |         |     |     | The JSON-LD namespace of the dataspace profile.                               |
| `edc.dataspace.profiles.<alias>.jsonld.context.urls` | `*`      | `string` | ``      |         |     |     | The JSON-LD context URLs of the dataspace profile.                            |

#### Provided services
- `org.eclipse.edc.protocol.spi.service.DataspaceProfileService`

#### Referenced (injected) services
- `org.eclipse.edc.protocol.spi.DefaultParticipantIdExtractionFunction` (required)
- `org.eclipse.edc.protocol.spi.DataspaceProfileContextRegistry` (required)
- `org.eclipse.edc.protocol.dsp.http.spi.api.DspBaseWebhookAddress` (required)
- `org.eclipse.edc.protocol.spi.store.DataspaceProfileStore` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)

#### Class: `org.eclipse.edc.protocol.dsp.http.DspVirtualHttpCoreExtension`
**Name:** "Dataspace Protocol Core Virtual Extension"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
- `org.eclipse.edc.protocol.dsp.spi.http.DspVirtualSubResourceLocator`

#### Referenced (injected) services
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.protocol.spi.DataspaceProfileContextRegistry` (required)
- `org.eclipse.edc.protocol.spi.ParticipantProfileService` (required)
- `org.eclipse.edc.participantcontext.spi.service.ParticipantContextService` (required)

Module `dsp-metadata-http-api-virtual`
--------------------------------------
**Artifact:** org.eclipse.edc:dsp-metadata-http-api-virtual:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.protocol.dsp.metadata.http.api.DspVirtualMetadataApiExtension`
**Name:** "Dataspace Protocol Virtual Metadata Api"

**Overview:**  Provide API for the protocol versions.



### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.protocol.spi.ParticipantProfileService` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.participantcontext.spi.service.ParticipantContextService` (required)

Module `dsp-negotiation-http-api-2025`
--------------------------------------
**Artifact:** org.eclipse.edc:dsp-negotiation-http-api-2025:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.protocol.dsp.negotiation.http.api.v2025.DspNegotiationApi2025Extension`
**Name:** "Dataspace Protocol Negotiation Api v2025/1"

**Overview:**  Creates and registers the controller for dataspace protocol v2025/1 negotiation requests.



### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.contractnegotiation.ContractNegotiationProtocolService` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.protocol.dsp.http.spi.message.DspRequestHandler` (required)
- `org.eclipse.edc.protocol.spi.DataspaceProfileContextRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.participantcontext.single.spi.SingleParticipantContextSupplier` (required)

Module `dsp-negotiation-http-api-2025-virtual`
----------------------------------------------
**Artifact:** org.eclipse.edc:dsp-negotiation-http-api-2025-virtual:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.protocol.dsp.negotiation.http.api.v2025.virtual.DspVirtualNegotiationApi2025Extension`
**Name:** "Dataspace Protocol Negotiation Api v2025/1"

**Overview:**  Creates and registers the controller for dataspace protocol v2025/1 negotiation requests.



### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.connector.controlplane.services.spi.contractnegotiation.ContractNegotiationProtocolService` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.protocol.dsp.http.spi.message.DspRequestHandler` (required)
- `org.eclipse.edc.protocol.spi.DataspaceProfileContextRegistry` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.participantcontext.spi.service.ParticipantContextService` (required)
- `org.eclipse.edc.protocol.spi.ParticipantProfileService` (required)
- `org.eclipse.edc.protocol.dsp.spi.http.DspVirtualSubResourceLocator` (required)

Module `dsp-negotiation-http-dispatcher`
----------------------------------------
**Artifact:** org.eclipse.edc:dsp-negotiation-http-dispatcher:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.protocol.dsp.negotiation.http.dispatcher.DspNegotiationHttpDispatcherExtension`
**Name:** "Dataspace Protocol Negotiation HTTP Dispatcher Extension"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolRemoteMessageDispatcher` (required)
- `org.eclipse.edc.protocol.dsp.http.spi.serialization.JsonLdRemoteMessageSerializer` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.protocol.dsp.spi.transform.DspProtocolTypeTransformerRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.protocol.RequestBasePathProvider` (required)

Module `dsp-negotiation-transform-2025`
---------------------------------------
**Artifact:** org.eclipse.edc:dsp-negotiation-transform-2025:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.protocol.dsp.negotiation.transform.v2025.DspNegotiationTransformV2025Extension`
**Name:** "Dataspace Protocol 2025/1 Negotiation Transform Extension"

**Overview:**  Provides the transformers for DSP v2025/1 negotiation message types via the {@link TypeTransformerRegistry}.



### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)

Module `dsp-transfer-process-http-api-2025`
-------------------------------------------
**Artifact:** org.eclipse.edc:dsp-transfer-process-http-api-2025:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.protocol.dsp.transferprocess.http.api.v2025.DspTransferProcessApi2025Extension`
**Name:** "Dataspace Protocol 2025/1: TransferProcess API Extension"

**Overview:**  Creates and registers the controller for dataspace protocol v2025/1 transfer process requests.



### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.transferprocess.TransferProcessProtocolService` (required)
- `org.eclipse.edc.protocol.dsp.http.spi.message.DspRequestHandler` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.protocol.spi.DataspaceProfileContextRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.participantcontext.single.spi.SingleParticipantContextSupplier` (required)

Module `dsp-transfer-process-http-api-2025-virtual`
---------------------------------------------------
**Artifact:** org.eclipse.edc:dsp-transfer-process-http-api-2025-virtual:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.protocol.dsp.transferprocess.http.api.v2025.virtual.DspVirtualTransferProcessApi2025Extension`
**Name:** "Dataspace Protocol 2025/1: TransferProcess API Extension"

**Overview:**  Creates and registers the controller for dataspace protocol v2025/1 transfer process requests.



### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.connector.controlplane.services.spi.transferprocess.TransferProcessProtocolService` (required)
- `org.eclipse.edc.protocol.dsp.http.spi.message.DspRequestHandler` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.protocol.spi.DataspaceProfileContextRegistry` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.participantcontext.spi.service.ParticipantContextService` (required)
- `org.eclipse.edc.protocol.spi.ParticipantProfileService` (required)
- `org.eclipse.edc.protocol.dsp.spi.http.DspVirtualSubResourceLocator` (required)

Module `dsp-transfer-process-http-dispatcher`
---------------------------------------------
**Artifact:** org.eclipse.edc:dsp-transfer-process-http-dispatcher:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.protocol.dsp.transferprocess.http.dispatcher.DspTransferProcessDispatcherExtension`
**Name:** "Dataspace Protocol Transfer HTTP Dispatcher Extension"

**Overview:**  Provides HTTP dispatching for Dataspace Protocol transfer process messages via the {@link ProtocolRemoteMessageDispatcher}.



### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.connector.controlplane.services.spi.protocol.ProtocolRemoteMessageDispatcher` (required)
- `org.eclipse.edc.protocol.dsp.http.spi.serialization.JsonLdRemoteMessageSerializer` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.protocol.dsp.spi.transform.DspProtocolTypeTransformerRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.protocol.RequestBasePathProvider` (required)

Module `dsp-transfer-process-transform-2025`
--------------------------------------------
**Artifact:** org.eclipse.edc:dsp-transfer-process-transform-2025:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.protocol.dsp.transferprocess.transform.v2025.DspTransferProcessTransformV2025Extension`
**Name:** "Dataspace Protocol 2025/1 Transfer Process Transform Extension"

**Overview:**  Provides the transformers for DSP v2025/1 transferprocess message types via the {@link TypeTransformerRegistry}.



### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)

Module `dsp-version-http-api`
-----------------------------
**Artifact:** org.eclipse.edc:dsp-version-http-api:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.protocol.dsp.version.http.api.DspVersionApiExtension`
**Name:** "Dataspace Protocol Version Api"

**Overview:**  Provide API for the protocol versions.



### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.protocol.VersionProtocolService` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)

Module `events-cloud-http`
--------------------------
**Artifact:** org.eclipse.edc:events-cloud-http:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.event.cloud.http.CloudEventsHttpExtension`
**Name:** "Cloud events HTTP"

**Overview:** No overview provided.


### Configuration

| Key                               | Required | Type     | Default | Pattern | Min | Max | Description |
| --------------------------------- | -------- | -------- | ------- | ------- | --- | --- | ----------- |
| `edc.events.cloudevents.endpoint` | `*`      | `string` | ``      |         |     |     |             |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.http.spi.EdcHttpClient` (required)
- `org.eclipse.edc.spi.event.EventRouter` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `java.time.Clock` (required)
- `org.eclipse.edc.spi.system.Hostname` (required)

Module `events-nats`
--------------------
**Artifact:** org.eclipse.edc:events-nats:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.event.nats.NatsPublishingExtension`
**Name:** "NATS Event Publishing Extension"

**Overview:** No overview provided.


**Feature:** `edc.feature.events=nats`

### Configuration

| Key                                   | Required | Type     | Default | Pattern | Min | Max | Description                                                                      |
| ------------------------------------- | -------- | -------- | ------- | ------- | --- | --- | -------------------------------------------------------------------------------- |
| `edc.events.nats.url`                 | `*`      | `string` | ``      |         |     |     | The URL of the NATS server'                                                      |
| `edc.events.nats.stream`              | `*`      | `string` | ``      |         |     |     | The name of the NATS stream to use for event publishing'                         |
| `edc.events.nats.stream.create`       |          | `string` | `true`  |         |     |     | If the stream should be attempted to be created. May fail if the stream exists.' |
| `edc.events.nats.stream.create.force` |          | `string` | `false` |         |     |     | If the stream should be created, and overwritten if it exists'                   |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.spi.event.EventRouter` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)
- `io.nats.client.Options` (optional)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.spi.system.Hostname` (required)
- `org.eclipse.edc.spi.telemetry.Telemetry` (required)

Module `federated-catalog-api`
------------------------------
**Artifact:** org.eclipse.edc:federated-catalog-api:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.catalog.api.query.FederatedCatalogApiExtension`
**Name:** "Management API: Federated Catalog"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.catalog.spi.QueryService` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.participant.spi.ParticipantIdMapper` (required)
- `org.eclipse.edc.participantcontext.single.spi.SingleParticipantContextSupplier` (optional)
- `org.eclipse.edc.api.auth.spi.AuthorizationService` (optional)

Module `federated-catalog-cache-sql`
------------------------------------
**Artifact:** org.eclipse.edc:federated-catalog-cache-sql:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.catalog.cache.sql.SqlFederatedCatalogCacheExtension`
**Name:** "SQL federated catalog cache"

**Overview:** No overview provided.


**Feature:** `edc.feature.persistence=postgres`

### Configuration

| Key                                         | Required | Type     | Default   | Pattern | Min | Max | Description               |
| ------------------------------------------- | -------- | -------- | --------- | ------- | --- | --- | ------------------------- |
| `edc.sql.store.federatedcatalog.datasource` | `*`      | `string` | `default` |         |     |     | The datasource to be used |

#### Provided services
- `org.eclipse.edc.catalog.spi.FederatedCatalogCache`

#### Referenced (injected) services
- `org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.catalog.cache.sql.FederatedCatalogCacheStatements` (optional)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.sql.QueryExecutor` (required)

Module `iam-mock`
-----------------
**Artifact:** org.eclipse.edc:iam-mock:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.iam.mock.IamMockExtension`
**Name:** "Mock IAM"

**Overview:**  An IAM provider mock used for testing.



### Configuration

| Key                         | Required | Type     | Default          | Pattern | Min | Max | Description                                                                           |
| --------------------------- | -------- | -------- | ---------------- | ------- | --- | --- | ------------------------------------------------------------------------------------- |
| `edc.participant.id`        | `*`      | `string` | ``               |         |     |     | Configures the participant id this runtime is operating on behalf of                  |
| `edc.mock.faulty_client_id` | `*`      | `string` | `faultyClientId` |         |     |     | Configures the faulty participant id that the requests to fail (for testing purposes) |

#### Provided services
- `org.eclipse.edc.spi.iam.IdentityService`
- `org.eclipse.edc.protocol.spi.DefaultParticipantIdExtractionFunction`
- `org.eclipse.edc.controlplane.iam.AudienceResolver`

#### Referenced (injected) services
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.participantcontext.spi.config.ParticipantContextConfig` (required)
- `org.eclipse.edc.participantcontext.spi.config.validation.ParticipantContextConfigValidatorRegistry` (required)

Module `identity-did-core`
--------------------------
**Artifact:** org.eclipse.edc:identity-did-core:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.iam.did.IdentityDidCoreExtension`
**Name:** "Identity Did Core"

**Overview:** No overview provided.


### Configuration

| Key                             | Required | Type     | Default  | Pattern | Min | Max | Description                                                         |
| ------------------------------- | -------- | -------- | -------- | ------- | --- | --- | ------------------------------------------------------------------- |
| `edc.did.resolver.cache.expiry` | `*`      | `string` | `300000` |         |     |     | Expiry time for caching DID Documents in milliseconds               |
| `edc.did.resolver.cache.size`   | `*`      | `string` | `50`     |         |     |     | The maximum number of cached DID Documents. 0 deactivates the cache |

#### Provided services
- `org.eclipse.edc.iam.did.spi.resolution.DidResolverRegistry`
- `org.eclipse.edc.iam.did.spi.resolution.DidPublicKeyResolver`

#### Referenced (injected) services
- `org.eclipse.edc.keys.spi.KeyParserRegistry` (required)
- `java.time.Clock` (required)

Module `identity-did-web`
-------------------------
**Artifact:** org.eclipse.edc:identity-did-web:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.iam.did.web.WebDidExtension`
**Name:** "Web DID"

**Overview:**  Initializes support for resolving Web DIDs.



### Configuration

| Key                                 | Required | Type     | Default   | Pattern | Min | Max | Description                                                                                                                   |
| ----------------------------------- | -------- | -------- | --------- | ------- | --- | --- | ----------------------------------------------------------------------------------------------------------------------------- |
| `edc.webdid.doh.url`                | `*`      | `string` | ``        |         |     |     |                                                                                                                               |
| `edc.iam.did.web.use.https`         | `*`      | `string` | ``        |         |     |     |                                                                                                                               |
| `edc.iam.did.web.timeout.call`      | `*`      | `string` | `PT5S`    |         |     |     | Maximum duration of a single DID document request, including connecting and reading the response, in ISO-8601 duration format |
| `edc.iam.did.web.retries.max`       | `*`      | `string` | `1`       |         |     |     | Maximum number of retries of a failed DID document request (connection failure or server error)                               |
| `edc.iam.did.web.response.size.max` | `*`      | `string` | `1048576` |         |     |     | Maximum size of a DID document, in bytes                                                                                      |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.iam.did.spi.resolution.DidResolverRegistry` (required)
- `org.eclipse.edc.http.spi.EdcHttpClient` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)

Module `jersey-core`
--------------------
**Artifact:** org.eclipse.edc:jersey-core:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.web.jersey.JerseyExtension`
**Name:** "JerseyExtension"

### Configuration

| Key                         | Required | Type     | Default | Pattern | Min | Max | Description |
| --------------------------- | -------- | -------- | ------- | ------- | --- | --- | ----------- |
| `edc.web.rest.cors.origins` | `*`      | `string` | ``      |         |     |     |             |
| `edc.web.rest.cors.enabled` | `*`      | `string` | ``      |         |     |     |             |
| `edc.web.rest.cors.headers` | `*`      | `string` | ``      |         |     |     |             |
| `edc.web.rest.cors.methods` | `*`      | `string` | ``      |         |     |     |             |

#### Provided services
- `org.eclipse.edc.web.spi.WebService`
- `org.eclipse.edc.web.spi.validation.InterceptorFunctionRegistry`

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebServer` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)

Module `jersey-micrometer`
--------------------------
**Artifact:** org.eclipse.edc:jersey-micrometer:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.web.jersey.micrometer.JerseyMicrometerExtension`
**Name:** "Jersey Micrometer Metrics"

**Overview:**  An extension that register a Micrometer {@link MetricsApplicationEventListener} into Jersey to
 provide metrics and request timings, for the API contexts configured in {@link #JERSEY_METRICS_CONTEXTS}.



**Feature:** `edc.feature.observability=true`

### Configuration

| Key                           | Required | Type     | Default   | Pattern | Min | Max | Description                                                                                                                         |
| ----------------------------- | -------- | -------- | --------- | ------- | --- | --- | ----------------------------------------------------------------------------------------------------------------------------------- |
| `edc.metrics.enabled`         | `*`      | `string` | ``        |         |     |     |                                                                                                                                     |
| `edc.metrics.jersey.enabled`  | `*`      | `string` | ``        |         |     |     |                                                                                                                                     |
| `edc.metrics.jersey.contexts` | `*`      | `string` | `default` |         |     |     | Comma-separated aliases of the API contexts whose requests are measured, e.g. 'default,management,protocol', or '*' for all of them |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `io.micrometer.core.instrument.MeterRegistry` (required)
- `org.eclipse.edc.web.spi.configuration.PortMappingRegistry` (required)

Module `jetty-core`
-------------------
**Artifact:** org.eclipse.edc:jetty-core:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.web.jetty.JettyExtension`
**Name:** "JettyExtension"

### Configuration

| Key                                 | Required | Type     | Default    | Pattern | Min | Max | Description                  |
| ----------------------------------- | -------- | -------- | ---------- | ------- | --- | --- | ---------------------------- |
| `edc.web.https.keystore.password`   | `*`      | `string` | `password` |         |     |     | Keystore password            |
| `edc.web.https.keymanager.password` | `*`      | `string` | `password` |         |     |     | Keymanager password          |
| `web.http.port`                     | `*`      | `string` | `8181`     |         |     |     | Port for default api context |
| `web.http.path`                     | `*`      | `string` | `/api`     |         |     |     | Path for default api context |
| `edc.web.https.keystore.path`       |          | `string` | ``         |         |     |     | Keystore path                |
| `edc.web.https.keystore.type`       | `*`      | `string` | `PKCS12`   |         |     |     | Keystore type                |

#### Provided services
- `org.eclipse.edc.web.spi.WebServer`
- `org.eclipse.edc.web.jetty.JettyService`
- `org.eclipse.edc.web.spi.configuration.PortMappingRegistry`

#### Referenced (injected) services
_None_

Module `jetty-micrometer`
-------------------------
**Artifact:** org.eclipse.edc:jetty-micrometer:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.web.jetty.micrometer.JettyMicrometerExtension`
**Name:** "Jetty Micrometer Metrics"

**Overview:**  An extension that registers Micrometer {@link JettyConnectionMetrics} into Jetty to
 provide server metrics.



**Feature:** `edc.feature.observability=true`

### Configuration

| Key                         | Required | Type     | Default | Pattern | Min | Max | Description |
| --------------------------- | -------- | -------- | ------- | ------- | --- | --- | ----------- |
| `edc.metrics.enabled`       | `*`      | `string` | ``      |         |     |     |             |
| `edc.metrics.jetty.enabled` | `*`      | `string` | ``      |         |     |     |             |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.jetty.JettyService` (required)
- `io.micrometer.core.instrument.MeterRegistry` (required)

Module `json-ld`
----------------
**Artifact:** org.eclipse.edc:json-ld:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.jsonld.JsonLdExtension`
**Name:** "JSON-LD Extension"

**Overview:**  Adds support for working with JSON-LD. Provides an ObjectMapper that works with Jakarta JSON-P
 types through the TypeManager context {@link CoreConstants#JSON_LD} and a registry
 for {@link JsonLdTransformer}s. The module also offers
 functions for working with JSON-LD structures.



### Configuration

| Key                                | Required | Type     | Default | Pattern | Min | Max | Description                                                                                     |
| ---------------------------------- | -------- | -------- | ------- | ------- | --- | --- | ----------------------------------------------------------------------------------------------- |
| `edc.jsonld.document.<alias>.path` | `*`      | `string` | ``      |         |     |     | Path of the JSON-LD document to cache                                                           |
| `edc.jsonld.document.<alias>.url`  | `*`      | `string` | ``      |         |     |     | URL of the JSON-LD document to cache                                                            |
| `edc.jsonld.http.enabled`          | `*`      | `string` | `false` |         |     |     | If set enable http json-ld document resolution                                                  |
| `edc.jsonld.https.enabled`         | `*`      | `string` | `false` |         |     |     | If set enable https json-ld document resolution                                                 |
| `edc.jsonld.vocab.disable`         | `*`      | `string` | `false` |         |     |     | If true disable the @vocab context definition. This could be used to avoid api breaking changes |
| `edc.jsonld.prefixes.check`        | `*`      | `string` | `true`  |         |     |     | If true a validation on expended object will be made against configured prefixes                |

#### Provided services
- `org.eclipse.edc.jsonld.spi.JsonLd`

#### Referenced (injected) services
_None_

Module `jti-validation-store-sql`
---------------------------------
**Artifact:** org.eclipse.edc:jti-validation-store-sql:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.jtivalidation.store.sql.SqlJtiValidationStoreExtension`
**Name:** "SQL JTI Validation store"

**Overview:** No overview provided.


**Feature:** `edc.feature.persistence=postgres`

### Configuration

| Key                            | Required | Type     | Default   | Pattern | Min | Max | Description               |
| ------------------------------ | -------- | -------- | --------- | ------- | --- | --- | ------------------------- |
| `edc.sql.store.jti.datasource` | `*`      | `string` | `default` |         |     |     | The datasource to be used |

#### Provided services
- `org.eclipse.edc.jwt.validation.jti.JtiValidationStore`

#### Referenced (injected) services
- `org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.jtivalidation.store.sql.schema.JtiValidationStoreStatements` (optional)
- `org.eclipse.edc.sql.QueryExecutor` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)

Module `management-api`
-----------------------
**Artifact:** org.eclipse.edc:management-api:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.api.management.authentication.ManagementApiAuthenticationCheckExtension`
**Name:** "Management API Authentication Check"

**Overview:**  Logs a warning at start-up when no authentication is configured for the Management API, i.e. when no
 {@link org.eclipse.edc.api.auth.spi.AuthenticationService} is registered for the {@code management} context, e.g.
 through {@code web.http.management.auth.type}.



### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.api.auth.spi.registry.ApiAuthenticationRegistry` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)

Module `management-api-authorization`
-------------------------------------
**Artifact:** org.eclipse.edc:management-api-authorization:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.api.management.authz.ManagementApiAuthorizationExtension`
**Name:** "Management API Authorization Extension"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
- `org.eclipse.edc.api.auth.spi.AuthorizationService`

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)

Module `management-api-configuration`
-------------------------------------
**Artifact:** org.eclipse.edc:management-api-configuration:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.api.management.configuration.ManagementApiConfigurationExtension`
**Name:** "Management API configuration"

**Overview:**  Configure 'management' api context.



### Configuration

| Key                        | Required | Type     | Default           | Pattern | Min | Max | Description                                                                                                     |
| -------------------------- | -------- | -------- | ----------------- | ------- | --- | --- | --------------------------------------------------------------------------------------------------------------- |
| `web.http.management.port` | `*`      | `string` | `8181`            |         |     |     | Port for management api context                                                                                 |
| `web.http.management.path` | `*`      | `string` | `/api/management` |         |     |     | Path for management api context                                                                                 |
| `edc.management.endpoint`  |          | `string` | ``                |         |     |     | Configures endpoint for reaching the Management API, in the format "<hostname:management.port/management.path>" |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.web.spi.configuration.PortMappingRegistry` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.participant.spi.ParticipantIdMapper` (required)
- `org.eclipse.edc.spi.system.Hostname` (required)
- `org.eclipse.edc.spi.query.CriterionOperatorRegistry` (required)
- `org.eclipse.edc.spi.system.apiversion.ApiVersionService` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)

Module `management-api-oauth2-authentication`
---------------------------------------------
**Artifact:** org.eclipse.edc:management-api-oauth2-authentication:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.api.management.authn.ManagementApiOauth2AuthenticationExtension`
**Name:** "Management API OAuth2 Authentication Extension"

**Overview:** No overview provided.


### Configuration

| Key                                  | Required | Type     | Default  | Pattern | Min | Max | Description                                                                                  |
| ------------------------------------ | -------- | -------- | -------- | ------- | --- | --- | -------------------------------------------------------------------------------------------- |
| `edc.iam.oauth2.issuer`              |          | `string` | ``       |         |     |     | Issuer of the OAuth2 server                                                                  |
| `edc.iam.oauth2.audience`            |          | `string` | ``       |         |     |     | Audience the 'aud' claim of the tokens must contain. If not set, the audience is not checked |
| `edc.iam.oauth2.jwks.url`            | `*`      | `string` | ``       |         |     |     | Absolute URL where the JWKS of the OAuth2 server is hosted                                   |
| `edc.iam.oauth2.jwks.cache.validity` | `*`      | `string` | `300000` |         |     |     | Time (in ms) that cached JWKS are cached                                                     |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `java.time.Clock` (required)
- `org.eclipse.edc.keys.spi.KeyParserRegistry` (required)
- `org.eclipse.edc.participantcontext.spi.service.ParticipantContextService` (required)
- `org.eclipse.edc.token.spi.TokenValidationService` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)

Module `management-api-schema-validator`
----------------------------------------
**Artifact:** org.eclipse.edc:management-api-schema-validator:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.api.management.schema.ManagementApiSchemaValidatorExtension`
**Name:** "Management API Schema Validator"

**Overview:** No overview provided.


### Configuration

| Key                                                                | Required | Type     | Default | Pattern | Min | Max | Description                                                                                                                 |
| ------------------------------------------------------------------ | -------- | -------- | ------- | ------- | --- | --- | --------------------------------------------------------------------------------------------------------------------------- |
| `edc.mgmt.api.schema.<groupAlias>.version`                         | `*`      | `string` | ``      |         |     |     | Namespace prefix used when registering custom validators on JsonObjectValidatorRegistry, e.g. 'v4'.                         |
| `edc.mgmt.api.schema.<groupAlias>.mapping.from`                    |          | `string` | ``      |         |     |     | Optional schema URL prefix to remap to a local location (paired with 'mapping.to').                                         |
| `edc.mgmt.api.schema.<groupAlias>.mapping.to`                      |          | `string` | ``      |         |     |     | Optional local URI the schema prefix is remapped to, e.g. 'file:///path' or 'classpath:/path' (paired with 'mapping.from'). |
| `edc.mgmt.api.schema.<groupAlias>.validator.<entryAlias>.type`     | `*`      | `string` | ``      |         |     |     | JSON-LD @type term the schema is registered against.                                                                        |
| `edc.mgmt.api.schema.<groupAlias>.validator.<entryAlias>.schema`   | `*`      | `string` | ``      |         |     |     | Absolute schema URL (resolved through 'mapping.from'/'mapping.to' when configured).                                         |
| `edc.mgmt.api.schema.<groupAlias>.validator.<entryAlias>.profiles` |          | `string` | ``      |         |     |     | Optional profile to associate with the validator in order to be activated                                                   |

#### Provided services
- `org.eclipse.edc.validator.registration.spi.SchemaValidatorFactory`

#### Referenced (injected) services
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.document.cache.spi.store.CachedDocumentStore` (optional)

Module `micrometer-core`
------------------------
**Artifact:** org.eclipse.edc:micrometer-core:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.metrics.micrometer.MicrometerExtension`
**Name:** "Micrometer Metrics"

**Overview:** No overview provided.


**Feature:** `edc.feature.observability=true`

### Configuration

| Key                            | Required | Type     | Default | Pattern | Min | Max | Description |
| ------------------------------ | -------- | -------- | ------- | ------- | --- | --- | ----------- |
| `edc.metrics.enabled`          | `*`      | `string` | ``      |         |     |     |             |
| `edc.metrics.system.enabled`   | `*`      | `string` | ``      |         |     |     |             |
| `edc.metrics.okhttp.enabled`   | `*`      | `string` | ``      |         |     |     |             |
| `edc.metrics.executor.enabled` | `*`      | `string` | ``      |         |     |     |             |

#### Provided services
- `okhttp3.EventListener`
- `org.eclipse.edc.spi.system.ExecutorInstrumentation`
- `io.micrometer.core.instrument.MeterRegistry`

#### Referenced (injected) services
_None_

Module `nats-auth-nkey`
-----------------------
**Artifact:** org.eclipse.edc:nats-auth-nkey:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.nats.auth.nkey.NatsNkeyAuthExtension`
**Name:** "NATS NKey Authentication Extension"

**Overview:**  Contributes NKey-based authentication to every NATS-connecting extension. The seed (the NKey private key) is read
 from a file — typically projected into the container by the deployment (e.g. a Vault-agent init container) — and
 used to answer the server's challenge: the client signs the server nonce with the seed, the server verifies the
 signature against the user's public key in its {@code authorization} block. The seed itself never leaves the
 process.
 <p>
 The resulting {@link Options} are registered as a service and picked up by the NATS event publisher and the task
 publisher/subscriber extensions, which copy them via {@link Options.Builder#Builder(Options)} and set their own
 server URL.
 <p>
 The extension is bound to the {@link #FEATURE_KEY} feature and is only loaded if it is set to {@link #FEATURE_VALUE}.
 Otherwise, no service is registered and connections are made without credentials. Once the extension is loaded, the
 path to the seed file is mandatory.



**Feature:** `edc.feature.nats.auth=nkey`

### Configuration

| Key                            | Required | Type     | Default | Pattern | Min | Max | Description                                                                    |
| ------------------------------ | -------- | -------- | ------- | ------- | --- | --- | ------------------------------------------------------------------------------ |
| `edc.nats.auth.nkey.seed.path` | `*`      | `string` | ``      |         |     |     | Path to a file containing the NKey seed used to authenticate NATS connections. |

#### Provided services
- `io.nats.client.Options`

#### Referenced (injected) services
- `org.eclipse.edc.spi.monitor.Monitor` (required)

Module `negotiation-tasks-publisher-nats`
-----------------------------------------
**Artifact:** org.eclipse.edc:negotiation-tasks-publisher-nats:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.controlplane.tasks.publisher.nats.NegotiationTaskNatsPublisherExtension`
**Name:** "NATS Contract Negotiation Task Publisher Extension"

**Overview:** No overview provided.


**Feature:** `edc.feature.statemachine=task`

### Configuration

| Key                                    | Required | Type     | Default                 | Pattern | Min | Max | Description                                                                         |
| -------------------------------------- | -------- | -------- | ----------------------- | ------- | --- | --- | ----------------------------------------------------------------------------------- |
| `edc.nats.cn.publisher.url`            | `*`      | `string` | `nats://localhost:4222` |         |     |     | The URL of the NATS server to connect to for publishing contract negotiation tasks. |
| `edc.nats.cn.publisher.subject-prefix` | `*`      | `string` | `negotiations`          |         |     |     | The prefix for the subjects                                                         |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `java.time.Clock` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)
- `org.eclipse.edc.controlplane.tasks.TaskObservable` (required)
- `io.nats.client.Options` (optional)

Module `negotiation-tasks-subscriber-nats`
------------------------------------------
**Artifact:** org.eclipse.edc:negotiation-tasks-subscriber-nats:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.virtual.controlplane.contract.negotiation.subscriber.NatsContractNegotiationSubscriberExtension`
**Name:** "NATS Contract Negotiation Task Subscriber Extension"

**Overview:** No overview provided.


**Feature:** `edc.feature.statemachine=task`

### Configuration

| Key                                              | Required | Type     | Default                 | Pattern | Min | Max | Description                                                                                                                                                                                                                                                                          |
| ------------------------------------------------ | -------- | -------- | ----------------------- | ------- | --- | --- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `edc.nats.cn.subscriber.url`                     | `*`      | `string` | `nats://localhost:4222` |         |     |     | The URL of the NATS server to connect to for contract negotiation events.                                                                                                                                                                                                            |
| `edc.nats.cn.subscriber.name`                    | `*`      | `string` | `cn-subscriber`         |         |     |     | The name of the consumer for contract negotiation events                                                                                                                                                                                                                             |
| `edc.nats.cn.subscriber.autocreate`              | `*`      | `string` | `false`                 |         |     |     | Convenience flag: when true, it will automatically create both the stream and the consumer if not present                                                                                                                                                                            |
| `edc.nats.cn.subscriber.stream.autocreate`       | `*`      | `string` | `false`                 |         |     |     | When true, it will automatically create the stream if not present                                                                                                                                                                                                                    |
| `edc.nats.cn.subscriber.consumer.autocreate`     | `*`      | `string` | `false`                 |         |     |     | When true, it will automatically create the consumer if not present                                                                                                                                                                                                                  |
| `edc.nats.cn.subscriber.stream`                  | `*`      | `string` | `cn-stream`             |         |     |     | The stream name where to attach the consumer                                                                                                                                                                                                                                         |
| `edc.nats.cn.subscriber.subject`                 | `*`      | `string` | `negotiations.>`        |         |     |     | The subject of the consumer for contract negotiation events                                                                                                                                                                                                                          |
| `edc.nats.cn.subscriber.batch-size`              | `*`      | `string` | `100`                   |         |     |     | The maximum number of messages per fetch                                                                                                                                                                                                                                             |
| `edc.nats.cn.subscriber.workers`                 | `*`      | `string` | `1`                     |         |     |     | The number of messages handled concurrently                                                                                                                                                                                                                                          |
| `edc.nats.cn.subscriber.prefetch`                | `*`      | `string` | `10`                    |         |     |     | The number of messages fetched ahead of the workers                                                                                                                                                                                                                                  |
| `edc.nats.cn.subscriber.max-wait`                | `*`      | `string` | `100`                   |         |     |     | The max waiting time for messages (ms)                                                                                                                                                                                                                                               |
| `edc.nats.cn.subscriber.max-retries`             | `*`      | `string` | `7`                     |         |     |     | Max number of message deliveries while the referenced task is not yet visible in the store (e.g. published before its transaction committed), after which the message is dropped. It does not cap processor/business retries, which are bounded by edc.negotiation.send.retry.limit. |
| `edc.nats.cn.subscriber.notfound.retry.delay.ms` | `*`      | `string` | `100`                   |         |     |     | The delay (ms) before a message whose task is not yet visible in the store is delivered again; it doubles at every delivery, up to edc.nats.cn.subscriber.max-retries deliveries.                                                                                                    |
| `edc.negotiation.send.retry.base-delay.ms`       | `*`      | `string` | `1000`                  |         |     |     | The base delay (ms) before a contract negotiation task that failed with a retryable error is delivered again; it doubles at every delivery. Shared with the polling state machine.                                                                                                   |
| `edc.negotiation.send.retry.limit`               | `*`      | `string` | `7`                     |         |     |     | The number of deliveries after which a contract negotiation task whose handling keeps throwing an exception is given up. Shared with the polling state machine.                                                                                                                      |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.controlplane.contract.spi.negotiation.ContractNegotiationTaskExecutor` (required)
- `org.eclipse.edc.spi.system.ExecutorInstrumentation` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)
- `org.eclipse.edc.controlplane.tasks.TaskService` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.spi.system.health.HealthCheckService` (required)
- `java.time.Clock` (required)
- `io.nats.client.Options` (optional)

Module `oauth2-client`
----------------------
**Artifact:** org.eclipse.edc:oauth2-client:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.iam.oauth2.client.Oauth2ClientExtension`
**Name:** "OAuth2 Client"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
- `org.eclipse.edc.iam.oauth2.spi.client.Oauth2Client`

#### Referenced (injected) services
- `org.eclipse.edc.http.spi.EdcHttpClient` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)

Module `otel-monitor`
---------------------
**Artifact:** org.eclipse.edc:otel-monitor:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.monitor.opentelemetry.OtelMonitorExtension`
**Name:** "OpenTelemetry Monitor Extension"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
_None_

Module `participant-context-api-v5`
-----------------------------------
**Artifact:** org.eclipse.edc:participant-context-api-v5:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.api.management.participantcontext.ParticipantContextManagementApiExtension`
**Name:** "ParticipantContext management API Extension"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.api.auth.spi.AuthorizationService` (required)
- `org.eclipse.edc.participantcontext.spi.service.ParticipantContextService` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)

Module `participant-context-config-api-v5`
------------------------------------------
**Artifact:** org.eclipse.edc:participant-context-config-api-v5:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.api.management.participantcontext.config.ParticipantContextConfigManagementApiExtension`
**Name:** "ParticipantContext config management API Extension"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.participantcontext.spi.config.service.ParticipantContextConfigService` (required)

Module `participant-context-config-core`
----------------------------------------
**Artifact:** org.eclipse.edc:participant-context-config-core:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.participantcontext.config.defaults.ParticipantContextConfigDefaultServicesExtension`
**Name:** "Participant Context Config Default Services Extension"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
- `org.eclipse.edc.participantcontext.spi.config.store.ParticipantContextConfigStore`

#### Referenced (injected) services
_None_

#### Class: `org.eclipse.edc.participantcontext.config.ParticipantContextConfigServicesExtension`
**Name:** "Participant Context Config Services Extension"

**Overview:** No overview provided.


### Configuration

| Key                                            | Required | Type     | Default | Pattern | Min | Max | Description                                                                                           |
| ---------------------------------------------- | -------- | -------- | ------- | ------- | --- | --- | ----------------------------------------------------------------------------------------------------- |
| `edc.participants.config.encryption.algorithm` |          | `string` | ``      |         |     |     | The encryption algorithm used for encrypting and decrypting sensitive config.                         |
| `edc.participants.config.validation.strict`    | `*`      | `string` | `false` |         |     |     | Whether participant context configuration keys that are not registered by any extension are rejected. |

#### Provided services
- `org.eclipse.edc.participantcontext.spi.config.service.ParticipantContextConfigService`
- `org.eclipse.edc.participantcontext.spi.config.validation.ParticipantContextConfigValidatorRegistry`
- `org.eclipse.edc.participantcontext.spi.config.ParticipantContextConfig`

#### Referenced (injected) services
- `org.eclipse.edc.participantcontext.spi.config.store.ParticipantContextConfigStore` (required)
- `org.eclipse.edc.participantcontext.spi.store.ParticipantContextStore` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.encryption.EncryptionAlgorithmRegistry` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)
- `java.time.Clock` (required)
- `org.eclipse.edc.participantcontext.spi.check.ParticipantResourceCheckRegistry` (optional)

Module `participant-context-connector-classic-core`
---------------------------------------------------
**Artifact:** org.eclipse.edc:participant-context-connector-classic-core:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.participantcontext.connector.ClassicParticipantContextDefaultServicesExtension`
**Name:** "Single Participant Context Default Services Extension"

**Overview:** No overview provided.


### Configuration

| Key                          | Required | Type     | Default     | Pattern | Min | Max | Description                                                              |
| ---------------------------- | -------- | -------- | ----------- | ------- | --- | --- | ------------------------------------------------------------------------ |
| `edc.participant.id`         | `*`      | `string` | `anonymous` |         |     |     | Configures the participant id this runtime is operating on behalf of     |
| `edc.participant.context.id` |          | `string` | ``          |         |     |     | Configures the participant context id for the single participant runtime |

#### Provided services
- `org.eclipse.edc.participantcontext.single.spi.SingleParticipantContextSupplier`
- `org.eclipse.edc.participantcontext.spi.config.store.ParticipantContextConfigStore`

#### Referenced (injected) services
- `org.eclipse.edc.spi.monitor.Monitor` (required)
- `org.eclipse.edc.api.auth.spi.AuthorizationService` (optional)

#### Class: `org.eclipse.edc.participantcontext.connector.ClassicParticipantContextServicesExtension`
**Name:** "Classic Participant Context Services Extension"

**Overview:** No overview provided.


### Configuration

| Key                          | Required | Type     | Default     | Pattern | Min | Max | Description                                                              |
| ---------------------------- | -------- | -------- | ----------- | ------- | --- | --- | ------------------------------------------------------------------------ |
| `edc.participant.id`         | `*`      | `string` | `anonymous` |         |     |     | Configures the participant id this runtime is operating on behalf of     |
| `edc.participant.context.id` |          | `string` | ``          |         |     |     | Configures the participant context id for the single participant runtime |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.spi.monitor.Monitor` (required)
- `org.eclipse.edc.participantcontext.spi.store.ParticipantContextStore` (required)

Module `participant-context-connector-core`
-------------------------------------------
**Artifact:** org.eclipse.edc:participant-context-connector-core:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.participantcontext.connector.ConnectorParticipantContextExtension`
**Name:** "Connector Participant Context Extension"

**Overview:** No overview provided.


### Configuration

| Key                                 | Required | Type     | Default | Pattern | Min | Max | Description                                                                                                |
| ----------------------------------- | -------- | -------- | ------- | ------- | --- | --- | ---------------------------------------------------------------------------------------------------------- |
| `edc.dataspace.enable.profiles.all` | `*`      | `string` | `false` |         |     |     | When running in virtual mode, enable all the participants to use all the profiles enabled in the connector |

#### Provided services
- `org.eclipse.edc.protocol.spi.ProtocolWebhookResolver`
- `org.eclipse.edc.protocol.spi.ParticipantProfileService`
- `org.eclipse.edc.participantcontext.spi.identity.ParticipantIdentityResolver`

#### Referenced (injected) services
- `org.eclipse.edc.protocol.spi.DataspaceProfileContextRegistry` (required)
- `org.eclipse.edc.participantcontext.spi.service.ParticipantContextService` (required)
- `org.eclipse.edc.participantcontext.spi.config.store.ParticipantContextConfigStore` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)
- `org.eclipse.edc.participantcontext.spi.config.validation.ParticipantContextConfigValidatorRegistry` (required)

Module `participant-context-core`
---------------------------------
**Artifact:** org.eclipse.edc:participant-context-core:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.participantcontext.ParticipantContextDefaultServicesExtension`
**Name:** "Participant Context Default Services Extension"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
- `org.eclipse.edc.participantcontext.spi.store.ParticipantContextStore`

#### Referenced (injected) services
- `org.eclipse.edc.spi.query.CriterionOperatorRegistry` (required)

#### Class: `org.eclipse.edc.participantcontext.ParticipantContextServicesExtension`
**Name:** "Participant Context Default Services Extension"

**Overview:** No overview provided.


### Configuration

| Key                                        | Required | Type     | Default | Pattern | Min | Max | Description                                                                                                                                                                                                             |
| ------------------------------------------ | -------- | -------- | ------- | ------- | --- | --- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `edc.participants.deletion.checks.enabled` | `*`      | `string` | `true`  |         |     |     | Whether a participant context can only be deleted when it has no data left. When false, it is deleted with its data left, e.g. for an extension that implements its own cleanup on the ParticipantContextDeleted event. |

#### Provided services
- `org.eclipse.edc.participantcontext.spi.service.ParticipantContextService`
- `org.eclipse.edc.participantcontext.spi.check.ParticipantResourceCheckRegistry`

#### Referenced (injected) services
- `org.eclipse.edc.participantcontext.spi.store.ParticipantContextStore` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.spi.event.EventRouter` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)

Module `participantcontext-config-store-sql`
--------------------------------------------
**Artifact:** org.eclipse.edc:participantcontext-config-store-sql:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.store.sql.participantcontext.config.SqlParticipantContextConfigStoreExtension`
**Name:** "ParticipantContextConfig SQL Store Extension"

**Overview:** No overview provided.


**Feature:** `edc.feature.persistence=postgres`

### Configuration

| Key                                                 | Required | Type     | Default   | Pattern | Min | Max | Description               |
| --------------------------------------------------- | -------- | -------- | --------- | ------- | --- | --- | ------------------------- |
| `edc.sql.store.participantcontextconfig.datasource` | `*`      | `string` | `default` |         |     |     | The datasource to be used |

#### Provided services
- `org.eclipse.edc.participantcontext.spi.config.store.ParticipantContextConfigStore`

#### Referenced (injected) services
- `org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.sql.QueryExecutor` (required)
- `org.eclipse.edc.connector.store.sql.participantcontext.config.ParticipantContextConfigStoreStatements` (optional)

Module `participantcontext-store-sql`
-------------------------------------
**Artifact:** org.eclipse.edc:participantcontext-store-sql:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.store.sql.participantcontext.SqlParticipantContextStoreExtension`
**Name:** "ParticipantContext SQL Store Extension"

**Overview:** No overview provided.


**Feature:** `edc.feature.persistence=postgres`

### Configuration

| Key                                           | Required | Type     | Default   | Pattern | Min | Max | Description               |
| --------------------------------------------- | -------- | -------- | --------- | ------- | --- | --- | ------------------------- |
| `edc.sql.store.participantcontext.datasource` | `*`      | `string` | `default` |         |     |     | The datasource to be used |

#### Provided services
- `org.eclipse.edc.participantcontext.spi.store.ParticipantContextStore`

#### Referenced (injected) services
- `org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.sql.QueryExecutor` (required)
- `org.eclipse.edc.connector.store.sql.participantcontext.ParticipantContextStoreStatements` (optional)

Module `partner-api-v5`
-----------------------
**Artifact:** org.eclipse.edc:partner-api-v5:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.api.management.partner.PartnerApiV5Extension`
**Name:** "Management API: Partners and Partner Groups"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.partner.PartnerService` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.partner.PartnerGroupService` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.api.auth.spi.AuthorizationService` (required)

Module `partner-cel`
--------------------
**Artifact:** org.eclipse.edc:partner-cel:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.partner.cel.PartnerCelExtension`
**Name:** "Partner Common Expression Language Extension"

**Overview:**  Registers the partner helper functions with the CEL engine, so policies can be written as
 {@code ctx.partners.byIdentity(ctx.agent.id).inGroup('gold')}. When CEL is not part of the runtime the extension
 does nothing.



### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.connector.controlplane.services.spi.partner.PartnerService` (required)
- `org.eclipse.edc.policy.cel.function.CelFunctionRegistry` (optional)

Module `partner-store-sql`
--------------------------
**Artifact:** org.eclipse.edc:partner-store-sql:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.store.sql.partner.SqlPartnerStoreExtension`
**Name:** "Partner and Partner Group SQL Store Extension"

**Overview:** No overview provided.


**Feature:** `edc.feature.persistence=postgres`

### Configuration

| Key                                | Required | Type     | Default   | Pattern | Min | Max | Description               |
| ---------------------------------- | -------- | -------- | --------- | ------- | --- | --- | ------------------------- |
| `edc.sql.store.partner.datasource` | `*`      | `string` | `default` |         |     |     | The datasource to be used |

#### Provided services
- `org.eclipse.edc.connector.controlplane.partner.spi.store.PartnerStore`
- `org.eclipse.edc.connector.controlplane.partner.spi.store.PartnerGroupStore`

#### Referenced (injected) services
- `org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.sql.QueryExecutor` (required)
- `org.eclipse.edc.connector.controlplane.store.sql.partner.PartnerStoreStatements` (optional)
- `org.eclipse.edc.connector.controlplane.store.sql.partner.PartnerGroupStoreStatements` (optional)

Module `policy-definition-api`
------------------------------
**Artifact:** org.eclipse.edc:policy-definition-api:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.api.management.policy.PolicyDefinitionApiExtension`
**Name:** "Management API: Policy Definition"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.policydefinition.PolicyDefinitionService` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.participantcontext.single.spi.SingleParticipantContextSupplier` (required)

Module `policy-definition-api-v5`
---------------------------------
**Artifact:** org.eclipse.edc:policy-definition-api-v5:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.api.management.policy.PolicyDefinitionApiV5Extension`
**Name:** "Management API: Policy Definition"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.policydefinition.PolicyDefinitionService` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.api.auth.spi.AuthorizationService` (required)

Module `policy-definition-store-sql`
------------------------------------
**Artifact:** org.eclipse.edc:policy-definition-store-sql:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
  - `org.eclipse.edc.connector.controlplane.store.sql.policydefinition.store.schema.SqlPolicyStoreStatements`

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.store.sql.policydefinition.SqlPolicyStoreExtension`
**Name:** "SQL policy store"

**Overview:** No overview provided.


**Feature:** `edc.feature.persistence=postgres`

### Configuration

| Key                               | Required | Type     | Default   | Pattern | Min | Max | Description               |
| --------------------------------- | -------- | -------- | --------- | ------- | --- | --- | ------------------------- |
| `edc.sql.store.policy.datasource` | `*`      | `string` | `default` |         |     |     | The datasource to be used |

#### Provided services
- `org.eclipse.edc.connector.controlplane.policy.spi.store.PolicyDefinitionStore`

#### Referenced (injected) services
- `org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.connector.controlplane.store.sql.policydefinition.store.schema.SqlPolicyStoreStatements` (optional)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.sql.QueryExecutor` (required)

Module `policy-monitor-core`
----------------------------
**Artifact:** org.eclipse.edc:policy-monitor-core:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.policy.monitor.PolicyMonitorDefaultServicesExtension`
**Name:** "PolicyMonitor Default Services"

**Overview:** No overview provided.


### Configuration

| Key                                 | Required | Type     | Default | Pattern | Min | Max | Description                                                                                                                                                                                                                                                                                                                               |
| ----------------------------------- | -------- | -------- | ------- | ------- | --- | --- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `edc.policy.monitor.lease-duration` | `*`      | `string` | `PT60S` |         |     |     | How long a runtime keeps the lease on a policy monitor entry while processing it, in ISO-8601 duration format. It must be longer than the slowest processing step, e.g. a protocol message dispatch including HTTP timeouts and retries, otherwise the policy monitor entry can be processed again, by another runtime or by the same one |

#### Provided services
- `org.eclipse.edc.connector.policy.monitor.spi.PolicyMonitorStore`

#### Referenced (injected) services
- `java.time.Clock` (required)
- `org.eclipse.edc.spi.query.CriterionOperatorRegistry` (required)

#### Class: `org.eclipse.edc.connector.policy.monitor.PolicyMonitorExtension`
**Name:** "Policy Monitor"

**Overview:** No overview provided.


### Configuration

| Key                             | Required | Type     | Default | Pattern | Min | Max | Description                                                                 |
| ------------------------------- | -------- | -------- | ------- | ------- | --- | --- | --------------------------------------------------------------------------- |
| `edc.policy.monitor.batch-size` | `*`      | `string` | `20`    |         |     |     | The number of policy monitor entries to be evaluated on every watchdog run. |
| `edc.policy.monitor.period`     | `*`      | `string` | `PT1H`  |         |     |     | Time period between policy monitor evaluations in ISO-8061 duration format. |

#### Provided services
- `org.eclipse.edc.connector.policy.monitor.spi.PolicyMonitorManager`

#### Referenced (injected) services
- `org.eclipse.edc.spi.system.ExecutorInstrumentation` (required)
- `org.eclipse.edc.spi.telemetry.Telemetry` (required)
- `java.time.Clock` (required)
- `org.eclipse.edc.spi.event.EventRouter` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.contractagreement.ContractAgreementService` (required)
- `org.eclipse.edc.policy.engine.spi.PolicyEngine` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.transferprocess.TransferProcessService` (required)
- `org.eclipse.edc.connector.policy.monitor.spi.PolicyMonitorStore` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)

Module `policy-monitor-store-sql`
---------------------------------
**Artifact:** org.eclipse.edc:policy-monitor-store-sql:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.policy.monitor.store.sql.SqlPolicyMonitorStoreExtension`
**Name:** "SQL policy monitor store"

**Overview:** No overview provided.


**Feature:** `edc.feature.persistence=postgres`

### Configuration

| Key                                       | Required | Type     | Default   | Pattern | Min | Max | Description                                                                                                                                                                                                                                                                                                                               |
| ----------------------------------------- | -------- | -------- | --------- | ------- | --- | --- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `edc.sql.store.policy-monitor.datasource` | `*`      | `string` | `default` |         |     |     | The datasource to be used                                                                                                                                                                                                                                                                                                                 |
| `edc.policy.monitor.lease-duration`       | `*`      | `string` | `PT60S`   |         |     |     | How long a runtime keeps the lease on a policy monitor entry while processing it, in ISO-8601 duration format. It must be longer than the slowest processing step, e.g. a protocol message dispatch including HTTP timeouts and retries, otherwise the policy monitor entry can be processed again, by another runtime or by the same one |

#### Provided services
- `org.eclipse.edc.connector.policy.monitor.spi.PolicyMonitorStore`

#### Referenced (injected) services
- `org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.connector.policy.monitor.store.sql.schema.PolicyMonitorStatements` (optional)
- `java.time.Clock` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.sql.QueryExecutor` (required)

Module `runtime-core`
---------------------
**Artifact:** org.eclipse.edc:runtime-core:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.runtime.core.RuntimeDefaultCoreServicesExtension`
**Name:** "Runtime Default Core Services"

**Overview:** No overview provided.


### Configuration

| Key                                      | Required | Type     | Default   | Pattern | Min | Max | Description                                                                                                                                                                                                                                                                                                                                                                                       |
| ---------------------------------------- | -------- | -------- | --------- | ------- | --- | --- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `edc.core.retry.retries.max`             | `*`      | `string` | `5`       |         |     |     | RetryPolicy: Maximum retries before a failure is propagated                                                                                                                                                                                                                                                                                                                                       |
| `edc.core.retry.backoff.min`             | `*`      | `string` | `500`     |         |     |     | RetryPolicy: Minimum number of milliseconds for exponential backoff                                                                                                                                                                                                                                                                                                                               |
| `edc.core.retry.backoff.max`             | `*`      | `string` | `10000`   |         |     |     | RetryPolicy: Maximum number of milliseconds for exponential backoff                                                                                                                                                                                                                                                                                                                               |
| `edc.core.retry.log.on.retry`            | `*`      | `string` | `false`   |         |     |     | RetryPolicy: Log onRetry events                                                                                                                                                                                                                                                                                                                                                                   |
| `edc.core.retry.log.on.retry.scheduled`  | `*`      | `string` | `false`   |         |     |     | RetryPolicy: Log onRetryScheduled events                                                                                                                                                                                                                                                                                                                                                          |
| `edc.core.retry.log.on.retries.exceeded` | `*`      | `string` | `false`   |         |     |     | RetryPolicy: Log onRetriesExceeded events                                                                                                                                                                                                                                                                                                                                                         |
| `edc.core.retry.log.on.failed.attempt`   | `*`      | `string` | `false`   |         |     |     | RetryPolicy: Log onFailedAttempt events                                                                                                                                                                                                                                                                                                                                                           |
| `edc.core.retry.log.on.abort`            | `*`      | `string` | `false`   |         |     |     | RetryPolicy: Log onAbort events                                                                                                                                                                                                                                                                                                                                                                   |
| `edc.http.client.https.enforce`          | `*`      | `string` | `false`   |         |     |     | OkHttpClient: If true, enable HTTPS call enforcement                                                                                                                                                                                                                                                                                                                                              |
| `edc.http.client.timeout.connect`        | `*`      | `string` | `30`      |         |     |     | OkHttpClient: connect timeout, in seconds                                                                                                                                                                                                                                                                                                                                                         |
| `edc.http.client.timeout.read`           | `*`      | `string` | `30`      |         |     |     | OkHttpClient: read timeout, in seconds                                                                                                                                                                                                                                                                                                                                                            |
| `edc.http.client.send.buffer.size`       | `*`      | `string` | `0`       |         |     |     | OkHttpClient: send buffer size, in bytes                                                                                                                                                                                                                                                                                                                                                          |
| `edc.http.client.receive.buffer.size`    | `*`      | `string` | `0`       |         |     |     | OkHttpClient: receive buffer size, in bytes                                                                                                                                                                                                                                                                                                                                                       |
| `edc.http.client.max.requests`           | `*`      | `string` | `64`      |         |     |     | OkHttpClient: maximum number of asynchronous requests executed concurrently. Further requests are queued                                                                                                                                                                                                                                                                                          |
| `edc.http.client.max.requests.per.host`  | `*`      | `string` | `5`       |         |     |     | OkHttpClient: maximum number of asynchronous requests executed concurrently against the same host. Further requests are queued. Every participant hosted by the same counter-party runtime shares the same host                                                                                                                                                                                   |
| `edc.json.recycler.pool`                 | `*`      | `string` | `default` |         |     |     | How the JSON mappers recycle the buffers of their parsers and generators: 'default' (Jackson's default, a concurrent deque shared by all the threads) or 'hybrid' (one set of buffers per platform thread, a striped pool for virtual threads). 'hybrid' avoids the contention of the deque when many threads (de)serialize at once, e.g. the SQL stores reading the policies of a large catalog. |

#### Provided services
- `org.eclipse.edc.transaction.spi.TransactionContext`
- `org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry`
- `dev.failsafe.RetryPolicy<T>`
- `okhttp3.OkHttpClient`
- `org.eclipse.edc.spi.types.TypeManager`
- `java.time.Clock`
- `org.eclipse.edc.spi.system.ExecutorInstrumentation`
- `org.eclipse.edc.spi.security.Vault`

#### Referenced (injected) services
- `okhttp3.EventListener` (optional)
- `org.eclipse.edc.participantcontext.single.spi.SingleParticipantContextSupplier` (optional)

#### Class: `org.eclipse.edc.runtime.core.RuntimeCoreServicesExtension`
**Name:** "Runtime Default Core Services"

**Overview:** No overview provided.


### Configuration

| Key                | Required | Type     | Default         | Pattern | Min | Max | Description                                                                                                                                                |
| ------------------ | -------- | -------- | --------------- | ------- | --- | --- | ---------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `edc.hostname`     | `*`      | `string` | `localhost`     |         |     |     | Runtime hostname, which e.g. is used in referer urls                                                                                                       |
| `edc.runtime.id`   | `*`      | `string` | `<random UUID>` |         |     |     | Configures the runtime id. This should be fully or partly randomized, and need not be stable across restarts. It is recommended to leave this value blank. |
| `edc.component.id` | `*`      | `string` | `<random UUID>` |         |     |     | Configures this component's ID. This should be a unique, stable and deterministic identifier.                                                              |

#### Provided services
- `org.eclipse.edc.spi.system.Hostname`
- `org.eclipse.edc.http.spi.EdcHttpClient`
- `org.eclipse.edc.spi.command.CommandHandlerRegistry`
- `org.eclipse.edc.spi.event.EventRouter`
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry`
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry`
- `org.eclipse.edc.spi.query.CriterionOperatorRegistry`
- `org.eclipse.edc.encryption.EncryptionAlgorithmRegistry`
- `org.eclipse.edc.spi.system.apiversion.ApiVersionService`
- `org.eclipse.edc.spi.telemetry.Telemetry`
- `org.eclipse.edc.spi.system.health.HealthCheckService`

#### Referenced (injected) services
- `okhttp3.OkHttpClient` (required)
- `dev.failsafe.RetryPolicy<okhttp3.Response>` (required)
- `java.time.Clock` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)

Module `schema-validation-api`
------------------------------
**Artifact:** org.eclipse.edc:schema-validation-api:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.validator.registration.api.SchemaValidationApiExtension`
**Name:** "Management API: Schema Validator Registration"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.validator.registration.spi.SchemaValidatorRegistrationService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)

Module `schema-validation-core`
-------------------------------
**Artifact:** org.eclipse.edc:schema-validation-core:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.validator.registration.SchemaValidationCoreExtension`
**Name:** "Schema Validator Registration"

**Overview:**  Provides the {@link SchemaValidatorRegistrationService} and re-activates persisted registrations at boot so the
 corresponding validators are wired into the {@link JsonObjectValidatorRegistry} across restarts.



### Configuration_None_

#### Provided services
- `org.eclipse.edc.validator.registration.spi.SchemaValidatorRegistrationService`

#### Referenced (injected) services
- `org.eclipse.edc.validator.registration.spi.store.SchemaValidatorRegistrationStore` (required)
- `org.eclipse.edc.validator.registration.spi.SchemaValidatorFactory` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.document.cache.spi.store.CachedDocumentStore` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)

#### Class: `org.eclipse.edc.validator.registration.SchemaValidationDefaultServicesExtension`
**Name:** "Schema Validator Registration Default Services"

**Overview:**  Provides the {@link SchemaValidatorRegistrationService} and re-activates persisted registrations at boot so the
 corresponding validators are wired into the {@link JsonObjectValidatorRegistry} across restarts.



### Configuration_None_

#### Provided services
- `org.eclipse.edc.validator.registration.spi.store.SchemaValidatorRegistrationStore`

#### Referenced (injected) services
- `org.eclipse.edc.spi.query.CriterionOperatorRegistry` (required)

Module `schema-validation-store-sql`
------------------------------------
**Artifact:** org.eclipse.edc:schema-validation-store-sql:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
  - `org.eclipse.edc.validator.registration.store.sql.schema.SchemaValidatorRegistrationStoreStatements`

### Extensions
#### Class: `org.eclipse.edc.validator.registration.store.sql.SqlSchemaValidatorRegistrationStoreExtension`
**Name:** "SQL schema validator registration store"

**Overview:** No overview provided.


**Feature:** `edc.feature.persistence=postgres`

### Configuration

| Key                                         | Required | Type     | Default   | Pattern | Min | Max | Description               |
| ------------------------------------------- | -------- | -------- | --------- | ------- | --- | --- | ------------------------- |
| `edc.sql.store.schemavalidation.datasource` | `*`      | `string` | `default` |         |     |     | The datasource to be used |

#### Provided services
- `org.eclipse.edc.validator.registration.spi.store.SchemaValidatorRegistrationStore`

#### Referenced (injected) services
- `org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.validator.registration.store.sql.schema.SchemaValidatorRegistrationStoreStatements` (optional)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.sql.QueryExecutor` (required)

Module `secrets-api`
--------------------
**Artifact:** org.eclipse.edc:secrets-api:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.api.management.secret.SecretsApiExtension`
**Name:** "Management API: Secret"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.connector.spi.service.SecretService` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)

Module `security-core`
----------------------
**Artifact:** org.eclipse.edc:security-core:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.security.SecurityDefaultServicesExtension`
**Name:** "Security Default Services Extension"

**Overview:**  This extension provides default/standard implementation for the {@link PrivateKeyResolver}
 Those provider methods CANNOT be implemented in the core default services extension, because that could potentially cause
 a conflict with injecting/providing the {@link Vault}



### Configuration_None_

#### Provided services
- `org.eclipse.edc.keys.spi.PrivateKeyResolver`
- `org.eclipse.edc.keys.spi.KeyParserRegistry`

#### Referenced (injected) services
- `org.eclipse.edc.spi.security.Vault` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)

#### Class: `org.eclipse.edc.security.LocalPublicKeyDefaultExtension`
**Name:** "Security Default Services Extension"

**Overview:**  This extension provides default/standard implementation for the {@link PrivateKeyResolver}
 Those provider methods CANNOT be implemented in the core default services extension, because that could potentially cause
 a conflict with injecting/providing the {@link Vault}



### Configuration

| Key                                | Required | Type     | Default | Pattern | Min | Max | Description                                                                                                                                      |
| ---------------------------------- | -------- | -------- | ------- | ------- | --- | --- | ------------------------------------------------------------------------------------------------------------------------------------------------ |
| `edc.iam.publickeys.<alias>.id`    | `*`      | `string` | ``      |         |     |     | ID of the public key.                                                                                                                            |
| `edc.iam.publickeys.<alias>.value` |          | `string` | ``      |         |     |     | Value of the public key. Multiple formats are supported, depending on the KeyParsers registered in the runtime                                   |
| `edc.iam.publickeys.<alias>.path`  |          | `string` | ``      |         |     |     | Path to a file that holds the public key, e.g. a PEM file. Multiple formats are supported, depending on the KeyParsers registered in the runtime |

#### Provided services
- `org.eclipse.edc.keys.spi.LocalPublicKeyService`

#### Referenced (injected) services
- `org.eclipse.edc.keys.spi.KeyParserRegistry` (required)
- `org.eclipse.edc.spi.security.Vault` (required)

Module `signaling-data-plane`
-----------------------------
**Artifact:** org.eclipse.edc:signaling-data-plane:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.test.runtime.signaling.SignalingDataPlaneRuntimeExtension`
**Name:** "SignalingDataPlaneRuntimeExtension"

### Configuration

| Key                                | Required | Type     | Default                     | Pattern | Min | Max | Description |
| ---------------------------------- | -------- | -------- | --------------------------- | ------- | --- | --- | ----------- |
| `web.http.path`                    | `*`      | `string` | ``                          |         |     |     |             |
| `web.http.port`                    | `*`      | `string` | ``                          |         |     |     |             |
| `dataplane.id`                     | `*`      | `string` | ``                          |         |     |     |             |
| `dataplane.authorization`          | `*`      | `string` | `oauth2_client_credentials` |         |     |     |             |
| `dataplane.authorization.jwks.uri` |          | `string` | ``                          |         |     |     |             |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)

Module `sql-core`
-----------------
**Artifact:** org.eclipse.edc:sql-core:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.sql.SqlCoreExtension`
**Name:** "SQL Core"

**Overview:** No overview provided.


**Feature:** `edc.feature.persistence=postgres`

### Configuration

| Key                  | Required | Type     | Default | Pattern | Min | Max | Description                          |
| -------------------- | -------- | -------- | ------- | ------- | --- | --- | ------------------------------------ |
| `edc.sql.fetch.size` | `*`      | `string` | `5000`  |         |     |     | Fetch size value used in SQL queries |

#### Provided services
- `org.eclipse.edc.sql.QueryExecutor`
- `org.eclipse.edc.sql.ConnectionFactory`

#### Referenced (injected) services
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)

Module `sql-lease-core`
-----------------------
**Artifact:** org.eclipse.edc:sql-lease-core:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.sql.lease.SqlLeaseCoreExtension`
**Name:** "SQL Lease Core"

**Overview:**  Provides the default {@link SqlLeaseContextBuilderProvider}, which stores leases in the {@code edc_lease} table.

 @deprecated the lease is now stored on the entity row (see {@code org.eclipse.edc.sql.lease.StatefulEntityStatements}), this will be removed in a future release.



**Feature:** `edc.feature.persistence=postgres`

### Configuration_None_

#### Provided services
- `org.eclipse.edc.sql.lease.spi.SqlLeaseContextBuilderProvider`

#### Referenced (injected) services
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `java.time.Clock` (required)
- `org.eclipse.edc.sql.QueryExecutor` (required)
- `org.eclipse.edc.sql.lease.spi.LeaseStatements` (required)

#### Class: `org.eclipse.edc.sql.lease.SqlLeaseStatementsExtension`
**Name:** "SQL Lease Statements"

**Overview:**  Provides the default {@link SqlLeaseContextBuilderProvider}, which stores leases in the {@code edc_lease} table.

 @deprecated the lease is now stored on the entity row (see {@code org.eclipse.edc.sql.lease.StatefulEntityStatements}), this will be removed in a future release.



**Feature:** `edc.feature.persistence=postgres`

### Configuration_None_

#### Provided services
- `org.eclipse.edc.sql.lease.spi.LeaseStatements`

#### Referenced (injected) services
_None_

Module `sql-pool-apache-commons`
--------------------------------
**Artifact:** org.eclipse.edc:sql-pool-apache-commons:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.sql.pool.commons.CommonsConnectionPoolServiceExtension`
**Name:** "Commons Connection Pool"

**Overview:** No overview provided.


**Feature:** `edc.feature.persistence=postgres`

### Configuration

| Key                                                      | Required | Type     | Default | Pattern | Min | Max | Description                                                                                                                 |
| -------------------------------------------------------- | -------- | -------- | ------- | ------- | --- | --- | --------------------------------------------------------------------------------------------------------------------------- |
| `edc.datasource.<alias>.url`                             |          | `string` | ``      |         |     |     | JDBC url                                                                                                                    |
| `edc.datasource.<alias>.user`                            |          | `string` | ``      |         |     |     | Username to be used for the JDBC connection. Can be omitted if not required, or if the user is encoded in the JDBC url.     |
| `edc.datasource.<alias>.password`                        |          | `string` | ``      |         |     |     | Username to be used for the JDBC connection. Can be omitted if not required, or if the password is encoded in the JDBC url. |
| `edc.datasource.<alias>.pool.connections.max-idle`       |          | `string` | ``      |         |     |     | Pool max idle connections                                                                                                   |
| `edc.datasource.<alias>.pool.connections.max-total`      |          | `string` | ``      |         |     |     | Pool max total connections                                                                                                  |
| `edc.datasource.<alias>.pool.connections.min-idle`       |          | `string` | ``      |         |     |     | Pool min idle connections                                                                                                   |
| `edc.datasource.<alias>.pool.connection.test.on-borrow`  |          | `string` | ``      |         |     |     | Pool test on borrow                                                                                                         |
| `edc.datasource.<alias>.pool.connection.test.on-create`  |          | `string` | ``      |         |     |     | Pool test on create                                                                                                         |
| `edc.datasource.<alias>.pool.connection.test.on-return`  |          | `string` | ``      |         |     |     | Pool test on return                                                                                                         |
| `edc.datasource.<alias>.pool.connection.test.while-idle` |          | `string` | ``      |         |     |     | Pool test while idle                                                                                                        |
| `edc.datasource.<alias>.pool.connection.test.query`      |          | `string` | ``      |         |     |     | Pool test query                                                                                                             |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)
- `org.eclipse.edc.sql.ConnectionFactory` (required)
- `org.eclipse.edc.spi.security.Vault` (required)

Module `target-node-directory-sql`
----------------------------------
**Artifact:** org.eclipse.edc:target-node-directory-sql:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.catalog.directory.sql.SqlTargetNodeDirectoryExtension`
**Name:** "SQL target node directory"

**Overview:** No overview provided.


**Feature:** `edc.feature.persistence=postgres`

### Configuration

| Key                                            | Required | Type     | Default   | Pattern | Min | Max | Description               |
| ---------------------------------------------- | -------- | -------- | --------- | ------- | --- | --- | ------------------------- |
| `edc.sql.store.targetnodedirectory.datasource` | `*`      | `string` | `default` |         |     |     | The datasource to be used |

#### Provided services
- `org.eclipse.edc.crawler.spi.TargetNodeDirectory`

#### Referenced (injected) services
- `org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.catalog.directory.sql.TargetNodeStatements` (optional)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.sql.QueryExecutor` (required)

Module `task-core`
------------------
**Artifact:** org.eclipse.edc:task-core:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.controlplane.tasks.defaults.TasksDefaultServicesExtension`
**Name:** "Tasks Default Services"

**Overview:** No overview provided.


**Feature:** `edc.feature.statemachine=task`

### Configuration_None_

#### Provided services
- `org.eclipse.edc.controlplane.tasks.store.TaskStore`

#### Referenced (injected) services
- `org.eclipse.edc.spi.query.CriterionOperatorRegistry` (required)

#### Class: `org.eclipse.edc.controlplane.tasks.TasksServicesExtension`
**Name:** "Tasks Core Services"

**Overview:** No overview provided.


**Feature:** `edc.feature.statemachine=task`

### Configuration_None_

#### Provided services
- `org.eclipse.edc.controlplane.tasks.TaskService`
- `org.eclipse.edc.controlplane.tasks.TaskObservable`

#### Referenced (injected) services
- `org.eclipse.edc.controlplane.tasks.store.TaskStore` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)

Module `task-store-sql`
-----------------------
**Artifact:** org.eclipse.edc:task-store-sql:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.controlplane.tasks.sql.SqlTaskStoreExtension`
**Name:** "Tasks SQL Store Extension"

**Overview:** No overview provided.


**Feature:** `edc.feature.persistence=postgres`

### Configuration

| Key                              | Required | Type     | Default   | Pattern | Min | Max | Description               |
| -------------------------------- | -------- | -------- | --------- | ------- | --- | --- | ------------------------- |
| `edc.sql.store.tasks.datasource` | `*`      | `string` | `default` |         |     |     | The datasource to be used |

#### Provided services
- `org.eclipse.edc.controlplane.tasks.store.TaskStore`

#### Referenced (injected) services
- `org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.sql.QueryExecutor` (required)
- `org.eclipse.edc.controlplane.tasks.sql.TaskStatements` (optional)

Module `tasks-tck-extension`
----------------------------
**Artifact:** org.eclipse.edc:tasks-tck-extension:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.tasks.tck.dsp.setup.TckSetupExtension`
**Name:** "DSP TCK Setup"

**Overview:**  Loads customizations and seed data for the TCK.



### Configuration

| Key                          | Required | Type     | Default                | Pattern | Min | Max | Description                                                     |
| ---------------------------- | -------- | -------- | ---------------------- | ------- | --- | --- | --------------------------------------------------------------- |
| `edc.participant.context.id` | `*`      | `string` | `participantContextId` |         |     |     | Configures the participant context id for the tck suite runtime |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.connector.controlplane.asset.spi.index.AssetIndex` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.policydefinition.PolicyDefinitionService` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.contractdefinition.ContractDefinitionService` (required)
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.store.ContractNegotiationStore` (required)
- `org.eclipse.edc.participantcontext.spi.service.ParticipantContextService` (required)
- `org.eclipse.edc.participantcontext.spi.config.service.ParticipantContextConfigService` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)

#### Class: `org.eclipse.edc.tasks.tck.dsp.transfer.TckDataPlaneExtension`
**Name:** "TckDataPlaneExtension"

**Overview:**  Loads customizations and seed data for the TCK.



### Configuration_None_

#### Provided services
- `org.eclipse.edc.connector.controlplane.transfer.spi.flow.DataFlowController`

#### Referenced (injected) services
_None_

#### Class: `org.eclipse.edc.tasks.tck.dsp.controller.TckControllerExtension`
**Name:** "TckControllerExtension"

**Overview:**  Loads customizations and seed data for the TCK.



### Configuration

| Key                 | Required | Type     | Default | Pattern | Min | Max | Description              |
| ------------------- | -------- | -------- | ------- | ------- | --- | --- | ------------------------ |
| `web.http.tck.port` | `*`      | `string` | `8687`  |         |     |     | Port for tck api context |
| `web.http.tck.path` | `*`      | `string` | `/tck`  |         |     |     | Path for tck api context |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.configuration.PortMappingRegistry` (required)
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.web.spi.WebServer` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.contractnegotiation.ContractNegotiationService` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.transferprocess.TransferProcessService` (required)
- `org.eclipse.edc.participantcontext.spi.service.ParticipantContextService` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)

#### Class: `org.eclipse.edc.tasks.tck.dsp.guard.TckGuardExtension`
**Name:** "TckGuardExtension"

**Overview:**  Loads customizations and seed data for the TCK.



### Configuration_None_

#### Provided services
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.ContractNegotiationPendingGuard`
- `org.eclipse.edc.connector.controlplane.transfer.spi.TransferProcessPendingGuard`

#### Referenced (injected) services
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.store.ContractNegotiationStore` (required)
- `org.eclipse.edc.connector.controlplane.transfer.spi.store.TransferProcessStore` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.spi.event.EventRouter` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)
- `org.eclipse.edc.controlplane.tasks.TaskService` (required)
- `java.time.Clock` (required)

Module `tck-extension`
----------------------
**Artifact:** org.eclipse.edc:tck-extension:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.tck.dsp.setup.TckSetupExtension`
**Name:** "DSP TCK Setup"

**Overview:**  Loads customizations and seed data for the TCK.



### Configuration

| Key                          | Required | Type     | Default                | Pattern | Min | Max | Description                                                     |
| ---------------------------- | -------- | -------- | ---------------------- | ------- | --- | --- | --------------------------------------------------------------- |
| `edc.participant.context.id` | `*`      | `string` | `participantContextId` |         |     |     | Configures the participant context id for the tck suite runtime |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.connector.controlplane.asset.spi.index.AssetIndex` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.policydefinition.PolicyDefinitionService` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.contractdefinition.ContractDefinitionService` (required)
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.store.ContractNegotiationStore` (required)

#### Class: `org.eclipse.edc.tck.dsp.transfer.TckDataPlaneExtension`
**Name:** "TckDataPlaneExtension"

**Overview:**  Loads customizations and seed data for the TCK.



### Configuration_None_

#### Provided services
- `org.eclipse.edc.connector.controlplane.transfer.spi.flow.DataFlowController`

#### Referenced (injected) services
_None_

#### Class: `org.eclipse.edc.tck.dsp.identity.TckIdentityExtension`
**Name:** "TckIdentityExtension"

**Overview:**  Loads customizations and seed data for the TCK.



### Configuration_None_

#### Provided services
- `org.eclipse.edc.spi.iam.IdentityService`
- `org.eclipse.edc.protocol.spi.DefaultParticipantIdExtractionFunction`
- `org.eclipse.edc.controlplane.iam.AudienceResolver`

#### Referenced (injected) services
_None_

#### Class: `org.eclipse.edc.tck.dsp.guard.TckGuardExtension`
**Name:** "TckGuardExtension"

**Overview:**  Loads customizations and seed data for the TCK.



### Configuration_None_

#### Provided services
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.ContractNegotiationPendingGuard`
- `org.eclipse.edc.connector.controlplane.transfer.spi.TransferProcessPendingGuard`

#### Referenced (injected) services
- `org.eclipse.edc.connector.controlplane.contract.spi.negotiation.store.ContractNegotiationStore` (required)
- `org.eclipse.edc.connector.controlplane.transfer.spi.store.TransferProcessStore` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.spi.event.EventRouter` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)

#### Class: `org.eclipse.edc.tck.dsp.controller.TckControllerExtension`
**Name:** "TckControllerExtension"

**Overview:**  Loads customizations and seed data for the TCK.



### Configuration

| Key                 | Required | Type     | Default | Pattern | Min | Max | Description              |
| ------------------- | -------- | -------- | ------- | ------- | --- | --- | ------------------------ |
| `web.http.tck.port` | `*`      | `string` | `8687`  |         |     |     | Port for tck api context |
| `web.http.tck.path` | `*`      | `string` | `/tck`  |         |     |     | Path for tck api context |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.configuration.PortMappingRegistry` (required)
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.contractnegotiation.ContractNegotiationService` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.transferprocess.TransferProcessService` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)
- `org.eclipse.edc.participantcontext.single.spi.SingleParticipantContextSupplier` (required)

Module `token-core`
-------------------
**Artifact:** org.eclipse.edc:token-core:1.1.0-SNAPSHOT

**Categories:** _token, security, auth, token, security, auth_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.token.TokenServicesExtension`
**Name:** "Token Services Extension"

**Overview:**  This extension registers the {@link TokenValidationService} and the {@link TokenValidationRulesRegistry}
 which can then be used by downstream modules.



### Configuration_None_

#### Provided services
- `org.eclipse.edc.token.spi.TokenValidationRulesRegistry`
- `org.eclipse.edc.token.spi.TokenValidationService`
- `org.eclipse.edc.token.spi.TokenDecoratorRegistry`
- `org.eclipse.edc.jwt.spi.signer.JwsSignerProvider`
- `org.eclipse.edc.jwt.validation.jti.JtiValidationStore`

#### Referenced (injected) services
- `org.eclipse.edc.keys.spi.PrivateKeyResolver` (required)

Module `transaction-local`
--------------------------
**Artifact:** org.eclipse.edc:transaction-local:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.transaction.local.LocalTransactionExtension`
**Name:** "Local Transaction"

**Overview:**  Support for transaction context backed by one or more local resources, including a {@link DataSourceRegistry}.



### Configuration_None_

#### Provided services
- `org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry`
- `org.eclipse.edc.transaction.spi.TransactionContext`

#### Referenced (injected) services
_None_

Module `transfer-process-api`
-----------------------------
**Artifact:** org.eclipse.edc:transfer-process-api:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.api.management.transferprocess.TransferProcessApiExtension`
**Name:** "Management API: Transfer Process"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.transferprocess.TransferProcessService` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.participantcontext.single.spi.SingleParticipantContextSupplier` (required)

Module `transfer-process-api-v5`
--------------------------------
**Artifact:** org.eclipse.edc:transfer-process-api-v5:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.api.management.transferprocess.TransferProcessApiV5Extension`
**Name:** "Management API: Transfer Process"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.transform.spi.TypeTransformerRegistry` (required)
- `org.eclipse.edc.connector.controlplane.services.spi.transferprocess.TransferProcessService` (required)
- `org.eclipse.edc.validator.spi.JsonObjectValidatorRegistry` (required)
- `org.eclipse.edc.jsonld.spi.JsonLd` (required)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.api.auth.spi.AuthorizationService` (required)
- `org.eclipse.edc.participantcontext.spi.service.ParticipantContextService` (required)
- `org.eclipse.edc.protocol.spi.ParticipantProfileService` (required)

Module `transfer-process-store-sql`
-----------------------------------
**Artifact:** org.eclipse.edc:transfer-process-store-sql:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
  - `org.eclipse.edc.connector.controlplane.store.sql.transferprocess.store.schema.TransferProcessStoreStatements`

### Extensions
#### Class: `org.eclipse.edc.connector.controlplane.store.sql.transferprocess.SqlTransferProcessStoreExtension`
**Name:** "SQL transfer process store"

**Overview:** No overview provided.


**Feature:** `edc.feature.persistence=postgres`

### Configuration

| Key                                         | Required | Type     | Default   | Pattern | Min | Max | Description                                                                                                                                                                                                                                                                                                                       |
| ------------------------------------------- | -------- | -------- | --------- | ------- | --- | --- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `edc.sql.store.transferprocess.datasource`  | `*`      | `string` | `default` |         |     |     | The datasource to be used                                                                                                                                                                                                                                                                                                         |
| `edc.transfer.state-machine.lease-duration` | `*`      | `string` | `PT60S`   |         |     |     | How long a runtime keeps the lease on a transfer process while processing it, in ISO-8601 duration format. It must be longer than the slowest processing step, e.g. a protocol message dispatch including HTTP timeouts and retries, otherwise the transfer process can be processed again, by another runtime or by the same one |

#### Provided services
- `org.eclipse.edc.connector.controlplane.transfer.spi.store.TransferProcessStore`

#### Referenced (injected) services
- `org.eclipse.edc.transaction.datasource.spi.DataSourceRegistry` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `java.time.Clock` (required)
- `org.eclipse.edc.connector.controlplane.store.sql.transferprocess.store.schema.TransferProcessStoreStatements` (optional)
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.sql.QueryExecutor` (required)

Module `transfer-tasks-publisher-nats`
--------------------------------------
**Artifact:** org.eclipse.edc:transfer-tasks-publisher-nats:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.controlplane.tasks.publisher.nats.TransferTaskNatsPublisherExtension`
**Name:** "NATS Transfer Task Publisher Extension"

**Overview:** No overview provided.


**Feature:** `edc.feature.statemachine=task`

### Configuration

| Key                                    | Required | Type     | Default                 | Pattern | Min | Max | Description                                                                     |
| -------------------------------------- | -------- | -------- | ----------------------- | ------- | --- | --- | ------------------------------------------------------------------------------- |
| `edc.nats.tp.publisher.url`            | `*`      | `string` | `nats://localhost:4222` |         |     |     | The URL of the NATS server to connect to for publishing transfer process tasks. |
| `edc.nats.tp.publisher.subject-prefix` | `*`      | `string` | `transfers`             |         |     |     | The prefix for the subjects                                                     |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `java.time.Clock` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)
- `org.eclipse.edc.controlplane.tasks.TaskObservable` (required)
- `io.nats.client.Options` (optional)

Module `transfer-tasks-subscriber-nats`
---------------------------------------
**Artifact:** org.eclipse.edc:transfer-tasks-subscriber-nats:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.virtual.controlplane.transfer.subscriber.nats.NatsTransferProcessTaskSubscriberExtension`
**Name:** "NATS Transfer Task Subscriber Extension"

**Overview:** No overview provided.


**Feature:** `edc.feature.statemachine=task`

### Configuration

| Key                                              | Required | Type     | Default                 | Pattern | Min | Max | Description                                                                                                                                                                                                                                                                       |
| ------------------------------------------------ | -------- | -------- | ----------------------- | ------- | --- | --- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `edc.nats.tp.subscriber.url`                     | `*`      | `string` | `nats://localhost:4222` |         |     |     | The URL of the NATS server to connect to for transfer process events.                                                                                                                                                                                                             |
| `edc.nats.tp.subscriber.name`                    | `*`      | `string` | `tp-subscriber`         |         |     |     | The name of the consumer for transfer process events                                                                                                                                                                                                                              |
| `edc.nats.tp.subscriber.autocreate`              | `*`      | `string` | `false`                 |         |     |     | Convenience flag: when true, it will automatically create both the stream and the consumer if not present                                                                                                                                                                         |
| `edc.nats.tp.subscriber.stream.autocreate`       | `*`      | `string` | `false`                 |         |     |     | When true, it will automatically create the stream if not present                                                                                                                                                                                                                 |
| `edc.nats.tp.subscriber.consumer.autocreate`     | `*`      | `string` | `false`                 |         |     |     | When true, it will automatically create the consumer if not present                                                                                                                                                                                                               |
| `edc.nats.tp.subscriber.stream`                  | `*`      | `string` | `tp-stream`             |         |     |     | The stream name where to attach the consumer                                                                                                                                                                                                                                      |
| `edc.nats.tp.subscriber.subject`                 | `*`      | `string` | `transfers.>`           |         |     |     | The subject of the consumer for transfer process events                                                                                                                                                                                                                           |
| `edc.nats.tp.subscriber.batch-size`              | `*`      | `string` | `100`                   |         |     |     | The maximum number of messages per fetch                                                                                                                                                                                                                                          |
| `edc.nats.tp.subscriber.workers`                 | `*`      | `string` | `1`                     |         |     |     | The number of messages handled concurrently                                                                                                                                                                                                                                       |
| `edc.nats.tp.subscriber.prefetch`                | `*`      | `string` | `10`                    |         |     |     | The number of messages fetched ahead of the workers                                                                                                                                                                                                                               |
| `edc.nats.tp.subscriber.max-wait`                | `*`      | `string` | `100`                   |         |     |     | The max waiting time for messages (ms)                                                                                                                                                                                                                                            |
| `edc.nats.tp.subscriber.max-retries`             | `*`      | `string` | `7`                     |         |     |     | Max number of message deliveries while the referenced task is not yet visible in the store (e.g. published before its transaction committed), after which the message is dropped. It does not cap processor/business retries, which are bounded by edc.transfer.send.retry.limit. |
| `edc.nats.tp.subscriber.notfound.retry.delay.ms` | `*`      | `string` | `100`                   |         |     |     | The delay (ms) before a message whose task is not yet visible in the store is delivered again; it doubles at every delivery, up to edc.nats.tp.subscriber.max-retries deliveries.                                                                                                 |
| `edc.transfer.send.retry.base-delay.ms`          | `*`      | `string` | `1000`                  |         |     |     | The base delay (ms) before a transfer process task that failed with a retryable error is delivered again; it doubles at every delivery. Shared with the polling state machine.                                                                                                    |
| `edc.transfer.send.retry.limit`                  | `*`      | `string` | `7`                     |         |     |     | The number of deliveries after which a transfer process task whose handling keeps throwing an exception is given up. Shared with the polling state machine.                                                                                                                       |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.controlplane.transfer.spi.TransferProcessTaskExecutor` (required)
- `org.eclipse.edc.spi.system.ExecutorInstrumentation` (required)
- `org.eclipse.edc.spi.monitor.Monitor` (required)
- `org.eclipse.edc.controlplane.tasks.TaskService` (required)
- `java.time.Clock` (required)
- `org.eclipse.edc.transaction.spi.TransactionContext` (required)
- `org.eclipse.edc.spi.system.health.HealthCheckService` (required)
- `io.nats.client.Options` (optional)

Module `vault-hashicorp`
------------------------
**Artifact:** org.eclipse.edc:vault-hashicorp:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.vault.hashicorp.HashicorpVaultExtension`
**Name:** "Hashicorp Vault"

**Overview:** No overview provided.


**Feature:** `edc.feature.vault=hashicorp`

### Configuration

| Key                                                | Required | Type     | Default          | Pattern | Min | Max | Description                                                                                                                        |
| -------------------------------------------------- | -------- | -------- | ---------------- | ------- | --- | --- | ---------------------------------------------------------------------------------------------------------------------------------- |
| `edc.vault.hashicorp.url`                          | `*`      | `string` | ``               |         |     |     | The URL of the Hashicorp Vault                                                                                                     |
| `edc.vault.hashicorp.health.check.enabled`         | `*`      | `string` | `true`           |         |     |     | Whether or not the vault health check is enabled                                                                                   |
| `edc.vault.hashicorp.api.health.check.path`        | `*`      | `string` | `/v1/sys/health` |         |     |     | The URL path of the vault's /health endpoint                                                                                       |
| `edc.vault.hashicorp.health.check.standby.ok`      | `*`      | `string` | `false`          |         |     |     | Specifies if being a standby should still return the active status code instead of the standby status code                         |
| `edc.vault.hashicorp.token.scheduledrenew.enabled` | `*`      | `string` | `true`           |         |     |     | Whether the automatic token renewal process will be triggered or not. Should be disabled only for development and testing purposes |
| `edc.vault.hashicorp.token.ttl`                    | `*`      | `string` | `300`            |         |     |     | The time-to-live (ttl) value of the Hashicorp Vault token in seconds                                                               |
| `edc.vault.hashicorp.token.renew-buffer`           | `*`      | `string` | `30`             |         |     |     | The renew buffer of the Hashicorp Vault token in seconds                                                                           |
| `edc.vault.hashicorp.api.secret.path`              | `*`      | `string` | `/v1/secret`     |         |     |     | The URL path of the vault's /secret endpoint                                                                                       |
| `edc.vault.hashicorp.folder`                       |          | `string` | ``               |         |     |     | The path of the folder that the secret is stored in, relative to VAULT_FOLDER_PATH                                                 |
| `edc.vault.hashicorp.allowfallback`                | `*`      | `string` | `true`           |         |     |     | Allow fallback to default vault partition if vault partitioning is not set up                                                      |

#### Provided services
- `org.eclipse.edc.spi.security.Vault`
- `org.eclipse.edc.spi.security.SignatureService`
- `@org.jetbrains.annotations.NotNull org.eclipse.edc.vault.hashicorp.client.HashicorpVaultHealthService`

#### Referenced (injected) services
- `org.eclipse.edc.http.spi.EdcHttpClient` (required)
- `org.eclipse.edc.spi.system.ExecutorInstrumentation` (required)
- `org.eclipse.edc.vault.hashicorp.spi.auth.HashicorpVaultTokenProviderFactory` (required)
- `org.eclipse.edc.participantcontext.spi.config.ParticipantContextConfig` (required)
- `org.eclipse.edc.participantcontext.spi.config.validation.ParticipantContextConfigValidatorRegistry` (required)

#### Class: `org.eclipse.edc.vault.hashicorp.health.HashicorpVaultHealthExtension`
**Name:** "Hashicorp Vault Health"

**Overview:** No overview provided.


**Feature:** `edc.feature.vault=hashicorp`

### Configuration

| Key                                                | Required | Type     | Default          | Pattern | Min | Max | Description                                                                                                                        |
| -------------------------------------------------- | -------- | -------- | ---------------- | ------- | --- | --- | ---------------------------------------------------------------------------------------------------------------------------------- |
| `edc.vault.hashicorp.url`                          | `*`      | `string` | ``               |         |     |     | The URL of the Hashicorp Vault                                                                                                     |
| `edc.vault.hashicorp.health.check.enabled`         | `*`      | `string` | `true`           |         |     |     | Whether or not the vault health check is enabled                                                                                   |
| `edc.vault.hashicorp.api.health.check.path`        | `*`      | `string` | `/v1/sys/health` |         |     |     | The URL path of the vault's /health endpoint                                                                                       |
| `edc.vault.hashicorp.health.check.standby.ok`      | `*`      | `string` | `false`          |         |     |     | Specifies if being a standby should still return the active status code instead of the standby status code                         |
| `edc.vault.hashicorp.token.scheduledrenew.enabled` | `*`      | `string` | `true`           |         |     |     | Whether the automatic token renewal process will be triggered or not. Should be disabled only for development and testing purposes |
| `edc.vault.hashicorp.token.ttl`                    | `*`      | `string` | `300`            |         |     |     | The time-to-live (ttl) value of the Hashicorp Vault token in seconds                                                               |
| `edc.vault.hashicorp.token.renew-buffer`           | `*`      | `string` | `30`             |         |     |     | The renew buffer of the Hashicorp Vault token in seconds                                                                           |
| `edc.vault.hashicorp.api.secret.path`              | `*`      | `string` | `/v1/secret`     |         |     |     | The URL path of the vault's /secret endpoint                                                                                       |
| `edc.vault.hashicorp.folder`                       |          | `string` | ``               |         |     |     | The path of the folder that the secret is stored in, relative to VAULT_FOLDER_PATH                                                 |
| `edc.vault.hashicorp.allowfallback`                | `*`      | `string` | `true`           |         |     |     | Allow fallback to default vault partition if vault partitioning is not set up                                                      |

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.spi.system.health.HealthCheckService` (required)
- `org.eclipse.edc.vault.hashicorp.client.HashicorpVaultHealthService` (required)

#### Class: `org.eclipse.edc.vault.hashicorp.auth.HashicorpVaultAuthenticationExtension`
**Name:** "Hashicorp Vault Authentication"

**Overview:** No overview provided.


**Feature:** `edc.feature.vault=hashicorp`

### Configuration

| Key                                                       | Required | Type     | Default       | Pattern | Min | Max | Description                                                                                                                                      |
| --------------------------------------------------------- | -------- | -------- | ------------- | ------- | --- | --- | ------------------------------------------------------------------------------------------------------------------------------------------------ |
| `edc.vault.hashicorp.token`                               |          | `string` | ``            |         |     |     | The token used to access the Hashicorp Vault. Only required if static token authentication is used.                                              |
| `edc.vault.hashicorp.url`                                 |          | `string` | ``            |         |     |     | The URL of the Hashicorp Vault. Required if token-exchange authentication is used.                                                               |
| `edc.vault.hashicorp.auth.tokenexchange.url`              |          | `string` | ``            |         |     |     | URL of the token-exchange service (e.g. jwtlet) used to exchange the workload token for a participant-scoped token                               |
| `edc.vault.hashicorp.auth.tokenexchange.subjecttokenpath` |          | `string` | ``            |         |     |     | Path to the file holding the projected workload (ServiceAccount) token used as the subject token in the exchange                                 |
| `edc.vault.hashicorp.auth.tokenexchange.audience`         | `*`      | `string` | `edcv`        |         |     |     | The audience requested for the exchanged token. Must match the token-exchange service's configured audience.                                     |
| `edc.vault.hashicorp.auth.tokenexchange.scope`            | `*`      | `string` | `read`        |         |     |     | The abstract scope (tier) requested for the exchanged token                                                                                      |
| `edc.vault.hashicorp.auth.tokenexchange.resource`         |          | `string` | ``            |         |     |     | The resource (participant context id) used for the default vault partition. Only relevant when token exchange is used for the default partition. |
| `edc.vault.hashicorp.auth.jwt.role`                       | `*`      | `string` | `participant` |         |     |     | The Hashicorp Vault JWT auth method role to authenticate with                                                                                    |

#### Provided services
- `org.eclipse.edc.vault.hashicorp.spi.auth.HashicorpVaultTokenProviderFactory`

#### Referenced (injected) services
- `org.eclipse.edc.http.spi.EdcHttpClient` (optional)

Module `verifiable-credentials`
-------------------------------
**Artifact:** org.eclipse.edc:verifiable-credentials:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.iam.verifiablecredentials.RevocationServiceRegistryExtension`
**Name:** "Revocation Service Registry"

**Overview:** No overview provided.


### Configuration

| Key                                                   | Required | Type     | Default  | Pattern | Min | Max | Description                                                                                                                                                                                                   |
| ----------------------------------------------------- | -------- | -------- | -------- | ------- | --- | --- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `edc.iam.credential.revocation.cache.validity`        | `*`      | `string` | `900000` |         |     |     | Validity period of cached StatusList2021 credential entries in milliseconds.                                                                                                                                  |
| `edc.iam.credential.revocation.mimetype`              | `*`      | `string` | `*/*`    |         |     |     | A comma-separated list of accepted content types of the revocation list credential.                                                                                                                           |
| `edc.iam.credential.revocation.bitstring.entries.min` | `*`      | `string` | `131072` |         |     |     | Minimum number of entries of a Bitstring status list, shorter lists are rejected. The W3C Bitstring Status List specification requires 131072 unless an ecosystem specification sets a different lower bound. |
| `edc.iam.credential.revocation.unknowntypes.ignore`   | `*`      | `string` | `false`  |         |     |     | If true, a credentialStatus whose type has no registered revocation service is not checked and the credential is considered not revoked. If false (default), such credentials are rejected.                   |

#### Provided services
- `org.eclipse.edc.iam.verifiablecredentials.spi.model.RevocationServiceRegistry`

#### Referenced (injected) services
- `org.eclipse.edc.spi.types.TypeManager` (required)
- `org.eclipse.edc.http.spi.EdcHttpClient` (required)
- `org.eclipse.edc.token.spi.TokenValidationService` (required)
- `org.eclipse.edc.iam.did.spi.resolution.DidPublicKeyResolver` (required)

Module `version-api`
--------------------
**Artifact:** org.eclipse.edc:version-api:1.1.0-SNAPSHOT

**Categories:** _None_

### Extension points
_None_

### Extensions
#### Class: `org.eclipse.edc.connector.api.management.version.VersionApiExtension`
**Name:** "Management API: Version Information"

**Overview:** No overview provided.


### Configuration_None_

#### Provided services
_None_

#### Referenced (injected) services
- `org.eclipse.edc.web.spi.WebService` (required)
- `org.eclipse.edc.spi.system.apiversion.ApiVersionService` (required)

