package com.nktai.app.ui.screens.importfile

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nktai.app.data.repository.FileImportRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ImportUiState(
    val isProcessing: Boolean = false,
    val lastImportedRecordingId: String? = null,
    val error: String? = null
)

@HiltViewModel
class ImportViewModel @Inject constructor(
    private val fileImportRepository: FileImportRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ImportUiState())
    val uiState: StateFlow<ImportUiState> = _uiState.asStateFlow()

    fun importPdf(uri: Uri) = run { fileImportRepository.importPdf(uri) }

    fun importAudio(uri: Uri) = run { fileImportRepository.importMedia(uri, isVideo = false) }

    fun importVideo(uri: Uri) = run { fileImportRepository.importMedia(uri, isVideo = true) }

    fun consumeNavigation() {
        _uiState.value = _uiState.value.copy(lastImportedRecordingId = null)
    }

    private fun run(block: suspend () -> String) {
        viewModelScope.launch {
            _uiState.value = ImportUiState(isProcessing = true)
            try {
                val id = block()
                _uiState.value = ImportUiState(isProcessing = false, lastImportedRecordingId = id)
            } catch (t: Throwable) {
                _uiState.value = ImportUiState(isProcessing = false, error = t.message ?: "Import failed")
            }
        }
    }
}
