package com.nktai.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class NktAiApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(applicationContext)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)

        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_RECORDING,
                "Recording",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Ongoing audio recording status" }
        )

        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_PROCESSING,
                "Transcription & summaries",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Transcript and summary ready notifications" }
        )
    }

    companion object {
        const val CHANNEL_RECORDING = "nkt_recording"
        const val CHANNEL_PROCESSING = "nkt_processing"
    }
}
