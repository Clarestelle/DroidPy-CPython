package org.droidpy.cpython.runtime

import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RuntimeTaskSubmissionPolicyTest {
    @Test
    fun acceptedTaskIsExecuted() {
        var executed = false
        var rejected = false

        RuntimeTaskSubmissionPolicy.submit(
            executor = Executor { command -> command.run() },
            task = { executed = true },
            onRejected = { rejected = true }
        )

        assertTrue(executed)
        assertFalse(rejected)
    }

    @Test
    fun rejectedTaskReportsShutdownWithoutRunningTask() {
        val rejection = RejectedExecutionException("executor stopped")
        var executed = false
        var reported: RejectedExecutionException? = null

        RuntimeTaskSubmissionPolicy.submit(
            executor = Executor { throw rejection },
            task = { executed = true },
            onRejected = { reported = it }
        )

        assertFalse(executed)
        assertSame(rejection, reported)
    }

    @Test
    fun rejectionCallbackIsInvokedExactlyOnce() {
        var callbackCount = 0

        RuntimeTaskSubmissionPolicy.submit(
            executor = Executor { throw RejectedExecutionException() },
            task = {},
            onRejected = { callbackCount++ }
        )

        assertEquals(1, callbackCount)
    }
}
