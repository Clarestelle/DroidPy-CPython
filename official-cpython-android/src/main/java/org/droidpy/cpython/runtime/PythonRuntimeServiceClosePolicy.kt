package org.droidpy.cpython.runtime

/**
 * Keeps local IPC cleanup unconditional while preserving a remote close failure for the caller.
 */
internal object PythonRuntimeServiceClosePolicy {
    fun close(remoteClose: () -> Unit, cleanup: () -> Unit) {
        var closeFailure: Exception? = null
        try {
            remoteClose()
        } catch (error: Exception) {
            closeFailure = error
        } finally {
            cleanup()
        }

        closeFailure?.let {
            throw IllegalStateException("Unable to close the Python service session cleanly", it)
        }
    }
}
