package com.nktai.app.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class RecordingPhase { IDLE, RECORDING, PAUSED, STOPPING }

data class RecordingUiState(
    val phase: RecordingPhase = RecordingPhase.IDLE,
    val recordingId: String? = null,
    val elapsedMs: Long = 0L,
    val isCallRecording: Boolean = false
)

/** Shared, injectable state so the recording service and the UI stay in sync without a bound Service. */
@Singleton
class RecordingSessionState @Inject constructor() {
    private val _state = MutableStateFlow(RecordingUiState())
    val state = _state.asStateFlow()

    fun update(transform: (RecordingUiState) -> RecordingUiState) {
        _state.value = transform(_state.value)
    }

    fun reset() {
        _state.value = RecordingUiState()
    }
}
