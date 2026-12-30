package com.bd4search.ffliveevidencemonitor

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

class EvidenceFrameIntegrityTest {
    @Test fun sha256IsStableAndContentSensitive() {
        val dir = Files.createTempDirectory("frame-integrity").toFile()
        try {
            val file = File(dir, "frame.jpg")
            file.writeBytes("frame-one".toByteArray())
            val first = EvidenceFrameIntegrity.sha256(file)
            assertEquals(64, first.length)
            assertEquals(first, EvidenceFrameIntegrity.sha256(file))
            file.writeBytes("frame-two".toByteArray())
            assertNotEquals(first, EvidenceFrameIntegrity.sha256(file))
        } finally { dir.deleteRecursively() }
    }

    @Test fun privateRootContainmentRejectsTraversalAndSiblingPrefix() {
        val dir = Files.createTempDirectory("frame-root").toFile()
        try {
            val root = File(dir, "frames").apply { mkdir() }
            assertTrue(EvidenceFrameIntegrity.isInsidePrivateRoot(root, File(root, "s1/a.jpg")))
            assertFalse(EvidenceFrameIntegrity.isInsidePrivateRoot(root, File(dir, "frames-evil/a.jpg")))
            assertFalse(EvidenceFrameIntegrity.isInsidePrivateRoot(root, File(root, "../outside.jpg")))
        } finally { dir.deleteRecursively() }
    }

    @Test fun archiveNamesRejectTraversalAndAbsolutePaths() {
        assertTrue(EvidenceFrameIntegrity.isSafeArchiveEntryName("session/frames/001.jpg"))
        assertFalse(EvidenceFrameIntegrity.isSafeArchiveEntryName("../outside"))
        assertFalse(EvidenceFrameIntegrity.isSafeArchiveEntryName("/absolute"))
        assertFalse(EvidenceFrameIntegrity.isSafeArchiveEntryName("a\\\\b"))
        assertFalse(EvidenceFrameIntegrity.isSafeArchiveEntryName("C:/outside"))
        assertFalse(EvidenceFrameIntegrity.isSafeArchiveEntryName("a//b"))
    }
}
