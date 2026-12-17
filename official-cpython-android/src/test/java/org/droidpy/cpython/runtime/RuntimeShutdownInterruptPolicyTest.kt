package org.droidpy.cpython.runtime

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.locks.ReentrantReadWriteLock

class RuntimeShutdownInterruptPolicyTest {
    @Test
    fun interruptRunsOffCallerThread() {
        val executor = Executors.newSingleThreadExecutor()
        val caller = Thread.currentThread()
        val completed = CountDownLatch(1)
        val ranOffCaller = AtomicBoolean(false)
        try {
            RuntimeShutdownInterruptPolicy.submit(
                executor = executor,
                lifecycleLock = ReentrantReadWriteLock(true),
                interrupt = {
                    ranOffCaller.set(Thread.currentThread() !== caller)
                    completed.countDown()
                },
                onRejected = { throw AssertionError("Unexpected rejection", it) }
            )
            assertTrue(completed.await(2, TimeUnit.SECONDS))
            assertTrue(ranOffCaller.get())
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun interruptHoldsLifecycleReadLockUntilItCompletes() {
        val executor = Executors.newSingleThreadExecutor()
        val lock = ReentrantReadWriteLock(true)
        val interruptEntered = CountDownLatch(1)
        val releaseInterrupt = CountDownLatch(1)
        val writerAcquired = CountDownLatch(1)
        val writer = Thread {
            lock.writeLock().lock()
            try {
                writerAcquired.countDown()
            } finally {
                lock.writeLock().unlock()
            }
        }
        try {
            RuntimeShutdownInterruptPolicy.submit(
                executor = executor,
                lifecycleLock = lock,
                interrupt = {
                    interruptEntered.countDown()
                    check(releaseInterrupt.await(2, TimeUnit.SECONDS))
                },
                onRejected = { throw AssertionError("Unexpected rejection", it) }
            )
            assertTrue(interruptEntered.await(2, TimeUnit.SECONDS))
            writer.start()
            assertFalse("Host close must wait for the shutdown interrupt", writerAcquired.await(100, TimeUnit.MILLISECONDS))
            releaseInterrupt.countDown()
            assertTrue(writerAcquired.await(2, TimeUnit.SECONDS))
            writer.join(2_000)
            assertFalse(writer.isAlive)
        } finally {
            releaseInterrupt.countDown()
            executor.shutdownNow()
            if (writer.isAlive) {
                writer.interrupt()
                writer.join(2_000)
            }
        }
    }

    @Test
    fun rejectedSubmissionIsReported() {
        val executor = Executors.newSingleThreadExecutor()
        executor.shutdown()
        var rejected = false
        RuntimeShutdownInterruptPolicy.submit(
            executor = executor,
            lifecycleLock = ReentrantReadWriteLock(true),
            interrupt = { throw AssertionError("Rejected task must not run") },
            onRejected = { rejected = true }
        )
        assertTrue(rejected)
    }
}
