package org.droidpy.cpython.android

import android.content.Context
import java.io.Closeable
import java.io.File
import java.nio.file.Files
import org.droidpy.next.runtime.OfficialPythonPackageEnvironment
import org.droidpy.next.runtime.OfficialPythonPackageManager
import org.droidpy.next.runtime.PythonRuntimeSession

/**
 * App-facing entry point for the isolated Official ARM64 CPython runtime.
 *
 * The host app owns only this adapter and the returned session/package manager. Binder,
 * Messenger, the foreground service and JNI remain implementation details of this module.
 * Packages are installed into one runtime-specific directory; no Termux or shared-runtime
 * package paths are accepted by this API.
 */
class OfficialPythonHostAdapter(
    context: Context,
    runtimePrefix: File,
    expectedMinorVersion: String,
    workingDirectory: File,
    packageDirectory: File
) : Closeable {
    data class InitializationResult(
        val runtimeVersion: String,
        val pipVersion: String,
        val purelib: File,
        val pipBootstrapped: Boolean
    )

    private val appContext = context.applicationContext
    private val privateRoot = appContext.filesDir.canonicalFile

    private val runtimePrefix = requirePrivateDirectory(
        candidate = runtimePrefix,
        label = "runtime prefix",
        createIfMissing = false
    )
    private val workingDirectory = requirePrivateDirectory(
        candidate = workingDirectory,
        label = "working directory",
        createIfMissing = true
    )
    private val packageDirectory = requirePrivateDirectory(
        candidate = packageDirectory,
        label = "package directory",
        createIfMissing = true
    )

    val session: PythonRuntimeSession
    val packageManager: OfficialPythonPackageManager

    init {
        require(expectedMinorVersion == "3.14" || expectedMinorVersion == "3.15") {
            "Unsupported official CPython minor version"
        }
        val runtimePath = this.runtimePrefix.toPath()
        val packagePath = this.packageDirectory.toPath()
        require(!runtimePath.startsWith(packagePath) && !packagePath.startsWith(runtimePath)) {
            "Official CPython packages must use a separate runtime-specific package directory"
        }

        session = PythonRuntimeServiceClient(
            context = appContext,
            runtimePrefix = this.runtimePrefix,
            expectedMinorVersion = expectedMinorVersion
        )
        packageManager = OfficialPythonPackageManager(
            session = session,
            workingDirectory = this.workingDirectory,
            targetDirectory = this.packageDirectory
        )
    }

    /**
     * Connects to the isolated Python service, initializes the selected runtime,
     * and bootstraps pip when it is not already available.
     */
    fun initialize(): InitializationResult {
        val runtimeVersion = session.initialize()
        val pip = OfficialPythonPackageEnvironment(privateRoot).ensurePip(
            runtimePrefix = runtimePrefix,
            session = session,
            workingDirectory = workingDirectory
        )
        return InitializationResult(
            runtimeVersion = runtimeVersion,
            pipVersion = pip.pipVersion,
            purelib = pip.purelib,
            pipBootstrapped = pip.bootstrapped
        )
    }

    override fun close() {
        session.close()
    }

    private fun requirePrivateDirectory(
        candidate: File,
        label: String,
        createIfMissing: Boolean
    ): File {
        require(!Files.isSymbolicLink(candidate.toPath())) {
            "Official CPython $label cannot be a symbolic link"
        }
        if (createIfMissing && !candidate.exists()) {
            require(candidate.mkdirs()) {
                "Cannot create Official CPython $label"
            }
        }
        val canonical = candidate.canonicalFile
        require(canonical != privateRoot && canonical.toPath().startsWith(privateRoot.toPath())) {
            "Official CPython $label must remain inside app-private storage"
        }
        require(canonical.isDirectory) {
            "Official CPython $label is unavailable"
        }
        return canonical
    }
}
