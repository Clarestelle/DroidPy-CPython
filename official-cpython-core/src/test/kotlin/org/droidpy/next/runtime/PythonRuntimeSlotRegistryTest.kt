package org.droidpy.cpython.runtime

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PythonRuntimeSlotRegistryTest {
    private lateinit var root: File
    private lateinit var registry: PythonRuntimeSlotRegistry

    @Before
    fun setUp() {
        root = Files.createTempDirectory("droidpy-python-slots").toFile()
        registry = PythonRuntimeSlotRegistry(root)
    }

    @Test
    fun acceptsOnlyPython310Through315PatchVersions() {
        (10..15).forEach { minor ->
            assertEquals("3.$minor.0", PythonRuntimeSlotRegistry.Version.parse("3.$minor.0").toString())
        }
        assertThrows(IllegalArgumentException::class.java) {
            PythonRuntimeSlotRegistry.Version.parse("3.9.9")
        }
        assertThrows(IllegalArgumentException::class.java) {
            PythonRuntimeSlotRegistry.Version.parse("3.16.0")
        }
        assertThrows(IllegalArgumentException::class.java) {
            PythonRuntimeSlotRegistry.Version.parse("3.14")
        }
    }

    @Test
    fun storesTwoIndependentRuntimesAndPersistsActiveSelection() {
        install(PythonRuntimeSlotRegistry.Slot.A, "3.14.11")
        install(PythonRuntimeSlotRegistry.Slot.B, "3.15.3")

        val activated = registry.activate(PythonRuntimeSlotRegistry.Slot.B)
        assertEquals("3.14.11", activated.runtimeIn(PythonRuntimeSlotRegistry.Slot.A)?.version.toString())
        assertEquals("3.15.3", activated.activeRuntime()?.version.toString())
        assertNotEquals(
            activated.runtimeIn(PythonRuntimeSlotRegistry.Slot.A)?.runtimeDirectory,
            activated.runtimeIn(PythonRuntimeSlotRegistry.Slot.B)?.runtimeDirectory
        )

        val reloaded = PythonRuntimeSlotRegistry(root).snapshot()
        assertEquals(PythonRuntimeSlotRegistry.Slot.B, reloaded.activeSlot)
        assertEquals(2, reloaded.installed.size)
    }

    @Test
    fun replacingInactiveSlotLeavesOtherRuntimeAndActiveSelectionUntouched() {
        install(PythonRuntimeSlotRegistry.Slot.A, "3.13.18")
        install(PythonRuntimeSlotRegistry.Slot.B, "3.14.11")
        registry.activate(PythonRuntimeSlotRegistry.Slot.B)

        install(PythonRuntimeSlotRegistry.Slot.A, "3.15.3")

        val state = registry.snapshot()
        assertEquals("3.15.3", state.runtimeIn(PythonRuntimeSlotRegistry.Slot.A)?.version.toString())
        assertEquals("3.14.11", state.runtimeIn(PythonRuntimeSlotRegistry.Slot.B)?.version.toString())
        assertEquals(PythonRuntimeSlotRegistry.Slot.B, state.activeSlot)
    }

    @Test
    fun refusesToReplaceActiveSlotUntilSwitchedOrDeactivated() {
        install(PythonRuntimeSlotRegistry.Slot.A, "3.14.11")
        registry.activate(PythonRuntimeSlotRegistry.Slot.A)

        assertThrows(IllegalArgumentException::class.java) {
            install(PythonRuntimeSlotRegistry.Slot.A, "3.15.3")
        }
        registry.deactivate()
        install(PythonRuntimeSlotRegistry.Slot.A, "3.15.3")
        assertEquals("3.15.3", registry.snapshot().runtimeIn(PythonRuntimeSlotRegistry.Slot.A)?.version.toString())
        assertNull(registry.snapshot().activeSlot)
    }

    @Test
    fun acceptsOfficialRuntimeApi24WithoutConfusingItWithWheelBuildApi29() {
        install(PythonRuntimeSlotRegistry.Slot.A, "3.14.11")
        assertEquals(24, registry.snapshot().runtimeIn(PythonRuntimeSlotRegistry.Slot.A)?.androidApi)

        registry.deactivate()
        registry.removeSlotRecord(PythonRuntimeSlotRegistry.Slot.A)
        registry.slotDirectory(PythonRuntimeSlotRegistry.Slot.A).mkdirs()
        assertThrows(IllegalArgumentException::class.java) {
            registry.recordVerifiedInstall(
                PythonRuntimeSlotRegistry.Slot.A,
                PythonRuntimeSlotRegistry.Version.parse("3.14.11"),
                PythonRuntimeSlotRegistry.OFFICIAL_ANDROID_DISTRIBUTION,
                PythonRuntimeSlotRegistry.ANDROID_ABI,
                23,
                "cpython-314-aarch64-linux-android",
                "b".repeat(64),
                2L
            )
        }
    }

    @Test
    fun rejectsNonOfficialDistributionAndNonAndroidAbi() {
        val slot = PythonRuntimeSlotRegistry.Slot.A
        registry.slotDirectory(slot).mkdirs()
        assertThrows(IllegalArgumentException::class.java) {
            registry.recordVerifiedInstall(
                slot, PythonRuntimeSlotRegistry.Version.parse("3.14.11"),
                "termux", PythonRuntimeSlotRegistry.ANDROID_ABI, 29, "cpython-314",
                "a".repeat(64), 1L
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            registry.recordVerifiedInstall(
                slot, PythonRuntimeSlotRegistry.Version.parse("3.14.11"),
                PythonRuntimeSlotRegistry.OFFICIAL_ANDROID_DISTRIBUTION, "linux-aarch64", 29,
                "cpython-314", "a".repeat(64), 1L
            )
        }
    }

    @Test
    fun removingActiveSlotRecordIsBlockedAndNeverDeletesUserWorkspace() {
        val workspace = File(root, "droidpy_workspace").apply { mkdirs() }
        val userScript = File(workspace, "hello.py").apply { writeText("print('hello')") }
        install(PythonRuntimeSlotRegistry.Slot.A, "3.14.11")
        registry.activate(PythonRuntimeSlotRegistry.Slot.A)

        assertThrows(IllegalArgumentException::class.java) {
            registry.removeSlotRecord(PythonRuntimeSlotRegistry.Slot.A)
        }
        registry.deactivate()
        registry.removeSlotRecord(PythonRuntimeSlotRegistry.Slot.A)

        assertTrue(userScript.isFile)
        assertEquals("print('hello')", userScript.readText())
        assertFalse(registry.snapshot().installed.any { it.slot == PythonRuntimeSlotRegistry.Slot.A })
    }

    private fun install(slot: PythonRuntimeSlotRegistry.Slot, version: String) {
        registry.slotDirectory(slot).mkdirs()
        registry.recordVerifiedInstall(
            slot = slot,
            version = PythonRuntimeSlotRegistry.Version.parse(version),
            distribution = PythonRuntimeSlotRegistry.OFFICIAL_ANDROID_DISTRIBUTION,
            abi = PythonRuntimeSlotRegistry.ANDROID_ABI,
            androidApi = PythonRuntimeSlotRegistry.MIN_RUNTIME_ANDROID_API,
            soabi = "cpython-${version.substringBeforeLast('.').replace(".", "")}-aarch64-linux-android",
            archiveSha256 = "a".repeat(64),
            installedAtEpochMs = 1L
        )
    }
}
