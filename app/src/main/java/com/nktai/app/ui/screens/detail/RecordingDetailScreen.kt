package com.nktai.app.ui.screens.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.nktai.app.R
import com.nktai.app.domain.model.ActionItem
import com.nktai.app.domain.model.ProcessingStatus
import com.nktai.app.domain.model.QaExchange
import com.nktai.app.domain.model.TranscriptSegment
import com.nktai.app.util.formatClockDuration

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordingDetailScreen(
    onBack: () -> Unit,
    viewModel: RecordingDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        stringResource(R.string.detail_tab_transcript),
        stringResource(R.string.detail_tab_summary),
        stringResource(R.string.detail_tab_ask)
    )

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(state.recording?.title.orEmpty()) })
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            StatusBanner(state, onRetry = viewModel::retryProcessing)

            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(selected = selectedTab == index, onClick = { selectedTab = index }, text = { Text(title) })
                }
            }

            when (selectedTab) {
                0 -> TranscriptTab(state, viewModel::onTranscriptQueryChange)
                1 -> SummaryTab(state)
                2 -> AskAiTab(state, viewModel::askQuestion)
            }
        }
    }
}

@Composable
private fun StatusBanner(state: RecordingDetailUiState, onRetry: () -> Unit) {
    val recording = state.recording ?: return
    val text = when (recording.status) {
        ProcessingStatus.PENDING, ProcessingStatus.UPLOADING, ProcessingStatus.TRANSCRIBING -> stringResource(R.string.detail_status_transcribing)
        ProcessingStatus.SUMMARIZING -> stringResource(R.string.detail_status_summarizing)
        ProcessingStatus.READY -> null
        ProcessingStatus.FAILED -> stringResource(R.string.detail_status_failed)
    }
    if (text != null) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (recording.status == ProcessingStatus.FAILED) {
                Text(text, color = MaterialTheme.colorScheme.error, modifier = Modifier.clickableRetry(onRetry))
            } else {
                CircularProgressIndicator(modifier = Modifier.padding(end = 4.dp))
                Text(text)
            }
        }
    }
}

private fun Modifier.clickableRetry(onRetry: () -> Unit): Modifier =
    this.then(androidx.compose.foundation.clickable(onClick = onRetry))

@Composable
private fun TranscriptTab(state: RecordingDetailUiState, onQueryChange: (String) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = state.transcriptQuery,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            placeholder = { Text(stringResource(R.string.home_search_hint)) },
            singleLine = true
        )
        LazyColumn {
            items(state.segments, key = { it.id }) { segment -> TranscriptRow(segment) }
        }
    }
}

@Composable
private fun TranscriptRow(segment: TranscriptSegment) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            if (segment.speaker != null) {
                Text(segment.speaker.displayName, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Text(formatClockDuration(segment.startMs), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
        }
        Text(segment.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun SummaryTab(state: RecordingDetailUiState) {
    val summary = state.summary
    if (summary == null) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text(stringResource(R.string.detail_status_summarizing))
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Text(summary.overview, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge)
            }
        }
        if (summary.keyPoints.isNotEmpty()) {
            item { Text(stringResource(R.string.detail_key_points), style = MaterialTheme.typography.titleMedium) }
            items(summary.keyPoints) { point -> Text("•  $point", Modifier.padding(vertical = 4.dp)) }
        }
        if (summary.actionItems.isNotEmpty()) {
            item { Text(stringResource(R.string.detail_action_items), style = MaterialTheme.typography.titleMedium) }
            items(summary.actionItems) { item -> ActionItemRow(item) }
        }
    }
}

@Composable
private fun ActionItemRow(item: ActionItem) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (item.assignee != null) {
            Text(item.assignee + ":", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Text(item.text)
    }
}

@Composable
private fun AskAiTab(state: RecordingDetailUiState, onAsk: (String) -> Unit) {
    var question by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().padding(16.dp).weight(1f, fill = true), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (state.qaHistory.isEmpty()) {
                item { Text(stringResource(R.string.detail_ask_empty), style = MaterialTheme.typography.bodyMedium) }
            }
            items(state.qaHistory) { exchange -> QaExchangeCard(exchange) }
            if (state.isAsking) {
                item { CircularProgressIndicator() }
            }
            state.askError?.let { error ->
                item { Text(error, color = MaterialTheme.colorScheme.error) }
            }
        }
        HorizontalDivider()
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            OutlinedTextField(
                value = question,
                onValueChange = { question = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text(stringResource(R.string.detail_ask_hint)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onAsk(question); question = "" }),
                singleLine = true
            )
            IconButton(onClick = { onAsk(question); question = "" }) {
                Icon(Icons.Default.Send, contentDescription = null)
            }
        }
    }
}

@Composable
private fun QaExchangeCard(exchange: QaExchange) {
    Column(Modifier.fillMaxWidth()) {
        Text(exchange.question, style = MaterialTheme.typography.titleMedium)
        Text(exchange.answer, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 4.dp))
    }
}
