package com.nktai.app.domain.transcription

import com.nktai.app.data.remote.assemblyai.AssemblyAiApi
import com.nktai.app.data.remote.assemblyai.CreateTranscriptRequest
import com.nktai.app.data.remote.assemblyai.LemurTaskRequest
import com.nktai.app.data.remote.assemblyai.TranscriptResponse
import com.nktai.app.data.remote.assemblyai.TranscriptStatus
import com.nktai.app.data.remote.assemblyai.Utterance
import com.nktai.app.domain.model.ActionItem
import com.nktai.app.domain.model.Speaker
import com.nktai.app.domain.model.SpokenLanguage
import com.nktai.app.domain.model.Summary
import com.nktai.app.domain.model.TranscriptSegment
import kotlinx.coroutines.delay
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AssemblyAiTranscriptionEngine @Inject constructor(
    private val api: AssemblyAiApi
) : TranscriptionEngine {

    override val supportsSpeakerLabels: Boolean = true
    override val supportsSummary: Boolean = true

    override suspend fun transcribeAudioFile(
        recordingId: String,
        audioFile: File,
        language: SpokenLanguage
    ): TranscriptionResult {
        val uploadUrl = uploadFile(audioFile)

        val request = CreateTranscriptRequest(
            audioUrl = uploadUrl,
            languageCode = language.code,
            languageDetection = language == SpokenLanguage.AUTO
        )
        val created = try {
            api.createTranscript(request)
        } catch (t: Throwable) {
            throw TranscriptionException("Failed to submit audio for transcription", t)
        }

        val finished = pollUntilDone(created.id)
        if (finished.status == TranscriptStatus.ERROR) {
            throw TranscriptionException(finished.error ?: "Transcription failed")
        }

        val segments = mapUtterancesToSegments(recordingId, finished.utterances)
        val summary = finished.summary?.let { toSummary(recordingId, it, finished.id) }

        return TranscriptionResult(
            remoteTranscriptId = finished.id,
            fullText = finished.text.orEmpty(),
            segments = segments,
            summary = summary,
            durationMs = ((finished.audioDurationSeconds ?: 0.0) * 1000).toLong()
        )
    }

    override suspend fun summarizeText(recordingId: String, text: String): Summary? {
        val overview = try {
            api.askQuestion(
                LemurTaskRequest(
                    inputText = text,
                    prompt = "Summarize this document in 2-3 sentences, focused on the main point."
                )
            ).response
        } catch (t: Throwable) {
            throw TranscriptionException("Failed to summarize document", t)
        }

        val bulletsRaw = try {
            api.askQuestion(
                LemurTaskRequest(
                    inputText = text,
                    prompt = "List the key points of this document as short bullet points, one per line, no numbering."
                )
            ).response
        } catch (t: Throwable) {
            ""
        }

        val actionItems = try {
            parseActionItems(
                recordingId,
                api.askQuestion(
                    LemurTaskRequest(
                        inputText = text,
                        prompt = "List any action items or follow-ups in this document. One per line as " +
                            "'Assignee: action' if an owner is named, otherwise just 'action'. " +
                            "Reply with 'None' if there are none."
                    )
                ).response
            )
        } catch (t: Throwable) {
            emptyList()
        }

        return Summary(
            recordingId = recordingId,
            overview = overview,
            keyPoints = parseBulletLines(bulletsRaw),
            actionItems = actionItems
        )
    }

    /** Uses LeMUR to answer a free-form question about a finished transcript ("Ask AI"). */
    suspend fun ask(remoteTranscriptId: String, question: String): String {
        return try {
            api.askQuestion(
                LemurTaskRequest(transcriptIds = listOf(remoteTranscriptId), prompt = question)
            ).response
        } catch (t: Throwable) {
            throw TranscriptionException("Failed to get an answer", t)
        }
    }

    private suspend fun uploadFile(audioFile: File): String {
        val mediaType = "application/octet-stream".toMediaType()
        val body = audioFile.asRequestBody(mediaType)
        return try {
            api.uploadAudio(body).uploadUrl
        } catch (t: Throwable) {
            throw TranscriptionException("Failed to upload audio", t)
        }
    }

    private suspend fun pollUntilDone(transcriptId: String): TranscriptResponse {
        var delayMs = INITIAL_POLL_DELAY_MS
        while (true) {
            val response = try {
                api.getTranscript(transcriptId)
            } catch (t: Throwable) {
                throw TranscriptionException("Failed to check transcription status", t)
            }
            if (response.status == TranscriptStatus.COMPLETED || response.status == TranscriptStatus.ERROR) {
                return response
            }
            delay(delayMs)
            delayMs = (delayMs * 1.4).toLong().coerceAtMost(MAX_POLL_DELAY_MS)
        }
    }

    private fun mapUtterancesToSegments(
        recordingId: String,
        utterances: List<Utterance>?
    ): List<TranscriptSegment> {
        if (utterances.isNullOrEmpty()) return emptyList()
        val speakerNames = mutableMapOf<String, String>()
        return utterances.map { u ->
            val displayName = speakerNames.getOrPut(u.speaker) {
                "Speaker ${speakerNames.size + 1}"
            }
            TranscriptSegment(
                id = UUID.randomUUID().toString(),
                recordingId = recordingId,
                speaker = Speaker(label = u.speaker, displayName = displayName),
                text = u.text,
                startMs = u.start,
                endMs = u.end
            )
        }
    }

    private suspend fun toSummary(recordingId: String, summaryText: String, transcriptId: String): Summary {
        val actionItems = try {
            parseActionItems(
                recordingId,
                api.askQuestion(
                    LemurTaskRequest(
                        transcriptIds = listOf(transcriptId),
                        prompt = "List any action items from this conversation. One per line as " +
                            "'Assignee: action' if an owner is named, otherwise just 'action'. " +
                            "Reply with 'None' if there are none."
                    )
                ).response
            )
        } catch (t: Throwable) {
            emptyList()
        }

        return Summary(
            recordingId = recordingId,
            overview = summaryText.lineSequence().firstOrNull { it.isNotBlank() && !it.trim().startsWith("-") }
                ?: summaryText.take(280),
            keyPoints = parseBulletLines(summaryText),
            actionItems = actionItems
        )
    }

    private fun parseBulletLines(raw: String): List<String> = raw.lineSequence()
        .map { it.trim().removePrefix("-").removePrefix("•").trim() }
        .filter { it.isNotBlank() }
        .toList()

    private fun parseActionItems(recordingId: String, raw: String): List<ActionItem> {
        if (raw.isBlank() || raw.trim().equals("none", ignoreCase = true)) return emptyList()
        return raw.lineSequence()
            .map { it.trim().removePrefix("-").removePrefix("•").trim() }
            .filter { it.isNotBlank() && !it.equals("none", ignoreCase = true) }
            .map { line ->
                val parts = line.split(":", limit = 2)
                if (parts.size == 2 && parts[0].length in 1..40) {
                    ActionItem(UUID.randomUUID().toString(), recordingId, parts[1].trim(), parts[0].trim())
                } else {
                    ActionItem(UUID.randomUUID().toString(), recordingId, line, null)
                }
            }
            .toList()
    }

    companion object {
        private const val INITIAL_POLL_DELAY_MS = 2_000L
        private const val MAX_POLL_DELAY_MS = 10_000L
    }
}
