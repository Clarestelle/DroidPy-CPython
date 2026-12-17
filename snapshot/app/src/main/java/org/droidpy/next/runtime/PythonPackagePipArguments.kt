package org.droidpy.next.runtime

import java.io.File

/**
 * Runtime-neutral pip argument validation and isolated staging helpers.
 *
 * This object deliberately has no dependency on an Official CPython session or a Termux
 * process executor. Runtime-specific package managers own execution and environment setup.
 */
internal object PythonPackagePipArguments {
    private const val PYPI_INDEX_URL = "https://pypi.org/simple"
    private val PACKAGE_NAME = Regex("[A-Za-z0-9][A-Za-z0-9_.-]{0,127}")
    private val PACKAGE_REQUIREMENT = Regex(
        "[A-Za-z0-9][A-Za-z0-9._+-]*(?:\\[[A-Za-z0-9._,-]+\\])?" +
            "(?:===|==|~=|!=|<=|>=|<|>)?[A-Za-z0-9.*+!_-]*"
    )
    private val PROTECTED_PACKAGES = setOf("pip", "setuptools", "wheel")

    /**
     * A staging target must already exist, be empty, and be physically separate from
     * the runtime overlay. This prevents pip --target from merging into live packages.
     */
    fun validateStagingDirectory(
        stagingDirectory: File,
        runtimeOverlay: File?
    ): File {
        require(!java.nio.file.Files.isSymbolicLink(stagingDirectory.toPath())) {
            "Package staging directory cannot be a symbolic link"
        }
        require(stagingDirectory.isDirectory) {
            "Package staging directory must already exist"
        }
        val staging = stagingDirectory.canonicalFile
        val overlay = runtimeOverlay?.canonicalFile
        if (overlay != null) {
            val stagingPath = staging.toPath()
            val overlayPath = overlay.toPath()
            require(stagingPath != overlayPath &&
                !stagingPath.startsWith(overlayPath) &&
                !overlayPath.startsWith(stagingPath)
            ) { "Package staging directory must be isolated from the runtime overlay" }
        }
        require(staging.listFiles().orEmpty().isEmpty()) {
            "Package staging directory must be empty before pip installation"
        }
        return staging
    }

    fun buildInstallArguments(
        packageNames: List<String>,
        upgrade: Boolean,
        trustedHost: Boolean,
        targetDirectory: File? = null,
        preferBinary: Boolean = false
    ): List<String> {
        require(packageNames.isNotEmpty()) { "At least one package is required" }
        packageNames.forEach(::requireValidPackageRequirement)
        return buildList {
            add("install")
            add("--no-cache-dir")
            if (preferBinary) add("--prefer-binary")
            add("--index-url")
            add(PYPI_INDEX_URL)
            if (upgrade) add("--upgrade")
            if (trustedHost) addTrustedHosts(this)
            targetDirectory?.canonicalFile?.let {
                addAll(listOf("--target", it.absolutePath))
            }
            addAll(packageNames)
        }
    }


    fun buildUpgradeAllArguments(
        packageNames: List<String>,
        trustedHost: Boolean,
        targetDirectory: File? = null
    ): List<String> {
        val targets = packageNames
            .onEach(::requireValidPackageName)
            .filterNot { normalizePackageName(it) in PROTECTED_PACKAGES }
            .distinctBy(::normalizePackageName)
            .ifEmpty { listOf("pip") }
        return buildInstallArguments(
            targets,
            upgrade = true,
            trustedHost = trustedHost,
            targetDirectory = targetDirectory
        )
    }

    fun buildUninstallArguments(packageName: String): List<String> {
        requireValidPackageName(packageName)
        require(normalizePackageName(packageName) !in PROTECTED_PACKAGES) {
            "Core pip tooling cannot be removed from the package manager"
        }
        return listOf("uninstall", "-y", packageName)
    }

    private fun requireValidPackageName(packageName: String) {
        require(PACKAGE_NAME.matches(packageName)) { "Invalid Python package name" }
    }

    private fun requireValidPackageRequirement(requirement: String) {
        require(PACKAGE_REQUIREMENT.matches(requirement)) {
            "Invalid Python package requirement"
        }
    }

    private fun normalizePackageName(packageName: String): String =
        packageName.lowercase().replace(Regex("[-_.]+"), "-")

    private fun addTrustedHosts(arguments: MutableList<String>) {
        arguments += listOf(
            "--trusted-host", "pypi.org",
            "--trusted-host", "files.pythonhosted.org"
        )
    }
}
