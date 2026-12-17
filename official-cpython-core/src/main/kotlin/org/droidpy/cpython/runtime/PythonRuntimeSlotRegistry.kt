package org.droidpy.cpython.runtime

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Persistent inventory for the two isolated official CPython Android runtimes.
 *
 * This registry deliberately does not install, launch, or delete runtime files.
 * A runtime installer must stage and verify an Android ARM64 distribution first,
 * then atomically place it in the selected slot before recording it here.
 * User projects and the legacy Termux prefix are outside this registry.
 */
class PythonRuntimeSlotRegistry(private val filesRoot: File) {
    enum class Slot(val key: String) {
        A("a"),
        B("b");

        companion object {
            fun fromKey(value: String): Slot =
                entries.firstOrNull { it.key == value }
                    ?: throw IllegalArgumentException("Unknown Python runtime slot: $value")
        }
    }

    data class Version(val major: Int, val minor: Int, val patch: Int) {
        init {
            require(major == 3) { "Only CPython 3.x versions are supported" }
            require(minor in MIN_SUPPORTED_MINOR..MAX_SUPPORTED_MINOR) {
                "Supported CPython versions are 3.10 through 3.15"
            }
            require(patch >= 0) { "Python patch version cannot be negative" }
        }

        override fun toString(): String = "$major.$minor.$patch"

        companion object {
            const val MIN_SUPPORTED_MINOR = 10
            const val MAX_SUPPORTED_MINOR = 15

            fun parse(value: String): Version {
                val match = Regex("^3\\.(10|11|12|13|14|15)\\.(\\d+)$")
                    .matchEntire(value.trim())
                    ?: throw IllegalArgumentException("Unsupported CPython version: $value")
                return Version(3, match.groupValues[1].toInt(), match.groupValues[2].toInt())
            }
        }
    }

    data class InstalledRuntime(
        val slot: Slot,
        val version: Version,
        val runtimeDirectory: File,
        val distribution: String,
        val abi: String,
        val androidApi: Int,
        val soabi: String,
        val archiveSha256: String,
        val installedAtEpochMs: Long
    )

    data class Snapshot(
        val activeSlot: Slot?,
        val installed: List<InstalledRuntime>
    ) {
        fun runtimeIn(slot: Slot): InstalledRuntime? = installed.firstOrNull { it.slot == slot }
        fun activeRuntime(): InstalledRuntime? = activeSlot?.let(::runtimeIn)
    }

    private val registryRoot = File(filesRoot, "python-runtimes")
    private val slotsRoot = File(registryRoot, "slots")
    private val stateFile = File(registryRoot, "slots.json")

    init {
        require(registryRoot.canonicalFile.toPath().startsWith(filesRoot.canonicalFile.toPath())) {
            "Python runtime registry must remain inside the app-private files directory"
        }
        require(slotsRoot.canonicalFile.toPath().startsWith(registryRoot.canonicalFile.toPath())) {
            "Python runtime slots must remain inside the registry directory"
        }
    }

    @Synchronized
    fun snapshot(): Snapshot {
        if (!stateFile.exists()) return Snapshot(activeSlot = null, installed = emptyList())
        val root = JSONObject(stateFile.readText(Charsets.UTF_8))
        require(root.optInt("schema_version") == SCHEMA_VERSION) {
            "Unsupported Python runtime registry schema"
        }
        val installed = mutableListOf<InstalledRuntime>()
        val rows = root.optJSONArray("slots") ?: JSONArray()
        require(rows.length() <= Slot.entries.size) { "Python runtime registry exceeds the two-slot limit" }
        val seen = mutableSetOf<Slot>()
        for (index in 0 until rows.length()) {
            val row = rows.getJSONObject(index)
            val slot = Slot.fromKey(row.getString("slot"))
            require(seen.add(slot)) { "Duplicate Python runtime slot: ${slot.key}" }
            val runtime = decodeRuntime(slot, row)
            installed += runtime
        }
        val activeKey = root.optString("active_slot").takeIf { it.isNotBlank() && it != "null" }
        val active = activeKey?.let(Slot::fromKey)
        require(active == null || installed.any { it.slot == active }) {
            "Active Python runtime slot is not installed"
        }
        return Snapshot(active, installed.sortedBy { it.slot.ordinal })
    }

    /**
     * Record a runtime only after the installer has verified the staged Android
     * ARM64 runtime and atomically promoted it to this slot's fixed directory.
     */
    @Synchronized
    fun recordVerifiedInstall(
        slot: Slot,
        version: Version,
        distribution: String,
        abi: String,
        androidApi: Int,
        soabi: String,
        archiveSha256: String,
        installedAtEpochMs: Long = System.currentTimeMillis()
    ): Snapshot {
        require(distribution == OFFICIAL_ANDROID_DISTRIBUTION) {
            "Only the pinned official python.org Android distribution may enter these slots"
        }
        require(abi == ANDROID_ABI) { "Python runtime must target Android arm64-v8a" }
        // This records the API level exposed by the official CPython runtime itself (API 24),
        // not Frostwork's separate minimum wheel build target (API 29).
        require(androidApi >= MIN_RUNTIME_ANDROID_API) { "Python runtime requires Android API $MIN_RUNTIME_ANDROID_API or newer" }
        require(soabi.isNotBlank()) { "Runtime SOABI must be probed from the installed interpreter" }
        require(Regex("^[a-fA-F0-9]{64}$").matches(archiveSha256)) {
            "Runtime archive SHA-256 must be a 64-character hexadecimal digest"
        }
        require(installedAtEpochMs > 0L) { "Installation timestamp is invalid" }

        val targetDirectory = slotDirectory(slot)
        require(!Files.isSymbolicLink(targetDirectory.toPath())) {
            "Python runtime slot must not be a symbolic link"
        }
        require(targetDirectory.isDirectory && targetDirectory.canonicalFile.parentFile == slotsRoot.canonicalFile) {
            "Verified runtime directory is missing or escapes the slot root: ${targetDirectory.absolutePath}"
        }
        val current = snapshot()
        require(current.activeSlot != slot || current.runtimeIn(slot) == null) {
            "Switch away from the active Python runtime before replacing its slot"
        }
        val next = current.installed.filterNot { it.slot == slot } + InstalledRuntime(
            slot = slot,
            version = version,
            runtimeDirectory = targetDirectory,
            distribution = distribution,
            abi = abi,
            androidApi = androidApi,
            soabi = soabi,
            archiveSha256 = archiveSha256.lowercase(),
            installedAtEpochMs = installedAtEpochMs
        )
        require(next.size <= Slot.entries.size) { "Only two Python runtimes may be installed" }
        writeSnapshot(Snapshot(current.activeSlot, next))
        return snapshot()
    }

    @Synchronized
    fun activate(slot: Slot): Snapshot {
        val current = snapshot()
        require(current.runtimeIn(slot) != null) { "Cannot activate an empty Python runtime slot" }
        writeSnapshot(current.copy(activeSlot = slot))
        return snapshot()
    }

    @Synchronized
    fun deactivate(): Snapshot {
        val current = snapshot()
        writeSnapshot(current.copy(activeSlot = null))
        return snapshot()
    }

    /**
     * Remove registry metadata only. The installer owns runtime-file deletion and
     * must do so only after stopping processes and confirming the slot is inactive.
     */
    @Synchronized
    fun removeSlotRecord(slot: Slot): Snapshot {
        val current = snapshot()
        require(current.activeSlot != slot) {
            "Deactivate or switch away from a Python runtime before removing its slot record"
        }
        writeSnapshot(Snapshot(current.activeSlot, current.installed.filterNot { it.slot == slot }))
        return snapshot()
    }

    fun slotDirectory(slot: Slot): File = File(slotsRoot, slot.key)

    private fun decodeRuntime(slot: Slot, row: JSONObject): InstalledRuntime {
        val slotPath = slotDirectory(slot)
        require(!Files.isSymbolicLink(slotPath.toPath())) {
            "Python runtime slot must not be a symbolic link: ${slot.key}"
        }
        val directory = slotPath.canonicalFile
        require(directory.isDirectory && directory.parentFile == slotsRoot.canonicalFile) {
            "Python runtime slot directory is missing or escapes the slot root: ${slot.key}"
        }
        val runtime = InstalledRuntime(
            slot = slot,
            version = Version.parse(row.getString("version")),
            runtimeDirectory = directory,
            distribution = row.getString("distribution"),
            abi = row.getString("abi"),
            androidApi = row.getInt("android_api"),
            soabi = row.getString("soabi"),
            archiveSha256 = row.getString("archive_sha256"),
            installedAtEpochMs = row.getLong("installed_at")
        )
        require(runtime.distribution == OFFICIAL_ANDROID_DISTRIBUTION)
        require(runtime.abi == ANDROID_ABI)
        require(runtime.androidApi >= MIN_RUNTIME_ANDROID_API)
        require(Regex("^[a-fA-F0-9]{64}$").matches(runtime.archiveSha256))
        require(runtime.soabi.isNotBlank())
        return runtime
    }

    private fun writeSnapshot(snapshot: Snapshot) {
        require(snapshot.installed.size <= Slot.entries.size) { "Only two Python runtimes may be installed" }
        require(snapshot.installed.map { it.slot }.distinct().size == snapshot.installed.size) {
            "A Python runtime slot can contain only one version"
        }
        require(snapshot.activeSlot == null || snapshot.runtimeIn(snapshot.activeSlot) != null) {
            "Active Python runtime slot is not installed"
        }
        registryRoot.mkdirs()
        slotsRoot.mkdirs()
        val root = JSONObject()
            .put("schema_version", SCHEMA_VERSION)
            .put("active_slot", snapshot.activeSlot?.key ?: JSONObject.NULL)
        val rows = JSONArray()
        snapshot.installed.sortedBy { it.slot.ordinal }.forEach { runtime ->
            rows.put(
                JSONObject()
                    .put("slot", runtime.slot.key)
                    .put("version", runtime.version.toString())
                    .put("distribution", runtime.distribution)
                    .put("abi", runtime.abi)
                    .put("android_api", runtime.androidApi)
                    .put("soabi", runtime.soabi)
                    .put("archive_sha256", runtime.archiveSha256)
                    .put("installed_at", runtime.installedAtEpochMs)
            )
        }
        root.put("slots", rows)
        val temp = File(registryRoot, "slots.json.tmp")
        temp.writeText(root.toString(2), Charsets.UTF_8)
        try {
            Files.move(
                temp.toPath(),
                stateFile.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(temp.toPath(), stateFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (error: Exception) {
            temp.delete()
            throw IllegalStateException("Cannot commit Python runtime registry", error)
        }
    }

    companion object {
        const val OFFICIAL_ANDROID_DISTRIBUTION = "official-python.org-android-embeddable"
        const val ANDROID_ABI = "arm64-v8a"
        const val MIN_RUNTIME_ANDROID_API = 24
        private const val SCHEMA_VERSION = 1
    }
}
