# Database Migrations

## Decision

Starting with version 1.0, EDC provides versioned SQL migration scripts for the database schemas of its components
(control plane, IdentityHub and IssuerService):

- every component gets a `migrations` folder with plain SQL scripts. The initial script is derived from the schema
  files that the Schema Bootstrapper uses today;
- the scripts mirror the semantic versions of EDC: a release that changes the schema has exactly one script, named
  after that release (`1.0.0`, `1.0.1` and so on). Scripts are applied in version order and none is skipped, so the
  migration history is the same everywhere;
- the scripts are applied with the open source edition of [Flyway](https://github.com/flyway/flyway);
- the migration runs outside the EDC runtime, in a short-lived container (sidecar) that runs before the runtime
  starts, e.g. as an init container or a Job on Kubernetes;
- there are three migration images, one per component, built by the
  [Platform Images](https://github.com/eclipse-cfm/platform-images) repository. Each contains the migration tool and
  the scripts of its component;
- to make that possible, every component publishes its migration scripts on GitHub as a zip or tar archive with every
  release.

The Schema Bootstrapper (`edc.sql.schema.autocreate`) is removed. It is replaced by a migration extension that applies
the migration scripts and is used solely for testing.

## Rationale

EDC has no upgrade path for its database. Every SQL store module ships one schema file (e.g.
`asset-index-schema.sql`) with `CREATE TABLE IF NOT EXISTS` statements, which is changed in place whenever the schema
evolves. The Schema Bootstrapper can execute these files at startup, which creates a schema on an empty database but
never alters an existing one. Adopters had to find the schema changes between two versions and maintain their own
migrations.

With version 1.0 adopters expect to upgrade without losing data. This requires an ordered, immutable history of schema
changes and a record in the database of which changes were applied.

### Migrations are stand-alone processes

Migrations do not run as part of the runtime, but as a separate process. The reasoning for that is as follows:

- **Modularity**: an EDC runtime is assembled from extensions, and with
  [conditional dependency resolution](../2026-11-24-conditional-dependency-resolution) the same distribution runs with
  or without SQL persistence. In-process migrations would put a migration tool and its boot logic into every runtime
  that uses SQL stores, including downstream ones.
- **Privileges**: a migration needs DDL privileges, the runtime only reads and writes data. A separate container can
  use its own database user.
- **Replicas**: replicas of a component start at the same time. A migration that runs once before the rollout needs no
  coordination between them and cannot run into startup or liveness probe timeouts.
- **Control for operators**: the migration is an explicit deployment step. Operators can inspect the SQL files, run
  them with their own tooling and take a backup right before. If the migration fails, the new runtime version does not
  start and the old one keeps running.
- **Dependencies**: the runtime gets no additional third-party dependency to maintain and check for licensing.
- **Resource impact**: migrations take some time to process, which will contribute negatively to components' startup
  time.

### Tool selection: Flyway

Flyway, Liquibase, golang-migrate, Atlas, dbmate and Sqitch were compared (see
[Alternatives considered](#alternatives-considered)). The tool has to

- run plain SQL scripts;
- have a license that an Eclipse project can redistribute in a container image, with no required feature reserved for
  a paid edition;
- fit an init container or a Job: configuration through environment variables, non-zero exit code on failure, and a
  lock against concurrent runs;
- record applied versions with checksums, so that modified scripts are detected;
- keep a separate history per component, so that components can share a database;
- be able to adopt a database that already contains the schema;
- be actively maintained.

All candidates run plain SQL against PostgreSQL. Only Flyway meets all other requirements with its open source engine:

- the engine is licensed under Apache 2.0, and EDC uses nothing else;
- it validates checksums, locks the database during a migration, supports a history table per component (`table`) and
  can baseline an existing database;
- it is configured with `FLYWAY_*` environment variables and can wait for the database (`connectRetries`);
- it has the largest user base in the Java ecosystem and is known to operators of EDC-based deployments, as downstream
  projects such as Tractus-X EDC have used it.

Flyway has two drawbacks, and both can be handled:

- **The official image does not fit**: it bundles a JRE and all JDBC drivers, is several hundred megabytes large and
  runs as root. EDC therefore builds its own slim images, see [Migration images](#migration-images).
- **It is controlled by a single vendor (Redgate)**: some features, notably undo migrations, are paid only, and the
  vendor decides the roadmap. EDC does not need them, as migrations are forward-only. The scripts are plain SQL
  without Flyway-specific features, so switching tools means renaming files and baselining databases, not rewriting
  SQL.

### One migration image per component

An image that already contains the scripts of its component runs as it is: operators do not have to obtain the scripts
and get them into a volume, and tool and scripts cannot be combined wrongly. The scripts are owned by the components,
while the images are built in the Platform Images repository. Publishing the scripts as an archive connects the two
without a build dependency between the repositories.

## Approach

### Migration scripts

- the scripts of a component live in a `migrations` folder in its repository and are released with it. Every release
  publishes them on GitHub as a zip or tar archive;
- they are named `V<version>__<description>.sql`, where the version is the semantic version of the EDC release the
  script belongs to, e.g. `V1.0.0__init.sql` and `V1.0.1__<description>.sql`;
- a release that changes the schema of a component has exactly one script. A release that does not has none;
- the first script, `V1.0.0`, creates the complete schema: the consolidated schema files of all SQL store modules of
  the component;
- a pull request that changes the schema of a store adds its statements to the script of the version under
  development;
- with the release the script is frozen. Released scripts are never changed, and no script is added before or between
  them;
- migrations only go forward. To get back to an older version, operators restore a backup;
- the scripts contain plain SQL only: no Flyway placeholders, Java-based or repeatable migrations, or callbacks. This
  keeps them independent of the tool;
- the scripts contain no test or seed data.

### Consistent migration histories

The migration history of a component must be the same in every database: all scripts up to the version the component
runs on, without a gap, applied in version order. Two databases at the same version have gone through the same steps
and have the same schema.

- an upgrade applies all scripts between the current and the target version in order, also across several releases;
- scripts are not applied selectively or out of order. The Flyway options for that (`outOfOrder`,
  `ignoreMigrationPatterns`, `cherryPick` and the like) are not used, and the migration images do not offer them;
- Flyway validates the history before it migrates and fails if an applied script is missing or modified, or if a
  script below the current version of the database was not applied;
- Flyway orders versions numerically part by part, so `1.0.10` comes after `1.0.9`.

### Migration images

The Platform Images repository builds three slim images, one each for the control plane, IdentityHub and
IssuerService. Every image contains a JRE, the open source Flyway command-line tool, the PostgreSQL JDBC driver and
the migration scripts of its component, and runs as a non-root user. This keeps the images small and their content
and security patches under the control of the project.

The image build downloads the script archive of the component release from GitHub. An image therefore belongs to one
version of its component and contains all scripts up to that version. It expects:

- the JDBC URL and the database credentials as environment variables;
- optionally the schema and the history table, see
  [Components that share a database](#components-that-share-a-database).

The container runs `migrate` and exits. A non-zero exit code means the migration failed and the runtime must not be
started. An example with a runtime will be provided along with the images.

### Components that share a database

Every component has its own scripts and versions, and therefore needs its own migration history:

- **a schema per component** (recommended): every component is migrated into its own schema, which also holds its
  history table. No further configuration is needed;
- **one schema for several components**: every component gets its own history table (`table`). As Flyway refuses to
  migrate a schema that contains tables but not the history table it looks for, the migration also has to run with
  `baselineOnMigrate` and a baseline version below the first script.

### Schema Bootstrapper

The Schema Bootstrapper (`sql-bootstrapper`, `edc.sql.schema.autocreate`) is removed, together with the schema files
of the store modules. The migration scripts become the only definition of the schema.

Tests still need a database that is created on the fly. For that, a migration extension applies the migration scripts
of a component when a test runtime starts. It is used **solely for testing and is not part of any runtime distribution**.
Tests therefore run against the same schema that the migration creates in a deployment.

Samples, local setups and downstream projects that use `edc.sql.schema.autocreate` today have to run the migration
container instead.

### Existing databases

EDC did not guarantee a stable schema before 1.0 and provides no migrations from pre-1.0 schemas. Operators either
start with an empty database, or bring their schema to the state of the initial script themselves and mark it as
migrated with the `baseline` command of Flyway. 

__We recommend to nuke-and-pave the DB before installing EDC v1.0.__

## Alternatives considered

### Other migration tools

| Tool           | License                           | Checksums | Rollback               | Why it was not chosen                                                        |
|----------------|-----------------------------------|-----------|------------------------|------------------------------------------------------------------------------|
| Flyway         | Apache-2.0 (engine)               | yes       | paid editions only     | chosen                                                                       |
| golang-migrate | MIT                               | no        | yes, `.down.sql` files | modified scripts are not detected, a failed run needs a manual `force`       |
| dbmate         | MIT                               | no        | yes, `migrate:down`    | modified scripts are not detected, one lead maintainer                       |
| Liquibase      | FSL-1.1-ALv2 since 5.0            | yes       | yes, rollback blocks   | not under an open source license anymore                                     |
| Atlas          | Apache-2.0 (community build only) | yes       | paid edition only      | the open source build lacks essential features                               |
| Sqitch         | MIT                               | yes       | yes, revert scripts    | plan file and three scripts per change, Perl runtime, little recent activity |

- **golang-migrate** is the runner-up and the fallback, should Flyway become unusable. It is small, MIT-licensed and
  widely used, but it only records a version and a `dirty` flag: modified scripts go unnoticed, and a failed migration
  blocks every later start until somebody runs `force` by hand.
- **dbmate** is similarly small and simple, but has no checksums either and depends on one lead maintainer.
- **Liquibase** is comparable to Flyway in what it can do, but since version 5.0 its community edition is published
  under the Functional Source License, which is not an open source license.

### Other approaches

- **Keep the Schema Bootstrapper only**: it can create a schema, but not change one. It has no versions and no record
  of what was applied, and it executes DDL at every start of every replica.
- **Run the migration in the runtime (as an extension)**: nothing extra to deploy, but with the disadvantages listed
  in the rationale.
- **One generic migration image with the scripts mounted**: only one image to build and maintain, but every deployment
  has to obtain the scripts and get them into a volume, and nothing ties the scripts to the image.
- **Publish the scripts only and leave the tooling to adopters**: every adopter and downstream project (e.g. CX-VE,
  JAD, MVD) would build the same tooling again.

## Consequences

- schema changes are made in the migration script of the upcoming release, which is the only definition of the
  schema;
- removing the Schema Bootstrapper is a breaking change: setups that rely on `edc.sql.schema.autocreate` have to run
  the migration container instead;
- released scripts are frozen and part of the compatibility guarantees of EDC;
- databases migrated with a snapshot version cannot be upgraded and have to be recreated;
- a bugfix release of an older version that is published after a newer one (e.g. `1.0.2` after `1.1.0`) cannot change
  the schema;
- there is no rollback: operators take a backup before an upgrade, and a faulty migration is fixed with a new one;
- deployments need an additional step and a database user with DDL privileges. Downstream projects (CX-VE, JAD, MVD)
  have to adopt the migration container;
- the project maintains three migration images (JRE, Flyway, JDBC driver), including updates and Eclipse IP checks,
  and builds them for every component release;
- the release process of every component has to publish the migration scripts as an archive;
- Flyway is controlled by a single vendor. Should that become a problem, golang-migrate is the fallback;
- schema changes that are incompatible with the previous runtime version cause downtime during a rolling upgrade,
  unless they are split over several releases (first add, later remove);
- downstream distributions with their own SQL stores provide their own migrations and their own image for them, with
  a separate history table.
- data migration: EDC will make a best-effort attempt to migrate data from the previous version to the new one, but will
  ultimately **not** guarantee it. Schema changes that make data migration impossible are marked with the
  `breaking-change` label. 
