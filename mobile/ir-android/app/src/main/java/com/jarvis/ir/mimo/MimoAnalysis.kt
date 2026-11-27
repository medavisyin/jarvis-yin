package com.jarvis.ir.mimo

import com.jarvis.ir.glm.AnalysisPrompts
import com.jarvis.ir.glm.AnalysisSequence
import com.jarvis.ir.glm.GlmTransport

class MimoAnalysis(
    private val key: () -> String,
    private val transport: GlmTransport,
) {
    fun run(kind: String, title: String, chunkIndex: Int, passage: String, emit: (String) -> Unit) {
        val apiKey = MimoKey.require(key())
        AnalysisSequence.run(passage, emit) { part, slice, prior, partEmit ->
            val body = MimoProtocol.analysisBody(
                AnalysisPrompts.system(kind),
                AnalysisPrompts.user(kind, title, chunkIndex, slice.text, slice.hasMore, part, prior),
            )
            transport.post(apiKey, body, partEmit)
        }
    }
}
