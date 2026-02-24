package com.midxv.cloudx

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

class UploadForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createNotificationChannel()

        val notification = NotificationCompat.Builder(this, "cloudx_upload_channel")
            .setContentTitle("CloudX Uploading")
            .setContentText("Your files are uploading securely in the background...")
            .setSmallIcon(android.R.drawable.stat_sys_upload) // System default upload icon
            .setProgress(0, 0, true) // Indeterminate progress
            .setOngoing(true)
            .build()

        // Keeps the app alive to finish S3 Uploads at maximum network speed
        startForeground(101, notification)

        return START_NOT_STICKY
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "cloudx_upload_channel",
                "File Uploads",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }
}