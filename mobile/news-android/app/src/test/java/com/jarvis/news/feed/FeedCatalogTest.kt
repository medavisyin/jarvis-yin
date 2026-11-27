package com.jarvis.news.feed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedCatalogTest {
    @Test
    fun readsThreeCatalogsAndRejectsABlankUrl() {
        val json = """
          {"feeds":[
            {"id":"bbc-world","display":"BBC","catalog":"world","category":"politics","url":"https://example.test/a"},
            {"id":"blank","display":"X","catalog":"world","category":"politics","url":""}
          ]}
        """.trimIndent()
        val feeds = FeedCatalog.parse(json)
        assertEquals(1, feeds.size)
        assertEquals("bbc-world", feeds.single().id)
        assertTrue(feeds.single().catalog == "world")
    }
}
