package org.droidpy.cpython.runtime

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RuntimeControlAvailabilityGateTest {
    @Test
    fun initializationCompletionOpensControlsForCurrentRequest() {
        val gate = RuntimeControlAvailabilityGate()

        val token = gate.beginInitialization()

        assertFalse(gate.isAccepting())
        assertTrue(gate.completeInitialization(token))
        assertTrue(gate.isAccepting())
    }

    @Test
    fun closeInvalidatesAnEarlierQueuedInitializationCompletion() {
        val gate = RuntimeControlAvailabilityGate()
        val initializationToken = gate.beginInitialization()

        gate.beginClose()

        assertFalse(gate.completeInitialization(initializationToken))
        assertFalse(gate.isAccepting())
    }

    @Test
    fun newerInitializationCanReopenControlsAfterClose() {
        val gate = RuntimeControlAvailabilityGate()
        val oldToken = gate.beginInitialization()
        gate.beginClose()
        val newToken = gate.beginInitialization()

        assertFalse(gate.completeInitialization(oldToken))
        assertTrue(gate.completeInitialization(newToken))
        assertTrue(gate.isAccepting())
    }

    @Test
    fun repeatedCloseRequestsKeepControlsClosed() {
        val gate = RuntimeControlAvailabilityGate()
        val token = gate.beginInitialization()
        assertTrue(gate.completeInitialization(token))

        gate.beginClose()
        gate.beginClose()

        assertFalse(gate.isAccepting())
        assertFalse(gate.completeInitialization(token))
    }
}
