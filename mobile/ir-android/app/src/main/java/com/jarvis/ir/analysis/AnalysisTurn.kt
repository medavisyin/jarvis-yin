package com.jarvis.ir.analysis

import com.jarvis.ir.books.ChapterSpan

object AnalysisTurn {
    fun keepsRun(titles: List<String>, from: Int, to: Int): Boolean {
        if (from == to) return true
        return ChapterSpan.bounds(titles, from).first == ChapterSpan.bounds(titles, to).first
    }
}
