package com.jarvis.wardrobe

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

object ForecastParser {
    fun parse(json: String): Forecast {
        val root = JSONObject(json)
        val current = root.optJSONObject("current")
        val daily = root.getJSONObject("daily")
        return Forecast(
            low = daily.getJSONArray("temperature_2m_min").getDouble(0).roundToInt(),
            high = daily.getJSONArray("temperature_2m_max").getDouble(0).roundToInt(),
            feelsLike = (current?.optDouble("apparent_temperature") ?: daily.getJSONArray("temperature_2m_max").getDouble(0)).roundToInt(),
            rainPercent = daily.optJSONArray("precipitation_probability_max")?.optDouble(0) ?.roundToInt() ?: 0,
            windKph = (current?.optDouble("wind_speed_10m") ?: 0.0).roundToInt(),
            morning = daily.optJSONArray("apparent_temperature_min")?.getDouble(0)?.roundToInt()
                ?: daily.getJSONArray("temperature_2m_min").getDouble(0).roundToInt(),
            evening = daily.optJSONArray("apparent_temperature_max")?.getDouble(0)?.roundToInt()
                ?: daily.getJSONArray("temperature_2m_max").getDouble(0).roundToInt(),
        )
    }
}

object GeocodeParser {
    fun parse(json: String): GeoHit? {
        val results = JSONObject(json).optJSONArray("results") ?: return null
        if (results.length() == 0) return null
        val first = results.getJSONObject(0)
        return GeoHit(
            name = first.optString("name"),
            latitude = first.getDouble("latitude"),
            longitude = first.getDouble("longitude"),
        )
    }
}

fun splitSuggestedIds(text: String, marks: Map<String, String>): Pair<String, List<String>> {
    val line = Regex("配上\\s*[:：]\\s*([^\\n]+)").find(text) ?: return text.trim() to emptyList()
    val ids = Regex("衣\\s*([0-9]+)").findAll(line.groupValues[1]).mapNotNull { found ->
        marks["衣${found.groupValues[1]}"]
    }.distinct().toList()
    return text.removeRange(line.range).trim() to ids
}

fun splitOutfitNotes(text: String): Map<Int, String> {
    val marks = Regex("第\\s*([0-9]+)\\s*套").findAll(text).toList()
    if (marks.isEmpty()) return emptyMap()
    return marks.mapIndexedNotNull { index, mark ->
        val number = mark.groupValues[1].toIntOrNull()?.minus(1) ?: return@mapIndexedNotNull null
        val start = mark.range.last + 1
        val end = marks.getOrNull(index + 1)?.range?.first ?: text.length
        val body = text.substring(start, end).trim().trimStart('：', ':', ' ', '\n')
        if (body.isBlank()) null else number to body
    }.toMap()
}

object VisionParser {
    fun answerText(raw: String): String {
        val message = JSONObject(raw).getJSONArray("choices").getJSONObject(0).getJSONObject("message")
        val content = message.optString("content").trim()
        return keepChinese(content).ifBlank { "这次建议没有写成中文。再点一次匹配建议。" }
    }

    private fun chineseCount(text: String): Int = text.count { it in '\u4e00'..'\u9fff' }

    private fun keepChinese(text: String): String =
        text.lines().filter { line ->
            val chinese = chineseCount(line)
            val latin = line.count { it in 'A'..'Z' || it in 'a'..'z' }
            chinese > 0 && chinese >= latin
        }.joinToString("\n").trim()

    fun messageText(raw: String): String {
        val message = JSONObject(raw).getJSONArray("choices").getJSONObject(0).getJSONObject("message")
        val content = message.optString("content").trim()
        val reasoning = message.optString("reasoning_content").trim()
        return when {
            content.contains('{') -> content
            reasoning.contains('{') -> reasoning
            content.isNotBlank() -> content
            else -> reasoning
        }
    }

    fun parseDraft(text: String): Draft? {
        val description = sanitizeCritique(plainDescription(text))
        if (description.isBlank()) return null
        val cleaned = text.trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start >= 0 && end > start) {
            val parsed = runCatching { JSONObject(cleaned.substring(start, end + 1)) }.getOrNull()
            if (parsed != null) {
                return Draft(
                    category = categoryOf(parsed.optString("category")),
                    pattern = patternOf(parsed.optString("pattern")),
                    tempMin = parsed.optInt("tempMin", 10),
                    tempMax = parsed.optInt("tempMax", 25),
                    fearsWet = parsed.optBoolean("fearsWet"),
                    formality = formalityOf(parsed.optString("formality")),
                    description = description,
                    structured = parsed.has("category") || parsed.has("tempMin"),
                    topKind = topKindOf(parsed.optString("topKind")) ?: topKindOf(parsed.optString("category")),
                    bottomKind = bottomKindOf(parsed.optString("bottomKind")) ?: bottomKindOf(parsed.optString("category")),
                )
            }
        }
        return Draft(
            category = Category.OTHER,
            pattern = Pattern.NONE,
            tempMin = 10,
            tempMax = 25,
            fearsWet = false,
            formality = Formality.SMART,
            description = description,
            structured = false,
        )
    }

    fun applyDraft(item: Garment, draft: Draft): Garment {
        val description = sanitizeCritique(draft.description).ifBlank { item.description }
        if (!draft.structured) {
            return item.copy(description = description).withFactsFromDescription()
        }
        return item.copy(
            category = draft.category,
            pattern = draft.pattern,
            tempMin = draft.tempMin,
            tempMax = draft.tempMax,
            fearsWet = draft.fearsWet,
            formality = draft.formality,
            description = description,
            topKind = draft.topKind ?: item.topKind,
            bottomKind = draft.bottomKind ?: item.bottomKind,
            confirmed = false,
            tempTouched = true,
        ).withFactsFromDescription()
    }

    private fun categoryOf(raw: String): Category {
        Category.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }?.let {
            return if (it == Category.DRESS) Category.OTHER else it
        }
        val text = raw.trim()
        return when {
            text.contains("裤") || text.contains("短裤") -> Category.BOTTOM
            text.contains("外套") || text.contains("大衣") || text.contains("夹克") -> Category.OUTER
            text.contains("帽") -> Category.HAT
            text.contains("鞋") || text.contains("靴") -> Category.SHOES
            text.contains("连衣裙") -> Category.OTHER
            text.contains("裙") -> Category.BOTTOM
            text.contains("上衣") || text.contains("衬衫") || text.contains("T恤") || text.contains("卫衣") -> Category.TOP
            else -> Category.OTHER
        }
    }

    private fun patternOf(raw: String): Pattern {
        Pattern.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }?.let { return it }
        val text = raw.trim()
        return when {
            text.contains("大") -> Pattern.BOLD
            text.contains("细") || text.contains("小") || text.contains("条纹") -> Pattern.SMALL
            else -> Pattern.NONE
        }
    }

    private fun formalityOf(raw: String): Formality {
        Formality.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }?.let { return it }
        val text = raw.trim()
        return when {
            text.contains("正式") -> Formality.FORMAL
            text.contains("休闲") -> Formality.CASUAL
            else -> Formality.SMART
        }
    }

    private fun topKindOf(raw: String): TopKind? {
        TopKind.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }?.let { return it }
        val text = raw.trim()
        return when {
            text.contains("内衣") -> TopKind.UNDER
            text.contains("衬衫") -> TopKind.SHIRT
            text.contains("T恤") || text.contains("体恤") -> TopKind.TEE
            text.contains("短袖") -> TopKind.SHORT
            text.contains("卫衣") -> TopKind.HOODIE
            text.contains("毛衣") || text.contains("针织") -> TopKind.SWEATER
            else -> null
        }
    }

    private fun bottomKindOf(raw: String): BottomKind? {
        BottomKind.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }?.let { return it }
        val text = raw.trim()
        return when {
            text.contains("牛仔") -> BottomKind.JEANS
            text.contains("休闲") -> BottomKind.CASUAL
            else -> null
        }
    }

    fun sanitizeCritique(text: String): String {
        val banned = listOf("很适合", "高级", "气质", "显精神", "看起来年轻", "漂亮", "很美")
        return text.lines().filter { line -> banned.none { word -> line.contains(word) } }.joinToString("\n").trim()
    }
}

object VisionRequest {
    private const val describeSystem =
        "你在给衣橱写目录。返回给人读的内容必须是中文。description 必须用中文写完整段，不要输出英文句子。JSON 的键和枚举值保持英文。"

    private const val describePrompt =
        "仔细看这件衣服的照片。多张图是同一件。只返回一个 JSON 对象，不要其他文字。" +
            "description 必须用中文，写成详细的一段：衣服种类、颜色和深浅、领口袖口或裤型、图案、看起来的材质、磨损或细节、适合春、夏、秋、冬里的哪些季节。不要写具体温度。写四到八句。不要用英文。description 里只能是这段正文，不要把 JSON 或代码块写进描述。" +
            "不要写适合、高级、气质、年轻。" +
            "category 用 TOP、BOTTOM、OUTER、HAT、SHOES、OTHER 之一，裤子用 BOTTOM。不要用连衣裙。" +
            "上衣再给 topKind：UNDER 内衣、SHORT 短袖、TEE T恤、SHIRT 衬衫、HOODIE 卫衣、SWEATER 毛衣。长袖衬衫用 SHIRT，圆领T恤用 TEE，不要把 T恤 写成 HOODIE 或 SHORT。裤子再给 bottomKind：JEANS 牛仔、CASUAL 休闲。" +
            "pattern 用 NONE、SMALL、BOLD 之一。tempMin 和 tempMax 是整数。fearsWet 是 true 或 false。" +
            "formality 用 CASUAL、SMART、FORMAL 之一。"

    fun describeBody(model: String, dataUrls: List<String>): String =
        body(model, dataUrls, describePrompt, describeSystem)

    fun checkBody(model: String, dataUrls: List<String>, confirmed: String, system: String): String =
        body(
            model,
            dataUrls,
            "遵守系统要求。不许改已确认的颜色和类别。\n" +
                "已确认：$confirmed\n" +
                "只回答两行，用中文。图文：一致，或图文：不一致并指出哪一张不同。图案：没有文字没写的大图案，或图案：有并指出。不要夸奖。",
            system,
        )

    fun matchSeenBody(model: String, dataUrls: List<String>, system: String, user: String): String =
        body(model, dataUrls, user, system)

    fun matchSeenUser(
        season: Season,
        chosenLines: List<String>,
        alternatives: List<String>,
        taste: String?,
        anchorsOnly: Boolean = false,
        filled: Set<Category> = emptySet(),
    ): String {
        val judge = if (taste.isNullOrBlank()) {
            "用户没有选衣品。你自己判断颜色和这一季合不合适。"
        } else {
            "用户选了衣品。按系统里的衣品判断。"
        }
        val held = listOfNotNull(
            if (Category.TOP in filled) "上衣" else null,
            if (Category.BOTTOM in filled) "裤子" else null,
            if (Category.SHOES in filled) "鞋" else null,
            if (Category.OUTER in filled) "外套" else null,
            if (Category.HAT in filled) "帽子" else null,
        )
        val needsOuter = (season == Season.AUTUMN || season == Season.WINTER) && Category.OUTER !in filled
        val missing = listOfNotNull(
            if (Category.TOP !in filled && Category.OUTER !in filled) "上衣" else null,
            if (Category.BOTTOM !in filled) "裤子" else null,
            if (Category.SHOES !in filled) "鞋" else null,
            if (needsOuter) "这一季的外套" else null,
        )
        val heldLine = if (held.isEmpty()) {
            ""
        } else {
            "用户已经选了${held.joinToString("、")}。这些不要再配另一件，不要再建议别的${held.joinToString("或")}。"
        }
        val missingLine = if (missing.isEmpty()) {
            "衣服已经齐了，不要再从衣橱里加裤子或鞋。"
        } else {
            "先从衣橱里把缺的补上，只补：${missing.joinToString("、")}。只配成一套。"
        }
        val task = "用户点的衣服是必穿，必须留下。$missingLine" +
            "哪怕只是勉强适合，也用这一套。不要先写不合适，也不要叫用户脱掉必穿。" +
            heldLine +
            (if (anchorsOnly) "现在上衣或裤子还不齐，优先把缺的那件补上。" else "已经有的类别不要再补。") +
            "评论只说新补上的那几件。不要把刚配上的衣服再换成另一件。进门脱掉外套后，说的仍是这一套剩下的衣服。"
        val swaps = if (alternatives.isEmpty()) "衣橱里没有其他已确认的衣服可换。" else alternatives.joinToString("\n")
        return "现在是${season.phrase()}。不要按具体温度、体感或降雨判断，只按这个季节看衣服厚薄。描述里如果写了度数，忽略度数。\n" +
            "$judge\n$task\n" +
            "用户点的，图片和下面文字是同一件，按图号对应：\n${chosenLines.joinToString("\n")}\n" +
            "衣橱里可以用来补全的，每件前面有衣编号：\n$swaps\n" +
            "用中文写三到四句。第一句只点名新补上的衣服，用颜色和种类，不要写衣编号。接着写颜色：过或颜色：不过，以及这一季：过或这一季：不过。不要展开评用户已经选好的衣服，不要写身材、空荡、压人，不要长篇，不要再建议换掉。不要夸奖，不要写思考过程，不要写英文。\n" +
            "最后单独一行只写新补上的编号，例如配上：衣2、衣4。这一行不要写进前面的句子。没有新补的就写配上：无。"
    }

    fun reviewUser(season: Season, photoCount: Int, taste: String?): String {
        val judge = if (taste.isNullOrBlank()) {
            "用户没有选衣品。你自己判断这身穿搭。"
        } else {
            "用户选了衣品。按系统里的衣品判断。"
        }
        return "这${photoCount}张是用户相册里的穿搭照片，人已经穿上或衣服已经摆好，不是衣橱单件。按顺序看。\n" +
            "现在是${season.phrase()}。不要按具体温度、体感或降雨判断，只按这个季节看厚薄。\n" +
            "$judge\n" +
            "用中文写四到八句。先写合适，或不合适。不合适就写问题出在哪几件的颜色、版型或这个季节。然后写可以怎么改。不要夸奖，不要写思考过程，不要写英文。"
    }

    fun matchBody(model: String, system: String, user: String): String {
        val root = JSONObject()
            .put("model", model)
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", system))
                    .put(JSONObject().put("role", "user").put("content", user)),
            )
        if (model.startsWith("mimo")) {
            root.put("max_completion_tokens", 2000)
        } else {
            root.put("max_tokens", 2000)
        }
        root.put("thinking", JSONObject().put("type", "disabled"))
        return root.toString()
    }

    fun matchUser(forecast: Forecast, outfitLines: List<String>): String =
        (if (forecast.manual) {
            "天气没读到。按你填的体感 ${forecast.feelsLike}℃。没有降雨数据。\n"
        } else {
            "今天 ${forecast.low}–${forecast.high}℃，体感 ${forecast.feelsLike}℃，降雨 ${forecast.rainPercent}%。\n"
        }) +
            "温度只是其中一项。下面每套都要按衣品写颜色评价，温度不过也要评价颜色。衣品和下面写的「颜色过」不一致时，以衣品为准。不要另起一套，不要改颜色。\n" +
            "标了「必穿」的是用户指定要穿的，不是衣品。必穿不合适就写颜色不过，点名是哪几件必穿冲突。不要因为用户选了这些就改口说能过，也不要顺着用户的审美找理由。必穿合适就照规则写过。\n" +
            outfitLines.joinToString("\n") +
            "\n每一套单独成段，以第1套、第2套开头。帽子不是必须的，只有必穿里点了才戴。有外套或帽子时，进门会脱掉，室内剩下的衣服也要按衣品写颜色。这套里有鞋，就写进这一段，不要漏。先写颜色是否符合衣品，再提温度。不要夸奖，不要写思考过程，不要写英文。"

    private fun body(model: String, dataUrls: List<String>, prompt: String, system: String? = null): String {
        val content = JSONArray()
        dataUrls.forEach { url ->
            content.put(
                JSONObject()
                    .put("type", "image_url")
                    .put("image_url", JSONObject().put("url", url)),
            )
        }
        content.put(JSONObject().put("type", "text").put("text", prompt))
        val messages = JSONArray()
        if (!system.isNullOrBlank()) {
            messages.put(JSONObject().put("role", "system").put("content", system))
        }
        messages.put(JSONObject().put("role", "user").put("content", content))
        val root = JSONObject()
            .put("model", model)
            .put("messages", messages)
        if (model.startsWith("mimo")) {
            root.put("max_completion_tokens", 2000)
        } else {
            root.put("max_tokens", 2000)
        }
        root.put("thinking", JSONObject().put("type", "disabled"))
        return root.toString()
    }
}
