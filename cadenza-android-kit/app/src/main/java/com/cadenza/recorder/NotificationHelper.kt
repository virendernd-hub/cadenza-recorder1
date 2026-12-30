package com.cadenza.recorder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

object NotificationHelper {
    const val CHANNEL_PROMPT = "cadenza_call_prompt"
    const val CHANNEL_RECORDING = "cadenza_recording_active"
    const val ID_PROMPT = 1001
    const val ID_RECORDING = 1002

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val promptChannel = NotificationChannel(
                CHANNEL_PROMPT,
                "Incoming Call Prompts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Asks whether to record when a phone call comes in or connects."
                enableVibration(true)
            }

            val recordingChannel = NotificationChannel(
                CHANNEL_RECORDING,
                "Active Call Recording",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shown while Cadenza is recording audio in the background."
            }

            manager.createNotificationChannel(promptChannel)
            manager.createNotificationChannel(recordingChannel)
        }
    }

    fun buildCallPromptNotification(context: Context, title: String, body: String): Notification {
        ensureChannels(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            10,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val recordIntent = Intent(context, RecordingService::class.java).apply {
            action = RecordingService.ACTION_START
        }
        val recordPending = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PendingIntent.getForegroundService(
                context,
                11,
                recordIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            PendingIntent.getService(
                context,
                11,
                recordIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val dismissIntent = Intent(context, CallStateReceiver::class.java).apply {
            action = CallStateReceiver.ACTION_DISMISS_PROMPT
        }
        val dismissPending = PendingIntent.getBroadcast(
            context,
            12,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_PROMPT)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(0, "Start Recording", recordPending)
            .addAction(0, "Dismiss", dismissPending)
            .build()
    }

    fun buildActiveRecordingNotification(context: Context): Notification {
        ensureChannels(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            20,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, RecordingService::class.java).apply {
            action = RecordingService.ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            context,
            21,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_RECORDING)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Cadenza is recording")
            .setContentText("Audio saves privately on this device.")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(0, "Stop & Save", stopPending)
            .build()
    }

    fun cancelPrompt(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(ID_PROMPT)
    }

    fun showPrompt(context: Context, title: String, body: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(ID_PROMPT, buildCallPromptNotification(context, title, body))
    }
}
