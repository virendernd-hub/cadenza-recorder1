package com.cadenza.recorder

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

class CallStateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_DISMISS_PROMPT) {
            NotificationHelper.cancelPrompt(context)
            return
        }

        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val autoPromptEnabled = prefs.getBoolean(KEY_AUTO_PROMPT, true)
        if (!autoPromptEnabled) return

        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        when (state) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                if (canPostNotification(context)) {
                    NotificationHelper.showPrompt(
                        context,
                        "Incoming Call",
                        "Record this call? Tap Start Recording to begin."
                    )
                }
            }
            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                if (!RecordingService.isRecording && canPostNotification(context)) {
                    NotificationHelper.showPrompt(
                        context,
                        "Call Connected",
                        "Would you like to record this call?"
                    )
                }
            }
            TelephonyManager.EXTRA_STATE_IDLE -> {
                NotificationHelper.cancelPrompt(context)
                if (RecordingService.isRecording) {
                    val stopIntent = Intent(context, RecordingService::class.java).apply {
                        action = RecordingService.ACTION_STOP
                    }
                    context.startService(stopIntent)
                }
            }
        }
    }

    private fun canPostNotification(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    companion object {
        const val ACTION_DISMISS_PROMPT = "com.cadenza.recorder.ACTION_DISMISS_PROMPT"
        const val PREFS_NAME = "cadenza_prefs"
        const val KEY_AUTO_PROMPT = "auto_prompt_calls"
    }
}
