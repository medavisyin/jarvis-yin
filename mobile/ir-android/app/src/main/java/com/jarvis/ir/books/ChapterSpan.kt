package com.jarvis.ir.books

object ChapterSpan {
    data class Mark(val page: Int, val start: Int, val length: Int)

    fun bounds(titles: List<String>, index: Int): IntRange {
        if (index < 0) return 0..0
        val title = titles.getOrElse(index) { "" }.trim()
        if (title.isEmpty()) return index..index
        var start = index
        while (start > 0 && titles.getOrElse(start - 1) { "" }.trim() == title) start -= 1
        var end = index
        while (titles.getOrElse(end + 1) { "" }.trim() == title) end += 1
        return start..end
    }

    fun joined(texts: List<String>, range: IntRange): String {
        if (range.first > range.last) return ""
        return range.joinToString("\n\n") { texts.getOrElse(it) { "" } }
    }

    fun marks(texts: List<String>, from: Int, toInclusive: Int): List<Mark> {
        if (from > toInclusive) return emptyList()
        val out = mutableListOf<Mark>()
        var cursor = 0
        for (page in from..toInclusive) {
            if (out.isNotEmpty()) cursor += 2
            val text = texts.getOrElse(page) { "" }
            out.add(Mark(page, cursor, text.length))
            cursor += text.length
        }
        return out
    }

    fun place(marks: List<Mark>, offset: Int): Pair<Int, Int> {
        if (marks.isEmpty()) return 0 to 0
        var chosen = marks.first()
        for (mark in marks) {
            if (mark.start <= offset) chosen = mark else break
        }
        val local = (offset - chosen.start).coerceIn(0, chosen.length)
        return chosen.page to local
    }
}
