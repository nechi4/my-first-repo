package com.nktai.app.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "recordings")
data class RecordingEntity(
    @PrimaryKey val id: String,
    val title: String,
    val source: String,
    val localAudioPath: String?,
    val durationMs: Long,
    val createdAtEpochMs: Long,
    val languageCode: String?,
    val status: String,
    val errorMessage: String?,
    val remoteTranscriptId: String?
)

@Entity(
    tableName = "transcript_segments",
    foreignKeys = [
        ForeignKey(
            entity = RecordingEntity::class,
            parentColumns = ["id"],
            childColumns = ["recordingId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("recordingId")]
)
data class TranscriptSegmentEntity(
    @PrimaryKey val id: String,
    val recordingId: String,
    val speakerLabel: String?,
    val speakerDisplayName: String?,
    val text: String,
    val startMs: Long,
    val endMs: Long
)

@Entity(
    tableName = "summaries",
    foreignKeys = [
        ForeignKey(
            entity = RecordingEntity::class,
            parentColumns = ["id"],
            childColumns = ["recordingId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("recordingId", unique = true)]
)
data class SummaryEntity(
    @PrimaryKey val recordingId: String,
    val overview: String,
    val keyPointsJoined: String
)

@Entity(
    tableName = "action_items",
    foreignKeys = [
        ForeignKey(
            entity = RecordingEntity::class,
            parentColumns = ["id"],
            childColumns = ["recordingId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("recordingId")]
)
data class ActionItemEntity(
    @PrimaryKey val id: String,
    val recordingId: String,
    val text: String,
    val assignee: String?
)

@Entity(
    tableName = "qa_exchanges",
    foreignKeys = [
        ForeignKey(
            entity = RecordingEntity::class,
            parentColumns = ["id"],
            childColumns = ["recordingId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("recordingId")]
)
data class QaExchangeEntity(
    @PrimaryKey val id: String,
    val recordingId: String,
    val question: String,
    val answer: String,
    val timestampEpochMs: Long
)
