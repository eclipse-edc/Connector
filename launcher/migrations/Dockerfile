#
#  Copyright (c) 2026 Metaform Systems, Inc.
#
#  This program and the accompanying materials are made available under the
#  terms of the Apache License, Version 2.0 which is available at
#  https://www.apache.org/licenses/LICENSE-2.0
#
#  SPDX-License-Identifier: Apache-2.0
#
#  Contributors:
#       Metaform Systems, Inc. - initial API and implementation
#

# A migration image: Flyway with the SQL migration scripts of one component (migrations/<component>). The build context
# is the root of the repository:
#
#   docker buildx build -f launcher/migrations/Dockerfile --build-arg COMPONENT=controlplane .

# Flyway: the command line, the PostgreSQL support and what these need to start. The rest of the distribution are the
# drivers and the SDKs of every other supported database. The JARs are the same for every platform, so this stage runs
# on the platform of the build and an image for another platform is built without emulation.
FROM --platform=$BUILDPLATFORM flyway/flyway:13.13.0-alpine AS flyway

# the component whose migration scripts the image contains, e.g. controlplane
ARG COMPONENT

COPY migrations/${COMPONENT}/ /src/

RUN set -e; \
    test -n "${COMPONENT}" || { echo "the build argument COMPONENT is missing" >&2; exit 1; }; \
    mkdir /slim /migrations; \
    cp /flyway/lib/flyway/flyway-commandline-*.jar \
       /flyway/lib/flyway/flyway-core-*.jar \
       /flyway/lib/flyway/flyway-command-mcp-*.jar \
       /flyway/lib/flyway/flyway-database-postgresql-*.jar \
       /flyway/lib/jackson-databind-3.*.jar \
       /flyway/lib/jackson-core-3.*.jar \
       /flyway/lib/jackson-dataformat-toml-3.*.jar \
       /flyway/lib/jackson-annotations-*.jar \
       /flyway/drivers/postgresql-*.jar \
       /slim/; \
    ls /src/V*.sql > /dev/null 2>&1 \
        || { echo "no migration scripts (V*.sql) in migrations/${COMPONENT}" >&2; exit 1; }; \
    cp /src/V*.sql /migrations/; \
    chmod -R a=rX /slim /migrations /flyway/licenses; \
    ls -l /migrations

# same base image as the runtime image, so that its layers are shared with it
FROM eclipse-temurin:27.0.1.1_4-jre-alpine

ARG COMPONENT

# the legal documentation of the image, and the license and the third-party licenses of Flyway
COPY LICENSE launcher/migrations/NOTICE.md /
COPY --from=flyway /flyway/licenses /flyway/licenses

COPY --from=flyway /slim /flyway/lib
COPY --from=flyway /migrations /migrations
COPY --chmod=0755 launcher/migrations/migrate.sh /flyway/migrate.sh

# - every component has its own schema history table, so that components can share a database schema
# - wait about a minute for the database, so that the container can be started together with it
# - reject scripts that do not follow the Flyway naming scheme, instead of silently skipping them
# - no usage data: the container must work without internet access
ENV MIGRATIONS_COMPONENT=${COMPONENT} \
    FLYWAY_TABLE=flyway_schema_history_${COMPONENT} \
    FLYWAY_CONNECT_RETRIES=30 \
    FLYWAY_CONNECT_RETRIES_INTERVAL=2 \
    FLYWAY_VALIDATE_MIGRATION_NAMING=true \
    REDGATE_DISABLE_TELEMETRY=true

# an unprivileged user. The image does not depend on its ID: it also runs with an arbitrary user ID of the root group,
# as OpenShift assigns it
USER 10001:0
WORKDIR /flyway

ENTRYPOINT ["/flyway/migrate.sh"]
CMD ["migrate"]
