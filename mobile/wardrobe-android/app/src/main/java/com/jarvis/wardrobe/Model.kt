package com.jarvis.wardrobe

enum class Category { TOP, BOTTOM, OUTER, HAT, SHOES, DRESS, OTHER }

enum class TopKind { UNDER, SHORT, TEE, SHIRT, HOODIE, SWEATER }

enum class BottomKind { JEANS, CASUAL }

fun wearableCategories(): List<Category> = Category.entries.filter { it != Category.OTHER && it != Category.DRESS }

data class Profile(
    val heightCm: Int = 170,
    val weightJin: Int = 107,
    val male: Boolean = true,
)

enum class Pattern { NONE, SMALL, BOLD }

enum class Formality { CASUAL, SMART, FORMAL }

enum class StyleSetting { YOUTHFUL, COLOR_SAFE }

enum class Season { SPRING, SUMMER, AUTUMN, WINTER }

enum class ComfortBias { COLDER, NEUTRAL, WARMER }

enum class Undertone { WARM, COOL, UNSET }

enum class Lightness { LIGHT, MID, DARK }

enum class Provider(val model: String, val url: String, val label: String) {
    DEEPSEEK("deepseek-flash", "https://api.deepseek.com/chat/completions", "DeepSeek"),
    MIMO("mimo-v2.6-flash", "https://api.xiaomimimo.com/v1/chat/completions", "MiMo"),
}

data class Rgb(val r: Int, val g: Int, val b: Int)

data class ColorSample(
    val hex: String,
    val name: String,
    val lightness: Lightness,
    val warm: Boolean,
    val saturated: Boolean,
)

data class Garment(
    val id: String,
    val photoPaths: List<String>,
    val category: Category,
    val colors: List<ColorSample>,
    val pattern: Pattern,
    val tempMin: Int,
    val tempMax: Int,
    val fearsWet: Boolean,
    val formality: Formality,
    val confirmed: Boolean,
    val description: String,
    val tempTouched: Boolean = false,
    val topKind: TopKind? = null,
    val bottomKind: BottomKind? = null,
)

data class Forecast(
    val low: Int,
    val high: Int,
    val feelsLike: Int,
    val rainPercent: Int,
    val windKph: Int,
    val morning: Int,
    val evening: Int,
    val manual: Boolean = false,
) {
    companion object {
        fun felt(degrees: Int) = Forecast(degrees, degrees, degrees, 0, 0, degrees, degrees, manual = true)
    }
}

data class GeoHit(val name: String, val latitude: Double, val longitude: Double)

data class Draft(
    val category: Category,
    val pattern: Pattern,
    val tempMin: Int,
    val tempMax: Int,
    val fearsWet: Boolean,
    val formality: Formality,
    val description: String,
    val structured: Boolean = true,
    val topKind: TopKind? = null,
    val bottomKind: BottomKind? = null,
)

data class OutfitAdvice(
    val pieceIds: List<String>,
    val weatherPassed: Boolean,
    val colorPassed: Boolean,
    val lines: List<String>,
    val wear: String = "",
)

data class PickResult(val outfits: List<OutfitAdvice>, val note: String)

fun TopKind.label(): String = when (this) {
    TopKind.UNDER -> "内衣"
    TopKind.SHORT -> "短袖"
    TopKind.TEE -> "T恤"
    TopKind.SHIRT -> "衬衫"
    TopKind.HOODIE -> "卫衣"
    TopKind.SWEATER -> "毛衣"
}

fun BottomKind.label(): String = when (this) {
    BottomKind.JEANS -> "牛仔"
    BottomKind.CASUAL -> "休闲"
}

fun Garment.kindLabel(): String = when {
    category == Category.TOP && topKind != null -> topKind.label()
    category == Category.BOTTOM && bottomKind != null -> bottomKind.label()
    else -> category.label()
}

fun plainDescription(text: String): String {
    val trimmed = text.trim()
    quotedField(trimmed, "description")?.let { return it.trim() }
    quotedField(trimmed, "描述")?.let { return it.trim() }
    if (trimmed.contains("\"category\"") || trimmed.contains("```")) return ""
    return trimmed
}

private fun quotedField(text: String, key: String): String? {
    val mark = Regex("\"$key\"\\s*:\\s*\"").find(text) ?: return null
    val body = StringBuilder()
    var index = mark.range.last + 1
    while (index < text.length) {
        val char = text[index]
        if (char == '\\' && index + 1 < text.length) {
            when (val next = text[index + 1]) {
                'n' -> body.append('\n')
                't' -> body.append('\t')
                '"' -> body.append('"')
                '\\' -> body.append('\\')
                else -> body.append(next)
            }
            index += 2
            continue
        }
        if (char == '"') break
        body.append(char)
        index++
    }
    return body.toString().ifBlank { null }
}

fun Garment.withFactsFromDescription(): Garment {
    val text = plainDescription(description)
    if (text.isBlank()) return if (text == description) this else copy(description = "")
    var next = if (text == description) this else copy(description = text)
    val temps = Regex("(\\d{1,2})\\s*[到至~～\\-–—]\\s*(\\d{1,2})").find(text)
    if (temps != null) {
        val low = temps.groupValues[1].toInt()
        val high = temps.groupValues[2].toInt()
        next = next.copy(tempMin = minOf(low, high), tempMax = maxOf(low, high), tempTouched = true)
    }
    next = when {
        text.contains("不怕湿") -> next.copy(fearsWet = false)
        text.contains("怕湿") || text.contains("遇水") -> next.copy(fearsWet = true)
        else -> next
    }
    next = when {
        text.contains("没有明显花纹") || text.contains("无任何图案") || text.contains("没有图案") ||
            text.contains("无图案") || text.contains("没有大图案") || text.contains("纯色") -> next.copy(pattern = Pattern.NONE)
        text.contains("大图案") || text.contains("印花") || text.contains("大格") -> next.copy(pattern = Pattern.BOLD)
        text.contains("细图案") || text.contains("细条纹") -> next.copy(pattern = Pattern.SMALL)
        else -> next
    }
    next = when {
        text.contains("正式") -> next.copy(formality = Formality.FORMAL)
        text.contains("便服") -> next.copy(formality = Formality.SMART)
        Regex("休闲(?!裤)").containsMatchIn(text) -> next.copy(formality = Formality.CASUAL)
        else -> next
    }
    val named = colorNameFrom(text)
    if (named != null && next.colors.isNotEmpty()) {
        val primary = next.colors.first().copy(name = named, warm = named in setOf("红", "橙", "黄", "棕", "米", "粉"))
        next = next.copy(colors = listOf(primary) + next.colors.drop(1))
    }
    return next.withInferredKind()
}

fun colorNameFrom(text: String): String? {
    val words = listOf(
        "浅雾粉" to "粉", "雾粉" to "粉", "藕粉" to "粉", "裸粉" to "粉", "粉" to "粉",
        "藏青" to "藏青", "墨绿" to "绿", "深绿" to "绿", "军绿" to "绿", "绿" to "绿",
        "橄榄" to "橄榄", "浅蓝" to "蓝", "深蓝" to "蓝", "蓝" to "蓝",
        "米白" to "米", "米色" to "米", "米" to "米", "棕" to "棕", "橙" to "橙", "黄" to "黄",
        "紫" to "紫", "红" to "红", "白" to "白", "黑" to "黑", "灰" to "灰",
    )
    return words.mapNotNull { (word, name) ->
        val at = text.indexOf(word)
        if (at < 0) null else Triple(at, word.length, name)
    }.minWithOrNull(compareBy<Triple<Int, Int, String>> { it.first }.thenByDescending { it.second })?.third
}

fun Garment.withInferredKind(): Garment {
    val inferredTop = if (category == Category.TOP) inferTopKind(description) else null
    val nextTop = when {
        category != Category.TOP -> null
        inferredTop != null -> inferredTop
        else -> topKind
    }
    val nextBottom = if (category == Category.BOTTOM) bottomKind ?: inferBottomKind(description) else null
    if (nextTop == topKind && nextBottom == bottomKind) return this
    return copy(topKind = nextTop, bottomKind = nextBottom)
}

fun inferTopKind(description: String): TopKind? = when {
    description.contains("内衣") || description.contains("打底") -> TopKind.UNDER
    description.contains("卫衣") -> TopKind.HOODIE
    description.contains("衬衫") -> TopKind.SHIRT
    description.contains("T恤") || description.contains("体恤") -> TopKind.TEE
    description.contains("毛衣") || description.contains("针织") -> TopKind.SWEATER
    description.contains("短袖") -> TopKind.SHORT
    else -> null
}

fun inferBottomKind(description: String): BottomKind? = when {
    description.contains("牛仔") -> BottomKind.JEANS
    description.contains("休闲裤") || description.contains("西裤") || description.contains("运动裤") || description.contains("卡其") -> BottomKind.CASUAL
    else -> null
}

fun Category.label(): String = when (this) {
    Category.TOP -> "上衣"
    Category.BOTTOM -> "裤子"
    Category.OUTER -> "外套"
    Category.HAT -> "帽子"
    Category.SHOES -> "鞋"
    Category.DRESS -> "连衣裙"
    Category.OTHER -> "未分类"
}

fun Formality.label(): String = when (this) {
    Formality.CASUAL -> "休闲"
    Formality.SMART -> "便服"
    Formality.FORMAL -> "正式"
}

fun StyleSetting.label(): String = when (this) {
    StyleSetting.YOUTHFUL -> "显年轻"
    StyleSetting.COLOR_SAFE -> "只保颜色不错"
}

fun Season.label(): String = when (this) {
    Season.SPRING -> "春"
    Season.SUMMER -> "夏"
    Season.AUTUMN -> "秋"
    Season.WINTER -> "冬"
}

fun Season.phrase(): String = when (this) {
    Season.SPRING -> "春天"
    Season.SUMMER -> "夏天"
    Season.AUTUMN -> "秋天"
    Season.WINTER -> "冬天"
}

fun currentSeason(): Season = when (java.time.LocalDate.now().monthValue) {
    in 3..5 -> Season.SPRING
    in 6..8 -> Season.SUMMER
    in 9..11 -> Season.AUTUMN
    else -> Season.WINTER
}

fun systemPrompt(profile: Profile, taste: String?): String =
    "穿衣的人：${if (profile.male) "男性" else "女性"}，身高 ${profile.heightCm} 厘米，体重 ${profile.weightJin} 斤。不要推荐连衣裙。\n" +
        "返回给人读的内容必须是中文。不要输出思考过程，不要写英文句子。\n" +
        if (taste.isNullOrBlank()) {
            "用户没有指定衣品。判断这套搭配合不合适。不合适就指出问题出在哪里，并建议换什么。不要夸奖。"
        } else {
            "衣品：$taste"
        }

object TastePrompt {
    const val YOUTHFUL =
        "核对这套衣服时，只看已经确认的颜色和图案，判断它会不会显老。不要改颜色。" +
            "上下身的明度要拉开：一件浅、一件深，或同色系里深浅差得开。" +
            "不要全身都是相近的米、棕、灰，远看糊成一块。" +
            "不要紫配绿。不要高饱和的粉配橙。" +
            "深咖啡、土灰、大面积深紫、大面积亮绿会把气色压暗；旁边有白或浅色把脸提亮时，可以过。" +
            "一套里要有一块干净的颜色：白、米、红、蓝、粉，或浅的绿。" +
            "饱和度要齐：不要一边是雾色、另一边是荧光。不要写夸奖。"

    const val COLOR_SAFE =
        "只核对颜色有没有搭错。不要改已确认的颜色。" +
            "有名字的颜色不超过三个。黑、白、灰、米、藏青不当作抢色。大图案最多一块。" +
            "对比色是粉对绿、红对绿、橙对蓝、黄对紫。它们可以同时出现，但必须三条都满足，少一条就写颜色不过。" +
            "第一，两色饱和度同一档：都发灰，或都鲜亮。一边发灰、一边又深又重，算脏。浅雾粉配墨绿就是这种。" +
            "第二，明度要么都浅，要么都深；若一深一浅，浅的那件只能是小配饰。毛衣和外套是两件衣服，领口露出的粉也算这件毛衣，不能写成小配饰。" +
            "第三，不要接近一半对一半。" +
            "另外这些高饱和对直接不过，不论面积：亮粉配亮绿、大红配大绿、亮粉配橙、紫配绿、亮黄配亮紫。" +
            "不要用面积小、饱和度低、内搭被盖住，把上面任何一条说成过。" +
            "先写颜色过或不过，再写这一季合不合适。不要夸奖。"
}

fun ComfortBias.label(): String = when (this) {
    ComfortBias.COLDER -> "怕冷"
    ComfortBias.NEUTRAL -> "标准"
    ComfortBias.WARMER -> "怕热"
}

fun Undertone.label(): String = when (this) {
    Undertone.WARM -> "暖"
    Undertone.COOL -> "冷"
    Undertone.UNSET -> "先不填"
}

fun Pattern.label(): String = when (this) {
    Pattern.NONE -> "没有大图案"
    Pattern.SMALL -> "细图案"
    Pattern.BOLD -> "大图案"
}

fun garmentBrief(piece: Garment): String {
    val base = "${piece.kindLabel()}，主色 ${piece.colors.first().name}，${piece.pattern.label()}"
    val note = piece.description.trim()
    return if (note.isEmpty()) base else "$base。描述：$note"
}

fun defaultBand(category: Category): Pair<Int, Int> = when (category) {
    Category.TOP -> 16 to 30
    Category.BOTTOM -> 8 to 28
    Category.OUTER -> -2 to 16
    Category.HAT -> -5 to 28
    Category.SHOES -> 0 to 35
    Category.DRESS -> 18 to 32
    Category.OTHER -> 10 to 25
}
