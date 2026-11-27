package com.jarvis.wardrobe

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdviceTest {
    @Test
    fun existingDescriptionsFillHoodieAndJeans() {
        val hoodie = garment("hoodie", Category.TOP, color("黑", Lightness.DARK, warm = false), 8, 20)
            .copy(description = "黑色半拉链长袖带帽卫衣")
            .withInferredKind()
        val jeans = garment("jeans", Category.BOTTOM, color("蓝", Lightness.MID, warm = false), 10, 22)
            .copy(description = "浅蓝色水洗牛仔裤")
            .withInferredKind()
        assertTrue(hoodie.topKind == TopKind.HOODIE)
        assertTrue(jeans.bottomKind == BottomKind.JEANS)
    }

    private val mild = Forecast(
        low = 8,
        high = 15,
        feelsLike = 6,
        rainPercent = 10,
        windKph = 12,
        morning = 8,
        evening = 15,
    )

    @Test
    fun youthfulOutfitPassesWhenContrastAndOneCleanColorHold() {
        val outfit = listOf(
            garment("top", Category.TOP, color("白", Lightness.LIGHT, warm = false), 16, 30),
            garment("bottom", Category.BOTTOM, color("藏青", Lightness.DARK, warm = false), 8, 28),
            garment("shoes", Category.SHOES, color("红", Lightness.MID, warm = true, saturated = true), 0, 35),
        )
        val advice = Advice.judge(outfit, StyleSetting.YOUTHFUL, mild, ComfortBias.NEUTRAL, Undertone.UNSET)
        assertTrue(advice.weatherPassed)
        assertTrue(advice.colorPassed)
        assertTrue(advice.lines.any { it.contains("天气：过") && it.contains("8–15℃") && it.contains("体感 6℃") })
        assertTrue(advice.lines.any { it.contains("颜色：过") && it.contains("这套规则下没有违规") })
        assertNoPraise(advice)
    }

    @Test
    fun muddyBeigeFailsYouthfulAndNamesThePieces() {
        val outfit = listOf(
            garment("top", Category.TOP, color("米", Lightness.MID, warm = true), 16, 30),
            garment("bottom", Category.BOTTOM, color("棕", Lightness.MID, warm = true), 8, 28),
            garment("shoes", Category.SHOES, color("灰", Lightness.MID, warm = false), 0, 35),
        )
        val advice = Advice.judge(outfit, StyleSetting.YOUTHFUL, mild, ComfortBias.NEUTRAL, Undertone.UNSET)
        assertTrue(advice.weatherPassed)
        assertFalse(advice.colorPassed)
        val color = advice.lines.first { it.startsWith("颜色：不过") }
        assertTrue(color.contains("米"))
        assertTrue(color.contains("棕"))
        assertTrue(color.contains("没有拉开") || color.contains("一块"))
        assertNoPraise(advice)
    }

    @Test
    fun purpleWithGreenAndHotPinkWithOrangeFail() {
        val purple = Advice.judge(
            listOf(
                garment("top", Category.TOP, color("紫", Lightness.DARK, warm = false, saturated = true), 16, 30),
                garment("bottom", Category.BOTTOM, color("绿", Lightness.MID, warm = false, saturated = true), 8, 28),
            ),
            StyleSetting.YOUTHFUL,
            mild,
            ComfortBias.NEUTRAL,
            Undertone.UNSET,
        )
        assertTrue(purple.lines.any { it.contains("紫和绿") })

        val pink = Advice.judge(
            listOf(
                garment("top", Category.TOP, color("白", Lightness.LIGHT, warm = false), 16, 30),
                garment("bottom", Category.BOTTOM, color("藏青", Lightness.DARK, warm = false), 8, 28),
                garment("shoes", Category.SHOES, color("粉", Lightness.LIGHT, warm = true, saturated = true), 0, 35),
                garment("hat", Category.HAT, color("橙", Lightness.MID, warm = true, saturated = true), -5, 28),
            ),
            StyleSetting.YOUTHFUL,
            mild,
            ComfortBias.NEUTRAL,
            Undertone.UNSET,
        )
        assertTrue(pink.lines.any { it.contains("亮粉和橙") })
    }

    @Test
    fun mutedPinkUnderDarkGreenFailsEvenWhenThePinkIsCovered() {
        val advice = Advice.judge(
            listOf(
                garment("knit", Category.TOP, color("粉", Lightness.LIGHT, warm = true), 10, 20, topKind = TopKind.SWEATER),
                garment("coat", Category.OUTER, color("绿", Lightness.DARK, warm = false), 0, 15),
                garment("jeans", Category.BOTTOM, color("蓝", Lightness.MID, warm = false), 0, 25),
            ),
            StyleSetting.COLOR_SAFE,
            mild,
            ComfortBias.NEUTRAL,
            Undertone.UNSET,
            coveredIds = setOf("knit"),
        )
        assertFalse(advice.colorPassed)
        assertTrue(advice.lines.any { it.startsWith("颜色：不过") && it.contains("粉") && it.contains("绿") })
    }

    @Test
    fun pastelPinkAndPaleGreenStayWithinOneBand() {
        val advice = Advice.judge(
            listOf(
                garment("top", Category.TOP, color("粉", Lightness.LIGHT, warm = true), 16, 30),
                garment("bottom", Category.BOTTOM, color("绿", Lightness.LIGHT, warm = false), 10, 28),
            ),
            StyleSetting.COLOR_SAFE,
            mild,
            ComfortBias.NEUTRAL,
            Undertone.UNSET,
        )
        assertTrue(advice.colorPassed)
    }

    @Test
    fun descriptionSuppliesTheColorRangeAndKind() {
        val piece = garment("knit", Category.TOP, color("灰", Lightness.LIGHT, warm = false), 16, 24)
            .copy(description = "浅雾粉色毛衣，适合8到20摄氏度，遇水会透，没有明显花纹。")
            .withFactsFromDescription()
        assertTrue(piece.colors.first().name == "粉")
        assertTrue(piece.tempMin == 8 && piece.tempMax == 20)
        assertTrue(piece.fearsWet)
        assertTrue(piece.pattern == Pattern.NONE)
        assertTrue(piece.topKind == TopKind.SWEATER)
    }

    @Test
    fun crewNeckTeeIsNotMarkedAsAHoodie() {
        val piece = garment("tee", Category.TOP, color("白", Lightness.LIGHT, warm = false), 16, 28, topKind = TopKind.HOODIE)
            .copy(description = "这是一件长袖圆领T恤，主色调为白色。")
            .withInferredKind()
        assertTrue(piece.topKind == TopKind.TEE)
    }

    @Test
    fun longSleeveShirtIsNotMarkedAsShortSleeve() {
        val piece = garment("shirt", Category.TOP, color("蓝", Lightness.DARK, warm = false), 10, 22, topKind = TopKind.SHORT)
            .copy(description = "这是一件长袖衬衫，主体为深蓝色。")
            .withInferredKind()
        assertTrue(piece.topKind == TopKind.SHIRT)
    }

    @Test
    fun fourCompetingColorsFailTheSafeSetting() {
        val outfit = listOf(
            garment("top", Category.TOP, color("红", Lightness.MID, warm = true, saturated = true), 16, 30),
            garment("bottom", Category.BOTTOM, color("蓝", Lightness.DARK, warm = false, saturated = true), 8, 28),
            garment("outer", Category.OUTER, color("黄", Lightness.LIGHT, warm = true, saturated = true), -2, 16),
            garment("shoes", Category.SHOES, color("绿", Lightness.MID, warm = false, saturated = true), 0, 35),
        )
        val advice = Advice.judge(outfit, StyleSetting.COLOR_SAFE, mild, ComfortBias.NEUTRAL, Undertone.UNSET)
        assertFalse(advice.colorPassed)
        assertTrue(advice.lines.any { it.contains("四个颜色") })
    }

    @Test
    fun twoBoldPatternsFail() {
        val outfit = listOf(
            garment("top", Category.TOP, color("白", Lightness.LIGHT, warm = false), 16, 30, pattern = Pattern.BOLD),
            garment("bottom", Category.BOTTOM, color("藏青", Lightness.DARK, warm = false), 8, 28, pattern = Pattern.BOLD),
        )
        val advice = Advice.judge(outfit, StyleSetting.COLOR_SAFE, mild, ComfortBias.NEUTRAL, Undertone.UNSET)
        assertTrue(advice.lines.any { it.contains("大图案") })
    }

    @Test
    fun rainRejectsWetSensitiveShoesAndAHotDayRejectsTheCoat() {
        val wet = Advice.judge(
            listOf(
                garment("top", Category.TOP, color("白", Lightness.LIGHT, warm = false), 16, 30),
                garment("bottom", Category.BOTTOM, color("藏青", Lightness.DARK, warm = false), 8, 28),
                garment("shoes", Category.SHOES, color("棕", Lightness.DARK, warm = true), 0, 35, fearsWet = true),
            ),
            StyleSetting.COLOR_SAFE,
            mild.copy(rainPercent = 60),
            ComfortBias.NEUTRAL,
            Undertone.UNSET,
        )
        assertFalse(wet.weatherPassed)
        assertTrue(wet.lines.any { it.contains("怕湿") && it.contains("60%") })

        val hot = Advice.judge(
            listOf(
                garment("outer", Category.OUTER, color("藏青", Lightness.DARK, warm = false), -2, 15),
                garment("top", Category.TOP, color("白", Lightness.LIGHT, warm = false), 16, 22),
                garment("bottom", Category.BOTTOM, color("藏青", Lightness.DARK, warm = false), 8, 20),
            ),
            StyleSetting.COLOR_SAFE,
            Forecast(28, 33, 34, 0, 5, 28, 33),
            ComfortBias.NEUTRAL,
            Undertone.UNSET,
        )
        assertFalse(hot.weatherPassed)
        assertTrue(hot.lines.any { it.contains("33℃") })
    }

    @Test
    fun feelingColderShiftsTheRangeTheAdviceQuotes() {
        val outfit = listOf(
            garment("outer", Category.OUTER, color("藏青", Lightness.DARK, warm = false), -2, 16),
            garment("top", Category.TOP, color("白", Lightness.LIGHT, warm = false), 10, 24),
            garment("bottom", Category.BOTTOM, color("藏青", Lightness.DARK, warm = false), 0, 24),
        )
        val advice = Advice.judge(
            outfit,
            StyleSetting.COLOR_SAFE,
            Forecast(12, 18, 12, 0, 8, 12, 18),
            ComfortBias.COLDER,
            Undertone.UNSET,
        )
        assertTrue(advice.weatherPassed)
        assertTrue(advice.lines.any { it.contains("怕冷") && it.contains("8–14℃") })
    }

    @Test
    fun wideSwingWithoutALayerFails() {
        val advice = Advice.judge(
            listOf(
                garment("top", Category.TOP, color("白", Lightness.LIGHT, warm = false), 8, 26),
                garment("bottom", Category.BOTTOM, color("藏青", Lightness.DARK, warm = false), 0, 26),
            ),
            StyleSetting.COLOR_SAFE,
            Forecast(8, 20, 14, 0, 6, 8, 20),
            ComfortBias.NEUTRAL,
            Undertone.UNSET,
        )
        assertFalse(advice.weatherPassed)
        assertTrue(advice.lines.any { it.contains("能脱掉的外套") })
    }

    @Test
    fun warmUndertoneRejectsALargeCoolColor() {
        val advice = Advice.judge(
            listOf(
                garment("top", Category.TOP, color("蓝", Lightness.MID, warm = false, saturated = true), 16, 30),
                garment("bottom", Category.BOTTOM, color("米", Lightness.MID, warm = true), 8, 28),
            ),
            StyleSetting.COLOR_SAFE,
            mild,
            ComfortBias.NEUTRAL,
            Undertone.WARM,
        )
        assertTrue(advice.lines.any { it.contains("暖调") && it.contains("冷色") })
    }

    private fun assertNoPraise(advice: OutfitAdvice) {
        val text = advice.lines.joinToString("\n")
        listOf("很适合", "高级", "气质", "显精神", "看起来年轻", "漂亮", "很美").forEach {
            assertFalse(text.contains(it))
        }
    }
}

internal fun color(
    name: String,
    lightness: Lightness,
    warm: Boolean,
    saturated: Boolean = false,
) = ColorSample(
    hex = "#888888",
    name = name,
    lightness = lightness,
    warm = warm,
    saturated = saturated,
)

internal fun garment(
    id: String,
    category: Category,
    sample: ColorSample,
    tempMin: Int,
    tempMax: Int,
    pattern: Pattern = Pattern.NONE,
    formality: Formality = Formality.SMART,
    fearsWet: Boolean = false,
    confirmed: Boolean = true,
    topKind: TopKind? = null,
    bottomKind: BottomKind? = null,
) = Garment(
    id = id,
    photoPaths = emptyList(),
    category = category,
    colors = listOf(sample),
    pattern = pattern,
    tempMin = tempMin,
    tempMax = tempMax,
    fearsWet = fearsWet,
    formality = formality,
    confirmed = confirmed,
    description = "",
    topKind = topKind,
    bottomKind = bottomKind,
)
