package org.droidpy.next.runtime

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RunButtonStatePolicyTest {
    @Test fun pendingRequestImmediatelyShowsStop() {
        assertTrue(RunButtonStatePolicy.showsStop(false, true))
    }

    @Test fun runningScriptShowsStop() {
        assertTrue(RunButtonStatePolicy.showsStop(true, false))
    }

    @Test fun idleStateShowsRun() {
        assertFalse(RunButtonStatePolicy.showsStop(false, false))
    }
}
