#!/bin/sh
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

# Runs a migration image against an empty PostgreSQL database: the migration must succeed, a second run must find
# nothing to do, and the scripts must have created tables. The container runs with a read-only root file system and an
# arbitrary user ID of the root group.
#
# Usage: smoke-test.sh <image>

set -eu

image="${1:?usage: smoke-test.sh <image>}"
network="migrations-test-$$"
database="migrations-test-db-$$"

cleanup() {
    docker rm -f "$database" > /dev/null 2>&1 || true
    docker network rm "$network" > /dev/null 2>&1 || true
}
trap cleanup EXIT

flyway() {
    docker run --rm --network "$network" --read-only --user 1234567:0 \
        -e FLYWAY_URL="jdbc:postgresql://$database:5432/edc" \
        -e FLYWAY_USER=edc \
        -e FLYWAY_PASSWORD=password \
        "$image" "$@"
}

docker network create "$network" > /dev/null
docker run -d --name "$database" --network "$network" \
    -e POSTGRES_USER=edc -e POSTGRES_PASSWORD=password -e POSTGRES_DB=edc \
    postgres:17-alpine > /dev/null

# the database is still starting: the image has to wait for it
flyway migrate
flyway migrate | tee /dev/stderr | grep -q "No migration necessary"
flyway validate

tables=$(docker exec "$database" psql -U edc -d edc -Atc \
    "SELECT count(*) FROM information_schema.tables WHERE table_schema = 'public' AND table_name NOT LIKE 'flyway_schema_history%'")
if [ "$tables" -eq 0 ]; then
    echo "FAILED: $image did not create any table" >&2
    exit 1
fi
echo "OK: $image created $tables tables"
