/*
 *  Copyright (c) 2026 Think-it GmbH
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Think-it GmbH - initial API and implementation
 *
 */

package org.eclipse.edc.policy.cel.engine;

import dev.cel.common.CelFunctionDecl;
import dev.cel.common.CelOptions;
import dev.cel.compiler.CelCompilerLibrary;
import dev.cel.extensions.CelBindingsExtensions;
import dev.cel.extensions.CelExtensions;
import dev.cel.extensions.CelSetsExtensions;
import dev.cel.extensions.CelStringExtensions;
import dev.cel.runtime.CelRuntimeLibrary;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The cel-java extension libraries enabled in the policy expression environment, on top of the standard functions and
 * macros:
 * <ul>
 *     <li>{@code strings}: {@code split}, {@code join}, {@code trim}, {@code lowerAscii}, {@code replace}, ...</li>
 *     <li>{@code bindings}: the {@code cel.bind(name, init, expr)} macro</li>
 *     <li>{@code sets}: {@code sets.contains}, {@code sets.intersects} and {@code sets.equivalent}</li>
 * </ul>
 * The compiler and the runtime share the same {@link CelOptions}, which the runtime passes on to the {@code sets} library.
 * Heterogeneous numeric comparisons are enabled, since the planner runtime does not allow to disable them.
 */
public final class CelExtensionLibraries {

    public static final CelOptions OPTIONS = CelOptions.current().enableHeterogeneousNumericComparisons(true).build();

    private static final CelStringExtensions STRINGS = CelExtensions.strings();
    private static final CelBindingsExtensions BINDINGS = CelExtensions.bindings();
    private static final CelSetsExtensions SETS = CelExtensions.sets();

    private static final Set<String> FUNCTION_NAMES = Stream.of(STRINGS.functions(), BINDINGS.functions(), SETS.functions())
            .flatMap(Set::stream)
            .map(CelFunctionDecl::name)
            .collect(Collectors.toUnmodifiableSet());

    private CelExtensionLibraries() {
    }

    /**
     * The libraries to add to the compiler. {@code bindings} is a macro, so it only applies at compile time.
     */
    public static List<CelCompilerLibrary> compilerLibraries() {
        return List.of(STRINGS, BINDINGS, SETS);
    }

    /**
     * The libraries to add to the runtime.
     */
    public static List<CelRuntimeLibrary> runtimeLibraries() {
        return List.of(STRINGS, SETS);
    }

    /**
     * The names of the functions declared by the extension libraries, which custom functions cannot reuse.
     */
    public static Set<String> functionNames() {
        return FUNCTION_NAMES;
    }
}
