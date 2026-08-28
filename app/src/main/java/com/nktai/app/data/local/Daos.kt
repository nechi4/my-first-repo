package com.nktai.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordingDao {
    @Query("SELECT * FROM recordings ORDER BY createdAtEpochMs DESC")
    fun observeAll(): Flow<List<RecordingEntity>>

    @Query(
        "SELECT * FROM recordings WHERE title LIKE '%' || :query || '%' " +
            "OR id IN (SELECT DISTINCT recordingId FROM transcript_segments WHERE text LIKE '%' || :query || '%') " +
            "ORDER BY createdAtEpochMs DESC"
    )
    fun search(query: String): Flow<List<RecordingEntity>>

    @Query("SELECT * FROM recordings WHERE id = :id")
    fun observeById(id: String): Flow<RecordingEntity?>

    @Query("SELECT * FROM recordings WHERE id = :id")
    suspend fun getById(id: String): RecordingEntity?

    @Upsert
    suspend fun upsert(recording: RecordingEntity)

    @Query("UPDATE recordings SET status = :status, errorMessage = :error WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, error: String? = null)

    @Query("UPDATE recordings SET remoteTranscriptId = :remoteId WHERE id = :id")
    suspend fun updateRemoteTranscriptId(id: String, remoteId: String)

    @Delete
    suspend fun delete(recording: RecordingEntity)
}

@Dao
interface TranscriptSegmentDao {
    @Query("SELECT * FROM transcript_segments WHERE recordingId = :recordingId ORDER BY startMs ASC")
    fun observeForRecording(recordingId: String): Flow<List<TranscriptSegmentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(segments: List<TranscriptSegmentEntity>)

    @Query("DELETE FROM transcript_segments WHERE recordingId = :recordingId")
    suspend fun deleteForRecording(recordingId: String)

    @Transaction
    suspend fun replaceForRecording(recordingId: String, segments: List<TranscriptSegmentEntity>) {
        deleteForRecording(recordingId)
        insertAll(segments)
    }
}

@Dao
interface SummaryDao {
    @Query("SELECT * FROM summaries WHERE recordingId = :recordingId")
    fun observeForRecording(recordingId: String): Flow<SummaryEntity?>

    @Upsert
    suspend fun upsert(summary: SummaryEntity)
}

@Dao
interface ActionItemDao {
    @Query("SELECT * FROM action_items WHERE recordingId = :recordingId")
    fun observeForRecording(recordingId: String): Flow<List<ActionItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ActionItemEntity>)

    @Query("DELETE FROM action_items WHERE recordingId = :recordingId")
    suspend fun deleteForRecording(recordingId: String)

    @Transaction
    suspend fun replaceForRecording(recordingId: String, items: List<ActionItemEntity>) {
        deleteForRecording(recordingId)
        insertAll(items)
    }
}

@Dao
interface QaExchangeDao {
    @Query("SELECT * FROM qa_exchanges WHERE recordingId = :recordingId ORDER BY timestampEpochMs ASC")
    fun observeForRecording(recordingId: String): Flow<List<QaExchangeEntity>>

    @Insert
    suspend fun insert(exchange: QaExchangeEntity)
}
