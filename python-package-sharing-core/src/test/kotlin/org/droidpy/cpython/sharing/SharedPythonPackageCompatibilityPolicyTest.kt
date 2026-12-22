package org.droidpy.cpython.sharing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedPythonPackageCompatibilityPolicyTest {
    private val python314 = SharedPythonPackageCompatibilityPolicy.RuntimeTarget(
        environmentId = "official-jni:3.14:arm64-v8a:android",
        pythonVersion = "3.14.11",
        abi = "arm64-v8a",
        androidApi = 29,
        soabi = "cpython-314-aarch64-linux-android"
    )
    private val python315 = SharedPythonPackageCompatibilityPolicy.RuntimeTarget(
        environmentId = "official-jni:3.15:arm64-v8a:android",
        pythonVersion = "3.15.3",
        abi = "arm64-v8a",
        androidApi = 29,
        soabi = "cpython-315-aarch64-linux-android"
    )

    @Test
    fun universalPurePythonWheelIsSharedBy314And315() {
        val decision = SharedPythonPackageCompatibilityPolicy.evaluate(
            wheel = wheel(),
            runtimes = setOf(python314, python315),
            satisfiesRequiresPython = { specifier, version ->
                specifier == ">=3.9" && version in setOf("3.14.11", "3.15.3")
            }
        )

        assertTrue(decision.isShared)
        assertEquals("sample-package", decision.normalizedDistribution)
        assertEquals("1.2.3", decision.version)
        assertNotNull(decision.compatibilityKey)
        assertEquals(64, decision.compatibilityKey!!.length)
        assertNull(decision.reason)
    }

    @Test
    fun nativeWheelRemainsRuntimeSpecific() {
        val decision = SharedPythonPackageCompatibilityPolicy.evaluate(
            wheel = wheel(abiTag = "cp314", platformTag = "android_29_arm64_v8a"),
            runtimes = setOf(python314, python315),
            satisfiesRequiresPython = { _, _ -> true }
        )

        assertFalse(decision.isShared)
        assertEquals(SharedPythonPackageCompatibilityPolicy.Placement.RUNTIME_SPECIFIC, decision.placement)
        assertTrue(decision.reason!!.contains("ABI or platform"))
    }

    @Test
    fun nativeInstalledFilePreventsSharingEvenWhenWheelTagsClaimUniversal() {
        val decision = SharedPythonPackageCompatibilityPolicy.evaluate(
            wheel = wheel(installedFilePaths = listOf("sample.py", "sample/_native.so")),
            runtimes = setOf(python314, python315),
            satisfiesRequiresPython = { _, _ -> true }
        )

        assertFalse(decision.isShared)
        assertTrue(decision.reason!!.contains("native or runtime-specific"))
    }

    @Test
    fun pthAndConsoleScriptsPreventSharing() {
        val pthDecision = SharedPythonPackageCompatibilityPolicy.evaluate(
            wheel = wheel(installedFilePaths = listOf("sample.py", "sample.pth")),
            runtimes = setOf(python314, python315),
            satisfiesRequiresPython = { _, _ -> true }
        )
        val scriptDecision = SharedPythonPackageCompatibilityPolicy.evaluate(
            wheel = wheel(installedFilePaths = listOf("sample.py", "bin/sample-tool")),
            runtimes = setOf(python314, python315),
            satisfiesRequiresPython = { _, _ -> true }
        )

        assertFalse(pthDecision.isShared)
        assertFalse(scriptDecision.isShared)
    }

    @Test
    fun requiresPythonMustAcceptBothRuntimeVersions() {
        val decision = SharedPythonPackageCompatibilityPolicy.evaluate(
            wheel = wheel(requiresPython = ">=3.15"),
            runtimes = setOf(python314, python315),
            satisfiesRequiresPython = { specifier, version ->
                specifier == ">=3.15" && version == "3.15.3"
            }
        )

        assertFalse(decision.isShared)
        assertTrue(decision.reason!!.contains("every active runtime"))
    }

    @Test
    fun failedRequiresPythonEvaluationFailsClosed() {
        val decision = SharedPythonPackageCompatibilityPolicy.evaluate(
            wheel = wheel(requiresPython = ">=3.9"),
            runtimes = setOf(python314, python315),
            satisfiesRequiresPython = { _, _ -> error("PEP 440 evaluator unavailable") }
        )

        assertFalse(decision.isShared)
    }

    @Test
    fun oneRuntimeCannotClaimCrossRuntimeSharedPackage() {
        val decision = SharedPythonPackageCompatibilityPolicy.evaluate(
            wheel = wheel(),
            runtimes = setOf(python314),
            satisfiesRequiresPython = { _, _ -> true }
        )

        assertFalse(decision.isShared)
    }

    @Test
    fun unsafePathsAndUnverifiedRecordAreRejected() {
        val pathDecision = SharedPythonPackageCompatibilityPolicy.evaluate(
            wheel = wheel(installedFilePaths = listOf("sample.py", "../outside.py")),
            runtimes = setOf(python314, python315),
            satisfiesRequiresPython = { _, _ -> true }
        )
        val recordDecision = SharedPythonPackageCompatibilityPolicy.evaluate(
            wheel = wheel(recordHashesVerified = false),
            runtimes = setOf(python314, python315),
            satisfiesRequiresPython = { _, _ -> true }
        )

        assertFalse(pathDecision.isShared)
        assertFalse(recordDecision.isShared)
    }

    private fun wheel(
        abiTag: String = "none",
        platformTag: String = "any",
        requiresPython: String? = ">=3.9",
        installedFilePaths: List<String> = listOf(
            "sample_package/__init__.py",
            "sample-package-1.2.3.dist-info/METADATA",
            "sample-package-1.2.3.dist-info/RECORD"
        ),
        recordHashesVerified: Boolean = true
    ) = SharedPythonPackageCompatibilityPolicy.WheelMetadata(
        distribution = "Sample_Package",
        version = "1.2.3",
        pythonTags = setOf("py3"),
        abiTag = abiTag,
        platformTag = platformTag,
        rootIsPurelib = true,
        requiresPython = requiresPython,
        installedFilePaths = installedFilePaths,
        recordHashesVerified = recordHashesVerified
    )
}
