package com.jarvis.wardrobe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OutfitPickerTest {
    @Test
    fun prefersAPassingOutfitAndSkipsUnconfirmedItems() {
        val closet = listOf(
            garment("white", Category.TOP, color("白", Lightness.LIGHT, warm = false), 16, 30),
            garment("navy", Category.BOTTOM, color("藏青", Lightness.DARK, warm = false), 8, 28),
            garment("red", Category.SHOES, color("红", Lightness.MID, warm = true, saturated = true), 0, 35),
            garment("beige", Category.TOP, color("米", Lightness.MID, warm = true), 16, 30),
            garment("brown", Category.BOTTOM, color("棕", Lightness.MID, warm = true), 8, 28),
            garment("hidden", Category.TOP, color("白", Lightness.LIGHT, warm = false), 16, 30, confirmed = false),
        )
        val result = OutfitPicker.pick(
            closet,
            StyleSetting.YOUTHFUL,
            Forecast(8, 15, 6, 0, 8, 8, 15),
            ComfortBias.NEUTRAL,
            Undertone.UNSET,
        )
        assertTrue(result.outfits.first().colorPassed)
        assertTrue(result.outfits.first().pieceIds.contains("white"))
        assertTrue(result.outfits.first().pieceIds.contains("navy"))
        assertFalse(result.outfits.any { it.pieceIds.contains("hidden") })
        assertTrue(result.outfits.size <= 5)
    }

    @Test
    fun enteredFeelsLikeStandsInWhenTheForecastIsMissing() {
        val closet = listOf(
            garment("tee", Category.TOP, color("白", Lightness.LIGHT, warm = false), 16, 30, topKind = TopKind.TEE),
            garment("jeans", Category.BOTTOM, color("蓝", Lightness.MID, warm = false), 0, 25, bottomKind = BottomKind.JEANS),
        )
        val covered = OutfitPicker.pick(closet, StyleSetting.COLOR_SAFE, Forecast.felt(18), ComfortBias.NEUTRAL, Undertone.UNSET)
        assertTrue(covered.outfits.first().weatherPassed)
        assertTrue(covered.outfits.first().lines.any { it.contains("按你填的体感 18℃") })
        val thin = listOf(
            garment("tee", Category.TOP, color("白", Lightness.LIGHT, warm = false), 16, 30, topKind = TopKind.TEE),
            garment("jeans", Category.BOTTOM, color("蓝", Lightness.MID, warm = false), 16, 28, bottomKind = BottomKind.JEANS),
        )
        val cold = OutfitPicker.pick(thin, StyleSetting.COLOR_SAFE, Forecast.felt(5), ComfortBias.NEUTRAL, Undertone.UNSET)
        assertFalse(cold.outfits.first().weatherPassed)
        assertTrue(cold.outfits.first().lines.any { it.contains("按你填的体感 5℃") && it.contains("没有一件能盖住") })
    }

    @Test
    fun suggestionsAreNotAllBuiltOnTheSameShirt() {
        val closet = listOf(
            garment("shirt", Category.TOP, color("蓝", Lightness.MID, warm = false), 10, 24, topKind = TopKind.SHIRT),
            garment("tee", Category.TOP, color("白", Lightness.LIGHT, warm = false), 16, 30, topKind = TopKind.TEE),
            garment("knit", Category.TOP, color("灰", Lightness.DARK, warm = false), 8, 20, topKind = TopKind.SWEATER),
            garment("jeans", Category.BOTTOM, color("黑", Lightness.DARK, warm = false), 0, 25, bottomKind = BottomKind.JEANS),
            garment("shoeA", Category.SHOES, color("黑", Lightness.DARK, warm = false), 0, 35),
            garment("shoeB", Category.SHOES, color("灰", Lightness.MID, warm = false), 0, 35),
            garment("hat", Category.HAT, color("黑", Lightness.DARK, warm = false), 0, 30),
        )
        val result = OutfitPicker.pick(
            closet,
            StyleSetting.COLOR_SAFE,
            Forecast(8, 15, 6, 0, 8, 8, 15),
            ComfortBias.NEUTRAL,
            Undertone.UNSET,
        )
        assertTrue(result.outfits.any { !it.pieceIds.contains("shirt") })
        assertTrue(result.outfits.any { it.pieceIds.contains("tee") })
        assertTrue(result.outfits.any { it.pieceIds.contains("knit") })
    }

    @Test
    fun shoesStayOnTheOutfitAndTheHatComesOffIndoors() {
        val closet = listOf(
            garment("tee", Category.TOP, color("白", Lightness.LIGHT, warm = false), 10, 28, topKind = TopKind.TEE),
            garment("jeans", Category.BOTTOM, color("蓝", Lightness.MID, warm = false), 0, 25, bottomKind = BottomKind.JEANS),
            garment("shoes", Category.SHOES, color("黑", Lightness.DARK, warm = false), 0, 35),
            garment("hat", Category.HAT, color("黑", Lightness.DARK, warm = false), 0, 30),
        )
        val day = Forecast(8, 15, 6, 0, 8, 8, 15)
        val result = OutfitPicker.pick(closet, StyleSetting.COLOR_SAFE, day, ComfortBias.NEUTRAL, Undertone.UNSET)
        val first = result.outfits.first()
        assertTrue(first.pieceIds.contains("shoes"))
        assertFalse(first.pieceIds.contains("hat"))
        assertTrue(first.wear.contains("配鞋"))
        assertFalse(first.wear.contains("配帽子"))
        val required = OutfitPicker.pick(
            closet,
            StyleSetting.COLOR_SAFE,
            day,
            ComfortBias.NEUTRAL,
            Undertone.UNSET,
            requiredIds = setOf("hat"),
        )
        val worn = required.outfits.first()
        assertTrue(worn.pieceIds.contains("hat"))
        assertTrue(worn.wear.contains("室内"))
        assertTrue(worn.wear.contains("脱掉帽子"))
        assertTrue(worn.lines.any { it.contains("进门脱掉帽子之后") })
        assertFalse(worn.lines.any { it.contains("不因为你选了就改成过") })
    }

    @Test
    fun takingOffTheCoatIndoorsIsJudgedOnItsOwn() {
        val closet = listOf(
            garment("tee", Category.TOP, color("白", Lightness.LIGHT, warm = false), 10, 28, topKind = TopKind.TEE),
            garment("jeans", Category.BOTTOM, color("蓝", Lightness.MID, warm = false), 0, 25, bottomKind = BottomKind.JEANS),
            garment("coat", Category.OUTER, color("黑", Lightness.DARK, warm = false), 0, 16),
            garment("hat", Category.HAT, color("灰", Lightness.MID, warm = false), 0, 30),
        )
        val result = OutfitPicker.pick(
            closet,
            StyleSetting.COLOR_SAFE,
            Forecast(8, 15, 6, 0, 8, 8, 15),
            ComfortBias.NEUTRAL,
            Undertone.UNSET,
        )
        val withCoat = result.outfits.find { it.pieceIds.contains("coat") }
        assertTrue(withCoat != null)
        assertFalse(withCoat!!.pieceIds.contains("hat"))
        assertTrue(withCoat.wear.contains("室内"))
        assertTrue(withCoat.wear.contains("脱掉外套"))
        assertTrue(withCoat.colorPassed)
        assertTrue(withCoat.lines.any { it.contains("进门脱掉外套之后") && it.startsWith("颜色：过") })
    }

    @Test
    fun indoorColorCanFailAfterTheCoatComesOff() {
        val closet = listOf(
            garment("tee", Category.TOP, color("蓝", Lightness.MID, warm = false), 10, 28, topKind = TopKind.TEE),
            garment("jeans", Category.BOTTOM, color("蓝", Lightness.MID, warm = false), 0, 25, bottomKind = BottomKind.JEANS),
            garment("coat", Category.OUTER, color("白", Lightness.LIGHT, warm = false), 0, 16),
        )
        val result = OutfitPicker.pick(
            closet,
            StyleSetting.YOUTHFUL,
            Forecast(8, 15, 6, 0, 8, 8, 15),
            ComfortBias.NEUTRAL,
            Undertone.UNSET,
        )
        val withCoat = result.outfits.find { it.pieceIds.contains("coat") }
        assertTrue(withCoat != null)
        assertFalse(withCoat!!.colorPassed)
        assertTrue(withCoat.lines.any { it.startsWith("颜色：过") && it.contains("出门") })
        assertTrue(withCoat.lines.any { it.startsWith("颜色：不过") && it.contains("进门脱掉外套之后") && it.contains("没有拉开") })
    }

    @Test
    fun saysSoWhenNothingPassesBothGates() {
        val closet = listOf(
            garment("beige", Category.TOP, color("米", Lightness.MID, warm = true), 16, 30),
            garment("brown", Category.BOTTOM, color("棕", Lightness.MID, warm = true), 8, 28),
            garment("gray", Category.SHOES, color("灰", Lightness.MID, warm = false), 0, 35),
        )
        val result = OutfitPicker.pick(
            closet,
            StyleSetting.YOUTHFUL,
            Forecast(8, 15, 6, 0, 8, 8, 15),
            ComfortBias.NEUTRAL,
            Undertone.UNSET,
        )
        assertTrue(result.outfits.isNotEmpty())
        assertTrue(result.outfits.all { it.weatherPassed && !it.colorPassed })
        assertTrue(result.note.contains("没有一套同时过天气和颜色"))
    }

    @Test
    fun layeringShowsSeveralWaysAndHidesTheInnerColor() {
        val closet = listOf(
            garment("tee", Category.TOP, color("红", Lightness.MID, warm = true, saturated = true), 16, 30, topKind = TopKind.SHORT),
            garment("knit", Category.TOP, color("藏青", Lightness.DARK, warm = false), 8, 22, topKind = TopKind.SWEATER),
            garment("jeans", Category.BOTTOM, color("蓝", Lightness.MID, warm = false), 0, 25, bottomKind = BottomKind.JEANS),
        )
        val result = OutfitPicker.pick(
            closet,
            StyleSetting.COLOR_SAFE,
            Forecast(8, 15, 6, 0, 8, 8, 15),
            ComfortBias.NEUTRAL,
            Undertone.UNSET,
        )
        val layered = result.outfits.find { it.pieceIds.contains("tee") && it.pieceIds.contains("knit") }
        assertTrue(layered != null)
        assertTrue(layered!!.wear.contains("里面短袖"))
        assertTrue(layered.wear.contains("外面毛衣"))
        assertTrue(layered.wear.contains("牛仔"))
        assertTrue(layered.colorPassed)
        assertTrue(result.outfits.any { it.pieceIds.contains("tee") && !it.pieceIds.contains("knit") })
        assertTrue(result.note.contains("几种穿法"))
    }

    @Test
    fun weatherFailureStillShowsTheColorVerdict() {
        val closet = listOf(
            garment("black", Category.TOP, color("黑", Lightness.DARK, warm = false), 16, 30),
            garment("blue", Category.BOTTOM, color("蓝", Lightness.MID, warm = false), 16, 28),
        )
        val result = OutfitPicker.pick(
            closet,
            StyleSetting.COLOR_SAFE,
            Forecast(6, 13, 5, 23, 8, 3, 10),
            ComfortBias.NEUTRAL,
            Undertone.UNSET,
            requiredIds = setOf("black", "blue"),
        )
        assertTrue(result.outfits.isNotEmpty())
        assertFalse(result.outfits.first().weatherPassed)
        assertTrue(result.outfits.first().colorPassed)
        assertTrue(result.outfits.first().lines.any { it.startsWith("颜色") })
        assertTrue(result.note.contains("温度只是一项"))
    }

    @Test
    fun everyOutfitKeepsThePieceThatMustBeWorn() {
        val closet = listOf(
            garment("white", Category.TOP, color("白", Lightness.LIGHT, warm = false), 16, 30),
            garment("navy", Category.BOTTOM, color("藏青", Lightness.DARK, warm = false), 8, 28),
            garment("brown", Category.BOTTOM, color("棕", Lightness.MID, warm = true), 8, 28),
            garment("red", Category.SHOES, color("红", Lightness.MID, warm = true, saturated = true), 0, 35),
        )
        val result = OutfitPicker.pick(
            closet,
            StyleSetting.YOUTHFUL,
            Forecast(8, 15, 6, 0, 8, 8, 15),
            ComfortBias.NEUTRAL,
            Undertone.UNSET,
            requiredIds = setOf("brown"),
        )
        assertTrue(result.outfits.isNotEmpty())
        assertTrue(result.outfits.all { it.pieceIds.contains("brown") })
        assertTrue(result.outfits.none { it.pieceIds.contains("navy") })
    }

    @Test
    fun twoRequiredTopsCannotShareOneOutfit() {
        val closet = listOf(
            garment("white", Category.TOP, color("白", Lightness.LIGHT, warm = false), 16, 30),
            garment("beige", Category.TOP, color("米", Lightness.MID, warm = true), 16, 30),
            garment("navy", Category.BOTTOM, color("藏青", Lightness.DARK, warm = false), 8, 28),
        )
        val result = OutfitPicker.pick(
            closet,
            StyleSetting.YOUTHFUL,
            Forecast(8, 15, 6, 0, 8, 8, 15),
            ComfortBias.NEUTRAL,
            Undertone.UNSET,
            requiredIds = setOf("white", "beige"),
        )
        assertTrue(result.outfits.isEmpty())
        assertTrue(result.note.contains("叠不下"))
    }

    @Test
    fun requiredSweaterAndJacketStillGetPantsChosen() {
        val closet = listOf(
            garment("knit", Category.TOP, color("粉", Lightness.MID, warm = true, saturated = true), 8, 22, topKind = TopKind.SWEATER),
            garment("coat", Category.OUTER, color("绿", Lightness.MID, warm = false, saturated = true), 0, 18),
            garment("jeans", Category.BOTTOM, color("蓝", Lightness.MID, warm = false), 0, 25, bottomKind = BottomKind.JEANS),
        )
        val day = Forecast(8, 15, 6, 0, 8, 8, 15)
        val sweaterAndJacket = OutfitPicker.pick(
            closet,
            StyleSetting.COLOR_SAFE,
            day,
            ComfortBias.NEUTRAL,
            Undertone.UNSET,
            requiredIds = setOf("knit", "coat"),
        )
        assertTrue(sweaterAndJacket.outfits.isNotEmpty())
        assertTrue(sweaterAndJacket.outfits.all { it.pieceIds.contains("knit") && it.pieceIds.contains("coat") && it.pieceIds.contains("jeans") })
        assertTrue(sweaterAndJacket.outfits.all { advice ->
            advice.lines.any { it.contains("必穿的毛衣粉、外套绿") && it.contains("不因为你选了就改成过") }
        })
        val allThree = OutfitPicker.pick(
            closet,
            StyleSetting.COLOR_SAFE,
            day,
            ComfortBias.NEUTRAL,
            Undertone.UNSET,
            requiredIds = setOf("knit", "coat", "jeans"),
        )
        assertTrue(allThree.outfits.isNotEmpty())
        assertTrue(allThree.outfits.all { it.pieceIds.contains("knit") && it.pieceIds.contains("coat") && it.pieceIds.contains("jeans") })
    }
}
