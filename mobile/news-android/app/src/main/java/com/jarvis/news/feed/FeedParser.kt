package com.jarvis.news.feed

import com.jarvis.news.model.NewsItem
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory

data class Feed(
    val id: String,
    val display: String,
    val catalog: String,
    val category: String,
    val url: String,
)

object FeedParser {
    fun parse(feed: Feed, xml: String): List<NewsItem> {
        if (xml.contains("<!DOCTYPE", ignoreCase = true)) return emptyList()
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            runCatching { setFeature(javax.xml.XMLConstants.FEATURE_SECURE_PROCESSING, true) }
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        }
        val builder = factory.newDocumentBuilder()
        val doc = builder.parse(xml.byteInputStream(Charsets.UTF_8))
        val root = doc.documentElement ?: return emptyList()
        val nodes = when {
            root.localName == "rss" || root.tagName == "rss" -> elements(root, "item")
            root.localName == "feed" -> elements(root, "entry")
            else -> emptyList()
        }
        return nodes.mapNotNull { node ->
            val title = text(node, "title")
            val link = rssLink(node) ?: atomLink(node).orEmpty()
            if (title.isBlank() || link.isBlank()) null
            else NewsItem(
                title = title,
                summary = stripTags(text(node, "description").ifBlank { text(node, "summary") }),
                url = link,
                source = feed.display,
                sources = listOf(feed.display),
                feedId = feed.id,
                catalog = feed.catalog,
                category = feed.category,
                published = text(node, "pubDate").ifBlank { text(node, "published") }.ifBlank { text(node, "updated") },
            )
        }
    }

    private fun elements(root: Element, name: String): List<Element> {
        val out = ArrayList<Element>()
        val all = root.getElementsByTagName("*")
        for (i in 0 until all.length) {
            val n = all.item(i)
            if (n is Element && (n.localName == name || n.tagName == name)) out.add(n)
        }
        return out
    }

    private fun text(parent: Element, name: String): String {
        val all = parent.getElementsByTagName("*")
        for (i in 0 until all.length) {
            val n = all.item(i)
            if (n is Element && (n.localName == name || n.tagName == name) && n.parentNode === parent) {
                return n.textContent?.trim().orEmpty()
            }
        }
        return ""
    }

    private fun rssLink(item: Element): String? = text(item, "link").ifBlank { null }

    private fun atomLink(entry: Element): String? {
        val all = entry.getElementsByTagName("*")
        var fallback: String? = null
        for (i in 0 until all.length) {
            val n = all.item(i)
            if (n !is Element || n.parentNode !== entry) continue
            if (n.localName != "link" && n.tagName != "link") continue
            val href = n.getAttribute("href")
            if (href.isBlank()) continue
            if (n.getAttribute("rel").isBlank() || n.getAttribute("rel") == "alternate") return href
            fallback = fallback ?: href
        }
        return fallback
    }

    private fun stripTags(raw: String): String =
        raw.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
}
