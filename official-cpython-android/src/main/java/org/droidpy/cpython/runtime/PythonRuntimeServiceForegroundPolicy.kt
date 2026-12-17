package org.droidpy.cpython.runtime

/**
 * Keeps the isolated Python service in the foreground for the lifetime of its client binding.
 *
 * Starting is idempotent so reconnects do not issue duplicate foreground-service starts.
 * A failed start leaves the policy retryable; stopping is likewise idempotent.
 */
internal class PythonRuntimeServiceForegroundPolicy(
    private val start: () -> Unit,
    private val stop: () -> Unit
) {
    private var started = false

    @Synchronized
    fun startIfNeeded() {
        if (started) return
        start()
        started = true
    }

    @Synchronized
    fun stopIfStarted() {
        if (!started) return
        stop()
        started = false
    }
}
