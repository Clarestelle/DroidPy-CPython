package org.droidpy.cpython.runtime

import org.junit.Assert.assertEquals
import org.junit.Test

class PythonRuntimeServiceForegroundPolicyTest {
    @Test
    fun startsOnlyOnceUntilStopped() {
        val events = mutableListOf<String>()
        val policy = PythonRuntimeServiceForegroundPolicy(
            start = { events += "start" },
            stop = { events += "stop" }
        )

        policy.startIfNeeded()
        policy.startIfNeeded()
        policy.stopIfStarted()
        policy.stopIfStarted()
        policy.startIfNeeded()

        assertEquals(listOf("start", "stop", "start"), events)
    }

    @Test
    fun failedStartCanBeRetried() {
        var attempts = 0
        val policy = PythonRuntimeServiceForegroundPolicy(
            start = {
                attempts += 1
                if (attempts == 1) error("foreground start denied")
            },
            stop = {}
        )

        runCatching { policy.startIfNeeded() }
        policy.startIfNeeded()

        assertEquals(2, attempts)
    }

    @Test
    fun stopBeforeStartDoesNothing() {
        val events = mutableListOf<String>()
        val policy = PythonRuntimeServiceForegroundPolicy(
            start = { events += "start" },
            stop = { events += "stop" }
        )

        policy.stopIfStarted()

        assertEquals(emptyList<String>(), events)
    }
}
