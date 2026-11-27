package com.jarvis.news.feed

import org.json.JSONObject

object FeedCatalog {
    fun parse(json: String): List<Feed> {
        val arr = JSONObject(json).getJSONArray("feeds")
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.getJSONObject(i)
            val url = o.optString("url")
            if (url.isBlank()) null
            else Feed(
                id = o.getString("id"),
                display = o.getString("display"),
                catalog = o.getString("catalog"),
                category = o.getString("category"),
                url = url,
            )
        }
    }
}
