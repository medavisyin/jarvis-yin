package com.jarvis.news.model

import org.json.JSONArray
import org.json.JSONObject

data class NewsItem(
    val title: String,
    val summary: String,
    val url: String,
    val source: String,
    val sources: List<String>,
    val feedId: String,
    val catalog: String,
    val category: String,
    val published: String,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("title", title)
        .put("summary", summary)
        .put("url", url)
        .put("source", source)
        .put("sources", JSONArray(sources))
        .put("feedId", feedId)
        .put("catalog", catalog)
        .put("category", category)
        .put("published", published)
}

object NewsItemJson {
    fun fromJson(o: JSONObject): NewsItem {
        val sourcesArr = o.optJSONArray("sources")
        val sources = if (sourcesArr == null) {
            emptyList()
        } else {
            (0 until sourcesArr.length()).map { sourcesArr.getString(it) }
        }
        return NewsItem(
            title = o.optString("title"),
            summary = o.optString("summary"),
            url = o.optString("url"),
            source = o.optString("source"),
            sources = sources,
            feedId = o.optString("feedId"),
            catalog = o.optString("catalog"),
            category = o.optString("category"),
            published = o.optString("published"),
        )
    }
}
