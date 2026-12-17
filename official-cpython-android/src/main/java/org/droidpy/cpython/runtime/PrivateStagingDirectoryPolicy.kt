package org.droidpy.cpython.runtime

import java.io.File
import java.nio.file.Files

/**
 * Validates package staging paths before a package transaction can write into them.
 *
 * The staging directory must be a descendant of the app-private files directory.
 * The files directory itself and symbolic-link targets are deliberately rejected.
 */
internal object PrivateStagingDirectoryPolicy {
    fun resolve(privateRoot: File, candidate: File): File {
        require(!Files.isSymbolicLink(candidate.toPath())) {
            "Official CPython staging directory cannot be a symbolic link"
        }
        val canonicalRoot = privateRoot.canonicalFile
        val canonicalCandidate = candidate.canonicalFile
        require(canonicalCandidate != canonicalRoot &&
            canonicalCandidate.toPath().startsWith(canonicalRoot.toPath())) {
            "Official CPython staging directory must remain inside app-private storage"
        }
        return canonicalCandidate
    }
}
