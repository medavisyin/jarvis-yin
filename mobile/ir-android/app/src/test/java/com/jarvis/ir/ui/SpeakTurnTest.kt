package com.jarvis.ir.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeakTurnTest {
    @Test
    fun autoTurnDoesNotStopAndWaitsForTheLanding() {
        val moving = SpeakTurn.onMove(armedPage = 5, from = 4, to = 5)
        assertFalse(moving.stop)
        assertFalse(moving.resetJump)
        assertEquals(5, moving.armedPage)
        val landed = SpeakTurn.onMove(armedPage = moving.armedPage, from = 5, to = 5)
        assertFalse(landed.stop)
        assertFalse(landed.resetJump)
        assertEquals(-1, landed.armedPage)
    }

    @Test
    fun landingElsewhereCancelsTheQueuedJumpAndStops() {
        val decision = SpeakTurn.onMove(armedPage = 5, from = 5, to = 7)
        assertTrue(decision.stop)
        assertTrue(decision.resetJump)
        assertEquals(-1, decision.armedPage)
    }

    @Test
    fun manualTurnStopsWithoutResettingAJump() {
        val decision = SpeakTurn.onMove(armedPage = -1, from = 4, to = 5)
        assertTrue(decision.stop)
        assertFalse(decision.resetJump)
        assertEquals(-1, decision.armedPage)
    }
}
