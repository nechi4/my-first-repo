package com.nktai.app.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaRecorder
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.nktai.app.NktAiApplication
import com.nktai.app.R
import com.nktai.app.data.repository.RecordingRepository
import com.nktai.app.data.repository.SettingsRepository
import com.nktai.app.domain.model.RecordingSource
import com.nktai.app.ui.MainActivity
import com.nktai.app.util.AudioFiles
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

private enum class CallAudioRoute { BLUETOOTH, WIRED_HEADSET, EARPIECE_OR_SPEAKER }

/**
 * Best-effort call recorder (see README for the platform limits this works within).
 *
 * Primary path is the user-chosen "speaker + mic" workaround, offered as a one-tap notification
 * action. In parallel, and especially when a Bluetooth headset (e.g. AirPods) is connected, this
 * service always also attempts direct capture via [MediaRecorder.AudioSource.VOICE_COMMUNICATION]
 * so recording stays active without forcing the user off their headset — on devices/OEMs that
 * allow it this captures both sides; where it doesn't, only the near end (your own voice) is
 * captured and the speaker fallback remains the only way to guarantee both sides.
 */
@AndroidEntryPoint
class CallRecordingService : LifecycleService() {

    @Inject lateinit var recordingRepository: RecordingRepository
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var sessionState: RecordingSessionState

    private var recorder: MediaRecorder? = null
    private var currentRecordingId: String? = null
    private var currentFile: File? = null
    private var usedBluetoothSco: Boolean = false

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_CALL_ACTIVE -> handleCallActive()
            ACTION_CALL_ENDED -> handleCallEnded()
            ACTION_SWITCH_TO_SPEAKER -> switchToSpeaker()
        }
        return START_NOT_STICKY
    }

    private fun handleCallActive() {
        // A foreground service must call startForeground shortly after being started, even if
        // we end up deciding not to record (e.g. the feature is off) — this notification is
        // replaced or dismissed within a second either way.
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, buildNotification(R.string.call_recording_title, null),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
        )

        lifecycleScope.launch {
            val enabled = settingsRepository.callRecordingEnabled.first()
            val consented = settingsRepository.callRecordingConsentGiven.first()
            if (!enabled || !consented) {
                ServiceCompat.stopForeground(this@CallRecordingService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
                return@launch
            }
            beginCapture()
        }
    }

    private suspend fun beginCapture() {
        val timestamp = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date())
        val recordingId = recordingRepository.createPendingRecording(
            title = "Call – $timestamp",
            source = RecordingSource.PHONE_CALL,
            localAudioPath = null
        )
        val file = AudioFiles.newRecordingFile(this, recordingId)
        currentRecordingId = recordingId
        currentFile = file

        val route = detectRoute()
        if (route == CallAudioRoute.BLUETOOTH) {
            startBluetoothScoIfNeeded()
        }

        try {
            recorder = MediaRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128_000)
                setAudioSamplingRate(44_100)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
        } catch (t: Throwable) {
            // Some OEMs block this audio source outright for third-party apps; keep going so the
            // notification action (switch to speaker) is still offered instead of failing silently.
            recorder = null
        }

        sessionState.update {
            it.copy(phase = RecordingPhase.RECORDING, recordingId = recordingId, elapsedMs = 0L, isCallRecording = true)
        }

        val messageRes = if (route == CallAudioRoute.BLUETOOTH) {
            R.string.call_recording_bluetooth_detected
        } else {
            R.string.call_recording_limitation_notice
        }
        getSystemService(android.app.NotificationManager::class.java)
            ?.notify(NOTIFICATION_ID, buildNotification(R.string.call_recording_title, messageRes, offerSpeakerAction = route != CallAudioRoute.BLUETOOTH))
    }

    private fun handleCallEnded() {
        val id = currentRecordingId
        val file = currentFile

        runCatching {
            recorder?.stop()
            recorder?.release()
        }
        recorder = null
        stopBluetoothScoIfNeeded()
        resetSpeakerphone()

        if (id != null && file != null && file.exists() && file.length() > 0) {
            lifecycleScope.launch {
                recordingRepository.processAudioRecording(id, file)
            }
        } else if (id != null) {
            // Nothing was captured at all (e.g. VOICE_COMMUNICATION was blocked and the user
            // never switched to speaker) — drop the empty placeholder rather than leave it stuck.
            lifecycleScope.launch {
                recordingRepository.observeRecording(id).first()?.let { recordingRepository.deleteRecording(it) }
            }
        }

        sessionState.reset()
        currentRecordingId = null
        currentFile = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun switchToSpeaker() {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        @Suppress("DEPRECATION")
        audioManager.isSpeakerphoneOn = true
    }

    private fun resetSpeakerphone() {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        @Suppress("DEPRECATION")
        audioManager.isSpeakerphoneOn = false
        audioManager.mode = AudioManager.MODE_NORMAL
    }

    private fun detectRoute(): CallAudioRoute {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val hasBluetooth = devices.any {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO || it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
        }
        if (hasBluetooth) return CallAudioRoute.BLUETOOTH
        val hasWired = devices.any {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET || it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
        }
        return if (hasWired) CallAudioRoute.WIRED_HEADSET else CallAudioRoute.EARPIECE_OR_SPEAKER
    }

    private fun startBluetoothScoIfNeeded() {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (!audioManager.isBluetoothScoAvailableOffCall) return
        audioManager.startBluetoothSco()
        @Suppress("DEPRECATION")
        audioManager.isBluetoothScoOn = true
        usedBluetoothSco = true
    }

    private fun stopBluetoothScoIfNeeded() {
        if (!usedBluetoothSco) return
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.stopBluetoothSco()
        @Suppress("DEPRECATION")
        audioManager.isBluetoothScoOn = false
        usedBluetoothSco = false
    }

    private fun buildNotification(titleRes: Int, messageRes: Int?, offerSpeakerAction: Boolean = false): android.app.Notification {
        val contentIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = NotificationCompat.Builder(this, NktAiApplication.CHANNEL_RECORDING)
            .setContentTitle(getString(titleRes))
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
        messageRes?.let { builder.setContentText(getString(it)).setStyle(NotificationCompat.BigTextStyle().bigText(getString(it))) }
        if (offerSpeakerAction) {
            val speakerIntent = PendingIntent.getService(
                this, 2, Intent(this, CallRecordingService::class.java).setAction(ACTION_SWITCH_TO_SPEAKER),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            builder.addAction(0, getString(R.string.call_recording_switch_to_speaker), speakerIntent)
        }
        return builder.build()
    }

    companion object {
        const val ACTION_CALL_ACTIVE = "com.nktai.app.action.CALL_ACTIVE"
        const val ACTION_CALL_ENDED = "com.nktai.app.action.CALL_ENDED"
        const val ACTION_SWITCH_TO_SPEAKER = "com.nktai.app.action.SWITCH_TO_SPEAKER"
        private const val NOTIFICATION_ID = 43
    }
}
