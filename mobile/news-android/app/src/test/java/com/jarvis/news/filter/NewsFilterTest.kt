package com.jarvis.news.filter

import com.jarvis.news.model.NewsItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NewsFilterTest {
    private fun item(title: String, catalog: String, category: String) = NewsItem(
        title, "", "https://e/$title", "S", listOf("S"), "id", catalog, category, "",
    )

    @Test
    fun aidDoesNotMatchInsideSaid() {
        val row = item("He said nothing", "world", "politics")
        assertTrue("happy" !in NewsFilter.layers(row))
    }

    @Test
    fun ceasefireIsHappyAndPoliticsStaysOnWorld() {
        val row = item("Ceasefire signed", "world", "politics")
        val layers = NewsFilter.layers(row)
        assertTrue(layers.contains("happy"))
        assertTrue(layers.contains("news_politics"))
        assertEquals(listOf(row.title), NewsFilter.visible(listOf(row), "happy", setOf("happy")).map { it.title })
        assertEquals(listOf(row.title), NewsFilter.visible(listOf(row), "world", setOf("news_politics")).map { it.title })
    }

    @Test
    fun techShowsAiAndHidesFinance() {
        val ai = item("New model", "ai", "technology")
        val gold = item("Gold rises", "finance", "gold")
        assertEquals(listOf("New model"), NewsFilter.visible(listOf(ai, gold), "tech", setOf("news_technology")).map { it.title })
        assertEquals(listOf("Gold rises"), NewsFilter.visible(listOf(ai, gold), "commodity", setOf("finance_commodities")).map { it.title })
    }

    @Test
    fun militaryKeywordStillMatchesWhenCategoryIsOff() {
        val row = item("Missile test", "world", "technology")
        assertEquals(listOf("Missile test"), NewsFilter.visible(listOf(row), "world", setOf("military")).map { it.title })
    }

    @Test
    fun techFilterDoesNotScanLongSummaries() {
        val items = List(400) { index ->
            NewsItem(
                "Model $index",
                "word ".repeat(2000),
                "https://a/$index",
                "arXiv",
                listOf("arXiv"),
                "arxiv",
                "ai",
                "science",
                "",
            )
        }
        val started = System.nanoTime()
        val visible = NewsFilter.visible(items, "tech", NewsFilter.layersFor("tech"))
        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        assertEquals(400, visible.size)
        assertTrue("filter took ${elapsedMs}ms", elapsedMs < 500)
    }
}
