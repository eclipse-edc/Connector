# Management API Configuration

This module provides central configuration for all Management APIs, i.e. the `ManagementApiConfiguration`, which
currently only contains the context alias, which all the Management API controllers should be registered under.

Further, this module registers the JSON-LD and JSON providers of the Management API in the same context.

## Configurations

Exemplary configuration:

```properties
web.http.management.port=9191
web.http.management.path=/api/v1/management
web.http.port=8181
web.http.path=/api
```

Please note that since a specific context is registered (here: `management`), then the default one **must** be registered
explicitly!

`web.http.management.port` and `web.http.management.path` default to `8181` and `/api/management`. The port is the
same as the default of `web.http.port`, so one of them has to be changed.

## Authentication

This module doesn't authenticate the Management API. To secure it, configure an authentication for the `management`
context with `web.http.management.auth.type` and an authentication module, e.g. `:extensions:common:auth:auth-tokenbased`
or `:extensions:common:auth:auth-delegated` (see the
[auth-configuration README](../../auth/auth-configuration/README.md)).
