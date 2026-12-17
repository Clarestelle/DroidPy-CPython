package org.droidpy.cpython.android

import android.content.Context
import java.io.Closeable
import java.io.File
import java.nio.file.Files
import org.json.JSONObject
import org.droidpy.cpython.runtime.OfficialPythonPackageEnvironment
import org.droidpy.cpython.runtime.OfficialPythonPackageManager
import org.droidpy.cpython.runtime.PythonRuntimeServiceClient
import org.droidpy.cpython.runtime.PythonRuntimeSession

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

    private val runtimePrefix = resolvePrivateDirectory(runtimePrefix, "runtime prefix")
    private val workingDirectory = resolvePrivateDirectory(
        workingDirectory,
        "working directory",
        allowPrivateRoot = true
    )
    private val packageDirectory = resolvePrivateDirectory(packageDirectory, "package directory")

    private val session: PythonRuntimeSession
    private val packageManager: OfficialPythonPackageManager

    data class InstalledPackage(val name: String, val version: String)
    data class OutdatedPackage(val name: String, val currentVersion: String, val latestVersion: String)

    init {
        require(expectedMinorVersion == "3.14" || expectedMinorVersion == "3.15") {
            "Unsupported official CPython minor version"
        }
        require(runtimePrefix.isDirectory) {
            "Official CPython runtime prefix is unavailable"
        }

        val runtimePath = this.runtimePrefix.toPath()
        val packagePath = this.packageDirectory.toPath()
        require(!runtimePath.startsWith(packagePath) && !packagePath.startsWith(runtimePath)) {
            "Official CPython packages must use a separate runtime-specific package directory"
        }

        ensureDirectory(this.workingDirectory, "working directory")
        ensureDirectory(this.packageDirectory, "package directory")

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

    /**
     * Executes a script through the isolated runtime without exposing the Binder session type.
     * Call from a worker thread; output callbacks are delivered by the runtime service.
     */
    fun executeScript(
        script: File,
        arguments: List<String> = emptyList(),
        bridgeUrl: String = "",
        bridgeToken: String = "",
        isCancelled: () -> Boolean = { false },
        onOutput: (String) -> Unit,
        onDiagnostic: (JSONObject) -> Unit = {},
        scriptSearchPaths: List<File> = emptyList()
    ): Int = session.execute(
        script = script,
        workingDirectory = workingDirectory,
        arguments = arguments,
        bridgeUrl = bridgeUrl,
        bridgeToken = bridgeToken,
        isCancelled = isCancelled,
        onOutput = onOutput,
        onDiagnostic = onDiagnostic,
        scriptSearchPaths = scriptSearchPaths
    )

    fun writeInput(data: String) = session.writeInput(data)

    fun setPaused(paused: Boolean): Boolean = session.setPaused(paused)

    fun interrupt(closeInput: Boolean = false): Boolean = session.interrupt(closeInput)

    fun installPackage(
        packageName: String,
        upgrade: Boolean = false,
        trustedHost: Boolean = false,
        preferBinary: Boolean = false,
        onOutput: (String) -> Unit
    ): Int = packageManager.install(
        packageName = packageName,
        upgrade = upgrade,
        trustedHost = trustedHost,
        preferBinary = preferBinary,
        onOutput = onOutput
    )

    fun installPackageToStaging(
        packageName: String,
        stagingDirectory: File,
        upgrade: Boolean = false,
        trustedHost: Boolean = false,
        preferBinary: Boolean = false,
        onOutput: (String) -> Unit
    ): Int = packageManager.installToStaging(
        packageName = packageName,
        stagingDirectory = resolvePrivateStagingDirectory(stagingDirectory),
        upgrade = upgrade,
        trustedHost = trustedHost,
        preferBinary = preferBinary,
        onOutput = onOutput
    )

    fun uninstallPackage(
        packageName: String,
        onOutput: (String) -> Unit
    ): Int = packageManager.uninstall(packageName, onOutput)

    fun upgradePackages(
        packageNames: List<String>,
        trustedHost: Boolean = false,
        onOutput: (String) -> Unit
    ): Int = packageManager.upgradeAll(packageNames, trustedHost, onOutput)

    fun upgradePackagesToStaging(
        packageNames: List<String>,
        stagingDirectory: File,
        trustedHost: Boolean = false,
        onOutput: (String) -> Unit
    ): Int = packageManager.upgradeAllToStaging(
        packageNames = packageNames,
        stagingDirectory = resolvePrivateStagingDirectory(stagingDirectory),
        trustedHost = trustedHost,
        onOutput = onOutput
    )

    fun listInstalledPackages(): List<InstalledPackage> =
        packageManager.listInstalled().map { InstalledPackage(it.name, it.version) }

    fun listOutdatedPackages(trustedHost: Boolean = false): List<OutdatedPackage> =
        packageManager.listOutdated(trustedHost).map {
            OutdatedPackage(it.name, it.currentVersion, it.latestVersion)
        }

    override fun close() {
        session.close()
    }

    private fun resolvePrivateStagingDirectory(candidate: File): File {
        require(!Files.isSymbolicLink(candidate.toPath())) {
            "Official CPython staging directory cannot be a symbolic link"
        }
        val canonical = candidate.canonicalFile
        require(canonical != privateRoot &&
            canonical.toPath().startsWith(privateRoot.toPath())) {
            "Official CPython staging directory must remain inside app-private storage"
        }
        return canonical
    }

    private fun resolvePrivateDirectory(
        candidate: File,
        label: String,
        allowPrivateRoot: Boolean = false
    ): File {
        require(!Files.isSymbolicLink(candidate.toPath())) {
            "Official CPython $label cannot be a symbolic link"
        }
        val canonical = candidate.canonicalFile
        require((allowPrivateRoot || canonical != privateRoot) &&
            canonical.toPath().startsWith(privateRoot.toPath())) {
            "Official CPython $label must remain inside app-private storage"
        }
        return canonical
    }

    private fun ensureDirectory(directory: File, label: String) {
        if (!directory.exists()) {
            require(directory.mkdirs()) {
                "Cannot create Official CPython $label"
            }
        }
        require(!Files.isSymbolicLink(directory.toPath()) && directory.isDirectory) {
            "Official CPython $label is unavailable or unsafe"
        }
        val canonical = directory.canonicalFile
        require(canonical == directory && canonical.toPath().startsWith(privateRoot.toPath())) {
            "Official CPython $label resolves outside app-private storage"
        }
    }
}
