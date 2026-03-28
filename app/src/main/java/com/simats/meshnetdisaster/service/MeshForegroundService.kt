package com.simats.meshnetdisaster.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.simats.meshnetdisaster.MainActivity
import com.simats.meshnetdisaster.R

class MeshForegroundService : Service() {

    override fun onCreate() {
        super.onCreate()

        try {
            createNotificationChannels()
            startForeground(FOREGROUND_NOTIFICATION_ID, buildForegroundNotification())
        } catch (_: Exception) {
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildForegroundNotification(): Notification {
        return NotificationCompat.Builder(this, FOREGROUND_CHANNEL_ID)
            .setContentTitle("MeshNet active")
            .setContentText("Listening for nearby mesh communication")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .build()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)

            val fgExisting = manager.getNotificationChannel(FOREGROUND_CHANNEL_ID)
            if (fgExisting == null) {
                val fgChannel = NotificationChannel(
                    FOREGROUND_CHANNEL_ID,
                    "Mesh Background Service",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Keeps mesh communication active"
                }
                manager.createNotificationChannel(fgChannel)
            }

            val sosExisting = manager.getNotificationChannel(SOS_CHANNEL_ID)
            if (sosExisting == null) {
                val sosChannel = NotificationChannel(
                    SOS_CHANNEL_ID,
                    "SOS Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Emergency SOS alerts from nearby mesh nodes"
                }
                manager.createNotificationChannel(sosChannel)
            }
        }
    }

    companion object {
        private const val FOREGROUND_CHANNEL_ID = "mesh_foreground_channel"
        private const val SOS_CHANNEL_ID = "mesh_sos_channel"
        private const val FOREGROUND_NOTIFICATION_ID = 1001

        const val EXTRA_OPEN_DESTINATION = "open_destination"
        const val DEST_INBOX = "inbox"

        fun showSosNotification(
            context: Context,
            senderNodeId: String,
            message: String
        ) {
            val appContext = context.applicationContext

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = appContext.getSystemService(NotificationManager::class.java)
                val existing = manager.getNotificationChannel(SOS_CHANNEL_ID)
                if (existing == null) {
                    val channel = NotificationChannel(
                        SOS_CHANNEL_ID,
                        "SOS Alerts",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "Emergency SOS alerts from nearby mesh nodes"
                    }
                    manager.createNotificationChannel(channel)
                }
            }

            val openAppIntent = Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_DESTINATION, DEST_INBOX)
            }

            val pendingIntent = PendingIntent.getActivity(
                appContext,
                2001,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(appContext, SOS_CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("🚨 EMERGENCY SOS")
                .setContentText(message)
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .bigText("From: ${senderNodeId.take(8)}\n\n$message")
                )
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            try {
                NotificationManagerCompat.from(appContext)
                    .notify((System.currentTimeMillis() % 100000).toInt(), notification)
            } catch (_: SecurityException) {
            }
        }
    }
}