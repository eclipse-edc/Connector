/*
 *  Copyright (c) 2026 Metaform Systems, Inc.
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Metaform Systems, Inc. - initial API and implementation
 *
 */

plugins {
    `java-library`
    id("application")
    alias(libs.plugins.shadow)
}

configurations.all {
    // jnats drags in the BouncyCastle LTS provider (bcprov-lts8on), which ships glibc-linked JNI natives that crash on
    // the musl-based Alpine image (UnsatisfiedLinkError in org.bouncycastle.crypto.NativeLoader), and duplicates the
    // org.bouncycastle.* classes of bcprov-jdk18on, which the runtime has anyway. The NKey code of jnats works with
    // plain bcprov-jdk18on.
    exclude(group = "org.bouncycastle", module = "bcprov-lts8on")
}

dependencies {
    // the virtual control plane with all major features. Which of them are loaded is selected through the
    // "edc.feature.*" configuration, see the README
    runtimeOnly(project(":dist:bom:controlplane-all-in-one"))
}

application {
    mainClass.set("org.eclipse.edc.boot.system.runtime.BaseRuntime")
}

tasks.shadowJar {
    mergeServiceFiles()
    archiveFileName.set("controlplane.jar")
    duplicatesStrategy = DuplicatesStrategy.INCLUDE
}

edcBuild {
    publish.set(false)
}
