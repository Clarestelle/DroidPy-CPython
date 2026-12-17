package org.droidpy.cpython.runtime

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PrivateStagingDirectoryPolicyTest {
    @Rule
    @JvmField
    val temporaryFolder = TemporaryFolder()

    @Test
    fun acceptsNestedDirectoryInsidePrivateStorage() {
        val privateRoot = temporaryFolder.newFolder("private")
        val staging = privateRoot.toPath().resolve("packages/staging").toFile()

        assertEquals(
            staging.canonicalFile,
            PrivateStagingDirectoryPolicy.resolve(privateRoot, staging)
        )
    }

    @Test
    fun rejectsPrivateStorageRootItself() {
        val privateRoot = temporaryFolder.newFolder("private")

        assertThrows(IllegalArgumentException::class.java) {
            PrivateStagingDirectoryPolicy.resolve(privateRoot, privateRoot)
        }
    }

    @Test
    fun rejectsDirectoryOutsidePrivateStorage() {
        val privateRoot = temporaryFolder.newFolder("private")
        val outside = temporaryFolder.newFolder("outside")

        assertThrows(IllegalArgumentException::class.java) {
            PrivateStagingDirectoryPolicy.resolve(privateRoot, outside)
        }
    }

    @Test
    fun rejectsSymbolicLinkAsStagingDirectory() {
        val privateRoot = temporaryFolder.newFolder("private")
        val target = privateRoot.toPath().resolve("target")
        Files.createDirectory(target)
        val link = privateRoot.toPath().resolve("staging-link")
        Files.createSymbolicLink(link, target)

        assertThrows(IllegalArgumentException::class.java) {
            PrivateStagingDirectoryPolicy.resolve(privateRoot, link.toFile())
        }
    }
}
