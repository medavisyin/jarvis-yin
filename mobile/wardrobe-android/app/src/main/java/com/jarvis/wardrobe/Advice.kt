package com.jarvis.wardrobe

object Advice {
    private val large = setOf(Category.TOP, Category.BOTTOM, Category.OUTER, Category.DRESS)
    private val neutrals = setOf("黑", "白", "灰")
    private val muddy = setOf("米", "棕", "灰", "橄榄")
    private val clean = setOf("白", "米", "红", "蓝", "粉")

    fun judge(
        pieces: List<Garment>,
        setting: StyleSetting,
        forecast: Forecast,
        comfort: ComfortBias,
        undertone: Undertone,
        coveredIds: Set<String> = emptySet(),
        wear: String = "",
    ): OutfitAdvice {
        val weather = weatherLines(pieces, forecast, comfort)
        val color = colorLines(pieces, setting, undertone, coveredIds)
        val lead = listOf("设定：${setting.label()}。") + if (wear.isBlank()) emptyList() else listOf(wear)
        return OutfitAdvice(
            pieceIds = pieces.map { it.id },
            weatherPassed = weather.first,
            colorPassed = color.first,
            lines = lead + weather.second + color.second,
            wear = wear,
        )
    }

    private fun weatherLines(
        pieces: List<Garment>,
        forecast: Forecast,
        comfort: ComfortBias,
    ): Pair<Boolean, List<String>> {
        val shift = when (comfort) {
            ComfortBias.COLDER -> -4
            ComfortBias.NEUTRAL -> 0
            ComfortBias.WARMER -> 4
        }
        val low = forecast.low + shift
        val high = forecast.high + shift
        val failures = mutableListOf<String>()
        val hasCore = pieces.any { it.category == Category.DRESS } ||
            (pieces.any { it.category == Category.TOP } && pieces.any { it.category == Category.BOTTOM })
        if (!hasCore) failures += "没有上衣加裤子，也没有连衣裙。"
        val coversLow = pieces.any { low in it.tempMin..it.tempMax }
        val coversHigh = pieces.any { high in it.tempMin..it.tempMax }
        if (!coversLow || !coversHigh) {
            failures += if (forecast.manual) {
                val adjusted = if (low == forecast.feelsLike) "" else "，按设定算成 $low℃"
                "按你填的体感 ${forecast.feelsLike}℃$adjusted，没有一件能盖住。"
            } else {
                "今天高到 ${forecast.high}℃，没有一件能盖住 $low–$high℃。"
            }
        }
        if (!forecast.manual && high - low >= 8 && pieces.none { it.category == Category.OUTER }) {
            failures += "早晚从 $low℃ 到 $high℃，没有一件能脱掉的外套。"
        }
        if (!forecast.manual && forecast.rainPercent >= 40 && pieces.any { it.category == Category.SHOES && it.fearsWet }) {
            failures += "降雨 ${forecast.rainPercent}%，鞋怕湿。"
        }
        if (failures.isNotEmpty()) {
            return false to failures.map { "天气：不过。$it" }
        }
        val bias = when (comfort) {
            ComfortBias.COLDER -> "按怕冷，按 $low–$high℃ 来配。"
            ComfortBias.WARMER -> "按怕热，按 $low–$high℃ 来配。"
            ComfortBias.NEUTRAL -> ""
        }
        val line = if (forecast.manual) {
            "天气：过。按你填的体感 ${forecast.feelsLike}℃。$bias"
        } else {
            "天气：过。今天 ${forecast.low}–${forecast.high}℃，体感 ${forecast.feelsLike}℃，降雨 ${forecast.rainPercent}%。$bias"
        }
        return true to listOf(line.trim())
    }

    private fun colorLines(
        pieces: List<Garment>,
        setting: StyleSetting,
        undertone: Undertone,
        coveredIds: Set<String>,
    ): Pair<Boolean, List<String>> {
        val failures = mutableListOf<String>()
        val samples = pieces.map { it to it.colors.first() }
        val names = samples.map { it.second.name }.distinct()
        if (names.size > 3) {
            val count = if (names.size == 4) "四" else names.size.toString()
            failures += "已经有${names.joinToString("、")}${count}个颜色。"
        }
        if (pieces.count { it.pattern == Pattern.BOLD && it.id !in coveredIds } > 1) {
            failures += "大图案有两块。"
        }
        val brightLarge = samples.filter { (piece, sample) ->
            piece.id !in coveredIds && piece.category in large && sample.saturated && sample.name !in neutrals
        }
        if (brightLarge.map { it.second.name }.distinct().size > 1) {
            failures += "有两块大面积亮色。"
        }
        val warmLarge = brightLarge.filter { it.second.warm }
        val coolLarge = brightLarge.filter { !it.second.warm }
        if (warmLarge.isNotEmpty() && coolLarge.isNotEmpty()) {
            failures += "暖色和冷色两块面积都大。"
        }
        if (undertone == Undertone.WARM && coolLarge.isNotEmpty()) {
            failures += "你填了暖调，${coolLarge.first().first.category.label()}却是大面积冷色。"
        }
        if (undertone == Undertone.COOL && warmLarge.isNotEmpty()) {
            failures += "你填了冷调，${warmLarge.first().first.category.label()}却是大面积暖色。"
        }
        complementaryFailures(samples, failures)
        if (setting == StyleSetting.YOUTHFUL) {
            youthfulFailures(pieces, samples, names, failures, coveredIds)
        }
        if (failures.isEmpty()) {
            return true to listOf("颜色：过。这套规则下没有违规。颜色是${names.joinToString("、")}。")
        }
        return false to failures.map { line -> "颜色：不过。$line" }
    }

    private fun complementaryFailures(
        samples: List<Pair<Garment, ColorSample>>,
        failures: MutableList<String>,
    ) {
        val clothing = setOf(Category.TOP, Category.BOTTOM, Category.OUTER)
        fun named(name: String) = samples.filter { it.second.name == name }
        fun offBalance(left: List<Pair<Garment, ColorSample>>, right: List<Pair<Garment, ColorSample>>): Boolean {
            if (left.isEmpty() || right.isEmpty()) return false
            val dirty = left.any { one -> right.any { other -> one.second.saturated != other.second.saturated } }
            val depth = left.any { one ->
                right.any { other ->
                    one.second.lightness != other.second.lightness &&
                        one.first.category in clothing &&
                        other.first.category in clothing
                }
            }
            val bothBright = left.any { it.second.saturated } && right.any { it.second.saturated }
            return dirty || depth || bothBright
        }
        if (offBalance(named("粉") + named("红"), named("绿"))) {
            failures += "粉或红和绿不在同一档。一边发灰或偏浅，另一边又深又重，或者两块都太亮。"
        }
        if (offBalance(named("橙"), named("蓝"))) {
            failures += "橙和蓝不在同一档。"
        }
        if (offBalance(named("黄"), named("紫"))) {
            failures += "黄和紫不在同一档。"
        }
        val brightPink = named("粉").any { it.second.saturated }
        if (brightPink && named("橙").isNotEmpty()) failures += "亮粉和橙配在一起。"
    }

    private fun youthfulFailures(
        pieces: List<Garment>,
        samples: List<Pair<Garment, ColorSample>>,
        names: List<String>,
        failures: MutableList<String>,
        coveredIds: Set<String>,
    ) {
        val top = pieces.find { it.category == Category.TOP && it.id !in coveredIds }
            ?: pieces.find { it.category == Category.OUTER && it.id !in coveredIds }
        val bottom = pieces.find { it.category == Category.BOTTOM }
        val shoes = pieces.find { it.category == Category.SHOES }
        val sameFamily = names.size == 1
        val shoesDarker = shoes != null && pieces.filter { it.id != shoes.id }.all {
            shoes.colors.first().lightness.ordinal > it.colors.first().lightness.ordinal
        }
        if (top != null && bottom != null) {
            val contrast = top.colors.first().lightness != bottom.colors.first().lightness || (sameFamily && shoesDarker)
            if (!contrast) {
                failures += "上衣和裤子都是中等明度的${top.colors.first().name}和${bottom.colors.first().name}，上下没有拉开。"
            }
        }
        if (samples.all { it.second.name in muddy && it.second.lightness == Lightness.MID }) {
            failures += "全身都是相近的米、棕、灰，远看是一块。"
        }
        if ("紫" in names && "绿" in names) failures += "紫和绿配在一起。"
        val hotPink = pieces.any { it.colors.first().name == "粉" && it.colors.first().saturated }
        if (hotPink && "橙" in names) failures += "亮粉和橙配在一起。"
        val hasClean = names.any { it in clean } || pieces.any { piece ->
            val sample = piece.colors.first()
            sample.name == "绿" && (sample.lightness == Lightness.LIGHT || (sample.saturated && sample.lightness == Lightness.DARK))
        }
        if (!hasClean) failures += "没有一处干净的颜色。"
    }
}
