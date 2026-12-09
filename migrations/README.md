# Database migrations

SQL migration scripts for the EDC Connector, one folder per component:

| Folder                           | Component     | Content                                                                    |
|----------------------------------|---------------|----------------------------------------------------------------------------|
| [`controlplane`](./controlplane) | Control Plane | all SQL stores of the control plane, including the virtual control plane |

The scripts are plain SQL for PostgreSQL and are applied with [Flyway](https://github.com/flyway/flyway) by the
migration container, outside the runtime. See the decision record about
[database migrations](../docs/developer/decision-records/2026-12-07-database-migrations) for the details.

The migration container of a component is the image `ghcr.io/eclipse-edc/<component>-migrations`, e.g.
`ghcr.io/eclipse-edc/controlplane-migrations`. It is built from this folder with every snapshot build and every
release, see the [Docker images](../launcher/README.md).

With every release, the scripts of a component are attached to the
[GitHub release](https://github.com/eclipse-edc/Connector/releases) as `<component>-migrations-<version>.tar.gz`, e.g.
`controlplane-migrations-1.0.0.tar.gz`. The archive contains all scripts up to that version at its root.

## Rules

- scripts are named `V<version>__<description>.sql`, where the version is the EDC release the script belongs to, e.g.
  `V1.0.0__init.sql`, `V1.0.1__<description>.sql`;
- a release that changes the schema of a component has exactly one script, a release that does not has none;
- a pull request that changes the schema adds its statements to the script of the version under development;
- released scripts are never changed, and no script is added before or between them;
- plain SQL only: no Flyway placeholders, repeatable migrations or callbacks, and no test or seed data.
