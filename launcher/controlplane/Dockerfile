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

# The control plane runtime: the shadow JAR of this module (./gradlew :launcher:controlplane:shadowJar), which contains
# the all-in-one BOM of the virtual control plane. The build context is the root of the repository:
#
#   docker buildx build -f launcher/controlplane/Dockerfile .
#
# There is no RUN instruction, so an image for another platform is built without emulation.
FROM eclipse-temurin:27.0.1.1_4-jre-alpine

WORKDIR /app

# The legal documentation of the image. DEPENDENCIES, the report about the third-party content, only exists in the
# source tree of a release, which is why it is copied with a pattern.
COPY LICENSE DEPENDENCIE[S] launcher/controlplane/NOTICE.md /

# owned by root and readable by everyone: the runtime does not write to the image
COPY launcher/controlplane/build/libs/controlplane.jar /app/controlplane.jar

# the default port of the web server, more ports are opened through the "web.http.<context>.port" configuration
EXPOSE 8181

# busybox wget is part of the base image, no package is added for the health check
HEALTHCHECK --interval=10s --timeout=5s --start-period=30s --retries=5 \
    CMD wget -q -O /dev/null "http://localhost:${WEB_HTTP_PORT:-8181}${WEB_HTTP_PATH:-/api}/check/health" || exit 1

# an unprivileged user. The image does not depend on its ID: it also runs with an arbitrary user ID of the root group,
# as OpenShift assigns it
USER 10001:0

# JVM options, such as memory settings or a Java agent, are passed with JAVA_TOOL_OPTIONS. The exec form makes the JVM
# the process 1 of the container, so that it receives SIGTERM and shuts down gracefully
ENTRYPOINT ["java", "-jar", "/app/controlplane.jar"]
