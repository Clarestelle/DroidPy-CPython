package org.droidpy.cpython.runtime

import java.util.concurrent.ExecutorService
import java.util.concurrent.TimeUnit

/**
 * Waits for accepted executor work to drain before running dependent cleanup.
 *
 * Interruption is remembered while waiting and restored only after cleanup. This prevents a
 * shutdown interrupt from skipping the drain or immediately interrupting the resource close
 * that must follow it.
 */
internal object ExecutorTerminationPolicy {
    fun runAfterTermination(
        executor: ExecutorService,
        afterTermination: () -> Unit
    ) {
        var interrupted = false
        try {
            while (true) {
                try {
                    if (executor.awaitTermination(Long.MAX_VALUE, TimeUnit.NANOSECONDS)) break
                } catch (_: InterruptedException) {
                    interrupted = true
                }
            }
            afterTermination()
        } finally {
            if (interrupted) Thread.currentThread().interrupt()
        }
    }
}
