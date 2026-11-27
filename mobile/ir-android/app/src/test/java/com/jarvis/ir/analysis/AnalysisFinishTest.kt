package com.jarvis.ir.analysis

import com.jarvis.ir.glm.AnalysisSequence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalysisFinishTest {
    @Test
    fun aFailedLaterPartDoesNotSaveAndRestoresTheChapter() {
        var writes = 0
        val passage = "word ".repeat(13000)
        var text = ""
        var error = ""
        var completed = false
        try {
            AnalysisSequence.run(passage, { text += it }) { part, _, _, emit ->
                if (part >= 2) throw IllegalStateException("later")
                emit("part$part")
            }
            completed = true
        } catch (_: Exception) {
            error = "failed"
        }
        val result = AnalysisFinish.apply(completed, error, text) {
            writes += 1
            true
        }
        assertFalse(result.saved)
        assertTrue(result.restore)
        assertEquals(0, writes)
        val restored = AnalysisRestore.screen(
            startedBook = "book",
            startedPage = 0,
            startedKind = "vocab",
            currentBook = "book",
            currentPage = 0,
            currentKind = "vocab",
            saved = "old chapter",
        )
        assertEquals("old chapter", restored?.text)
        assertTrue(text.contains("part1"))
    }
}
