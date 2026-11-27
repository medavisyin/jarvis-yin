package com.jarvis.ir.analysis

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalysisTurnTest {
    @Test
    fun sameChapterKeepsTheRun() {
        val titles = listOf("Visit", "Visit", "Drive")
        assertTrue(AnalysisTurn.keepsRun(titles, 0, 1))
        assertFalse(AnalysisTurn.keepsRun(titles, 1, 2))
        assertTrue(AnalysisTurn.keepsRun(titles, 2, 2))
    }

    @Test
    fun blankTitleDoesNotJoinTheNeighbour() {
        val titles = listOf("Visit", "", "Visit")
        assertFalse(AnalysisTurn.keepsRun(titles, 0, 1))
        assertFalse(AnalysisTurn.keepsRun(titles, 1, 2))
    }
}
