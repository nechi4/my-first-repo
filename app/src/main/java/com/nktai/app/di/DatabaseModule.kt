package com.nktai.app.di

import android.content.Context
import androidx.room.Room
import com.nktai.app.data.local.AppDatabase
import com.nktai.app.data.local.ActionItemDao
import com.nktai.app.data.local.QaExchangeDao
import com.nktai.app.data.local.RecordingDao
import com.nktai.app.data.local.SummaryDao
import com.nktai.app.data.local.TranscriptSegmentDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "recordings.db").build()

    @Provides
    fun provideRecordingDao(db: AppDatabase): RecordingDao = db.recordingDao()

    @Provides
    fun provideTranscriptSegmentDao(db: AppDatabase): TranscriptSegmentDao = db.transcriptSegmentDao()

    @Provides
    fun provideSummaryDao(db: AppDatabase): SummaryDao = db.summaryDao()

    @Provides
    fun provideActionItemDao(db: AppDatabase): ActionItemDao = db.actionItemDao()

    @Provides
    fun provideQaExchangeDao(db: AppDatabase): QaExchangeDao = db.qaExchangeDao()
}
