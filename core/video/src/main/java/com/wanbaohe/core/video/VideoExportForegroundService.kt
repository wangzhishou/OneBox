/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.core.video

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.shifenmiao.core.R
import java.util.concurrent.atomic.AtomicReference

/**
 * 视频后台转码前台服务：用户切出应用时持续保活并在通知栏展示进度，完成后推送可点击直达播放器的通知。
 */
class VideoExportForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        when (intent?.action) {
            ACTION_START -> {
                val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
                val notification = buildProgressNotification(title = title, percent = 0)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID_PROGRESS,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
                    )
                } else {
                    startForeground(NOTIFICATION_ID_PROGRESS, notification)
                }
            }

            ACTION_PROGRESS -> {
                val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
                val percent = intent.getIntExtra(EXTRA_PERCENT, 0).coerceIn(0, 100)
                val manager = getSystemService(NotificationManager::class.java)
                manager?.notify(
                    NOTIFICATION_ID_PROGRESS,
                    buildProgressNotification(title = title, percent = percent),
                )
            }

            ACTION_CANCEL -> {
                activeCancelCallback.get()?.invoke()
                stopSelfSafely()
            }

            ACTION_COMPLETE -> {
                val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
                val text = intent.getStringExtra(EXTRA_TEXT).orEmpty()
                val deepLink = intent.getStringExtra(EXTRA_DEEP_LINK).orEmpty()
                stopSelfSafely()
                if (title.isNotBlank()) {
                    val manager = getSystemService(NotificationManager::class.java)
                    manager?.notify(
                        NOTIFICATION_ID_RESULT,
                        buildCompleteNotification(title = title, text = text, deepLink = deepLink),
                    )
                }
            }

            ACTION_STOP -> stopSelfSafely()
        }
        return START_NOT_STICKY
    }

    private fun stopSelfSafely() {
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.video_tools_title),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
        if (manager.getNotificationChannel(CHANNEL_ID_DONE) == null) {
            val doneChannel = NotificationChannel(
                CHANNEL_ID_DONE,
                getString(R.string.video_tools_export_done),
                NotificationManager.IMPORTANCE_DEFAULT,
            )
            manager.createNotificationChannel(doneChannel)
        }
    }

    private fun buildProgressNotification(title: String, percent: Int): Notification {
        val cancelIntent = Intent(this, VideoExportForegroundService::class.java).apply {
            action = ACTION_CANCEL
        }
        val cancelPending = PendingIntent.getService(
            this,
            1,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title.ifBlank { getString(R.string.video_tools_exporting_title) })
            .setContentText("$percent%")
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setProgress(100, percent, percent <= 0)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, getString(R.string.cancel), cancelPending)
            .build()
    }

    private fun buildCompleteNotification(
        title: String,
        text: String,
        deepLink: String,
    ): Notification {
        val openPending = deepLink.takeIf { it.isNotBlank() }?.let { uriStr ->
            val openIntent = Intent(Intent.ACTION_VIEW, Uri.parse(uriStr)).apply {
                setPackage(packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            PendingIntent.getActivity(
                this,
                2,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
        return NotificationCompat.Builder(this, CHANNEL_ID_DONE)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .apply {
                if (openPending != null) setContentIntent(openPending)
            }
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "video_tools_export"
        private const val CHANNEL_ID_DONE = "video_tools_export_done"
        private const val NOTIFICATION_ID_PROGRESS = 42011
        private const val NOTIFICATION_ID_RESULT = 42012

        private const val ACTION_START = "com.wanbaohe.core.video.action.START"
        private const val ACTION_PROGRESS = "com.wanbaohe.core.video.action.PROGRESS"
        private const val ACTION_CANCEL = "com.wanbaohe.core.video.action.CANCEL"
        private const val ACTION_COMPLETE = "com.wanbaohe.core.video.action.COMPLETE"
        private const val ACTION_STOP = "com.wanbaohe.core.video.action.STOP"

        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_TEXT = "extra_text"
        private const val EXTRA_PERCENT = "extra_percent"
        private const val EXTRA_DEEP_LINK = "extra_deep_link"

        private val activeCancelCallback = AtomicReference<(() -> Unit)?>(null)

        fun start(context: Context, title: String, onCancel: () -> Unit) {
            activeCancelCallback.set(onCancel)
            val intent = Intent(context, VideoExportForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TITLE, title)
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun updateProgress(context: Context, title: String, percent: Int) {
            val intent = Intent(context, VideoExportForegroundService::class.java).apply {
                action = ACTION_PROGRESS
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_PERCENT, percent)
            }
            runCatching { context.startService(intent) }
        }

        fun complete(context: Context, title: String, text: String, deepLink: String) {
            activeCancelCallback.set(null)
            val intent = Intent(context, VideoExportForegroundService::class.java).apply {
                action = ACTION_COMPLETE
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_TEXT, text)
                putExtra(EXTRA_DEEP_LINK, deepLink)
            }
            runCatching { context.startService(intent) }
        }

        fun stop(context: Context) {
            activeCancelCallback.set(null)
            val intent = Intent(context, VideoExportForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }
    }
}
