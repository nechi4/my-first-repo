package com.nktai.app.ui.screens.record

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.nktai.app.R
import com.nktai.app.service.RecordingPhase
import com.nktai.app.util.formatClockDuration

@Composable
fun RecordScreen(viewModel: RecorderViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsState()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted[Manifest.permission.RECORD_AUDIO] == true) {
            viewModel.startRecording(context)
        }
    }

    fun requestAndStart() {
        val required = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            required += Manifest.permission.POST_NOTIFICATIONS
        }
        val missing = required.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) viewModel.startRecording(context) else permissionLauncher.launch(missing.toTypedArray())
    }

    Scaffold { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = formatClockDuration(state.elapsedMs),
                style = MaterialTheme.typography.titleLarge
            )

            Text(
                text = when (state.phase) {
                    RecordingPhase.IDLE -> ""
                    RecordingPhase.RECORDING -> stringResource(R.string.record_in_progress)
                    RecordingPhase.PAUSED -> stringResource(R.string.record_pause)
                    RecordingPhase.STOPPING -> ""
                },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp, bottom = 32.dp)
            )

            when (state.phase) {
                RecordingPhase.IDLE -> {
                    FilledIconButton(
                        onClick = { requestAndStart() },
                        modifier = Modifier.size(84.dp),
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors()
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = stringResource(R.string.record_start), modifier = Modifier.size(36.dp))
                    }
                }
                RecordingPhase.RECORDING, RecordingPhase.PAUSED -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        FilledIconButton(
                            onClick = {
                                if (state.phase == RecordingPhase.RECORDING) viewModel.pauseRecording(context)
                                else viewModel.resumeRecording(context)
                            },
                            modifier = Modifier.size(64.dp),
                            shape = CircleShape
                        ) {
                            Icon(
                                if (state.phase == RecordingPhase.RECORDING) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = null
                            )
                        }
                        FilledIconButton(
                            onClick = { viewModel.stopRecording(context) },
                            modifier = Modifier.size(64.dp),
                            shape = CircleShape,
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = stringResource(R.string.record_stop))
                        }
                    }
                }
                RecordingPhase.STOPPING -> Text("…")
            }

            if (state.phase != RecordingPhase.IDLE) {
                Text(
                    text = stringResource(R.string.record_background_notice),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 32.dp)
                )
            }
        }
    }
}
