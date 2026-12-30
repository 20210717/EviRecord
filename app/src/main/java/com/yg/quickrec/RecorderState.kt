package com.yg.quickrec

import kotlinx.coroutines.flow.MutableStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class RecStatus { IDLE, STARTING, RECORDING, STOPPING, ERROR }

object RecorderState {
    val status = MutableStateFlow(RecStatus.IDLE)
    val elapsedSeconds = MutableStateFlow(0L)
    val currentFile = MutableStateFlow<String?>(null)
    val message = MutableStateFlow<String?>(null)
    val segmentFallback = MutableStateFlow(false)
    val logs = MutableStateFlow<List<String>>(emptyList())

    fun log(text: String) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        logs.value = (logs.value + "[$ts] $text").takeLast(200)
    }

    fun clearLogs() {
        logs.value = emptyList()
    }
}
