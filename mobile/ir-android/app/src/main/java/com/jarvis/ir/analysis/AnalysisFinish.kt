package com.jarvis.ir.analysis

object AnalysisFinish {
    data class Result(val saved: Boolean, val restore: Boolean)

    fun apply(completed: Boolean, error: String, text: String, persist: () -> Boolean): Result {
        val saved = AnalysisSave.shouldPersist(completed, error, text) && persist()
        return Result(saved = saved, restore = !saved)
    }
}
