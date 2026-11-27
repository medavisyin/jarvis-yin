package com.jarvis.ir.books

import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterSpanTest {
    @Test
    fun sameTitleIsOneChapterAndABlankTitleStaysAlone() {
        val titles = listOf("2 The Official Visit", "2 The Official Visit", "", "3 The Economy Drive")
        assertEquals(0..1, ChapterSpan.bounds(titles, 1))
        assertEquals(0..1, ChapterSpan.bounds(titles, 0))
        assertEquals(2..2, ChapterSpan.bounds(titles, 2))
        assertEquals(3..3, ChapterSpan.bounds(titles, 3))
    }

    @Test
    fun numberedMagazineTitlesStaySeparate() {
        val titles = listOf("Fed shift (1)", "Fed shift (2)")
        assertEquals(0..0, ChapterSpan.bounds(titles, 0))
        assertEquals(1..1, ChapterSpan.bounds(titles, 1))
    }

    @Test
    fun joinedTextAndSpeechPlaceFollowThePages() {
        val texts = listOf("Hello.", "World.")
        assertEquals("Hello.\n\nWorld.", ChapterSpan.joined(texts, 0..1))
        val marks = ChapterSpan.marks(texts, 1, 1)
        assertEquals(listOf(ChapterSpan.Mark(1, 0, "World.".length)), marks)
        val both = ChapterSpan.marks(texts, 0, 1)
        val worldAt = "Hello.\n\n".length
        assertEquals(1 to 0, ChapterSpan.place(both, worldAt))
        assertEquals(0 to 3, ChapterSpan.place(both, 3))
    }
}
