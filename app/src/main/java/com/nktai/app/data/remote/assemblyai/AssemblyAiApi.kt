package com.nktai.app.data.remote.assemblyai

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.RequestBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/**
 * Thin Retrofit client for AssemblyAI (https://www.assemblyai.com/docs).
 * One provider covers transcription, speaker diarization, summarization and
 * Q&A over the transcript (LeMUR), so a single API key is all a user needs.
 */
interface AssemblyAiApi {

    @POST("v2/upload")
    suspend fun uploadAudio(@Body body: RequestBody): UploadResponse

    @POST("v2/transcript")
    suspend fun createTranscript(@Body request: CreateTranscriptRequest): TranscriptResponse

    @GET("v2/transcript/{id}")
    suspend fun getTranscript(@Path("id") id: String): TranscriptResponse

    @POST("lemur/v3/generate/task")
    suspend fun askQuestion(@Body request: LemurTaskRequest): LemurTaskResponse
}

@Serializable
data class UploadResponse(@SerialName("upload_url") val uploadUrl: String)

@Serializable
data class CreateTranscriptRequest(
    @SerialName("audio_url") val audioUrl: String,
    @SerialName("speaker_labels") val speakerLabels: Boolean = true,
    @SerialName("summarization") val summarization: Boolean = true,
    @SerialName("summary_model") val summaryModel: String = "informative",
    @SerialName("summary_type") val summaryType: String = "bullets",
    @SerialName("punctuate") val punctuate: Boolean = true,
    @SerialName("format_text") val formatText: Boolean = true,
    @SerialName("language_code") val languageCode: String? = null,
    @SerialName("language_detection") val languageDetection: Boolean = false
)

@Serializable
data class TranscriptResponse(
    val id: String,
    val status: String,
    val text: String? = null,
    val error: String? = null,
    val summary: String? = null,
    val utterances: List<Utterance>? = null,
    val words: List<Word>? = null,
    @SerialName("audio_duration") val audioDurationSeconds: Double? = null
)

@Serializable
data class Utterance(
    val speaker: String,
    val text: String,
    val start: Long,
    val end: Long
)

@Serializable
data class Word(
    val text: String,
    val start: Long,
    val end: Long,
    val speaker: String? = null
)

@Serializable
data class LemurTaskRequest(
    @SerialName("transcript_ids") val transcriptIds: List<String>? = null,
    @SerialName("input_text") val inputText: String? = null,
    val prompt: String,
    @SerialName("final_model") val finalModel: String = "default"
)

@Serializable
data class LemurTaskResponse(val response: String)

object TranscriptStatus {
    const val QUEUED = "queued"
    const val PROCESSING = "processing"
    const val COMPLETED = "completed"
    const val ERROR = "error"
}
