package org.droidpy.cpython.runtime

import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.util.concurrent.CancellationException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class OfficialPythonRuntimeArchiveDownloaderTest {
    private lateinit var root: File
    private val release = OfficialPythonRuntimeCatalog.primary()

    @Before
    fun setUp() {
        root = Files.createTempDirectory("droidpy-runtime-download").toFile()
    }

    @Test
    fun rejectsModifiedReleaseMetadataBeforeOpeningConnection() {
        var opened = false
        val downloader = OfficialPythonRuntimeArchiveDownloader(
            OfficialPythonRuntimeArchiveDownloader.ConnectionFactory {
                opened = true
                error("connection must not be opened")
            }
        )
        val modified = release.copy(sha256 = "0".repeat(64))

        assertThrows(IllegalArgumentException::class.java) {
            downloader.download(
                modified, root, File(root, release.archiveFileName)
            )
        }
        assertFalse(opened)
    }

    @Test
    fun rejectsDestinationOutsideAppPrivateFilesRoot() {
        val downloader = OfficialPythonRuntimeArchiveDownloader()
        val outside = Files.createTempDirectory("outside-runtime").toFile()
        assertThrows(IllegalArgumentException::class.java) {
            downloader.download(
                release, root, File(outside, release.archiveFileName)
            )
        }
    }

    @Test
    fun rejectsUnexpectedArchiveFilenameBeforeOpeningConnection() {
        var opened = false
        val downloader = OfficialPythonRuntimeArchiveDownloader(
            OfficialPythonRuntimeArchiveDownloader.ConnectionFactory {
                opened = true
                error("connection must not be opened")
            }
        )
        assertThrows(IllegalArgumentException::class.java) {
            downloader.download(release, root, File(root, "renamed.tar.gz"))
        }
        assertFalse(opened)
    }

    @Test
    fun removesPartialDownloadWhenSha256DoesNotMatch() {
        val bytes = "not-the-official-runtime".toByteArray()
        val downloader = OfficialPythonRuntimeArchiveDownloader(
            OfficialPythonRuntimeArchiveDownloader.ConnectionFactory { url ->
                FakeConnection(url, bytes)
            }
        )
        val destination = File(root, release.archiveFileName)

        assertThrows(IOException::class.java) {
            downloader.download(release, root, destination)
        }

        assertFalse(destination.exists())
        assertFalse(File(root, destination.name + ".part").exists())
    }

    @Test
    fun cancellationBeforeNetworkDoesNotCreateAnArchive() {
        var opened = false
        val downloader = OfficialPythonRuntimeArchiveDownloader(
            OfficialPythonRuntimeArchiveDownloader.ConnectionFactory {
                opened = true
                error("cancelled download must not open a connection")
            }
        )
        val destination = File(root, release.archiveFileName)

        assertThrows(CancellationException::class.java) {
            downloader.download(
                release, root, destination, isCancelled = { true }
            )
        }

        assertFalse(opened)
        assertFalse(destination.exists())
    }

    private class FakeConnection(
        url: URL,
        private val payload: ByteArray
    ) : HttpURLConnection(url) {
        override fun connect() = Unit
        override fun disconnect() = Unit
        override fun usingProxy(): Boolean = false
        override fun getResponseCode(): Int = HTTP_OK
        override fun getInputStream() = ByteArrayInputStream(payload)
        override fun getHeaderFieldLong(name: String?, default: Long): Long =
            if (name.equals("Content-Length", ignoreCase = true)) payload.size.toLong() else default
    }
}
