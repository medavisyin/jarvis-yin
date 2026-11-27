package com.jarvis.news.filter

import com.jarvis.news.model.NewsItem

object NewsFilter {
    val variants = listOf("world", "tech", "finance", "commodity", "happy", "energy")

    private val streamKeywords = mapOf(
        "military" to words("troop", "missile", "airstrike", "air strike", "nato", "warship", "drone strike", "artillery", "军队", "导弹", "空袭", "军演", "pla navy"),
        "economic" to words("sanctions", "tariff", "inflation", "rate cut", "default", "制裁", "关税", "降准", "降息"),
        "disaster" to words("earthquake", "flood", "hurricane", "wildfire", "famine", "typhoon", "地震", "洪水", "飓风", "山火", "饥荒"),
        "escalation" to words("invasion", "nuclear", "martial law", "mobilization", "red line", "invasion threat", "入侵", "核", "戒严", "总动员"),
        "happy" to words("ceasefire", "peace", "aid", "rescue", "agreement", "cooperation", "harvest", "停火", "和平", "救援", "合作", "丰收"),
        "energy" to words("oil", "gas", "opec", "lng", "hormuz", "brent", "petroleum", "nuclear plant", "石油", "天然气", "能源", "霍尔木兹"),
    )

    private val allowed = mapOf(
        "world" to setOf("news_politics", "news_economics", "military", "economic", "disaster", "escalation"),
        "tech" to setOf("news_technology", "news_science"),
        "finance" to setOf("news_economics", "economic", "finance_exchanges", "finance_commodities", "finance_crypto"),
        "commodity" to setOf("finance_commodities"),
        "energy" to setOf("finance_commodities", "energy"),
        "happy" to setOf("happy"),
    )

    fun layersFor(variant: String): Set<String> = allowed[variant].orEmpty()

    fun layers(item: NewsItem): List<String> {
        val out = ArrayList<String>()
        out.addAll(categoryLayers(item.category))
        out.addAll(keywordLayers("${item.title} ${item.summary}"))
        return out.distinct()
    }

    fun visible(items: List<NewsItem>, variant: String, enabled: Set<String>): List<NewsItem> =
        items.filter { item ->
            if (accepts(item, categoryLayers(item.category), variant, enabled)) return@filter true
            accepts(item, layers(item), variant, enabled)
        }

    fun accepts(item: NewsItem, layers: Collection<String>, variant: String, enabled: Set<String>): Boolean {
        if (item.catalog !in poolFor(variant)) return false
        val layersOk = allowed[variant].orEmpty()
        return layers.any { it in layersOk && it in enabled }
    }

    private fun poolFor(variant: String): Set<String> = when (variant) {
        "tech" -> setOf("world", "ai")
        "finance" -> setOf("finance")
        "commodity", "energy" -> setOf("finance", "world")
        else -> setOf("world")
    }

    private fun categoryLayers(category: String): List<String> = when (category) {
        "politics" -> listOf("news_politics")
        "economics" -> listOf("news_economics")
        "technology" -> listOf("news_technology")
        "science" -> listOf("news_science")
        "markets", "us-political", "china-policy" -> listOf("finance_exchanges")
        "gold", "oil" -> listOf("finance_commodities")
        "crypto" -> listOf("finance_crypto")
        else -> emptyList()
    }

    private fun keywordLayers(blob: String): List<String> {
        val lower = blob.lowercase()
        val out = ArrayList<String>()
        for ((layer, keys) in streamKeywords) {
            if (keys.any { matches(lower, it) }) out.add(layer)
        }
        return out
    }

    private fun matches(lowerBlob: String, keyword: String): Boolean {
        if (keyword.any { it.code > 127 }) return lowerBlob.contains(keyword.lowercase())
        return asciiPatterns.getValue(keyword.lowercase()).containsMatchIn(lowerBlob)
    }

    private fun words(vararg values: String) = values.toList()

    private val asciiPatterns: Map<String, Regex> = streamKeywords.values
        .asSequence()
        .flatten()
        .map { it.lowercase() }
        .filter { keyword -> keyword.none { it.code > 127 } }
        .distinct()
        .associateWith { keyword ->
            Regex("(?<![\\p{L}\\p{N}])${Regex.escape(keyword)}(?![\\p{L}\\p{N}])")
        }
}
