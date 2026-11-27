package com.jarvis.news.feed

import org.junit.Assert.assertEquals
import org.junit.Test

class FeedParserTest {
    private val feed = Feed("bbc-world", "BBC", "world", "politics", "https://example.test/rss")

    @Test
    fun parsesRssItem() {
        val xml = """
            <rss version="2.0"><channel>
              <item>
                <title>Ceasefire talks</title>
                <link>https://example.test/a</link>
                <description>&lt;p&gt;Short summary&lt;/p&gt;</description>
                <pubDate>Thu, 12 Nov 2026 08:00:00 GMT</pubDate>
              </item>
            </channel></rss>
        """.trimIndent()
        val items = FeedParser.parse(feed, xml)
        assertEquals(1, items.size)
        assertEquals("Ceasefire talks", items[0].title)
        assertEquals("https://example.test/a", items[0].url)
        assertEquals("Short summary", items[0].summary)
        assertEquals("bbc-world", items[0].feedId)
        assertEquals("world", items[0].catalog)
        assertEquals("politics", items[0].category)
    }

    @Test
    fun parsesAtomEntry() {
        val xml = """
            <feed xmlns="http://www.w3.org/2005/Atom">
              <entry>
                <title>Model card</title>
                <link rel="alternate" href="https://example.test/b"/>
                <summary>A note</summary>
                <updated>2026-11-12T01:00:00Z</updated>
              </entry>
            </feed>
        """.trimIndent()
        val items = FeedParser.parse(feed, xml)
        assertEquals("Model card", items.single().title)
        assertEquals("https://example.test/b", items.single().url)
        assertEquals("A note", items.single().summary)
    }

    @Test
    fun skipsItemsWithoutTitleOrLink() {
        val xml = """
            <rss version="2.0"><channel>
              <item><title>Only title</title></item>
              <item><link>https://example.test/c</link></item>
            </channel></rss>
        """.trimIndent()
        assertEquals(0, FeedParser.parse(feed, xml).size)
    }

    @Test
    fun rejectsDoctype() {
        val xml = """
            <!DOCTYPE foo [<!ENTITY xxe "no">]>
            <rss><channel><item><title>&xxe;</title><link>https://example.test/x</link></item></channel></rss>
        """.trimIndent()
        val items = FeedParser.parse(feed, xml)
        assertEquals(0, items.size)
    }
}
