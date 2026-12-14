# Management API

This group of modules provides the Management API. With this API you can manage different things of the connector.

## Authentication

The Management API is not authenticated unless an authentication is configured for the `management` context. Add
`:extensions:common:auth:auth-configuration` and an authentication module, e.g. `:extensions:common:auth:auth-tokenbased`
or `:extensions:common:auth:auth-delegated`, and set `web.http.management.auth.type` (see the
[auth-configuration README](../../../common/auth/auth-configuration/README.md)).

A warning is logged at start-up when no authentication is configured for the Management API.
