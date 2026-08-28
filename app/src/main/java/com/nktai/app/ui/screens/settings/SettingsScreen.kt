package com.nktai.app.ui.screens.settings

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.nktai.app.R
import com.nktai.app.domain.model.SpokenLanguage

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var apiKeyField by remember(state.apiKey) { mutableStateOf(state.apiKey) }
    var showConsentDialog by remember { mutableStateOf(false) }
    var languageMenuExpanded by remember { mutableStateOf(false) }

    val phoneStatePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) showConsentDialog = true }

    if (showConsentDialog) {
        AlertDialog(
            onDismissRequest = { showConsentDialog = false },
            title = { Text(stringResource(R.string.call_recording_consent_title)) },
            text = { Text(stringResource(R.string.call_recording_consent_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showConsentDialog = false
                    viewModel.enableCallRecordingWithConsent()
                }) { Text(stringResource(R.string.call_recording_consent_accept)) }
            },
            dismissButton = {
                TextButton(onClick = { showConsentDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_settings)) }) }) { padding ->
        Column(
            Modifier.fillMaxWidth().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column {
                Text(stringResource(R.string.settings_api_key_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.settings_api_key_help), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = apiKeyField,
                    onValueChange = { apiKeyField = it },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    placeholder = { Text(stringResource(R.string.settings_api_key_hint)) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    trailingIcon = {
                        TextButton(onClick = { viewModel.setApiKey(apiKeyField) }) { Text(stringResource(R.string.action_save)) }
                    }
                )
            }

            HorizontalDivider()

            Column {
                Text(stringResource(R.string.settings_language_title), style = MaterialTheme.typography.titleMedium)
                ExposedDropdownMenuBox(expanded = languageMenuExpanded, onExpandedChange = { languageMenuExpanded = it }) {
                    OutlinedTextField(
                        value = state.spokenLanguage.displayName,
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier.fillMaxWidth().menuAnchor(),
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = languageMenuExpanded) }
                    )
                    DropdownMenu(expanded = languageMenuExpanded, onDismissRequest = { languageMenuExpanded = false }) {
                        SpokenLanguage.entries.forEach { language ->
                            DropdownMenuItem(
                                text = { Text(language.displayName) },
                                onClick = {
                                    viewModel.setSpokenLanguage(language)
                                    languageMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            Column {
                Text(stringResource(R.string.call_recording_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.call_recording_limitation_notice), style = MaterialTheme.typography.bodyMedium)
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.call_recording_toggle))
                    Switch(
                        checked = state.callRecordingEnabled,
                        onCheckedChange = { enabled ->
                            if (!enabled) {
                                viewModel.disableCallRecording()
                                return@Switch
                            }
                            val hasPermission = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.READ_PHONE_STATE
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!hasPermission) {
                                phoneStatePermissionLauncher.launch(Manifest.permission.READ_PHONE_STATE)
                            } else {
                                showConsentDialog = true
                            }
                        }
                    )
                }
            }

            HorizontalDivider()

            Column {
                Text(stringResource(R.string.settings_privacy_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.settings_privacy_body), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
