package com.mika.dspot.preview

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Coordinates 20-second press-and-hold song previews and restores the previous playback position on release.
 */
object SongPreviewManager {
    private val _previewingId = MutableStateFlow<String?>(null)
    val previewingId: StateFlow<String?> = _previewingId.asStateFlow()

    private var timerJob: Job? = null
    private var savedPositionMs: Long = 0L
    private var wasPlaying: Boolean = false

    fun startPreview(
        scope: CoroutineScope,
        targetId: String,
        currentPositionMs: Long,
        isCurrentlyPlaying: Boolean,
        onPlayPreview: (String) -> Unit,
        onRestore: (positionMs: Long, resumePlaying: Boolean) -> Unit,
    ) {
        timerJob?.cancel()
        savedPositionMs = currentPositionMs
        wasPlaying = isCurrentlyPlaying
        _previewingId.value = targetId
        onPlayPreview(targetId)
        timerJob =
            scope.launch {
                delay(20_000L)
                stopPreview(onRestore)
            }
    }

    fun stopPreview(onRestore: (positionMs: Long, resumePlaying: Boolean) -> Unit) {
        if (_previewingId.value == null) return
        timerJob?.cancel()
        timerJob = null
        _previewingId.value = null
        onRestore(savedPositionMs, wasPlaying)
    }
}

