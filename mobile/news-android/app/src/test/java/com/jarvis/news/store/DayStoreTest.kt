package com.jarvis.news.store

import com.jarvis.news.model.NewsItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.time.LocalDate

class DayStoreTest {
    private fun item(title: String, url: String, source: String = "BBC") = NewsItem(
        title, "s", url, source, listOf(source), "bbc-world", "world", "politics", "",
    )

    @Test
    fun mergesSameUrlAndSameNormalizedTitle() {
        val merged = DayStore.dedupe(listOf(
            item("Hello, World!", "https://a"),
            item("Hello World", "https://b", "Reuters"),
            item("Other", "https://a", "DW"),
        ))
        assertEquals(1, merged.size)
        assertEquals(listOf("BBC", "Reuters", "DW"), merged.single().sources)
    }

    @Test
    fun keepsThirtyOneDaysAndDeletesOlder() {
        val dir = Files.createTempDirectory("news").toFile()
        val store = DayStore(dir)
        val today = LocalDate.of(2026, 11, 12)
        store.write(today.minusDays(40), emptyList(), emptyList(), today)
        store.write(today.minusDays(31), emptyList(), emptyList(), today)
        store.write(today, listOf(item("Now", "https://now")), listOf("bbc-world"), today)
        store.prune(today)
        assertFalse(dir.resolve("2026-10-03.json").exists())
        assertTrue(dir.resolve("2026-10-12.json").exists())
        assertEquals("Now", store.read(today).items.single().title)
        assertEquals(listOf("bbc-world"), store.read(today).failures)
    }

    @Test
    fun lookbackSkipsMissingDays() {
        val dir = Files.createTempDirectory("news2").toFile()
        val store = DayStore(dir)
        val today = LocalDate.of(2026, 11, 12)
        store.write(today, emptyList(), emptyList(), today)
        store.write(today.minusDays(2), emptyList(), emptyList(), today)
        val days = store.recentDays(today, 2)
        assertEquals(listOf(today, today.minusDays(2)), days)
        assertFalse(dir.resolve("2026-11-12.json.tmp").exists())
    }

    @Test
    fun corruptFileIsDeletedAndReadsEmpty() {
        val dir = Files.createTempDirectory("news-bad").toFile()
        val store = DayStore(dir)
        val today = LocalDate.of(2026, 11, 12)
        dir.resolve("2026-11-12.json").writeText("{")
        val day = store.read(today)
        assertTrue(day.items.isEmpty())
        assertTrue(day.failures.isEmpty())
        assertFalse(dir.resolve("2026-11-12.json").exists())
    }

    @Test
    fun remembersWhyASourceFailed() {
        val dir = Files.createTempDirectory("news-notes").toFile()
        val store = DayStore(dir)
        val today = LocalDate.of(2026, 11, 12)
        store.write(today, emptyList(), listOf("bbc-world"), today, mapOf("bbc-world" to "HTTP 403"))
        val day = store.read(today)
        assertEquals(listOf("bbc-world"), day.failures)
        assertEquals("HTTP 403", day.notes["bbc-world"])
    }
}
