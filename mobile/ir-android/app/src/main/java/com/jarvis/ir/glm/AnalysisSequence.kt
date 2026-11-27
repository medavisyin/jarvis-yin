package com.jarvis.ir.glm

object AnalysisSequence {
    fun slices(passage: String): List<Slice> {
        if (passage.isEmpty()) return listOf(PassageWindow.slice(passage))
        val out = mutableListOf<Slice>()
        var rest = passage
        while (rest.isNotEmpty()) {
            val slice = PassageWindow.slice(rest)
            out.add(slice)
            if (!slice.hasMore || slice.text.isEmpty()) break
            rest = rest.substring(slice.text.length.coerceAtMost(rest.length))
        }
        return out
    }

    fun run(
        passage: String,
        emit: (String) -> Unit,
        call: (part: Int, slice: Slice, prior: String, emit: (String) -> Unit) -> Unit,
    ) {
        val prior = StringBuilder()
        slices(passage).forEachIndexed { index, slice ->
            if (index > 0) emit("\n\n")
            val piece = StringBuilder()
            call(index + 1, slice, prior.toString()) { delta ->
                piece.append(delta)
                emit(delta)
            }
            if (index > 0) prior.append("\n\n")
            prior.append(piece)
        }
    }
}
