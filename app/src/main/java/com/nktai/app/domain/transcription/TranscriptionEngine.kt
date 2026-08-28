package com.nktai.app.domain.transcription

import com.nktai.app.domain.model.SpokenLanguage
import com.nktai.app.domain.model.Summary
import com.nktai.app.domain.model.TranscriptSegment
import java.io.File

data class TranscriptionResult(
    val remoteTranscriptId: String?,
    val fullText: String,
    val segments: List<TranscriptSegment>,
    /** Null when this engine cannot produce an AI summary (e.g. the on-device fallback). */
    val summary: Summary?,
    val durationMs: Long
)

class TranscriptionException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Abstraction over a speech-to-text + speaker-diarization + summarization backend, so the
 * provider can be swapped without touching the rest of the app. [AssemblyAiTranscriptionEngine]
 * is the default (transcription, speaker labels, summaries and Q&A from one API key);
 * [OnDeviceTranscriptionEngine] is a free, offline fallback used when no API key is configured,
 * with the tradeoff of no speaker labels and no AI summary.
 */
interface TranscriptionEngine {
    val supportsSpeakerLabels: Boolean
    val supportsSummary: Boolean

    suspend fun transcribeAudioFile(
        recordingId: String,
        audioFile: File,
        language: SpokenLanguage
    ): TranscriptionResult

    /** Extracts a transcript + summary directly from already-available text (e.g. an imported PDF). */
    suspend fun summarizeText(recordingId: String, text: String): Summary?
}
