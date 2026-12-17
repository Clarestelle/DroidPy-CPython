package org.droidpy.cpython.runtime

import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException

/** Keeps service-shutdown rejection handling consistent for lifecycle requests. */
internal object RuntimeTaskSubmissionPolicy {
    fun submit(
        executor: Executor,
        task: () -> Unit,
        onRejected: (RejectedExecutionException) -> Unit
    ) {
        try {
            executor.execute { task() }
        } catch (error: RejectedExecutionException) {
            onRejected(error)
        }
    }
}
