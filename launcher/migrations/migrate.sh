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

# Applies the SQL migration scripts of the image (/migrations) with Flyway. The arguments are passed to Flyway, the
# default is "migrate". Flyway is configured with its FLYWAY_* environment variables, see the README.

set -eu

fail() {
    echo "[migrations] ERROR: $*" >&2
    exit 1
}

# Supports secrets that are mounted as files: if <NAME>_FILE is set, the content of that file becomes the value of <NAME>
file_env() {
    name="$1"
    eval "file=\${${name}_FILE:-}"
    eval "value=\${${name}:-}"
    if [ -n "$file" ]; then
        [ -z "$value" ] || fail "both $name and ${name}_FILE are set, use only one of them"
        [ -r "$file" ] || fail "${name}_FILE points to '$file', which is not readable"
        export "$name=$(cat "$file")"
    fi
}

file_env FLYWAY_URL
file_env FLYWAY_USER
file_env FLYWAY_PASSWORD

[ -n "${FLYWAY_URL:-}" ] || fail "FLYWAY_URL is not set, e.g. jdbc:postgresql://postgres:5432/edc"

# The scripts of the image are the only source of migrations. They are applied completely and in order, no version is
# skipped, and the database is never cleaned.
export FLYWAY_LOCATIONS="filesystem:/migrations"
export FLYWAY_CLEAN_DISABLED=true
export FLYWAY_OUT_OF_ORDER=false
unset FLYWAY_IGNORE_MIGRATION_PATTERNS FLYWAY_CHERRY_PICK FLYWAY_SKIP_EXECUTING_MIGRATIONS

for arg in "$@"; do
    case "$arg" in
        clean | undo)
            fail "'$arg' is not supported"
            ;;
        -locations=* | -cleanDisabled=* | -outOfOrder* | -ignoreMigrationPatterns=* | -cherryPick=* | -skipExecutingMigrations*)
            fail "'${arg%%=*}' is not supported: the scripts of the image are applied completely and in order"
            ;;
    esac
done

echo "[migrations] component: ${MIGRATIONS_COMPONENT}, history table: ${FLYWAY_TABLE}, flyway $*"

# shellcheck disable=SC2086
exec java -XX:+UseSerialGC -XX:TieredStopAtLevel=1 ${JAVA_ARGS:-} -cp "/flyway/lib/*" org.flywaydb.commandline.Main "$@"
