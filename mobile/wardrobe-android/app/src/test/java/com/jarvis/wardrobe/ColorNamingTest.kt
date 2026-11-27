package com.jarvis.wardrobe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorNamingTest {
    @Test
    fun namesTheSwatchesTheClosetUses() {
        assertEquals("黑", ColorNaming.fromRgb(10, 12, 16).name)
        assertEquals("白", ColorNaming.fromRgb(245, 243, 238).name)
        assertEquals("灰", ColorNaming.fromRgb(140, 140, 140).name)
        assertEquals("藏青", ColorNaming.fromRgb(22, 38, 82).name)
        assertEquals("蓝", ColorNaming.fromRgb(40, 90, 180).name)
        assertEquals("红", ColorNaming.fromRgb(170, 40, 48).name)
        assertEquals("粉", ColorNaming.fromRgb(230, 120, 160).name)
        assertEquals("橙", ColorNaming.fromRgb(220, 120, 40).name)
        assertEquals("紫", ColorNaming.fromRgb(90, 40, 140).name)
        assertEquals("绿", ColorNaming.fromRgb(40, 130, 70).name)
        assertEquals("米", ColorNaming.fromRgb(190, 168, 130).name)
        assertEquals("棕", ColorNaming.fromRgb(120, 78, 48).name)
        assertEquals("橄榄", ColorNaming.fromRgb(100, 108, 58).name)
    }

    @Test
    fun dominantColorIgnoresTheSmallerBackground() {
        val navy = Rgb(22, 38, 82)
        val paper = Rgb(245, 243, 238)
        val pixels = List(8) { navy } + List(2) { paper }
        val colors = Palette.dominant(pixels, take = 2)
        assertEquals("藏青", colors.first().name)
        assertEquals("白", colors[1].name)
    }

    @Test
    fun pinkAndRedAreSaturatedWarmColors() {
        assertTrue(ColorNaming.fromRgb(230, 120, 160).saturated)
        assertTrue(ColorNaming.fromRgb(170, 40, 48).warm)
        assertFalse(ColorNaming.fromRgb(190, 168, 130).saturated)
        assertEquals(Lightness.DARK, ColorNaming.fromRgb(22, 38, 82).lightness)
        assertEquals(Lightness.LIGHT, ColorNaming.fromRgb(245, 243, 238).lightness)
    }
}
