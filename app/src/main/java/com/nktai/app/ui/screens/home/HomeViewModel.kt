package com.nktai.app.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nktai.app.data.repository.RecordingRepository
import com.nktai.app.domain.model.Recording
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val recordings: List<Recording> = emptyList(),
    val query: String = ""
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val recordingRepository: RecordingRepository
) : ViewModel() {

    private val query = MutableStateFlow("")

    val uiState: StateFlow<HomeUiState> = query
        .flatMapLatest { q ->
            val recordings = if (q.isBlank()) recordingRepository.observeRecordings() else recordingRepository.search(q)
            recordings.map { list -> HomeUiState(list, q) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    fun onQueryChange(newQuery: String) {
        query.value = newQuery
    }

    fun deleteRecording(recording: Recording) {
        viewModelScope.launch { recordingRepository.deleteRecording(recording) }
    }
}
