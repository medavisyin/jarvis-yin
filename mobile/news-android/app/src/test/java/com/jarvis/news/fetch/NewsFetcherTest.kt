package com.jarvis.news.fetch

import com.jarvis.news.feed.Feed
import com.jarvis.news.store.DayStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import java.net.SocketTimeoutException
import org.junit.Test
import java.nio.file.Files
import java.time.LocalDate

class NewsFetcherTest {
    @Test
    fun writesSuccessesAndRecordsFailures() = runBlocking {
        val good = Feed("ok", "OK", "world", "politics", "https://example.test/ok")
        val bad = Feed("bad", "Bad", "world", "politics", "https://example.test/bad")
        val xml = """<rss><channel><item><title>One</title><link>https://example.test/1</link></item></channel></rss>"""
        val http = HttpGetter { feed -> if (feed.id == "ok") xml else error("down") }
        val dir = Files.createTempDirectory("fetch").toFile()
        val today = LocalDate.of(2026, 11, 12)
        NewsFetcher(DayStore(dir), http).refresh(listOf(good, bad), today)
        val day = DayStore(dir).read(today)
        assertEquals("One", day.items.single().title)
        assertEquals(listOf("bad"), day.failures)
        assertTrue(dir.resolve("2026-11-12.json").isFile)
    }

    @Test
    fun cancellationIsNotRecordedAsFailure() = runBlocking {
        val feed = Feed("ok", "OK", "world", "politics", "https://example.test/ok")
        val http = HttpGetter { throw kotlin.coroutines.cancellation.CancellationException("stop") }
        val dir = Files.createTempDirectory("fetch-cancel").toFile()
        val today = LocalDate.of(2026, 11, 12)
        try {
            NewsFetcher(DayStore(dir), http).refresh(listOf(feed), today)
            org.junit.Assert.fail("expected cancellation")
        } catch (_: kotlin.coroutines.cancellation.CancellationException) {
            assertFalse(dir.resolve("2026-11-12.json").exists())
        }
    }

    @Test
    fun retriesTimeoutsAndRateLimitsOnly() {
        assertEquals("timeout", retryPlan(SocketTimeoutException("Read timed out")))
        assertEquals("429", retryPlan(IllegalStateException("HTTP 429")))
        assertNull(retryPlan(IllegalStateException("HTTP 404")))
        assertNull(retryPlan(kotlin.coroutines.cancellation.CancellationException("stop")))
    }
}
