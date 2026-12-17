package org.droidpy.cpython.runtime

import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.locks.ReentrantReadWriteLock

/**
 * Dispatches runtime controls away from the service looper while coordinating them with close.
 *
 * A control holds the lifecycle read lock for its complete operation. Closing takes the write
 * lock, so the runtime host cannot be closed while an accepted control is still using its session.
 */
internal object RuntimeControlTaskPolicy {
    fun submit(
        executor: Executor,
        lifecycleLock: ReentrantReadWriteLock,
        isAccepting: () -> Boolean,
        task: () -> Unit,
        onFailure: (Exception) -> Unit,
        onRejected: (RejectedExecutionException) -> Unit
    ) {
        try {
            executor.execute {
                lifecycleLock.readLock().lock()
                try {
                    check(isAccepting()) { "Python runtime is closing" }
                    task()
                } catch (error: Exception) {
                    onFailure(error)
                } finally {
                    lifecycleLock.readLock().unlock()
                }
            }
        } catch (error: RejectedExecutionException) {
            onRejected(error)
        }
    }
}
