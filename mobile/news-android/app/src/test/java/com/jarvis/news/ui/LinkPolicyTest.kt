package com.jarvis.news.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkPolicyTest {
    @Test
    fun onlyHttpSchemesOpen() {
        assertTrue(isHttpUrl("https://example.test/a"))
        assertTrue(isHttpUrl("HTTP://example.test/a"))
        assertFalse(isHttpUrl("intent://example.test/a"))
        assertFalse(isHttpUrl("javascript:alert(1)"))
        assertFalse(isHttpUrl("not a url"))
    }
}
