package com.bd4search.ffliveevidencemonitor

import java.io.File
import java.security.MessageDigest

/**
 * Defensive helpers for local evidence files and ZIP entry names.
 * This does not claim that a frame is authentic; it provides integrity
 * fingerprints and prevents path traversal during import/export.
 */
object EvidenceFrameIntegrity {
    fun sha256(file: File): String {
        require(file.isFile && file.canRead()) { "Evidence frame is not a readable file" }
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun isInsidePrivateRoot(privateRoot: File, candidate: File): Boolean {
        val root = runCatching { privateRoot.canonicalFile }.getOrNull() ?: return false
        val target = runCatching { candidate.canonicalFile }.getOrNull() ?: return false
        return target != root && target.path.startsWith(root.path + File.separator)
    }

    fun isSafeArchiveEntryName(name: String): Boolean {
        if (name.isBlank() || name.startsWith("/") || name.startsWith("\\\\")) return false
        if (name.contains('\\u0000') || name.contains('\\\\')) return false
        val segments = name.split('/')
        return segments.none { it.isBlank() || it == "." || it == ".." } &&
            !Regex("^[A-Za-z]:").containsMatchIn(name)
    }
}
