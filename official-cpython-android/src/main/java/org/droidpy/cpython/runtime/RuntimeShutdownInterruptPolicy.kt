package org.droidpy.cpython.runtime

import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.locks.ReentrantReadWriteLock

/**
 * Dispatches the final interpreter interrupt independently of the runtime execution queue.
 *
 * Shutdown can begin while the runtime executor is occupied by a long-running script. This
 * task must therefore have its own executor, but still hold the lifecycle read lock so host
 * cleanup cannot race the interrupt operation.
 */
internal object RuntimeShutdownInterruptPolicy {
    fun submit(
        executor: Executor,
        lifecycleLock: ReentrantReadWriteLock,
        interrupt: () -> Unit,
        onRejected: (RejectedExecutionException) -> Unit
    ) {
        try {
            executor.execute {
                lifecycleLock.readLock().lock()
                try {
                    interrupt()
                } finally {
                    lifecycleLock.readLock().unlock()
                }
            }
        } catch (error: RejectedExecutionException) {
            onRejected(error)
        }
    }
}
