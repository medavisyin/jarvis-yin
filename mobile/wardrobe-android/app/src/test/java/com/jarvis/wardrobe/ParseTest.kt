package com.jarvis.wardrobe

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParseTest {
    @Test
    fun parsesOpenMeteoForecast() {
        val forecast = ForecastParser.parse(
            """
            {
              "current": {"apparent_temperature": 6.2, "wind_speed_10m": 11.4},
              "daily": {
                "temperature_2m_max": [15.4],
                "temperature_2m_min": [8.2],
                "apparent_temperature_max": [14.0],
                "apparent_temperature_min": [5.5],
                "precipitation_probability_max": [10]
              }
            }
            """.trimIndent(),
        )
        assertEquals(8, forecast.low)
        assertEquals(15, forecast.high)
        assertEquals(6, forecast.feelsLike)
        assertEquals(10, forecast.rainPercent)
        assertEquals(11, forecast.windKph)
        assertEquals(6, forecast.morning)
        assertEquals(14, forecast.evening)
    }

    @Test
    fun parsesTheFirstGeocodeHit() {
        val hit = GeocodeParser.parse(
            """{"results":[{"name":"上海","latitude":31.23,"longitude":121.47}]}""",
        )
        assertEquals(31.23, hit!!.latitude, 0.001)
        assertEquals("上海", hit.name)
    }

    @Test
    fun parsesAFencedVisionDraftWithoutTouchingConfirmedColors() {
        val draft = VisionParser.parseDraft(
            """
            好的。
            ```json
            {"category":"TOP","pattern":"NONE","tempMin":18,"tempMax":30,"fearsWet":false,"formality":"SMART","description":"平铺的白短袖，没有大图案。"}
            ```
            """.trimIndent(),
        )!!
        assertEquals(Category.TOP, draft.category)
        assertEquals("平铺的白短袖，没有大图案。", draft.description)
        val item = garment(
            "top",
            Category.OTHER,
            color("藏青", Lightness.DARK, warm = false),
            1,
            2,
        )
        val updated = VisionParser.applyDraft(item, draft)
        assertEquals(Category.TOP, updated.category)
        assertEquals("白", updated.colors.first().name)
        assertEquals(18, updated.tempMin)
        assertFalse(updated.confirmed)
    }

    @Test
    fun prettyJsonKeepsOnlyTheDescriptionParagraph() {
        val raw = """
            ```json
            {
              "category": "OUTER",
              "description": "这是一件深紫色的长袖拉链外套。
            衣服表面为纯色。适合春季和秋季。",
              "pattern": "NONE",
              "tempMin": 10,
              "tempMax": 20,
              "fearsWet": true,
              "formality": "CASUAL"
            }
            ```
        """.trimIndent()
        val text = plainDescription(raw)
        assertTrue(text.startsWith("这是一件深紫色的长袖拉链外套"))
        assertTrue(text.contains("适合春季和秋季"))
        assertFalse(text.contains("tempMin"))
        assertFalse(text.contains("category"))
        assertFalse(text.contains("```"))
        val updated = garment("coat", Category.OUTER, color("紫", Lightness.DARK, warm = false), 10, 20)
            .copy(description = raw)
            .withFactsFromDescription()
        assertEquals(text.trim(), updated.description.trim())
        assertFalse(VisionParser.parseDraft(raw)!!.description.contains("tempMin"))
    }

    @Test
    fun rejectsADraftThatIsNotJson() {
        assertNull(VisionParser.parseDraft("这件看起来很高级"))
    }

    @Test
    fun keepsAChineseCatalogAndTheLongDescription() {
        val draft = VisionParser.parseDraft(
            """
            {"category":"裤子","pattern":"SMALL","tempMin":8,"tempMax":26,"fearsWet":false,"formality":"CASUAL","description":"这是一条中深蓝色牛仔裤。裤脚有一圈磨白。面料看起来是棉，没有大花纹。腰部是正常松紧。"}
            """.trimIndent(),
        )!!
        assertEquals(Category.BOTTOM, draft.category)
        assertEquals(Pattern.SMALL, draft.pattern)
        assertTrue(draft.description.contains("磨白"))
        assertTrue(draft.description.contains("面料看起来是棉"))
        assertTrue(draft.structured)
    }

    @Test
    fun proseWithoutJsonBecomesTheDescriptionAndDoesNotResetTheCategory() {
        val draft = VisionParser.parseDraft("这是一条中深蓝色牛仔裤。裤脚有一圈磨白。没有大花纹。")!!
        assertFalse(draft.structured)
        assertTrue(draft.description.contains("磨白"))
        val item = garment("pants", Category.BOTTOM, color("藏青", Lightness.DARK, warm = false), 8, 28)
        val updated = VisionParser.applyDraft(item, draft)
        assertEquals(Category.BOTTOM, updated.category)
        assertEquals(8, updated.tempMin)
        assertTrue(updated.description.contains("磨白"))
    }

    @Test
    fun readsTheAnswerFromReasoningWhenContentIsEmpty() {
        val inner = """{"category":"TOP","description":"白色短袖，圆领，棉质，没有图案。"}"""
        val raw = JSONObject()
            .put(
                "choices",
                JSONArray().put(
                    JSONObject().put(
                        "message",
                        JSONObject().put("content", "").put("reasoning_content", inner),
                    ),
                ),
            )
            .toString()
        val text = VisionParser.messageText(raw)
        assertTrue(text.contains("白色短袖"))
        assertEquals("白色短袖，圆领，棉质，没有图案。", VisionParser.parseDraft(text)!!.description)
    }

    @Test
    fun describeRequestAsksForADetailedDescription() {
        val body = VisionRequest.describeBody("deepseek-flash", listOf("data:image/jpeg;base64,abc"))
        assertTrue(body.contains("详细"))
    }

    @Test
    fun describeRequestAsksForJsonAndForbidsPraise() {
        val body = VisionRequest.describeBody("deepseek-flash", listOf("data:image/jpeg;base64,abc"))
        assertTrue(body.contains("deepseek-flash"))
        assertTrue(body.contains("data:image/jpeg;base64,abc"))
        assertTrue(body.contains("不要写"))
        assertTrue(body.contains("高级"))
        assertTrue(body.contains("\"role\":\"system\""))
        assertTrue(body.contains("必须是中文"))
    }

    @Test
    fun checkRequestForbidsChangingConfirmedColors() {
        val body = VisionRequest.checkBody(
            "mimo-v2.6-flash",
            listOf("data:image/jpeg;base64,abc"),
            "类别：上衣。主色：藏青。",
            systemPrompt(Profile(), TastePrompt.COLOR_SAFE),
        )
        assertTrue(body.contains("不许改"))
        assertTrue(body.contains("藏青"))
        assertTrue(body.contains("107"))
        assertTrue(body.contains("不超过三个"))
        assertTrue(body.contains("mimo-v2.6-flash"))
    }

    @Test
    fun matchRequestUsesProfileAndTasteAsTheSystemPrompt() {
        val system = systemPrompt(Profile(), TastePrompt.YOUTHFUL)
        val body = VisionRequest.matchBody(
            "deepseek-flash",
            system,
            VisionRequest.matchUser(Forecast(6, 13, 5, 23, 8, 3, 10), listOf("第1套：裤子，主色 蓝。")),
        )
        assertTrue(body.contains("\"role\":\"system\""))
        assertTrue(body.contains("男性"))
        assertTrue(body.contains("170"))
        assertTrue(body.contains("107"))
        assertTrue(body.contains("不要全身都是相近的米"))
        assertTrue(body.contains("第1套"))
        assertTrue(body.contains("以衣品为准"))
        assertTrue(body.contains("不要因为用户选了这些就改口说能过"))
        assertTrue(body.contains("点名是哪几件必穿冲突"))
        val seenSystem = systemPrompt(Profile(), null)
        assertTrue(seenSystem.contains("没有指定衣品"))
        assertFalse(seenSystem.contains("衣品："))
        val seenUser = VisionRequest.matchSeenUser(
            Season.AUTUMN,
            listOf("图1：衬衫，主色 蓝"),
            listOf("牛仔裤，主色 黑"),
            null,
        )
        assertTrue(seenUser.contains("秋天"))
        assertTrue(seenUser.contains("不要按具体温度"))
        assertTrue(seenUser.contains("没有选衣品"))
        assertTrue(seenUser.contains("先从衣橱里把缺的"))
        assertTrue(seenUser.contains("勉强适合"))
        assertTrue(seenUser.contains("不要把刚配上的衣服再换成另一件"))
        assertTrue(seenUser.contains("不要再建议换掉"))
        assertTrue(seenUser.contains("配上：衣2、衣4"))
        val (shown, picked) = splitSuggestedIds("粉色毛衣配深灰裤子。\n配上：衣2、衣4", mapOf("衣2" to "jeans", "衣4" to "shoes"))
        assertEquals("粉色毛衣配深灰裤子。", shown)
        assertEquals(listOf("jeans", "shoes"), picked)
        assertTrue(seenUser.contains("图1"))
        val anchored = VisionRequest.matchSeenUser(
            Season.AUTUMN,
            listOf("图1：外套，主色 紫"),
            listOf("牛仔裤，主色 蓝"),
            null,
            anchorsOnly = true,
        )
        assertTrue(anchored.contains("必穿"))
        assertTrue(anchored.contains("优先把缺的那件补上"))
        assertTrue(anchored.contains("不要把刚配上的衣服再换成另一件"))
        val held = VisionRequest.matchSeenUser(
            Season.AUTUMN,
            listOf("图1：牛仔，主色 蓝", "图2：鞋，主色 灰"),
            listOf("卫衣，主色 黑"),
            null,
            filled = setOf(Category.BOTTOM, Category.SHOES),
        )
        assertTrue(held.contains("已经选了裤子、鞋"))
        assertTrue(held.contains("不要再配另一件"))
        assertTrue(held.contains("只补：上衣、这一季的外套"))
        assertFalse(held.contains("只补：上衣、裤子、鞋"))
        val review = VisionRequest.reviewUser(Season.AUTUMN, 2, null)
        assertTrue(review.contains("相册"))
        assertTrue(review.contains("没有选衣品"))
        assertTrue(review.contains("不合适"))
        assertFalse(review.contains("必穿"))
        val seen = VisionRequest.matchSeenBody("mimo-v2.6-flash", listOf("data:image/jpeg;base64,abc"), seenSystem, seenUser)
        assertTrue(seen.contains("image_url"))
        assertTrue(seen.contains("\"type\":\"disabled\""))
        val deepseek = VisionRequest.matchSeenBody("deepseek-flash", listOf("data:image/jpeg;base64,abc"), seenSystem, seenUser)
        assertTrue(deepseek.contains("\"type\":\"disabled\""))
        val felt = VisionRequest.matchUser(Forecast.felt(7), listOf("第1套：裤子，主色 蓝。"))
        assertTrue(felt.contains("按你填的体感 7℃"))
        assertTrue(felt.contains("没有降雨数据"))
        assertTrue(body.contains("必须是中文"))
        val mimo = VisionRequest.matchBody("mimo-v2.6-flash", system, "写建议")
        assertTrue(mimo.contains("\"type\":\"disabled\""))
    }

    @Test
    fun suggestionSplitsOntoEachOutfit() {
        val notes = splitOutfitNotes("第1套：粉和黑过。\n第2套：鞋是灰的，温度过。")
        assertEquals("粉和黑过。", notes[0])
        assertEquals("鞋是灰的，温度过。", notes[1])
    }

    @Test
    fun suggestionDropsEnglishReasoningAndKeepsChinese() {
        val raw = JSONObject()
            .put(
                "choices",
                JSONArray().put(
                    JSONObject().put(
                        "message",
                        JSONObject()
                            .put("content", "The task: evaluate color in English.\n第1套：颜色不过。浅雾粉和墨绿不在同一档。")
                            .put("reasoning_content", "Color check: pink versus green fails."),
                    ),
                ),
            )
            .toString()
        val text = VisionParser.answerText(raw)
        assertTrue(text.contains("颜色不过"))
        assertFalse(text.contains("The task"))
        assertFalse(text.contains("Color check"))
    }

    @Test
    fun suggestionDropsChineseReasoningAndKeepsTheAnswer() {
        val raw = JSONObject()
            .put(
                "choices",
                JSONArray().put(
                    JSONObject().put(
                        "message",
                        JSONObject()
                            .put("content", "这套不合适。浅蓝色裤子和深紫色外套不协调。建议换成衣橱里的深蓝色修身牛仔裤。")
                            .put("reasoning_content", "要优先点名一件。回答要4-8句。不要夸奖。可以写：这套不合适。最终要简洁。"),
                    ),
                ),
            )
            .toString()
        val text = VisionParser.answerText(raw)
        assertTrue(text.contains("建议换成衣橱里的深蓝色修身牛仔裤"))
        assertFalse(text.contains("4-8"))
        assertFalse(text.contains("最终要简洁"))
        assertFalse(text.contains("不要夸奖"))
    }

    @Test
    fun critiqueDropsPraiseLines() {
        val clean = VisionParser.sanitizeCritique("图文：一致\n看起来年轻，很适合你\n图案：没有文字没写的大图案")
        assertFalse(clean.contains("看起来年轻"))
        assertTrue(clean.contains("图文：一致"))
        assertTrue(clean.contains("图案：没有"))
    }

    @Test
    fun briefKeepsTheDescriptionTheUserWrote() {
        val item = garment(
            "top",
            Category.TOP,
            color("白", Lightness.LIGHT, warm = false),
            16,
            30,
        ).copy(description = "袖口有一点磨白")
        val brief = garmentBrief(item)
        assertTrue(brief.contains("上衣"))
        assertTrue(brief.contains("袖口有一点磨白"))
        val blank = garmentBrief(item.copy(description = "  "))
        assertFalse(blank.contains("描述"))
    }

    @Test
    fun wardrobeJsonRoundTripsChineseFields() {
        val item = garment(
            "a",
            Category.HAT,
            color("米", Lightness.LIGHT, warm = true),
            0,
            20,
        ).copy(photoPaths = listOf("photos/a.jpg", "photos/a-2.jpg"), description = "浅色帽子", confirmed = true)
        val decoded = WardrobeJson.decode(WardrobeJson.encode(listOf(item)))
        assertEquals(1, decoded.size)
        assertEquals(listOf("photos/a.jpg", "photos/a-2.jpg"), decoded[0].photoPaths)
        assertEquals("浅色帽子", decoded[0].description)
        assertEquals("米", decoded[0].colors[0].name)
        assertTrue(decoded[0].confirmed)
    }
}
