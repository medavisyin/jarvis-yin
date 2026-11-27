package com.jarvis.wardrobe

import kotlin.math.abs
import kotlin.math.roundToInt

object ColorNaming {
    fun fromRgb(r: Int, g: Int, b: Int): ColorSample {
        val rf = r / 255.0
        val gf = g / 255.0
        val bf = b / 255.0
        val max = maxOf(rf, gf, bf)
        val min = minOf(rf, gf, bf)
        val lightnessValue = (max + min) / 2.0
        val delta = max - min
        val saturation = if (delta == 0.0) 0.0 else delta / (1.0 - abs(2.0 * lightnessValue - 1.0))
        var hue = 0.0
        if (delta != 0.0) {
            hue = when (max) {
                rf -> ((gf - bf) / delta) % 6.0
                gf -> ((bf - rf) / delta) + 2.0
                else -> ((rf - gf) / delta) + 4.0
            } * 60.0
            if (hue < 0) hue += 360.0
        }
        val name = nameOf(hue, saturation, lightnessValue, delta)
        val lightness = when {
            lightnessValue >= 0.65 -> Lightness.LIGHT
            lightnessValue < 0.40 -> Lightness.DARK
            else -> Lightness.MID
        }
        val warm = name in setOf("红", "橙", "黄", "棕", "米", "粉")
        return ColorSample(
            hex = String.format("#%02X%02X%02X", r, g, b),
            name = name,
            lightness = lightness,
            warm = warm,
            saturated = saturation >= 0.45,
        )
    }

    private fun nameOf(hue: Double, saturation: Double, lightness: Double, delta: Double): String {
        if (delta < 0.08 && lightness > 0.82) return "白"
        if (delta < 0.08 && lightness < 0.18) return "黑"
        if (delta < 0.08) return "灰"
        if (lightness < 0.14) return "黑"
        if (hue in 200.0..255.0 && lightness < 0.35 && saturation < 0.70) return "藏青"
        if (hue in 20.0..50.0 && saturation < 0.40 && lightness > 0.45) return "米"
        if (hue in 15.0..45.0 && lightness < 0.50 && saturation >= 0.25) return "棕"
        if (hue in 60.0..95.0 && saturation < 0.50 && lightness < 0.50) return "橄榄"
        if ((hue >= 330.0 || hue <= 15.0) && lightness > 0.55 && saturation > 0.25) return "粉"
        if (hue <= 15.0 || hue >= 345.0) return "红"
        if (hue in 15.0..42.0 && saturation > 0.40) return "橙"
        if (hue in 42.0..70.0) return "黄"
        if (hue in 70.0..165.0) return "绿"
        if (hue in 165.0..255.0) return "蓝"
        if (hue in 255.0..330.0) return "紫"
        return "杂色"
    }
}

object Palette {
    fun dominant(pixels: List<Rgb>, take: Int = 2): List<ColorSample> {
        if (pixels.isEmpty() || take <= 0) return emptyList()
        val buckets = linkedMapOf<Triple<Int, Int, Int>, MutableList<Rgb>>()
        for (pixel in pixels) {
            val key = Triple(pixel.r / 24, pixel.g / 24, pixel.b / 24)
            buckets.getOrPut(key) { mutableListOf() }.add(pixel)
        }
        return buckets.entries
            .sortedByDescending { it.value.size }
            .take(take)
            .map { entry ->
                val group = entry.value
                ColorNaming.fromRgb(
                    group.map { it.r }.average().roundToInt(),
                    group.map { it.g }.average().roundToInt(),
                    group.map { it.b }.average().roundToInt(),
                )
            }
    }
}
