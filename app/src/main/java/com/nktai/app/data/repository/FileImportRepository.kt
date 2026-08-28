package com.nktai.app.data.repository

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.nktai.app.domain.model.RecordingSource
import com.nktai.app.util.AudioFiles
import com.nktai.app.util.PdfTextExtractor
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FileImportRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val pdfTextExtractor: PdfTextExtractor,
    private val recordingRepository: RecordingRepository
) {
    /** Extracts text locally, then hands it to the summarization engine. No audio is stored. */
    suspend fun importPdf(uri: Uri): String {
        val title = displayNameOf(uri) ?: "Imported PDF"
        val recordingId = recordingRepository.createPendingRecording(title, RecordingSource.IMPORTED_PDF, null)
        val text = pdfTextExtractor.extractText(context, uri)
        recordingRepository.processImportedText(recordingId, text)
        return recordingId
    }

    /**
     * Copies the picked audio/video into app storage, then uploads it as-is. AssemblyAI accepts
     * common video containers directly and extracts the audio track server-side, so no local
     * transcoding is needed here.
     */
    suspend fun importMedia(uri: Uri, isVideo: Boolean): String {
        val title = displayNameOf(uri) ?: if (isVideo) "Imported video" else "Imported audio"
        val source = if (isVideo) RecordingSource.IMPORTED_VIDEO else RecordingSource.IMPORTED_AUDIO
        val recordingId = recordingRepository.createPendingRecording(title, source, null)
        val file = copyToLocalFile(uri, recordingId)
        recordingRepository.processAudioRecording(recordingId, file)
        return recordingId
    }

    private suspend fun copyToLocalFile(uri: Uri, recordingId: String): File = withContext(Dispatchers.IO) {
        val extension = context.contentResolver.getType(uri)?.substringAfterLast('/') ?: "dat"
        val destination = File(AudioFiles.recordingsDir(context), "$recordingId.$extension")
        context.contentResolver.openInputStream(uri)?.use { input ->
            destination.outputStream().use { output -> input.copyTo(output) }
        } ?: throw IllegalStateException("Could not open selected file")
        destination
    }

    private fun displayNameOf(uri: Uri): String? =
        DocumentFile.fromSingleUri(context, uri)?.name
}
