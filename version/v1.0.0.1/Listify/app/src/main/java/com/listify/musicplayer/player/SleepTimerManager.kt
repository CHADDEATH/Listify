package com.listify.musicplayer.player

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SleepTimerManager(
    private val scope: CoroutineScope,
    private val onFinished: () -> Unit
) {
    private var timerJob: Job? = null

    private val _remainingMs = MutableStateFlow(0L)
    val remainingMs: StateFlow<Long> = _remainingMs.asStateFlow()

    private val _totalMs = MutableStateFlow(0L)
    val totalMs: StateFlow<Long> = _totalMs.asStateFlow()

    fun start(minutes: Int) {
        if (minutes <= 0) {
            cancel()
            return
        }
        startMs(minutes * 60_000L)
    }

    fun startMs(durationMs: Long) {
        cancel()
        if (durationMs <= 0L) return
        val endTime = System.currentTimeMillis() + durationMs
        _totalMs.value = durationMs
        _remainingMs.value = durationMs

        timerJob = scope.launch {
            while (true) {
                val left = (endTime - System.currentTimeMillis()).coerceAtLeast(0L)
                _remainingMs.value = left
                if (left <= 0L) {
                    _totalMs.value = 0L
                    onFinished()
                    break
                }
                delay(500L)
            }
        }
    }

    fun cancel() {
        timerJob?.cancel()
        timerJob = null
        _remainingMs.value = 0L
        _totalMs.value = 0L
    }
}
