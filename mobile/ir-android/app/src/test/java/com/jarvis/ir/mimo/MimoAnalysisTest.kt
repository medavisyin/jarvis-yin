package com.jarvis.ir.mimo

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MimoAnalysisTest {
    @Test
    fun missingKeyDoesNotCallTransport() {
        var called = false
        val analysis = MimoAnalysis(key = { "" }) { _, _, _ -> called = true }
        try {
            analysis.run("vocab", "Emma", 0, "Hello.") {}
            throw AssertionError("expected missing key")
        } catch (e: MimoConfigException) {
            assertEquals(MimoKey.MISSING, e.message)
        }
        assertEquals(false, called)
    }

    @Test
    fun sendsSlicedPassageAndForwardsDeltas() {
        var seenKey = ""
        var seenBody = ""
        val analysis = MimoAnalysis(key = { "sk-1234567890abcd" }) { key, body, emit ->
            seenKey = key
            seenBody = body
            emit("句")
        }
        val parts = mutableListOf<String>()
        analysis.run("culture", "Emma", 1, "She walked.", parts::add)
        assertEquals("sk-1234567890abcd", seenKey)
        val json = JSONObject(seenBody)
        assertEquals("mimo-v2.6-flash", json.getString("model"))
        assertEquals(true, json.getBoolean("stream"))
        assertEquals(8192, json.getInt("max_completion_tokens"))
        assertEquals("disabled", json.getJSONObject("thinking").getString("type"))
        val user = json.getJSONArray("messages").getJSONObject(1).getString("content")
        assertTrue(user.contains("She walked."))
        assertEquals(listOf("句"), parts)
    }

    @Test
    fun longPassageIsSentInPartsWithPriorAnalysis() {
        val passage = "word ".repeat(13000)
        val bodies = mutableListOf<String>()
        val analysis = MimoAnalysis(key = { "sk-1234567890abcd" }) { _, body, emit ->
            bodies.add(body)
            emit("part${bodies.size}")
        }
        val emitted = StringBuilder()
        analysis.run("culture", "Emma", 0, passage) { emitted.append(it) }
        assertTrue(bodies.size >= 2)
        val second = JSONObject(bodies[1]).getJSONArray("messages").getJSONObject(1).getString("content")
        assertTrue(second.contains("Passage part: 2"))
        assertTrue(second.contains("part1"))
        assertTrue(emitted.toString().contains("part1\n\npart2"))
    }
}
