package com.yg.quickrec

import kotlinx.coroutines.flow.MutableStateFlow

enum class RecStatus { IDLE, STARTING, RECORDING, STOPPING, ERROR }

object RecorderState {
    val status = MutableStateFlow(RecStatus.IDLE)
    val elapsedSeconds = MutableStateFlow(0L)
    val currentFile = MutableStateFlow<String?>(null)
    val message = MutableStateFlow<String?>(null)
    val segmentFallback = MutableStateFlow(false)
}
