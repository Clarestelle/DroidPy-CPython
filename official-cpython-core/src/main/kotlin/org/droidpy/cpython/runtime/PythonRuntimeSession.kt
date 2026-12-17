package org.droidpy.cpython.runtime

import java.io.Closeable
import java.io.File
import org.json.JSONObject

/**
 * Lifecycle and execution contract for one official CPython runtime session.
 *
 * Package operations and runtime execution share this boundary without depending on a
 * particular Android Activity, service, IPC protocol or user interface.
 */
interface PythonRuntimeSession : PythonRuntimeExecutor, Closeable {
    val isInputReady: Boolean

    fun initialize(): String

    fun execute(
        script: File,
        workingDirectory: File,
        arguments: List<String> = emptyList(),
        bridgeUrl: String = "",
        bridgeToken: String = "",
        isCancelled: () -> Boolean = { false },
        onOutput: (String) -> Unit,
        onDiagnostic: (JSONObject) -> Unit = {},
        scriptSearchPaths: List<File> = emptyList()
    ): Int

    fun writeInput(data: String)

    fun setPaused(paused: Boolean): Boolean

    fun interrupt(closeInput: Boolean = false): Boolean
}
