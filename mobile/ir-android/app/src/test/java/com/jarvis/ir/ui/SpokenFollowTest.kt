package com.jarvis.ir.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpokenFollowTest {
    @Test
    fun aLineAlreadyVisibleDoesNotScroll() {
        assertEquals(100, SpokenFollow.target(scroll = 100, viewport = 400, lineTop = 120, lineBottom = 160))
    }

    @Test
    fun aLineBelowTheViewportScrollsToIt() {
        assertEquals(700, SpokenFollow.target(scroll = 100, viewport = 400, lineTop = 724, lineBottom = 760))
    }

    @Test
    fun aLineAboveTheViewportScrollsBack() {
        assertEquals(0, SpokenFollow.target(scroll = 200, viewport = 400, lineTop = 10, lineBottom = 40))
    }

    @Test
    fun visibleRangeClampsToThePassage() {
        assertEquals(2..4, SpokenFollow.visibleRange(5, 2, 8))
        assertNull(SpokenFollow.visibleRange(5, -1, 3))
        assertNull(SpokenFollow.visibleRange(0, 0, 1))
    }
}
