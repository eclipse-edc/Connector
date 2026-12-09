# Notice for the Docker image `controlplane`

Image: [ghcr.io/eclipse-edc/controlplane](https://github.com/eclipse-edc/Connector/pkgs/container/controlplane)

This image contains the control plane runtime of the Eclipse Dataspace Components (EDC) Connector and the OpenTelemetry
Java agent.

## Eclipse Dataspace Components

- Project home: https://projects.eclipse.org/projects/technology.edc
- Source code: https://github.com/eclipse-edc/Connector
- Dockerfile: https://github.com/eclipse-edc/Connector/blob/main/launcher/controlplane/Dockerfile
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

The runtime contains third-party libraries. They are listed with their licenses in the
[DEPENDENCIES](https://eclipse-edc.github.io/Connector/DEPENDENCIES) file of the project, which is produced with the
[Eclipse Dash License Tool](https://github.com/eclipse-dash/dash-licenses). The image of a release contains the
DEPENDENCIES file of that release (`/DEPENDENCIES`).

The image also contains the [OpenTelemetry Java agent](https://github.com/open-telemetry/opentelemetry-java-instrumentation)
(`/app/opentelemetry-javaagent.jar`), which is licensed under the Apache License, Version 2.0, and bundles third-party
libraries of its own. Their licenses are part of the agent (`META-INF/licenses` in the JAR).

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
