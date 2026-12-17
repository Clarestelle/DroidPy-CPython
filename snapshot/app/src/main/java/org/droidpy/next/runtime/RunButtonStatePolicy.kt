package org.droidpy.next.runtime

/**
 * A queued Run request is already an accepted user action, so the toolbar
 * should switch to Stop before asynchronous persistence and health checks.
 */
object RunButtonStatePolicy {
    fun showsStop(isRunning: Boolean, isRequestPending: Boolean): Boolean =
        isRunning || isRequestPending
}
