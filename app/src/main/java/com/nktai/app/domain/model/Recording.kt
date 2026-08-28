package com.nktai.app.domain.model

/** Where a recording's audio originated from. */
enum class RecordingSource {
    MIC_RECORDING,
    PHONE_CALL,
    IMPORTED_AUDIO,
    IMPORTED_VIDEO,
    IMPORTED_PDF
}

enum class ProcessingStatus {
    PENDING,
    UPLOADING,
    TRANSCRIBING,
    SUMMARIZING,
    READY,
    FAILED
}

/** Spoken language for transcription. Codes follow AssemblyAI's language_code values. */
enum class SpokenLanguage(val code: String?, val displayName: String) {
    AUTO(null, "Auto-detect"),
    ENGLISH("en", "English"),
    FRENCH("fr", "Français"),
    ROMANIAN("ro", "Română"),
    SPANISH("es", "Español");

    companion object {
        fun fromCode(code: String?): SpokenLanguage =
            entries.firstOrNull { it.code == code } ?: AUTO
    }
}

data class Recording(
    val id: String,
    val title: String,
    val source: RecordingSource,
    val localAudioPath: String?,
    val durationMs: Long,
    val createdAtEpochMs: Long,
    val language: SpokenLanguage,
    val status: ProcessingStatus,
    val errorMessage: String? = null,
    val remoteTranscriptId: String? = null
)

data class Speaker(
    val label: String,
    val displayName: String
)

data class TranscriptSegment(
    val id: String,
    val recordingId: String,
    val speaker: Speaker?,
    val text: String,
    val startMs: Long,
    val endMs: Long
)

data class ActionItem(
    val id: String,
    val recordingId: String,
    val text: String,
    val assignee: String? = null
)

data class Summary(
    val recordingId: String,
    val overview: String,
    val keyPoints: List<String>,
    val actionItems: List<ActionItem>
)

data class QaExchange(
    val id: String,
    val recordingId: String,
    val question: String,
    val answer: String,
    val timestampEpochMs: Long
)
