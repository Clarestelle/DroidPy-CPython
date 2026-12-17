package org.droidpy.cpython.runtime

/**
 * Prevents a queued initialization from reopening controls after a later close request.
 *
 * Lifecycle requests are issued on the service looper, while initialization completes on the
 * runtime executor. The token makes completion conditional on still being the newest request.
 */
internal class RuntimeControlAvailabilityGate {
    private var generation: Long = 0
    private var accepting: Boolean = false

    @Synchronized
    fun beginInitialization(): Long {
        generation += 1
        accepting = false
        return generation
    }

    @Synchronized
    fun completeInitialization(token: Long): Boolean {
        if (token != generation) return false
        accepting = true
        return true
    }

    @Synchronized
    fun beginClose() {
        generation += 1
        accepting = false
    }

    @Synchronized
    fun isAccepting(): Boolean = accepting
}
