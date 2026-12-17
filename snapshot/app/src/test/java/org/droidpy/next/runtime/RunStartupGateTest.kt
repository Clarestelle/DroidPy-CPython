package org.droidpy.next.runtime

import org.junit.Assert.assertEquals
import org.junit.Test

class RunStartupGateTest {
    @Test
    fun waitsWhenRuntimeAndWorkspaceAreStillStarting() {
        assertEquals(
            RunStartupDecision.WAIT,
            evaluateRunStartup(false, false, false, false)
        )
    }

    @Test
    fun waitsForWorkspaceAfterRuntimeIsReady() {
        assertEquals(
            RunStartupDecision.WAIT,
            evaluateRunStartup(true, true, false, false)
        )
    }

    @Test
    fun startsOnlyAfterBothRuntimeAndWorkspaceAreReady() {
        assertEquals(
            RunStartupDecision.START,
            evaluateRunStartup(true, true, true, true)
        )
    }

    @Test
    fun failsWhenRuntimeStartupHasCompletedWithoutReadiness() {
        assertEquals(
            RunStartupDecision.RUNTIME_FAILED,
            evaluateRunStartup(false, true, true, true)
        )
    }

    @Test
    fun failsWhenWorkspaceLoadHasCompletedWithoutAWorkspace() {
        assertEquals(
            RunStartupDecision.WORKSPACE_FAILED,
            evaluateRunStartup(true, true, false, true)
        )
    }
}
