package org.droidpy.cpython.runtime

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.locks.ReentrantReadWriteLock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RuntimeControlTaskPolicyTest {
    @Test
    fun controlRunsOnExecutorThreadRatherThanSubmittingThread() {
        val executor = Executors.newSingleThreadExecutor { task ->
            Thread(task, "runtime-control-test")
        }
        val completed = CountDownLatch(1)
        val executionThread = AtomicReference<String?>()
        val failure = AtomicReference<Exception?>()

        try {
            RuntimeControlTaskPolicy.submit(
                executor = executor,
                lifecycleLock = ReentrantReadWriteLock(true),
                isAccepting = { true },
                task = {
                    executionThread.set(Thread.currentThread().name)
                    completed.countDown()
                },
                onFailure = { failure.set(it); completed.countDown() },
                onRejected = { throw AssertionError("Unexpected executor rejection", it) }
            )

            assertTrue("Control task did not complete", completed.await(2, TimeUnit.SECONDS))
            assertEquals(null, failure.get())
            assertEquals("runtime-control-test", executionThread.get())
            assertFalse(executionThread.get() == Thread.currentThread().name)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun closedGateRejectsControlWithoutRunningIt() {
        val executed = AtomicBoolean(false)
        val failure = AtomicReference<Exception?>()
        val rejected = AtomicReference<RejectedExecutionException?>()

        RuntimeControlTaskPolicy.submit(
            executor = Executor { it.run() },
            lifecycleLock = ReentrantReadWriteLock(true),
            isAccepting = { false },
            task = { executed.set(true) },
            onFailure = { failure.set(it) },
            onRejected = { rejected.set(it) }
        )

        assertFalse(executed.get())
        assertNotNull(failure.get())
        assertEquals("Python runtime is closing", failure.get()?.message)
        assertEquals(null, rejected.get())
    }

    @Test
    fun closeWriteLockWaitsForRunningControlToFinish() {
        val executor = Executors.newSingleThreadExecutor()
        val lifecycleLock = ReentrantReadWriteLock(true)
        val controlEntered = CountDownLatch(1)
        val releaseControl = CountDownLatch(1)
        val closeAcquired = CountDownLatch(1)
        val failure = AtomicReference<Exception?>()

        val closeThread = Thread {
            lifecycleLock.writeLock().lock()
            try {
                closeAcquired.countDown()
            } finally {
                lifecycleLock.writeLock().unlock()
            }
        }

        try {
            RuntimeControlTaskPolicy.submit(
                executor = executor,
                lifecycleLock = lifecycleLock,
                isAccepting = { true },
                task = {
                    controlEntered.countDown()
                    check(releaseControl.await(2, TimeUnit.SECONDS)) {
                        "Timed out waiting to release control task"
                    }
                },
                onFailure = { failure.set(it) },
                onRejected = { throw AssertionError("Unexpected executor rejection", it) }
            )

            assertTrue("Control task did not start", controlEntered.await(2, TimeUnit.SECONDS))
            closeThread.start()
            assertFalse(
                "Close acquired the write lock while a control still held the read lock",
                closeAcquired.await(100, TimeUnit.MILLISECONDS)
            )

            releaseControl.countDown()
            assertTrue("Close did not acquire the lock after control completed", closeAcquired.await(2, TimeUnit.SECONDS))
            assertEquals(null, failure.get())
        } finally {
            releaseControl.countDown()
            if (closeThread.isAlive) closeThread.join(2_000)
            executor.shutdownNow()
        }
    }

    @Test
    fun fullOrStoppedExecutorReportsRejectionWithoutRunningControl() {
        val rejection = RejectedExecutionException("control queue full")
        val executed = AtomicBoolean(false)
        val reported = AtomicReference<RejectedExecutionException?>()
        val failure = AtomicReference<Exception?>()

        RuntimeControlTaskPolicy.submit(
            executor = Executor { throw rejection },
            lifecycleLock = ReentrantReadWriteLock(true),
            isAccepting = { true },
            task = { executed.set(true) },
            onFailure = { failure.set(it) },
            onRejected = { reported.set(it) }
        )

        assertFalse(executed.get())
        assertSame(rejection, reported.get())
        assertEquals(null, failure.get())
    }
}
