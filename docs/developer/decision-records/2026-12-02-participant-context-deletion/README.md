# Participant Context Deletion

## Decision

We will only delete a participant context once nothing belongs to it anymore:

- the participant context configuration can be deleted, through the service and the Management API;
- every module that stores data of a participant context registers a check that tells whether the participant context
  still has data of that kind;
- a participant context can only be deleted when it is deactivated and none of these checks finds data. Otherwise the
  deletion is rejected with a conflict that lists the kinds of data that are left.

EDC does not delete the data of a participant context by itself, neither when the participant context is deleted nor
in any other way.

## Rationale

Deleting a participant context today removes only the participant context itself (#6304). Everything else that belongs
to it stays: its configuration, assets, policies, contract definitions, negotiations, agreements, transfer processes and
the data of other modules.

EDC does not clean these up, and it should not decide how: a runtime is assembled from components, and whether an
operator archives agreements, keeps them for legal reasons or deletes them depends on the deployment. A cascading
delete would take that decision away from the operator.

Leaving the data behind silently is not an option either:

- the configuration holds the identity and the wiring of the participant context: its DID, its STS client and secret
  alias, its vault partition and its callbacks. A participant context created later with the same id finds the old
  configuration and uses it. #6219 rejects writes to the configuration of an unknown participant context, but entries
  that already exist are read as they are;
- the same applies to the other data: a new participant context with the same id inherits the assets, agreements and
  transfer processes of the deleted one;
- a participant context can be deleted while its negotiations and transfer processes are still running, and the state
  machines then keep processing entities whose participant context does not exist anymore;
- an extension can't do the cleanup either: the configuration store has no delete operation, and there is no event or
  listener for the deletion of a participant context.

Rejecting the deletion while data is left keeps the decision with the operator and makes it explicit. It follows what
EDC already does for single resources: an asset that is referenced by an agreement or an ongoing negotiation, and a
policy definition that is used by a contract definition, can't be deleted either (`409 Conflict`).

### Data without a delete operation

Agreements and transfer processes can't be deleted through the Management API, and a negotiation can only be deleted
when it was terminated without an agreement. So a participant context that has agreed a contract can't be deleted
through the API at all: the operator has to remove its agreements, negotiations and transfer processes, e.g. in the
database, after archiving whatever has to be kept.

This is intended. Deleting a participant context becomes a decommissioning step that the operator prepares, while
deactivating it stays the way to retire it. Excluding agreements, negotiations and transfer processes from the checks
would make the deletion possible, but they would stay behind and be inherited by a participant context created later
with the same id.

## Approach

### Deleting the configuration

`ParticipantContextConfigStore` and `ParticipantContextConfigService` get a `delete(participantContextId)` operation,
implemented by all stores (in-memory, SQL and the store of the single-participant runtime).

The Management API gets `DELETE /v5/participants/{participantContextId}/config`, with the `management-api:admin` scope
like the other configuration operations. Unlike writes to the configuration, the deletion does not require the
participant context to exist, so that configurations left behind by participant contexts deleted before this change
can be removed.

### Checks for data of a participant context

A new SPI lets modules register a check for each kind of data they store per participant context, e.g.:

```java
public interface ParticipantResourceCheck {

    /**
     * The kind of data this check looks for, e.g. "assets", reported when the deletion is rejected.
     */
    String resourceType();

    /**
     * Tells whether the participant context still has data of this kind.
     */
    boolean hasResources(String participantContextId);
}
```

The checks are collected in a registry. Modules register one for every kind of data they store per participant
context:

- control plane: configuration, assets, policy definitions, contract definitions, contract negotiations, contract
  agreements, transfer processes, partners and partner groups;
- other modules and extensions register checks for the data they add.

Data that belongs to another entity rather than to the participant context directly, e.g. the policy monitor entry of a
transfer process, is covered by the check of that entity. Data of the runtime that is shared by all participant
contexts, e.g. CEL expressions, dataspace profiles and DCP scopes, is not checked.

A check only reads, usually with a query limited to one result.

### Deleting a participant context

`ParticipantContextService.deleteParticipantContext` deletes the participant context only if:

1. it is `DEACTIVATED`. A deactivated participant context can't use the Management API anymore, so it can't create
   new data while it is checked and deleted;
2. no check finds data. Otherwise the deletion fails with a conflict that lists the resource types that are left, and
   the Management API answers `409 Conflict`.

The checks may query stores with different datasources, so they are not atomic with the deletion. Requiring the
participant context to be deactivated reduces the window to writes of an administrator, which is acceptable.

### Data the checks can't see

Some data of a participant context is held outside the stores of the runtime: secrets in the vault (e.g. the data
addresses of transfer processes, `transfer-process-<id>-data-address`), and data flows on data planes of other
runtimes. The checks can't find it, so the documentation recommends not to reuse the id of a deleted participant
context.

### Documentation

The documentation of participant contexts describes how to decommission one:

1. deactivate it;
2. delete its configuration and the data that has a delete operation;
3. archive and remove agreements, negotiations and transfer processes, and the vault secrets that belong to them;
4. delete the participant context.

### Compatibility

`DELETE /v5/participants/{participantContextId}` answers `409 Conflict` in cases where it succeeds today: when the
participant context is not deactivated, or when data is left. Callers that delete participant contexts, e.g.
provisioning tools, have to deactivate them and remove their data first. The change is best made before the 1.0.0
release.
