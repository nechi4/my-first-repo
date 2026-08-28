package com.nktai.app.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.nktai.app.NktAiApplication
import com.nktai.app.R
import com.nktai.app.data.repository.RecordingRepository
import com.nktai.app.ui.MainActivity
import com.nktai.app.util.AudioFiles
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

/**
 * Foreground service that records microphone audio for as long as the user wants, including
 * while the app is backgrounded or the screen is locked. Android keeps a foreground service
 * with an active notification alive in those states, which is what makes unlimited-length,
 * background/locked-screen recording possible without special OEM permissions.
 */
@AndroidEntryPoint
class RecordingService : Service() {

    @Inject lateinit var recordingRepository: RecordingRepository
    @Inject lateinit var sessionState: RecordingSessionState

    private val serviceScope = CoroutineScope(SupervisorJob())
    private var tickerJob: Job? = null
    private var recorder: MediaRecorder? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var currentRecordingId: String? = null
    private var currentFile: File? = null
    private var recordingStartElapsedRealtime: Long = 0L
    private var accumulatedPausedMs: Long = 0L
    private var pausedAtElapsedRealtime: Long = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val id = intent.getStringExtra(EXTRA_RECORDING_ID) ?: return START_NOT_STICKY
                val isCall = intent.getBooleanExtra(EXTRA_IS_CALL, false)
                startRecording(id, isCall)
            }
            ACTION_PAUSE -> pauseRecording()
            ACTION_RESUME -> resumeRecording()
            ACTION_STOP -> stopRecording()
        }
        return START_STICKY
    }

    private fun startRecording(recordingId: String, isCall: Boolean) {
        val file = AudioFiles.newRecordingFile(this, recordingId)
        currentRecordingId = recordingId
        currentFile = file

        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, buildNotification(0L), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        )
        acquireWakeLock()

        recorder = MediaRecorder().apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioEncodingBitRate(128_000)
            setAudioSamplingRate(44_100)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }

        recordingStartElapsedRealtime = SystemClock.elapsedRealtime()
        accumulatedPausedMs = 0L
        sessionState.update {
            it.copy(phase = RecordingPhase.RECORDING, recordingId = recordingId, elapsedMs = 0L, isCallRecording = isCall)
        }
        startTicker()
    }

    private fun pauseRecording() {
        val activeRecorder = recorder ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching { activeRecorder.pause() }
        }
        pausedAtElapsedRealtime = SystemClock.elapsedRealtime()
        sessionState.update { it.copy(phase = RecordingPhase.PAUSED) }
    }

    private fun resumeRecording() {
        val activeRecorder = recorder ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching { activeRecorder.resume() }
        }
        accumulatedPausedMs += SystemClock.elapsedRealtime() - pausedAtElapsedRealtime
        sessionState.update { it.copy(phase = RecordingPhase.RECORDING) }
    }

    private fun stopRecording() {
        sessionState.update { it.copy(phase = RecordingPhase.STOPPING) }
        tickerJob?.cancel()
        val id = currentRecordingId
        val file = currentFile

        runCatching {
            recorder?.stop()
            recorder?.release()
        }
        recorder = null
        releaseWakeLock()

        if (id != null && file != null && file.exists() && file.length() > 0) {
            serviceScope.launch {
                recordingRepository.processAudioRecording(id, file)
            }
        }

        sessionState.reset()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (true) {
                val state = sessionState.state.value
                if (state.phase == RecordingPhase.RECORDING) {
                    val elapsed = SystemClock.elapsedRealtime() - recordingStartElapsedRealtime - accumulatedPausedMs
                    sessionState.update { it.copy(elapsedMs = elapsed) }
                    updateNotification(elapsed)
                }
                delay(500)
            }
        }
    }

    private fun buildNotification(elapsedMs: Long): Notification {
        val contentIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this, 1, Intent(this, RecordingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, NktAiApplication.CHANNEL_RECORDING)
            .setContentTitle(getString(R.string.record_notification_title))
            .setContentText(formatElapsed(elapsedMs))
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(contentIntent)
            .addAction(0, getString(R.string.record_stop), stopIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun updateNotification(elapsedMs: Long) {
        getSystemService(android.app.NotificationManager::class.java)
            ?.notify(NOTIFICATION_ID, buildNotification(elapsedMs))
    }

    private fun formatElapsed(ms: Long): String {
        val totalSeconds = ms / 1000
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) "%02d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }

    private fun acquireWakeLock() {
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "NktAi:RecordingWakeLock").apply {
            setReferenceCounted(false)
            acquire(MAX_WAKE_LOCK_MS)
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.nktai.app.action.START_RECORDING"
        const val ACTION_PAUSE = "com.nktai.app.action.PAUSE_RECORDING"
        const val ACTION_RESUME = "com.nktai.app.action.RESUME_RECORDING"
        const val ACTION_STOP = "com.nktai.app.action.STOP_RECORDING"
        const val EXTRA_RECORDING_ID = "recording_id"
        const val EXTRA_IS_CALL = "is_call"
        private const val NOTIFICATION_ID = 42
        private const val MAX_WAKE_LOCK_MS = 12 * 60 * 60 * 1000L // 12h safety cap, unlimited in practice

        fun start(context: Context, recordingId: String, isCall: Boolean = false) {
            val intent = Intent(context, RecordingService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RECORDING_ID, recordingId)
                putExtra(EXTRA_IS_CALL, isCall)
            }
            context.startForegroundService(intent)
        }

        fun pause(context: Context) =
            context.startService(Intent(context, RecordingService::class.java).setAction(ACTION_PAUSE))

        fun resume(context: Context) =
            context.startService(Intent(context, RecordingService::class.java).setAction(ACTION_RESUME))

        fun stop(context: Context) =
            context.startService(Intent(context, RecordingService::class.java).setAction(ACTION_STOP))
    }
}
