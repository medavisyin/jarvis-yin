package com.jarvis.news.model

import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object NewsOrder {
    private val rfc1123 = DateTimeFormatter.RFC_1123_DATE_TIME
    private val rfcOffset = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US)

    fun newestFirst(items: List<NewsItem>): List<NewsItem> =
        items.sortedByDescending { epochMillis(it.published) }

    fun epochMillis(published: String): Long {
        val text = published.trim()
        if (text.isEmpty()) return Long.MIN_VALUE
        parseInstant(text)?.let { return it.toEpochMilli() }
        return Long.MIN_VALUE
    }

    private fun parseInstant(text: String): Instant? =
        runCatching { Instant.parse(text) }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(text).toInstant() }.getOrNull()
            ?: runCatching { ZonedDateTime.parse(text, rfc1123).toInstant() }.getOrNull()
            ?: runCatching { ZonedDateTime.parse(text, rfcOffset).toInstant() }.getOrNull()
}
