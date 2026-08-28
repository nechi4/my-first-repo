package com.nktai.app.ui.screens.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nktai.app.data.repository.RecordingRepository
import com.nktai.app.domain.model.QaExchange
import com.nktai.app.domain.model.Recording
import com.nktai.app.domain.model.Summary
import com.nktai.app.domain.model.TranscriptSegment
import com.nktai.app.ui.navigation.Destination
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RecordingDetailUiState(
    val recording: Recording? = null,
    val segments: List<TranscriptSegment> = emptyList(),
    val summary: Summary? = null,
    val qaHistory: List<QaExchange> = emptyList(),
    val transcriptQuery: String = "",
    val isAsking: Boolean = false,
    val askError: String? = null
)

@HiltViewModel
class RecordingDetailViewModel @Inject constructor(
    private val recordingRepository: RecordingRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val recordingId: String = checkNotNull(savedStateHandle[Destination.Detail.ARG_RECORDING_ID])
    private val transcriptQuery = MutableStateFlow("")
    private val askState = MutableStateFlow<Pair<Boolean, String?>>(false to null)

    val uiState: StateFlow<RecordingDetailUiState> = combine(
        recordingRepository.observeRecording(recordingId),
        recordingRepository.observeSegments(recordingId),
        recordingRepository.observeSummary(recordingId),
        recordingRepository.observeQaHistory(recordingId),
        transcriptQuery,
        askState
    ) { array ->
        @Suppress("UNCHECKED_CAST")
        val recording = array[0] as Recording?
        @Suppress("UNCHECKED_CAST")
        val segments = array[1] as List<TranscriptSegment>
        val summary = array[2] as Summary?
        @Suppress("UNCHECKED_CAST")
        val qa = array[3] as List<QaExchange>
        val query = array[4] as String
        @Suppress("UNCHECKED_CAST")
        val asking = array[5] as Pair<Boolean, String?>

        val filtered = if (query.isBlank()) segments else segments.filter { it.text.contains(query, ignoreCase = true) }

        RecordingDetailUiState(
            recording = recording,
            segments = filtered,
            summary = summary,
            qaHistory = qa,
            transcriptQuery = query,
            isAsking = asking.first,
            askError = asking.second
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RecordingDetailUiState())

    fun onTranscriptQueryChange(query: String) {
        transcriptQuery.value = query
    }

    fun askQuestion(question: String) {
        val recording = uiState.value.recording ?: return
        if (question.isBlank()) return
        viewModelScope.launch {
            askState.value = true to null
            try {
                recordingRepository.askQuestion(recording, question)
                askState.value = false to null
            } catch (t: Throwable) {
                askState.value = false to (t.message ?: "Failed to get an answer")
            }
        }
    }

    fun retryProcessing() {
        val recording = uiState.value.recording ?: return
        val path = recording.localAudioPath ?: return
        viewModelScope.launch {
            recordingRepository.processAudioRecording(recording.id, java.io.File(path))
        }
    }

    fun renameRecording(newTitle: String) {
        val recording = uiState.value.recording ?: return
        viewModelScope.launch { recordingRepository.renameRecording(recording, newTitle) }
    }
}
