package com.nktai.app.ui.screens.record

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nktai.app.data.repository.RecordingRepository
import com.nktai.app.domain.model.RecordingSource
import com.nktai.app.service.RecordingPhase
import com.nktai.app.service.RecordingService
import com.nktai.app.service.RecordingSessionState
import com.nktai.app.service.RecordingUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class RecorderViewModel @Inject constructor(
    private val recordingRepository: RecordingRepository,
    sessionState: RecordingSessionState
) : ViewModel() {

    val state: StateFlow<RecordingUiState> = sessionState.state

    fun startRecording(context: Context) {
        if (state.value.phase != RecordingPhase.IDLE) return
        viewModelScope.launch {
            val timestamp = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date())
            val id = recordingRepository.createPendingRecording(
                title = "Recording – $timestamp",
                source = RecordingSource.MIC_RECORDING,
                localAudioPath = null
            )
            RecordingService.start(context, id)
        }
    }

    fun pauseRecording(context: Context) {
        if (state.value.phase == RecordingPhase.RECORDING) RecordingService.pause(context)
    }

    fun resumeRecording(context: Context) {
        if (state.value.phase == RecordingPhase.PAUSED) RecordingService.resume(context)
    }

    fun stopRecording(context: Context) {
        RecordingService.stop(context)
    }
}
