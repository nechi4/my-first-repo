package com.nktai.app.ui.screens.importfile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.nktai.app.R

@Composable
fun ImportScreen(
    onImported: (String) -> Unit,
    viewModel: ImportViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()

    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::importPdf)
    }
    val audioLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::importAudio)
    }
    val videoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::importVideo)
    }

    LaunchedEffect(state.lastImportedRecordingId) {
        state.lastImportedRecordingId?.let {
            onImported(it)
            viewModel.consumeNavigation()
        }
    }

    Scaffold { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(stringResource(R.string.import_title), style = MaterialTheme.typography.titleLarge)

            Button(
                onClick = { pdfLauncher.launch(arrayOf("application/pdf")) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isProcessing
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                Text("  " + stringResource(R.string.import_pick_pdf))
            }

            Button(
                onClick = { audioLauncher.launch(arrayOf("audio/*")) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isProcessing
            ) {
                Icon(Icons.Default.AudioFile, contentDescription = null)
                Text("  " + stringResource(R.string.import_pick_audio))
            }

            Button(
                onClick = { videoLauncher.launch(arrayOf("video/*")) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isProcessing
            ) {
                Icon(Icons.Default.VideoFile, contentDescription = null)
                Text("  " + stringResource(R.string.import_pick_video))
            }

            if (state.isProcessing) {
                CircularProgressIndicator()
            }
            state.error?.let { error ->
                Text(error, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
