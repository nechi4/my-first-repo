package com.nktai.app.ui.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.nktai.app.R
import com.nktai.app.domain.model.ProcessingStatus
import com.nktai.app.domain.model.Recording
import com.nktai.app.domain.model.RecordingSource
import com.nktai.app.util.formatClockDuration
import com.nktai.app.util.formatRelativeDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenRecording: (String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.app_name)) })
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                placeholder = { Text(stringResource(R.string.home_search_hint)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true
            )

            if (state.recordings.isEmpty()) {
                EmptyState()
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                    items(state.recordings, key = { it.id }) { recording ->
                        RecordingRow(
                            recording = recording,
                            onClick = { onOpenRecording(recording.id) },
                            onDelete = { viewModel.deleteRecording(recording) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyState() {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.padding(bottom = 16.dp))
        Text(stringResource(R.string.home_empty_title), style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.home_empty_subtitle),
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun RecordingRow(recording: Recording, onClick: () -> Unit, onDelete: () -> Unit) {
    ListItem(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        headlineContent = { Text(recording.title) },
        supportingContent = {
            Text(
                "${formatRelativeDate(recording.createdAtEpochMs)} · ${formatClockDuration(recording.durationMs)} · ${statusLabel(recording.status)}"
            )
        },
        leadingContent = { Icon(iconFor(recording.source), contentDescription = null) },
        trailingContent = {
            if (recording.status == ProcessingStatus.TRANSCRIBING || recording.status == ProcessingStatus.SUMMARIZING || recording.status == ProcessingStatus.UPLOADING) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete))
                }
            }
        }
    )
}

private fun iconFor(source: RecordingSource) = when (source) {
    RecordingSource.MIC_RECORDING -> Icons.Default.Mic
    RecordingSource.PHONE_CALL -> Icons.Default.Call
    RecordingSource.IMPORTED_AUDIO -> Icons.Default.Mic
    RecordingSource.IMPORTED_VIDEO -> Icons.Default.VideoFile
    RecordingSource.IMPORTED_PDF -> Icons.Default.PictureAsPdf
}

private fun statusLabel(status: ProcessingStatus): String = when (status) {
    ProcessingStatus.PENDING -> "Pending"
    ProcessingStatus.UPLOADING -> "Uploading"
    ProcessingStatus.TRANSCRIBING -> "Transcribing"
    ProcessingStatus.SUMMARIZING -> "Summarizing"
    ProcessingStatus.READY -> "Ready"
    ProcessingStatus.FAILED -> "Failed"
}
