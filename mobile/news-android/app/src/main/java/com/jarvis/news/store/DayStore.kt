package com.jarvis.news.store

import com.jarvis.news.model.NewsItem
import com.jarvis.news.model.NewsItemJson
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class DayFile(
    val date: LocalDate,
    val items: List<NewsItem>,
    val failures: List<String>,
    val notes: Map<String, String> = emptyMap(),
)

class DayStore(private val dir: File) {
    init { dir.mkdirs() }

    fun write(
        date: LocalDate,
        items: List<NewsItem>,
        failures: List<String>,
        today: LocalDate,
        notes: Map<String, String> = emptyMap(),
    ) {
        val merged = dedupe(items)
        val json = JSONObject()
            .put("date", date.toString())
            .put("failures", JSONArray(failures))
            .put("notes", JSONObject(notes))
            .put("items", JSONArray(merged.map { it.toJson() }))
        val target = file(date)
        val tmp = File(dir, "${target.name}.tmp")
        tmp.writeText(json.toString(), Charsets.UTF_8)
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            target.writeText(tmp.readText(Charsets.UTF_8), Charsets.UTF_8)
            tmp.delete()
        }
        prune(today)
    }

    fun has(date: LocalDate): Boolean = file(date).isFile

    fun read(date: LocalDate): DayFile {
        val file = file(date)
        if (!file.isFile) return DayFile(date, emptyList(), emptyList())
        val text = file.readText(Charsets.UTF_8)
        val json = try {
            JSONObject(text)
        } catch (_: org.json.JSONException) {
            file.delete()
            return DayFile(date, emptyList(), emptyList())
        }
        val items = json.optJSONArray("items") ?: JSONArray()
        val failures = json.optJSONArray("failures") ?: JSONArray()
        val notesJson = json.optJSONObject("notes") ?: JSONObject()
        val notes = buildMap {
            val keys = notesJson.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                put(key, notesJson.optString(key))
            }
        }
        return DayFile(
            date,
            (0 until items.length()).map { NewsItemJson.fromJson(items.getJSONObject(it)) },
            (0 until failures.length()).map { failures.getString(it) },
            notes,
        )
    }

    fun prune(today: LocalDate) {
        val cutoff = today.minusDays(31)
        dir.listFiles()?.forEach { file ->
            val date = runCatching { LocalDate.parse(file.nameWithoutExtension) }.getOrNull() ?: return@forEach
            if (date.isBefore(cutoff)) file.delete()
        }
    }

    fun recentDays(today: LocalDate, count: Int): List<LocalDate> {
        val found = ArrayList<LocalDate>()
        var cursor = today
        while (found.size < count && !cursor.isBefore(today.minusDays(31))) {
            if (file(cursor).isFile) found.add(cursor)
            cursor = cursor.minusDays(1)
        }
        return found
    }

    private fun file(date: LocalDate) = File(dir, "${date.format(DateTimeFormatter.ISO_LOCAL_DATE)}.json")

    companion object {
        fun dedupe(items: List<NewsItem>): List<NewsItem> {
            val byKey = LinkedHashMap<String, NewsItem>()
            val titleToKey = HashMap<String, String>()
            for (item in items) {
                val titleKey = normalize(item.title)
                val key = item.url.ifBlank { titleKey }
                val existingKey = when {
                    key in byKey -> key
                    titleKey in titleToKey -> titleToKey.getValue(titleKey)
                    else -> null
                }
                if (existingKey == null) {
                    byKey[key] = item
                    if (titleKey.isNotEmpty()) titleToKey[titleKey] = key
                } else {
                    val existing = byKey.getValue(existingKey)
                    val sources = (existing.sources + item.sources).distinct()
                    byKey[existingKey] = existing.copy(sources = sources, source = sources.joinToString(" · "))
                }
            }
            return byKey.values.toList()
        }

        private val titleBreaks = Regex("[^\\p{L}\\p{N}]+")

        fun normalize(title: String): String =
            title.lowercase().replace(titleBreaks, " ").trim()
    }
}
