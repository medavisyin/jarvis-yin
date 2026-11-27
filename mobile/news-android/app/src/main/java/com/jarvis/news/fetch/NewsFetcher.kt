package com.jarvis.news.fetch

import com.jarvis.news.feed.Feed
import com.jarvis.news.feed.FeedParser
import com.jarvis.news.store.DayStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.time.LocalDate
import kotlin.coroutines.cancellation.CancellationException

fun interface HttpGetter {
    suspend fun get(feed: Feed): String
}

class NewsFetcher(
    private val store: DayStore,
    private val http: HttpGetter,
) {
    suspend fun refresh(feeds: List<Feed>, today: LocalDate) {
        val failures = ArrayList<String>()
        val notes = HashMap<String, String>()
        val items = coroutineScope {
            val gate = Semaphore(6)
            feeds.map { feed ->
                async {
                    gate.withPermit {
                        runCatching { FeedParser.parse(feed, http.get(feed)) }
                            .onFailure { error ->
                                if (error is CancellationException) throw error
                                synchronized(failures) {
                                    failures.add(feed.id)
                                    notes[feed.id] = failureNote(error)
                                }
                            }
                            .getOrDefault(emptyList())
                    }
                }
            }.awaitAll().flatten()
        }
        store.write(today, items, failures.toList(), today, notes.toMap())
    }
}

internal fun failureNote(error: Throwable): String {
    val message = error.message?.trim().orEmpty()
    if (message.isNotEmpty()) return message.take(80)
    return error.javaClass.simpleName
}

internal fun retryPlan(error: Throwable): String? {
    if (error is CancellationException) return null
    val message = error.message?.lowercase().orEmpty()
    if (error is SocketTimeoutException || "timed out" in message || "timeout" in message) return "timeout"
    if ("http 429" in message) return "429"
    return null
}

object UrlHttpGetter : HttpGetter {
    private const val BROWSER_UA =
        "Mozilla/5.0 (Linux; Android 12; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

    override suspend fun get(feed: Feed): String = withContext(Dispatchers.IO) {
        getOnce(feed, 12_000).recoverCatching { first ->
            when (retryPlan(first)) {
                "429" -> {
                    delay(1_500)
                    getOnce(feed, 12_000).getOrThrow()
                }
                "timeout" -> getOnce(feed, 20_000).getOrThrow()
                else -> throw first
            }
        }.getOrThrow()
    }

    private fun getOnce(feed: Feed, timeoutMs: Int): Result<String> = runCatching {
        val conn = (URL(feed.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", BROWSER_UA)
            setRequestProperty("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml, */*")
        }
        try {
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
