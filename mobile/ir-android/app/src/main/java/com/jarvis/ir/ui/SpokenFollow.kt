package com.jarvis.ir.ui

object SpokenFollow {
    fun target(scroll: Int, viewport: Int, lineTop: Int, lineBottom: Int, padding: Int = 24): Int {
        if (viewport <= 0) return scroll.coerceAtLeast(0)
        val bottom = scroll + viewport
        if (lineTop >= scroll && lineBottom <= bottom) return scroll
        return (lineTop - padding).coerceAtLeast(0)
    }

    fun visibleRange(length: Int, start: Int, end: Int): IntRange? {
        if (length <= 0 || end <= start || start < 0) return null
        val from = start.coerceAtMost(length - 1)
        val to = (end - 1).coerceIn(from, length - 1)
        return from..to
    }
}
