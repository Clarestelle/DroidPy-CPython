package org.droidpy.cpython.runtime

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PythonPackagePipArgumentsTest {
    @Test
    fun buildsInstallArgumentsWithoutShellInterpolation() {
        val arguments = PythonPackagePipArguments.buildInstallArguments(
            packageNames = listOf("httpx[socks]>=0.27"),
            upgrade = true,
            trustedHost = true,
            preferBinary = true
        )

        assertEquals(
            listOf(
                "install",
                "--no-cache-dir",
                "--prefer-binary",
                "--index-url",
                "https://pypi.org/simple",
                "--upgrade",
                "--trusted-host", "pypi.org",
                "--trusted-host", "files.pythonhosted.org",
                "httpx[socks]>=0.27"
            ),
            arguments
        )
    }

    @Test
    fun rejectsShellSyntaxInPackageRequirements() {
        assertThrows(IllegalArgumentException::class.java) {
            PythonPackagePipArguments.buildInstallArguments(
                listOf("httpx; rm -rf /"),
                upgrade = false,
                trustedHost = false
            )
        }
    }

    @Test
    fun rejectsInvalidAndProtectedUninstallTargets() {
        listOf("../pip", "pip", "Setuptools", "wheel").forEach { packageName ->
            assertThrows(IllegalArgumentException::class.java) {
                PythonPackagePipArguments.buildUninstallArguments(packageName)
            }
        }
    }

    @Test
    fun validatesAnEmptyStagingDirectorySeparateFromRuntimeOverlay() {
        val root = Files.createTempDirectory("droidpy-generic-pip-stage").toFile()
        try {
            val staging = File(root, "staging").apply { mkdirs() }
            val overlay = File(root, "overlay").apply { mkdirs() }
            assertEquals(
                staging.canonicalFile,
                PythonPackagePipArguments.validateStagingDirectory(staging, overlay)
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun rejectsStagingDirectoryThatOverlapsRuntimeOverlay() {
        val root = Files.createTempDirectory("droidpy-generic-pip-stage").toFile()
        try {
            val staging = File(root, "packages").apply { mkdirs() }
            val overlay = File(staging, "overlay").apply { mkdirs() }
            assertThrows(IllegalArgumentException::class.java) {
                PythonPackagePipArguments.validateStagingDirectory(staging, overlay)
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun rejectsNonEmptyStagingDirectory() {
        val root = Files.createTempDirectory("droidpy-generic-pip-stage").toFile()
        try {
            val staging = File(root, "staging").apply { mkdirs() }
            File(staging, "stale.py").writeText("stale = True")
            assertThrows(IllegalArgumentException::class.java) {
                PythonPackagePipArguments.validateStagingDirectory(staging, null)
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun rejectsSymbolicLinkStagingDirectory() {
        val root = Files.createTempDirectory("droidpy-generic-pip-stage").toFile()
        try {
            val target = File(root, "target").apply { mkdirs() }
            val link = File(root, "link")
            Files.createSymbolicLink(link.toPath(), target.toPath())
            assertThrows(IllegalArgumentException::class.java) {
                PythonPackagePipArguments.validateStagingDirectory(link, null)
            }
        } finally {
            root.deleteRecursively()
        }
    }
}
