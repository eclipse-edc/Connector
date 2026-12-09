# Docker Images

## Decision

Starting with version 1.0, EDC provides Docker images for its components:

- runtime images: `controlplane`, `identityhub` and `issuerservice`;
- migration images: `controlplane-migrations`, `identityhub-migrations` and `issuerservice-migrations`, as described
  in the [Database Migrations](../2026-12-07-database-migrations) decision record.

The images are built by the EDC project and published to the GitHub Container Registry (GHCR) with every snapshot
build and every release.
They move here from the [Platform Images](https://github.com/eclipse-cfm/platform-images) repository, where they are
built today.

Initially there is exactly one variant of every image, based on the
[Eclipse Temurin](https://hub.docker.com/_/eclipse-temurin) JRE on Alpine Linux
(`eclipse-temurin:<version>-jre-alpine`).
This follows the Eclipse Foundation's
[best practices for container images](https://gitlab.eclipse.org/eclipsefdn/emo-team/best-practices/-/merge_requests/1/diffs).
Other variants may be released later if they are requested.

## Rationale

EDC publishes Maven artifacts only. Everyone who wants to run it has to assemble a runtime and build an image first,
and downstream projects have each maintained their own, nearly identical, images. Official images give adopters
something they can run and test right away, and one place where base image and dependency updates are made.

The migration images contain the migration scripts of one component version. They belong to the release of that
component and are therefore built with it.

## Approach

- every component (control plane, IdentityHub and IssuerService) builds its own images: its runtime image and its
  migration image;
- they are built for `linux/amd64` and `linux/arm64` and published to GHCR (`ghcr.io/eclipse-edc/<image>`);
- the base image is pinned to an exact version and updated through Dependabot;
- the runtime images contain the all-in-one BOM of their component;
- all images run as a non-root user and do not depend on its user ID: they also run with an arbitrary user ID of the
  root group, as OpenShift assigns it;
- packages are not added to or upgraded in the base image, unless the image cannot work without them;
- every build scans the images for known vulnerabilities with an open source scanner, ideally one that needs no account
  or subscription (e.g. [Grype](https://github.com/anchore/grype)). The findings are reported to GitHub code scanning;
- an additional variant would get its own tag suffix (e.g. `1.0.0-<variant>`). The tags without a suffix remain the
  Alpine variant.

### Base image

The Eclipse Foundation has no binding rule for the base image of Java containers, but the guidance that exists points
the same way:

- the [best practices for container images](https://gitlab.eclipse.org/eclipsefdn/emo-team/best-practices/-/merge_requests/1/diffs)
of the Eclipse Management Organization recommend a trusted base image with published package scan results, such as
the Docker Official Images, and advise against modifying its packages. Their example is `eclipse-temurin` JRE on
Alpine;
- Eclipse Temurin is the Java runtime of the Eclipse Foundation (Eclipse Adoptium).
  [Its images](https://adoptium.net/installation/containers/) are Docker Official Images and come on Ubuntu, Alpine
  and Red Hat UBI. Adoptium recommends Ubuntu as the general default and Alpine for minimal image size. It offers no
  distroless image.

The JRE on Alpine is the smallest of the Temurin images and has the fewest packages, which means fewer
vulnerabilities to track.

### One variant

Every variant has to be built, scanned, tested and patched with every release. Which other variants adopters need (e.g.
Ubuntu or UBI for glibc or corporate policies, or distroless) is not known yet, so we start with one and add
others if substantial demand arises.

### Release scheme

- every snapshot build publishes the images with the tags `latest`, `<version>-snapshot` (e.g. `1.1.0-snapshot`) and
  `<sha>`, the hash of the commit they were built from. `latest` and `<version>-snapshot` move with every build, which
  GHCR allows, as its tags are mutable;
- a version release additionally tags the images with the release version in all its precisions, e.g. `1`, `1.0` and
  `1.0.0`. `1` and `1.0` move to the newest release of their line, `1.0.0` is never overwritten;
- the images are released once the modules of that version are published to Maven Central.

## Consequences

- the Database Migrations decision record states that the migration images are built by Platform Images. This record
  supersedes that statement;
- the Connector and IdentityHub release workflows build and publish images;
- Platform Images no longer has to build these images. Downstream projects reference the EDC images, or build their
  own from them.
