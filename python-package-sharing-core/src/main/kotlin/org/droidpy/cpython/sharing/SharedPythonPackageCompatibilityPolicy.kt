package org.droidpy.cpython.sharing

import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * Decides whether one installed wheel may be visible to both official CPython runtimes.
 *
 * This module is deliberately independent of Android, JNI, pip execution and filesystem writes.
 * Callers must inspect the real wheel, verify RECORD hashes, and stage files before promotion.
 */
object SharedPythonPackageCompatibilityPolicy {
    const val POLICY_VERSION = 1

    enum class Placement {
        SHARED_PURE_PYTHON,
        RUNTIME_SPECIFIC
    }

    data class RuntimeTarget(
        val environmentId: String,
        val pythonVersion: String,
        val abi: String,
        val androidApi: Int,
        val soabi: String
    ) {
        init {
            require(environmentId.matches(Regex("[A-Za-z0-9][A-Za-z0-9._:-]{0,191}"))) {
                "Invalid Python runtime environment identifier"
            }
            require(pythonVersion.matches(PYTHON_VERSION)) {
                "Runtime Python version must be an exact 3.x.y version"
            }
            require(abi == "arm64-v8a") {
                "Shared package policy currently supports Android ARM64 runtimes only"
            }
            require(androidApi >= MIN_ANDROID_API) {
                "Official CPython Android runtime requires API $MIN_ANDROID_API or newer"
            }
            require(soabi.isNotBlank()) { "Runtime SOABI is required" }
        }
    }

    data class WheelMetadata(
        val distribution: String,
        val version: String,
        val pythonTags: Set<String>,
        val abiTag: String,
        val platformTag: String,
        val rootIsPurelib: Boolean,
        val requiresPython: String?,
        val installedFilePaths: List<String>,
        val recordHashesVerified: Boolean
    )

    data class Decision(
        val placement: Placement,
        val normalizedDistribution: String,
        val version: String,
        val compatibilityKey: String?,
        val reason: String?
    ) {
        val isShared: Boolean
            get() = placement == Placement.SHARED_PURE_PYTHON
    }

    /**
     * Shared placement is granted only when every active runtime accepts the same universal wheel.
     * Unknown PEP 440 evaluation, incomplete metadata or runtime-specific files fail closed.
     */
    fun evaluate(
        wheel: WheelMetadata,
        runtimes: Set<RuntimeTarget>,
        satisfiesRequiresPython: (specifier: String, pythonVersion: String) -> Boolean
    ): Decision {
        val normalizedName = normalizeDistributionName(wheel.distribution)
        val normalizedVersion = wheel.version.trim()

        fun reject(reason: String) = Decision(
            placement = Placement.RUNTIME_SPECIFIC,
            normalizedDistribution = normalizedName ?: wheel.distribution,
            version = normalizedVersion,
            compatibilityKey = null,
            reason = reason
        )

        if (normalizedName == null || !VERSION.matches(normalizedVersion)) {
            return reject("Distribution identity is invalid")
        }
        if (runtimes.size < 2) {
            return reject("At least two active CPython runtimes are required for shared placement")
        }
        if (runtimes.map { it.environmentId }.distinct().size != runtimes.size) {
            return reject("Runtime environment identifiers are not unique")
        }
        if (wheel.pythonTags.isEmpty() || "py3" !in wheel.pythonTags ||
            wheel.pythonTags.any { it !in UNIVERSAL_PYTHON_TAGS }
        ) {
            return reject("Python wheel tags are not universal across Python 3 runtimes")
        }
        if (wheel.abiTag != "none" || wheel.platformTag != "any") {
            return reject("Wheel ABI or platform tag is runtime-specific")
        }
        if (!wheel.rootIsPurelib) {
            return reject("Wheel metadata does not declare Root-Is-Purelib: true")
        }
        if (!wheel.recordHashesVerified) {
            return reject("Installed distribution RECORD hashes have not been verified")
        }
        if (wheel.installedFilePaths.isEmpty()) {
            return reject("Installed distribution contains no files")
        }

        val normalizedPaths = mutableListOf<String>()
        for (rawPath in wheel.installedFilePaths) {
            val normalizedPath = normalizeRelativePath(rawPath)
                ?: return reject("Installed distribution contains an unsafe file path")
            normalizedPaths += normalizedPath
            if (isRuntimeSpecificPath(normalizedPath)) {
                return reject("Installed distribution contains native or runtime-specific files")
            }
        }
        if (normalizedPaths.distinct().size != normalizedPaths.size) {
            return reject("Installed distribution contains duplicate file paths")
        }
        if (normalizedPaths.none { !isDistributionMetadataPath(it) }) {
            return reject("Distribution contains no portable Python package files")
        }

        val requiresPython = wheel.requiresPython?.trim()?.takeIf { it.isNotEmpty() }
        if (requiresPython != null) {
            for (runtime in runtimes) {
                val accepted = runCatching {
                    satisfiesRequiresPython(requiresPython, runtime.pythonVersion)
                }.getOrDefault(false)
                if (!accepted) {
                    return reject("Requires-Python is not satisfied by every active runtime")
                }
            }
        }

        return Decision(
            placement = Placement.SHARED_PURE_PYTHON,
            normalizedDistribution = normalizedName,
            version = normalizedVersion,
            compatibilityKey = compatibilityKey(),
            reason = null
        )
    }

    /**
     * The key is stable across CPython minor versions: compatibility is decided per package
     * by wheel tags and Requires-Python, not by forcing 3.14 and 3.15 into separate stores.
     */
    fun compatibilityKey(): String {
        val descriptor = """
            official-cpython-shared-pure-python
            policy-version=$POLICY_VERSION
            target-abi=arm64-v8a
            wheel-tags=py3-none-any,py2.py3-none-any
            root-is-purelib=true
            requires-python=verified-for-every-active-runtime
            record=sha256-verified
            excluded=.so,.pyd,.dll,.dylib,.a,.o,.pyc,.pyo,.pth,.data,bin
        """.trimIndent()
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(descriptor.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
    }

    private fun normalizeDistributionName(value: String): String? {
        val normalized = value.trim().lowercase().replace(Regex("[-_.]+"), "-")
        return normalized.takeIf { it.matches(DISTRIBUTION_NAME) }
    }

    private fun normalizeRelativePath(value: String): String? {
        if (value.isBlank() || '\\' in value || '\u0000' in value) return null
        if (value.startsWith('/') || value.matches(Regex("^[A-Za-z]:.*"))) return null
        val segments = value.split('/')
        if (segments.any { it.isEmpty() || it == "." || it == ".." }) return null
        return segments.joinToString("/")
    }

    private fun isRuntimeSpecificPath(path: String): Boolean {
        val lower = path.lowercase()
        val segments = lower.split('/')
        return lower.endsWithAny(NATIVE_SUFFIXES) ||
            lower.endsWith(".pth") ||
            lower.endsWith(".pyc") ||
            lower.endsWith(".pyo") ||
            segments.any { it == "__pycache__" || it.endsWith(".data") } ||
            (segments.size == 2 && segments[0] == "bin")
    }

    private fun isDistributionMetadataPath(path: String): Boolean =
        path.split('/').any { it.endsWith(".dist-info") || it.endsWith(".egg-info") }

    private fun String.endsWithAny(suffixes: Set<String>): Boolean =
        suffixes.any(::endsWith)

    private const val MIN_ANDROID_API = 24
    private val PYTHON_VERSION = Regex("3\\.\\d+\\.\\d+")
    private val DISTRIBUTION_NAME = Regex("[a-z0-9]+(?:-[a-z0-9]+)*")
    private val VERSION = Regex("[A-Za-z0-9][A-Za-z0-9.+!_-]{0,127}")
    private val UNIVERSAL_PYTHON_TAGS = setOf("py2", "py3")
    private val NATIVE_SUFFIXES = setOf(".so", ".pyd", ".dll", ".dylib", ".a", ".o")
}
