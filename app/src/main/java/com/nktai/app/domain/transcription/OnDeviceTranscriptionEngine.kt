package com.nktai.app.domain.transcription

import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.nktai.app.domain.model.SpokenLanguage
import com.nktai.app.domain.model.Summary
import com.nktai.app.domain.model.TranscriptSegment
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Free, offline fallback used when no AssemblyAI API key is configured. It plays the recorded
 * file back through [android.speech.SpeechRecognizer] and captures the recognized text.
 *
 * Tradeoffs vs. [AssemblyAiTranscriptionEngine]: no speaker labels, no AI summary/Q&A, and
 * accuracy depends entirely on the on-device recognizer for the selected language.
 */
@Singleton
class OnDeviceTranscriptionEngine @Inject constructor(
    @ApplicationContext private val context: Context
) : TranscriptionEngine {

    override val supportsSpeakerLabels: Boolean = false
    override val supportsSummary: Boolean = false

    override suspend fun transcribeAudioFile(
        recordingId: String,
        audioFile: File,
        language: SpokenLanguage
    ): TranscriptionResult {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            throw TranscriptionException("On-device speech recognition is not available on this device")
        }
        val locale = when (language) {
            SpokenLanguage.ENGLISH -> Locale.US
            SpokenLanguage.FRENCH -> Locale.FRANCE
            SpokenLanguage.ROMANIAN -> Locale("ro", "RO")
            SpokenLanguage.SPANISH -> Locale("es", "ES")
            SpokenLanguage.AUTO -> Locale.getDefault()
        }

        val text = recognizeFromFile(audioFile, locale)
        val segment = TranscriptSegment(
            id = UUID.randomUUID().toString(),
            recordingId = recordingId,
            speaker = null,
            text = text,
            startMs = 0,
            endMs = audioFile.durationMsOrZero()
        )
        return TranscriptionResult(
            remoteTranscriptId = null,
            fullText = text,
            segments = if (text.isBlank()) emptyList() else listOf(segment),
            summary = null,
            durationMs = segment.endMs
        )
    }

    override suspend fun summarizeText(recordingId: String, text: String): Summary? = null

    /**
     * Streams the audio file into the recognizer as simulated live microphone input by playing
     * it back and listening concurrently. This mirrors the common workaround used since
     * [SpeechRecognizer] has no official "recognize from file" API.
     */
    private suspend fun recognizeFromFile(audioFile: File, locale: Locale): String =
        suspendCancellableCoroutine { continuation ->
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            val player = MediaPlayer()
            val builder = StringBuilder()

            fun cleanup() {
                runCatching { player.release() }
                runCatching { recognizer.destroy() }
            }

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle) {
                    results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.let { if (builder.isNotEmpty()) builder.append(" "); builder.append(it) }
                    cleanup()
                    if (continuation.isActive) continuation.resume(builder.toString().trim())
                }

                override fun onError(error: Int) {
                    cleanup()
                    if (continuation.isActive) continuation.resume(builder.toString().trim())
                }

                override fun onReadyForSpeech(params: Bundle?) {
                    runCatching {
                        player.setDataSource(audioFile.absolutePath)
                        player.prepare()
                        player.start()
                    }
                }

                override fun onPartialResults(partialResults: Bundle) {
                    partialResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.let { latest -> if (latest.length > builder.length) { builder.clear(); builder.append(latest) } }
                }

                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale.toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 60_000)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 60_000)
            }

            continuation.invokeOnCancellation { cleanup() }

            try {
                recognizer.startListening(intent)
            } catch (t: Throwable) {
                cleanup()
                if (continuation.isActive) continuation.resumeWithException(
                    TranscriptionException("On-device recognition failed to start", t)
                )
            }
        }

    private fun File.durationMsOrZero(): Long = runCatching {
        val player = MediaPlayer()
        player.setDataSource(absolutePath)
        player.prepare()
        val duration = player.duration.toLong()
        player.release()
        duration
    }.getOrDefault(0L)
}
