package com.nktai.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager

/**
 * Listens for call state changes and forwards them to [CallRecordingService], which then
 * checks the user's preference/consent before doing anything. Kept deliberately dumb so it
 * can stay a fast, synchronous BroadcastReceiver.
 */
class PhoneStateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return

        val serviceIntent = Intent(context, CallRecordingService::class.java)
        when (state) {
            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                serviceIntent.action = CallRecordingService.ACTION_CALL_ACTIVE
                context.startForegroundService(serviceIntent)
            }
            TelephonyManager.EXTRA_STATE_IDLE -> {
                serviceIntent.action = CallRecordingService.ACTION_CALL_ENDED
                context.startService(serviceIntent)
            }
        }
    }
}
