package com.jarvis.news.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.jarvis.news.feed.Feed
import com.jarvis.news.fetch.HttpGetter
import com.jarvis.news.fetch.NewsFetcher
import com.jarvis.news.fetch.UrlHttpGetter
import com.jarvis.news.filter.NewsFilter
import com.jarvis.news.model.NewsItem
import com.jarvis.news.model.NewsOrder
import com.jarvis.news.store.DayStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicInteger

class NewsViewModel(
    private val store: DayStore,
    private val feeds: List<Feed>,
    private val http: HttpGetter = UrlHttpGetter,
) {
    var variant by mutableStateOf("world")
        private set
    var lookback by mutableIntStateOf(1)
        private set
    var enabled by mutableStateOf(NewsFilter.layersFor("world"))
        private set
    var loading by mutableStateOf(false)
        private set
    var items by mutableStateOf<List<NewsItem>>(emptyList())
        private set
    var failures by mutableStateOf<List<String>>(emptyList())
        private set
    var notes by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var counts by mutableStateOf<Map<String, Int>?>(null)
        private set
    var total by mutableStateOf(0)
        private set

    val sourceCount: Int get() = feeds.size

    private val generation = AtomicInteger()
    private var shelf: Shelf? = null

    fun feedOrNull(id: String): Feed? = feeds.firstOrNull { it.id == id }

    suspend fun ensureToday() {
        val today = LocalDate.now()
        if (!store.has(today)) {
            refresh()
            return
        }
        reload(reread = true)
        if (!store.has(today)) refresh()
    }

    suspend fun refresh() {
        if (loading) return
        loading = true
        try {
            withContext(Dispatchers.IO) {
                NewsFetcher(store, http).refresh(feeds, LocalDate.now())
            }
            reload(reread = true)
        } finally {
            loading = false
        }
    }

    suspend fun selectVariant(next: String) {
        variant = next
        enabled = NewsFilter.layersFor(next)
        if (!showFromShelf()) reload(reread = true)
    }

    suspend fun selectLookback(days: Int) {
        lookback = days
        reload(reread = true)
    }

    suspend fun toggleLayer(layer: String) {
        enabled = if (layer in enabled) enabled - layer else enabled + layer
        if (!showFromShelf()) reload(reread = true)
    }

    private fun showFromShelf(): Boolean {
        val current = shelf ?: return false
        if (current.today != LocalDate.now() || current.lookback != lookback) return false
        items = NewsOrder.newestFirst(filtered(current))
        return true
    }

    private fun filtered(current: Shelf): List<NewsItem> =
        current.rows.mapNotNull { row ->
            if (NewsFilter.accepts(row.item, row.layers, variant, enabled)) row.item else null
        }

    private suspend fun reload(reread: Boolean) {
        val gen = generation.incrementAndGet()
        val today = LocalDate.now()
        val daysBack = lookback
        val variantNow = variant
        val enabledNow = enabled
        val current = shelf
        val loaded = withContext(Dispatchers.Default) {
            val base = if (!reread && current != null && current.today == today && current.lookback == daysBack) {
                current
            } else {
                val days = store.recentDays(today, daysBack)
                val files = days.map { store.read(it) }
                val deduped = DayStore.dedupe(files.flatMap { it.items })
                val todayFile = files.firstOrNull { it.date == today } ?: store.read(today)
                val rows = deduped.map { ShelfRow(it, NewsFilter.layers(it)) }
                Shelf(
                    today,
                    daysBack,
                    rows,
                    todayFile.failures,
                    todayFile.notes,
                    NewsFilter.variants.associateWith { name ->
                        rows.count { row -> NewsFilter.accepts(row.item, row.layers, name, NewsFilter.layersFor(name)) }
                    },
                )
            }
            base to base.rows.mapNotNull { row ->
                if (NewsFilter.accepts(row.item, row.layers, variantNow, enabledNow)) row.item else null
            }
        }
        if (gen != generation.get()) return
        shelf = loaded.first
        items = NewsOrder.newestFirst(loaded.second)
        failures = loaded.first.failures
        notes = loaded.first.notes
        counts = loaded.first.counts
        total = loaded.first.rows.size
    }

    private data class ShelfRow(val item: NewsItem, val layers: List<String>)

    private data class Shelf(
        val today: LocalDate,
        val lookback: Int,
        val rows: List<ShelfRow>,
        val failures: List<String>,
        val notes: Map<String, String>,
        val counts: Map<String, Int>,
    )
}
