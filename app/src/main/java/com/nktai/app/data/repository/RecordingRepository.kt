package com.nktai.app.data.repository

import com.nktai.app.data.local.ActionItemDao
import com.nktai.app.data.local.QaExchangeDao
import com.nktai.app.data.local.QaExchangeEntity
import com.nktai.app.data.local.RecordingDao
import com.nktai.app.data.local.SummaryDao
import com.nktai.app.data.local.TranscriptSegmentDao
import com.nktai.app.domain.model.ProcessingStatus
import com.nktai.app.domain.model.QaExchange
import com.nktai.app.domain.model.Recording
import com.nktai.app.domain.model.RecordingSource
import com.nktai.app.domain.model.SpokenLanguage
import com.nktai.app.domain.model.Summary
import com.nktai.app.domain.transcription.AssemblyAiTranscriptionEngine
import com.nktai.app.domain.transcription.OnDeviceTranscriptionEngine
import com.nktai.app.domain.transcription.TranscriptionEngine
import com.nktai.app.domain.transcription.TranscriptionException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecordingRepository @Inject constructor(
    private val recordingDao: RecordingDao,
    private val transcriptSegmentDao: TranscriptSegmentDao,
    private val summaryDao: SummaryDao,
    private val actionItemDao: ActionItemDao,
    private val qaExchangeDao: QaExchangeDao,
    private val assemblyAiEngine: AssemblyAiTranscriptionEngine,
    private val onDeviceEngine: OnDeviceTranscriptionEngine,
    private val settingsRepository: SettingsRepository
) {
    fun observeRecordings(): Flow<List<Recording>> =
        recordingDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun search(query: String): Flow<List<Recording>> =
        recordingDao.search(query).map { list -> list.map { it.toDomain() } }

    fun observeRecording(id: String): Flow<Recording?> =
        recordingDao.observeById(id).map { it?.toDomain() }

    fun observeSegments(recordingId: String) =
        transcriptSegmentDao.observeForRecording(recordingId).map { list -> list.map { it.toDomain() } }

    fun observeSummary(recordingId: String): Flow<Summary?> =
        combine(
            summaryDao.observeForRecording(recordingId),
            actionItemDao.observeForRecording(recordingId)
        ) { summaryEntity, actionItems ->
            summaryEntity?.toDomain(actionItems.map { it.toDomain() })
        }

    fun observeQaHistory(recordingId: String): Flow<List<QaExchange>> =
        qaExchangeDao.observeForRecording(recordingId).map { list ->
            list.map { QaExchange(it.id, it.recordingId, it.question, it.answer, it.timestampEpochMs) }
        }

    /** Creates a placeholder DB row before the audio file is ready to process. */
    suspend fun createPendingRecording(
        title: String,
        source: RecordingSource,
        localAudioPath: String?
    ): String {
        val id = UUID.randomUUID().toString()
        recordingDao.upsert(
            Recording(
                id = id,
                title = title,
                source = source,
                localAudioPath = localAudioPath,
                durationMs = 0,
                createdAtEpochMs = System.currentTimeMillis(),
                language = settingsRepository.spokenLanguage.first(),
                status = ProcessingStatus.PENDING
            ).toEntity()
        )
        return id
    }

    suspend fun processAudioRecording(recordingId: String, audioFile: File) {
        val language = settingsRepository.spokenLanguage.first()
        val engine = activeEngine()
        try {
            recordingDao.updateStatus(recordingId, ProcessingStatus.UPLOADING.name)
            recordingDao.updateStatus(recordingId, ProcessingStatus.TRANSCRIBING.name)
            val result = engine.transcribeAudioFile(recordingId, audioFile, language)

            transcriptSegmentDao.replaceForRecording(recordingId, result.segments.map { it.toEntity() })
            result.remoteTranscriptId?.let { recordingDao.updateRemoteTranscriptId(recordingId, it) }

            if (result.summary != null) {
                recordingDao.updateStatus(recordingId, ProcessingStatus.SUMMARIZING.name)
                persistSummary(recordingId, result.summary)
            }

            val existing = recordingDao.getById(recordingId)
            if (existing != null) {
                recordingDao.upsert(existing.copy(durationMs = result.durationMs))
            }
            recordingDao.updateStatus(recordingId, ProcessingStatus.READY.name)
        } catch (t: TranscriptionException) {
            recordingDao.updateStatus(recordingId, ProcessingStatus.FAILED.name, t.message)
        } catch (t: Throwable) {
            recordingDao.updateStatus(recordingId, ProcessingStatus.FAILED.name, t.message ?: "Unknown error")
        }
    }

    suspend fun processImportedText(recordingId: String, text: String) {
        try {
            recordingDao.updateStatus(recordingId, ProcessingStatus.SUMMARIZING.name)
            val summary = activeEngine().summarizeText(recordingId, text)
            if (summary != null) persistSummary(recordingId, summary)
            recordingDao.updateStatus(recordingId, ProcessingStatus.READY.name)
        } catch (t: Throwable) {
            recordingDao.updateStatus(recordingId, ProcessingStatus.FAILED.name, t.message ?: "Unknown error")
        }
    }

    suspend fun askQuestion(recording: Recording, question: String): String {
        val remoteId = recording.remoteTranscriptId
            ?: throw TranscriptionException("Ask AI needs an AssemblyAI transcript; on-device transcripts don't support it.")
        val answer = assemblyAiEngine.ask(remoteId, question)
        qaExchangeDao.insert(
            QaExchangeEntity(
                id = UUID.randomUUID().toString(),
                recordingId = recording.id,
                question = question,
                answer = answer,
                timestampEpochMs = System.currentTimeMillis()
            )
        )
        return answer
    }

    suspend fun deleteRecording(recording: Recording) {
        recording.localAudioPath?.let { File(it).delete() }
        recordingDao.delete(recording.toEntity())
    }

    suspend fun renameRecording(recording: Recording, newTitle: String) {
        recordingDao.upsert(recording.copy(title = newTitle).toEntity())
    }

    private suspend fun persistSummary(recordingId: String, summary: Summary) {
        summaryDao.upsert(summary.toEntity())
        actionItemDao.replaceForRecording(recordingId, summary.actionItems.map { it.toEntity(recordingId) })
    }

    private suspend fun activeEngine(): TranscriptionEngine =
        if (settingsRepository.currentApiKey().isNotBlank()) assemblyAiEngine else onDeviceEngine
}
