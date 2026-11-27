package com.jarvis.ir.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Job

class SpeakSession {
    var armedPage: Int = -1
    var job: Job? = null
    var busy by mutableStateOf(false)
    var error by mutableStateOf("")
    var resumeOffset by mutableIntStateOf(0)
    var origin by mutableIntStateOf(-1)
    var shownPage by mutableIntStateOf(0)
    var placeOffset by mutableIntStateOf(0)
    var highlightPage by mutableIntStateOf(-1)
    var highlightStart by mutableIntStateOf(0)
    var highlightEnd by mutableIntStateOf(0)
    var stopPlayback: () -> Unit = {}

    fun stop(keepPlace: Boolean) {
        job?.cancel()
        job = null
        stopPlayback()
        busy = false
        armedPage = -1
        if (!keepPlace) {
            resumeOffset = 0
            origin = -1
            placeOffset = 0
            highlightPage = -1
            highlightStart = 0
            highlightEnd = 0
            error = ""
        }
    }
}
