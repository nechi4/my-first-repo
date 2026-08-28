package com.nktai.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        RecordingEntity::class,
        TranscriptSegmentEntity::class,
        SummaryEntity::class,
        ActionItemEntity::class,
        QaExchangeEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun recordingDao(): RecordingDao
    abstract fun transcriptSegmentDao(): TranscriptSegmentDao
    abstract fun summaryDao(): SummaryDao
    abstract fun actionItemDao(): ActionItemDao
    abstract fun qaExchangeDao(): QaExchangeDao
}
