package com.jarvis.news.ui

import com.jarvis.news.fetch.HttpGetter
import com.jarvis.news.model.NewsItem
import com.jarvis.news.store.DayStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.time.LocalDate

class NewsViewModelTest {
    @Test
    fun worldAndTechShowDifferentTitles() = runBlocking {
        val dir = Files.createTempDirectory("vm").toFile()
        val store = DayStore(dir)
        val today = LocalDate.now()
        store.write(
            today,
            listOf(
                NewsItem("Ceasefire talks", "s", "https://w", "BBC", listOf("BBC"), "bbc-world", "world", "politics", ""),
                NewsItem("New model released", "s", "https://a", "TechCrunch", listOf("TechCrunch"), "techcrunch", "ai", "technology", ""),
            ),
            emptyList(),
            today,
        )
        val vm = NewsViewModel(store, emptyList(), HttpGetter { error("no network") })
        vm.ensureToday()
        assertEquals(listOf("Ceasefire talks"), vm.items.map { it.title })
        vm.selectVariant("tech")
        assertEquals(listOf("New model released"), vm.items.map { it.title })
    }

    @Test
    fun switchingCategoryUsesTheShelfAlreadyLoaded() = runBlocking {
        val dir = Files.createTempDirectory("vm-fast").toFile()
        val store = DayStore(dir)
        val today = LocalDate.now()
        val stories = List(1500) { index ->
            NewsItem(
                "Headline $index",
                "word ".repeat(200),
                "https://e/$index",
                "BBC",
                listOf("BBC"),
                "bbc-world",
                "world",
                "politics",
                "",
            )
        }
        store.write(today, stories, emptyList(), today)
        val vm = NewsViewModel(store, emptyList(), HttpGetter { error("no network") })
        vm.ensureToday()
        val started = System.nanoTime()
        vm.selectVariant("tech")
        vm.selectVariant("world")
        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        assertEquals(1500, vm.items.size)
        assertTrue("switch took ${elapsedMs}ms", elapsedMs < 300)
    }
}
