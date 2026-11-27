package com.jarvis.wardrobe

object OutfitPicker {
    fun pick(
        items: List<Garment>,
        setting: StyleSetting,
        forecast: Forecast,
        comfort: ComfortBias,
        undertone: Undertone,
        limit: Int = 5,
        requiredIds: Set<String> = emptySet(),
    ): PickResult {
        val usable = items.filter { it.confirmed && it.category != Category.OTHER && it.category != Category.DRESS }
        val required = requiredIds.mapNotNull { id -> items.find { it.id == id } }
        if (required.any { it.category == Category.DRESS }) {
            return PickResult(emptyList(), "连衣裙不参加搭配。")
        }
        val blocked = required.firstOrNull { !it.confirmed || it.category == Category.OTHER }
        if (blocked != null) {
            val why = if (!blocked.confirmed) "还没确认" else "类别还是未分类"
            return PickResult(emptyList(), "必须穿的这件$why，先改好再搭配。")
        }
        conflictNote(required)?.let { return PickResult(emptyList(), it) }
        fun pool(category: Category, cap: Int): List<Garment> {
            val must = required.filter { it.category == category }
            val room = (cap - must.size).coerceAtLeast(0)
            val rest = usable.filter { it.category == category && it.id !in requiredIds }.take(room)
            return must + rest
        }
        val tops = pool(Category.TOP, 8)
        val bottoms = pool(Category.BOTTOM, 6)
        val shoes = pool(Category.SHOES, 4)
        val outers = pool(Category.OUTER, 3)
        val hats = pool(Category.HAT, 2)
        val bases = tops.filter {
            it.topKind == null || it.topKind == TopKind.SHORT || it.topKind == TopKind.TEE || it.topKind == TopKind.SHIRT
        }
        val mids = tops.filter { it.topKind == TopKind.HOODIE || it.topKind == TopKind.SWEATER }
        val unders = tops.filter { it.topKind == TopKind.UNDER }
        val stacks = layerStacks(bases, mids, unders, outers, required)
        val mustBottom = required.any { it.category == Category.BOTTOM }
        val bottomPool = if (mustBottom) bottoms.filter { it.id in requiredIds } else bottoms
        if (stacks.isEmpty() || bottomPool.isEmpty()) {
            return PickResult(emptyList(), missingPartnerNote(required, bases + mids, bottomPool))
        }
        val shoeChoices = choices(required, Category.SHOES, shoes)
        val hatChoices = choices(required, Category.HAT, hats)
        val judged = mutableListOf<OutfitAdvice>()
        for (stack in stacks) {
            for (bottom in bottomPool) {
                for (shoe in shoeChoices) {
                    for (hat in hatChoices) {
                        val covered = stack.dropLast(1).map { it.id }.toSet()
                        val wear = wearSentence(stack, bottom, shoe, hat)
                        val pieces = stack + listOfNotNull(bottom, shoe, hat)
                        val outdoor = Advice.judge(pieces, setting, forecast, comfort, undertone, covered, wear)
                        val dropped = listOfNotNull(
                            if (pieces.any { it.category == Category.OUTER }) "外套" else null,
                            if (pieces.any { it.category == Category.HAT }) "帽子" else null,
                        )
                        judged += if (dropped.isEmpty()) {
                            outdoor
                        } else {
                            val indoorLayers = stack.filter { it.category != Category.OUTER }
                            val indoorPieces = pieces.filter { it.category != Category.OUTER && it.category != Category.HAT }
                            val indoorCovered = indoorLayers.dropLast(1).map { it.id }.toSet()
                            val indoorWear = wearSentence(indoorLayers, bottom, shoe, null)
                            val indoor = Advice.judge(indoorPieces, setting, forecast, comfort, undertone, indoorCovered, indoorWear)
                            withIndoor(outdoor, indoor, "脱掉${dropped.joinToString("和")}")
                        }
                    }
                }
            }
        }
        fun has(advice: OutfitAdvice, category: Category) =
            advice.pieceIds.any { id -> items.any { it.id == id && it.category == category } }
        val ranked = dedupe(
            judged.sortedWith(
                compareByDescending<OutfitAdvice> { it.colorPassed && it.weatherPassed }
                    .thenByDescending { it.colorPassed }
                    .thenByDescending { it.weatherPassed }
                    .thenByDescending { has(it, Category.SHOES) },
            ),
        )
        val chosen = ranked.distinctBy { coreKey(it, items) }.take(limit).map { noteRequired(it, required) }
        val ways = if (chosen.map { it.wear }.distinct().size > 1) "有几种穿法，写在每套上面。" else ""
        val note = when {
            chosen.isEmpty() -> "确认过的衣服里，还没有能配成一套的上衣和裤子。"
            chosen.none { it.weatherPassed } -> listOf(ways, "温度只是一项，这几套今天盖不住。颜色评价写在下面。").filter { it.isNotBlank() }.joinToString("")
            chosen.none { it.colorPassed } -> listOf(ways, "没有一套同时过天气和颜色。下面是温度能穿的，颜色违规写在每套下面。").filter { it.isNotBlank() }.joinToString("")
            else -> ways
        }
        return PickResult(chosen, note)
    }

    private fun layerStacks(
        bases: List<Garment>,
        mids: List<Garment>,
        unders: List<Garment>,
        outers: List<Garment>,
        required: List<Garment>,
    ): List<List<Garment>> {
        val needed = required.filter { it.category == Category.TOP || it.category == Category.OUTER }.map { it.id }.toSet()
        val found = mutableListOf<List<Garment>>()
        fun add(layers: List<Garment>) {
            if (layers.isEmpty() || layers.all { it.topKind == TopKind.UNDER }) return
            found += layers
        }
        for (base in bases) add(listOf(base))
        for (mid in mids) add(listOf(mid))
        for (base in bases) for (mid in mids) add(listOf(base, mid))
        for (under in unders) for (base in bases) add(listOf(under, base))
        for (under in unders) for (mid in mids) add(listOf(under, mid))
        for (under in unders) for (base in bases) for (mid in mids) add(listOf(under, base, mid))
        val inner = found.toList()
        for (stack in inner) for (outer in outers) add(stack + outer)
        return found
            .filter { layers -> needed.all { id -> layers.any { it.id == id } } }
            .distinctBy { it.joinToString(",") { piece -> piece.id } }
            .take(24)
    }

    private fun wearSentence(layers: List<Garment>, bottom: Garment, shoe: Garment?, hat: Garment?): String {
        val names = layers.map { it.kindLabel() }
        val pants = bottom.kindLabel()
        val upper = when (names.size) {
            1 -> "${names[0]}单穿"
            2 -> "里面${names[0]}，外面${names[1]}"
            else -> "最里${names[0]}，中间${names[1]}，最外${names[2]}"
        }
        val extras = listOfNotNull(shoe?.let { "配${it.kindLabel()}" }, hat?.let { "配${it.kindLabel()}" })
        val tail = if (extras.isEmpty()) "" else "，${extras.joinToString("，")}"
        return "穿法：$upper，下身$pants$tail。"
    }

    private fun choices(required: List<Garment>, category: Category, pool: List<Garment>): List<Garment?> {
        val must = required.filter { it.category == category }
        return if (must.isNotEmpty()) must else listOf(null) + pool
    }

    private fun conflictNote(required: List<Garment>): String? {
        val doubled = required.groupingBy { slot(it) }.eachCount().entries.firstOrNull { it.value > 1 }?.value
        if (doubled != null) {
            val slot = required.groupingBy { slot(it) }.eachCount().entries.first { it.value > 1 }.key
            return "必须穿的里面有两件${slotLabel(slot)}，一套里叠不下。"
        }
        return null
    }

    private fun slot(piece: Garment): String = when {
        piece.category == Category.TOP && piece.topKind == TopKind.UNDER -> "under"
        piece.category == Category.TOP && (piece.topKind == TopKind.HOODIE || piece.topKind == TopKind.SWEATER) -> "mid"
        piece.category == Category.TOP -> "base"
        else -> piece.category.name
    }

    private fun slotLabel(slot: String): String = when (slot) {
        "under" -> "内衣"
        "base" -> "贴身上衣"
        "mid" -> "毛衣或卫衣"
        Category.BOTTOM.name -> "裤子"
        Category.OUTER.name -> "外套"
        Category.SHOES.name -> "鞋"
        Category.HAT.name -> "帽子"
        else -> "同类衣服"
    }

    private fun missingPartnerNote(required: List<Garment>, tops: List<Garment>, bottoms: List<Garment>): String {
        val mustTop = required.any { it.category == Category.TOP }
        val mustBottom = required.any { it.category == Category.BOTTOM }
        return when {
            mustTop && bottoms.isEmpty() -> "必须穿这件上衣，衣橱里没有确认过的裤子。"
            mustBottom && tops.isEmpty() -> "必须穿这条裤子，衣橱里没有确认过的上衣。"
            else -> "确认过的衣服里，还没有能配成一套的上衣和裤子。"
        }
    }

    private fun noteRequired(advice: OutfitAdvice, required: List<Garment>): OutfitAdvice {
        val must = required.filter { it.id in advice.pieceIds }
        if (must.isEmpty() || advice.colorPassed) return advice
        val names = must.joinToString("、") { "${it.kindLabel()}${it.colors.first().name}" }
        val line = "颜色：不过。必穿的$names 按规则不过，不因为你选了就改成过。"
        return advice.copy(lines = advice.lines + line)
    }

    private fun withIndoor(outdoor: OutfitAdvice, indoor: OutfitAdvice, removed: String): OutfitAdvice {
        val indoorBody = indoor.wear.removePrefix("穿法：").trim().trimEnd('。')
        val wear = outdoor.wear.trimEnd() + "\n室内：$removed。$indoorBody。"
        val lines = outdoor.lines.map { line ->
            when {
                line == outdoor.wear -> wear
                line.startsWith("颜色：不过。") -> "颜色：不过。出门这套，${line.removePrefix("颜色：不过。")}"
                line.startsWith("颜色：过。") -> "颜色：过。出门这套，${line.removePrefix("颜色：过。")}"
                else -> line
            }
        }
        val indoorColors = indoor.lines.filter { it.startsWith("颜色") }.map { line ->
            if (line.startsWith("颜色：不过。")) {
                "颜色：不过。进门${removed}之后，${line.removePrefix("颜色：不过。")}"
            } else {
                "颜色：过。进门${removed}之后，${line.removePrefix("颜色：过。")}"
            }
        }
        return outdoor.copy(
            colorPassed = outdoor.colorPassed && indoor.colorPassed,
            lines = lines + indoorColors,
            wear = wear,
        )
    }

    private fun coreKey(advice: OutfitAdvice, items: List<Garment>): String =
        advice.pieceIds.filter { id ->
            val category = items.find { it.id == id }?.category
            category != Category.SHOES && category != Category.HAT
        }.sorted().joinToString(",")

    private fun dedupe(list: List<OutfitAdvice>): List<OutfitAdvice> {
        val seen = mutableSetOf<String>()
        val kept = mutableListOf<OutfitAdvice>()
        for (advice in list) {
            val key = advice.pieceIds.sorted().joinToString(",")
            if (seen.add(key)) kept += advice
        }
        return kept
    }
}
