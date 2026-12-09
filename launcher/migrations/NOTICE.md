# Notice for the Docker image `controlplane-migrations`

Image: [ghcr.io/eclipse-edc/controlplane-migrations](https://github.com/eclipse-edc/Connector/pkgs/container/controlplane-migrations)

This image contains the SQL migration scripts of the control plane of the Eclipse Dataspace Components (EDC) Connector,
and Flyway to apply them to a PostgreSQL database.

## Eclipse Dataspace Components

- Project home: https://projects.eclipse.org/projects/technology.edc
- Source code: https://github.com/eclipse-edc/Connector
- Migration scripts: https://github.com/eclipse-edc/Connector/tree/main/migrations
- Dockerfile: https://github.com/eclipse-edc/Connector/blob/main/launcher/migrations/Dockerfile
- Project license: [Apache License, Version 2.0](https://github.com/eclipse-edc/Connector/blob/main/LICENSE). A copy is
  part of this image (`/LICENSE`). This is the license of the project, not the license of the image

### Trademarks

Eclipse Dataspace Connector and the Eclipse Dataspace Connector logo are trademarks of the Eclipse Foundation.
Eclipse and the Eclipse Logo are registered trademarks of the Eclipse Foundation.

### Copyright

All content is the property of the respective authors or their employers. For more information regarding authorship of
content, please consult the listed source code repository logs.

### Declared Project Licenses

This program and the accompanying materials are made available under the terms of the Apache License, Version 2.0 which
is available at https://www.apache.org/licenses/LICENSE-2.0.

SPDX-License-Identifier: Apache-2.0

## Third-party Content

The image contains the following third-party content, taken from the official
[Flyway image](https://hub.docker.com/r/flyway/flyway); the exact tag is in the Dockerfile. The license of Flyway and
the licenses of its third-party content are part of this image (`/flyway/licenses`).

| Content                                                              | License      | Source                               |
|----------------------------------------------------------------------|--------------|--------------------------------------|
| Flyway, open source edition (command line, core, PostgreSQL support) | Apache-2.0   | https://github.com/flyway/flyway     |
| PostgreSQL JDBC Driver                                               | BSD-2-Clause | https://github.com/pgjdbc/pgjdbc     |
| Jackson (core, databind, annotations, TOML data format)              | Apache-2.0   | https://github.com/FasterXML/jackson |

## Base Image

- [eclipse-temurin](https://hub.docker.com/_/eclipse-temurin), JRE on Alpine Linux; the exact tag is in the Dockerfile
- Eclipse Temurin project: https://projects.eclipse.org/projects/adoptium.temurin
- Dockerfiles of the Eclipse Temurin images: https://github.com/adoptium/containers
- Additional information about the Eclipse Temurin images, such as their packages and licenses:
  https://github.com/docker-library/repo-info/tree/master/repos/eclipse-temurin

## Cryptography

Content may contain encryption software. The country in which you are currently may have restrictions on the import,
possession, and use, and/or re-export to another country, of encryption software. BEFORE using any encryption software,
please check the country's laws, regulations and policies concerning the import, possession, or use, and re-export of
encryption software, to see if this is permitted.

## General Notice

As with all Docker images, these likely also contain other software which may be under other licenses (such as Bash,
etc. from the base distribution, along with any direct or indirect dependencies of the primary software being
contained).

As for any pre-built image usage, it is the image user's responsibility to ensure that any use of this image complies
with any relevant licenses for all software contained within.
