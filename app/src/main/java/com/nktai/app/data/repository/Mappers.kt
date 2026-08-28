package com.nktai.app.data.repository

import com.nktai.app.data.local.ActionItemEntity
import com.nktai.app.data.local.RecordingEntity
import com.nktai.app.data.local.SummaryEntity
import com.nktai.app.data.local.TranscriptSegmentEntity
import com.nktai.app.domain.model.ActionItem
import com.nktai.app.domain.model.ProcessingStatus
import com.nktai.app.domain.model.Recording
import com.nktai.app.domain.model.RecordingSource
import com.nktai.app.domain.model.Speaker
import com.nktai.app.domain.model.SpokenLanguage
import com.nktai.app.domain.model.Summary
import com.nktai.app.domain.model.TranscriptSegment

fun RecordingEntity.toDomain(): Recording = Recording(
    id = id,
    title = title,
    source = RecordingSource.valueOf(source),
    localAudioPath = localAudioPath,
    durationMs = durationMs,
    createdAtEpochMs = createdAtEpochMs,
    language = SpokenLanguage.fromCode(languageCode),
    status = ProcessingStatus.valueOf(status),
    errorMessage = errorMessage,
    remoteTranscriptId = remoteTranscriptId
)

fun Recording.toEntity(): RecordingEntity = RecordingEntity(
    id = id,
    title = title,
    source = source.name,
    localAudioPath = localAudioPath,
    durationMs = durationMs,
    createdAtEpochMs = createdAtEpochMs,
    languageCode = language.code,
    status = status.name,
    errorMessage = errorMessage,
    remoteTranscriptId = remoteTranscriptId
)

fun TranscriptSegmentEntity.toDomain(): TranscriptSegment = TranscriptSegment(
    id = id,
    recordingId = recordingId,
    speaker = speakerLabel?.let { Speaker(it, speakerDisplayName ?: it) },
    text = text,
    startMs = startMs,
    endMs = endMs
)

fun TranscriptSegment.toEntity(): TranscriptSegmentEntity = TranscriptSegmentEntity(
    id = id,
    recordingId = recordingId,
    speakerLabel = speaker?.label,
    speakerDisplayName = speaker?.displayName,
    text = text,
    startMs = startMs,
    endMs = endMs
)

fun ActionItemEntity.toDomain(): ActionItem = ActionItem(id, recordingId, text, assignee)

fun ActionItem.toEntity(recordingId: String): ActionItemEntity =
    ActionItemEntity(id, recordingId, text, assignee)

fun SummaryEntity.toDomain(actionItems: List<ActionItem>): Summary = Summary(
    recordingId = recordingId,
    overview = overview,
    keyPoints = if (keyPointsJoined.isBlank()) emptyList() else keyPointsJoined.split(KEY_POINT_DELIMITER),
    actionItems = actionItems
)

fun Summary.toEntity(): SummaryEntity = SummaryEntity(
    recordingId = recordingId,
    overview = overview,
    keyPointsJoined = keyPoints.joinToString(KEY_POINT_DELIMITER)
)

private const val KEY_POINT_DELIMITER = "␟"
