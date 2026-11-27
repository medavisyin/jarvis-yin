package com.jarvis.news.model

import org.junit.Assert.assertEquals
import org.junit.Test

class NewsOrderTest {
    private fun item(title: String, published: String) = NewsItem(
        title, "", "https://e/$title", "BBC", listOf("BBC"), "bbc", "world", "politics", published,
    )

    @Test
    fun newestPublicationIsFirst() {
        val ordered = NewsOrder.newestFirst(listOf(
            item("older", "Sun, 15 Nov 2026 19:32:39 GMT"),
            item("newest", "2026-11-16T03:21:56Z"),
            item("undated", ""),
            item("middle", "Mon, 16 Nov 2026 01:47:57 +0000"),
        ))
        assertEquals(listOf("newest", "middle", "older", "undated"), ordered.map { it.title })
    }
}
