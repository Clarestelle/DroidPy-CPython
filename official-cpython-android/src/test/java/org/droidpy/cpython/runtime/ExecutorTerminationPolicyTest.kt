package org.droidpy.cpython.runtime

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExecutorTerminationPolicyTest {
    @Test
    fun interruptionDoesNotSkipDrainOrInterruptDependentCleanup() {
        val executor = Executors.newSingleThreadExecutor()
        val controlEntered = CountDownLatch(1)
        val releaseControl = CountDownLatch(1)
        val waiterStarted = CountDownLatch(1)
        val cleanupInvoked = CountDownLatch(1)
        val cleanupSawInterrupt = AtomicBoolean(false)
        val interruptRestoredAfterCleanup = AtomicBoolean(false)

        executor.execute {
            controlEntered.countDown()
            releaseControl.await()
        }
        assertTrue("Control task did not start", controlEntered.await(2, TimeUnit.SECONDS))
        executor.shutdown()

        val waiter = Thread {
            waiterStarted.countDown()
            ExecutorTerminationPolicy.runAfterTermination(executor) {
                cleanupSawInterrupt.set(Thread.currentThread().isInterrupted)
                cleanupInvoked.countDown()
            }
            interruptRestoredAfterCleanup.set(Thread.currentThread().isInterrupted)
        }

        try {
            waiter.start()
            assertTrue("Termination waiter did not start", waiterStarted.await(2, TimeUnit.SECONDS))
            waiter.interrupt()

            assertFalse(
                "Cleanup ran while an accepted control was still active",
                cleanupInvoked.await(100, TimeUnit.MILLISECONDS)
            )

            releaseControl.countDown()
            assertTrue("Cleanup did not run after the control drained", cleanupInvoked.await(2, TimeUnit.SECONDS))
            waiter.join(2_000)

            assertFalse("Cleanup inherited the waiter's interrupt flag", cleanupSawInterrupt.get())
            assertTrue("Interrupt status was not restored after cleanup", interruptRestoredAfterCleanup.get())
            assertFalse("Termination waiter did not finish", waiter.isAlive)
        } finally {
            releaseControl.countDown()
            executor.shutdownNow()
            if (waiter.isAlive) {
                waiter.interrupt()
                waiter.join(2_000)
            }
        }
    }
}
