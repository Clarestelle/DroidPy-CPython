package org.droidpy.cpython.runtime

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.concurrent.CancellationException

/**
 * Downloads only catalog-pinned official Android CPython archives into app-private storage.
 *
 * This class deliberately does not extract or activate a runtime. Callers must verify the
 * archive first, then pass it to the separate staging/extraction and ABI-probe stages.
 */
class OfficialPythonRuntimeArchiveDownloader(
    private val connectionFactory: ConnectionFactory = ConnectionFactory { url ->
        (url.openConnection() as? HttpURLConnection)
            ?: throw IOException("Runtime download requires HTTPS HTTP transport")
    }
) {
    fun interface ConnectionFactory {
        fun open(url: URL): HttpURLConnection
    }

    data class Progress(val downloadedBytes: Long, val totalBytes: Long?)

    data class DownloadedArchive(
        val file: File,
        val sha256: String,
        val sizeBytes: Long
    )

    fun download(
        release: OfficialPythonRuntimeCatalog.Release,
        filesRoot: File,
        destination: File,
        isCancelled: () -> Boolean = { false },
        onProgress: (Progress) -> Unit = {}
    ): DownloadedArchive {
        val pinned = OfficialPythonRuntimeCatalog.find(release.version)
            ?: throw IllegalArgumentException("Runtime release is not in the official catalog")
        require(pinned == release) { "Runtime metadata differs from the pinned catalog" }
        require(release.downloadUrl.startsWith("https://www.python.org/")) {
            "Runtime archive URL is not an approved official source"
        }
        require(destination.name == release.archiveFileName) {
            "Runtime archive filename does not match the pinned release"
        }

        val root = filesRoot.canonicalFile.toPath()
        destination.parentFile?.mkdirs()
        val parent = destination.parentFile?.canonicalFile
            ?: throw IllegalArgumentException("Runtime archive destination has no parent")
        require(parent.toPath().startsWith(root)) {
            "Runtime archive must remain inside app-private files storage"
        }
        require(!Files.isSymbolicLink(parent.toPath())) {
            "Runtime archive destination directory cannot be a symbolic link"
        }
        require(!Files.isSymbolicLink(destination.toPath())) {
            "Runtime archive destination cannot be a symbolic link"
        }

        val temporary = File(parent, destination.name + ".part")
        require(!Files.isSymbolicLink(temporary.toPath())) {
            "Runtime download temporary file cannot be a symbolic link"
        }
        temporary.delete()

        var connection: HttpURLConnection? = null
        try {
            var currentUrl = URL(release.downloadUrl)
            var redirects = 0
            while (true) {
                checkCancelled(isCancelled)
                requireApprovedUrl(currentUrl)
                connection = connectionFactory.open(currentUrl).apply {
                    instanceFollowRedirects = false
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", USER_AGENT)
                    setRequestProperty("Accept-Encoding", "identity")
                    connect()
                }

                val status = connection.responseCode
                if (status in REDIRECT_CODES) {
                    val location = connection.getHeaderField("Location")
                        ?: throw IOException("Runtime server returned a redirect without a location")
                    connection.disconnect()
                    connection = null
                    redirects += 1
                    if (redirects > MAX_REDIRECTS) {
                        throw IOException("Runtime download exceeded the redirect limit")
                    }
                    currentUrl = URL(currentUrl, location)
                    continue
                }
                if (status != HttpURLConnection.HTTP_OK) {
                    throw IOException("Runtime download failed with HTTP $status")
                }

                val total = connection.getHeaderFieldLong("Content-Length", -1L)
                    .takeIf { it >= 0L }
                if (total != null && total > MAX_ARCHIVE_BYTES) {
                    throw IOException("Runtime archive exceeds the permitted size")
                }

                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                connection.inputStream.use { input ->
                    temporary.outputStream().buffered().use { output ->
                        val buffer = ByteArray(BUFFER_SIZE)
                        while (true) {
                            checkCancelled(isCancelled)
                            val count = input.read(buffer)
                            if (count < 0) break
                            downloaded += count
                            if (downloaded > MAX_ARCHIVE_BYTES) {
                                throw IOException("Runtime archive exceeds the permitted size")
                            }
                            digest.update(buffer, 0, count)
                            output.write(buffer, 0, count)
                            onProgress(Progress(downloaded, total))
                        }
                    }
                }

                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                if (actual != release.sha256) {
                    throw IOException(
                        "Runtime archive SHA-256 mismatch: expected ${release.sha256}, got $actual"
                    )
                }
                checkCancelled(isCancelled)
                try {
                    Files.move(
                        temporary.toPath(),
                        destination.toPath(),
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE
                    )
                } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                    Files.move(
                        temporary.toPath(),
                        destination.toPath(),
                        StandardCopyOption.REPLACE_EXISTING
                    )
                }
                return DownloadedArchive(destination, actual, downloaded)
            }
        } catch (error: Exception) {
            temporary.delete()
            throw error
        } finally {
            connection?.disconnect()
        }
    }

    private fun requireApprovedUrl(url: URL) {
        require(url.protocol.equals("https", ignoreCase = true) &&
            url.host.equals(APPROVED_HOST, ignoreCase = true) &&
            url.userInfo == null
        ) { "Runtime download redirected outside the approved python.org host" }
    }

    private fun checkCancelled(isCancelled: () -> Boolean) {
        if (isCancelled()) throw CancellationException("Runtime download was cancelled")
    }

    companion object {
        private const val APPROVED_HOST = "www.python.org"
        private const val USER_AGENT = "DroidPy-Official-Android-CPython/1"
        private const val CONNECT_TIMEOUT_MS = 20_000
        private const val READ_TIMEOUT_MS = 30_000
        private const val BUFFER_SIZE = 64 * 1024
        private const val MAX_ARCHIVE_BYTES = 512L * 1024L * 1024L
        private const val MAX_REDIRECTS = 5
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
    }
}
