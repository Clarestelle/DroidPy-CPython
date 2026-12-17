package org.droidpy.cpython.runtime

import java.io.File

/**
 * Execution boundary consumed by official-runtime package operations.
 *
 * Keeping pip and compatibility probes behind this interface avoids coupling package
 * management to a particular session implementation.
 */
interface PythonRuntimeExecutor {
    fun executeSource(
        source: String,
        workingDirectory: File,
        onOutput: (String) -> Unit
    ): Int

    fun executeModule(
        module: String,
        arguments: List<String>,
        workingDirectory: File,
        moduleSearchPaths: List<File> = emptyList(),
        bridgeUrl: String = "",
        bridgeToken: String = "",
        isCancelled: () -> Boolean = { false },
        onOutput: (String) -> Unit
    ): Int
}
