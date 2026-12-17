package org.droidpy.cpython.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

class PythonRuntimeServiceClosePolicyTest {
    @Test
    fun successfulRemoteCloseRunsLocalCleanupAfterward() {
        val events = mutableListOf<String>()

        PythonRuntimeServiceClosePolicy.close(
            remoteClose = { events += "remote-close" },
            cleanup = { events += "cleanup" }
        )

        assertEquals(listOf("remote-close", "cleanup"), events)
    }

    @Test
    fun failedRemoteCloseStillRunsLocalCleanupAndPreservesCause() {
        val events = mutableListOf<String>()
        val remoteFailure = IllegalStateException("remote close timed out")

        val thrown = assertThrows(IllegalStateException::class.java) {
            PythonRuntimeServiceClosePolicy.close(
                remoteClose = {
                    events += "remote-close"
                    throw remoteFailure
                },
                cleanup = { events += "cleanup" }
            )
        }

        assertEquals(listOf("remote-close", "cleanup"), events)
        assertEquals("Unable to close the Python service session cleanly", thrown.message)
        assertSame(remoteFailure, thrown.cause)
    }

    @Test
    fun cleanupRunsWhenRemoteCloseFailsWithRuntimeException() {
        var cleanupCalled = false

        assertThrows(IllegalStateException::class.java) {
            PythonRuntimeServiceClosePolicy.close(
                remoteClose = { throw RuntimeException("binder unavailable") },
                cleanup = { cleanupCalled = true }
            )
        }

        assertEquals(true, cleanupCalled)
    }
}
