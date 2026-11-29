package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.R
import com.example.webplayer.XenosWebPlayerActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Foreground service that keeps XenosPad's GeForce NOW Web Play session alive in the background
 * while waiting in a cloud rig queue, showing live queue count in the Android notification bar
 * and firing a heads-up alert as soon as the game rig is ready.
 */
class GfnQueueKeeperService : Service() {

    companion object {
        private const val CHANNEL_QUEUE = "xenospad_gfn_queue_channel"
        private const val CHANNEL_READY = "xenospad_gfn_ready_channel"
        private const val NOTIFICATION_ID = 4291
        private const val READY_NOTIFICATION_ID = 4292

        private const val ACTION_START_OR_UPDATE = "com.example.action.GFN_QUEUE_UPDATE"
        private const val ACTION_STOP = "com.example.action.GFN_QUEUE_STOP"
        private const val ACTION_RIG_READY = "com.example.action.GFN_QUEUE_RIG_READY"

        private const val EXTRA_GAMERS_AHEAD = "extra_gamers_ahead"
        private const val EXTRA_STATUS_TEXT = "extra_status_text"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _gamersAhead = MutableStateFlow(-1)
        val gamersAhead: StateFlow<Int> = _gamersAhead.asStateFlow()

        fun startOrUpdate(context: Context, gamersAhead: Int, statusText: String) {
            val intent = Intent(context.applicationContext, GfnQueueKeeperService::class.java).apply {
                action = ACTION_START_OR_UPDATE
                putExtra(EXTRA_GAMERS_AHEAD, gamersAhead)
                putExtra(EXTRA_STATUS_TEXT, statusText)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.applicationContext.startForegroundService(intent)
                } else {
                    context.applicationContext.startService(intent)
                }
            }
        }

        fun notifyRigReadyAndStop(context: Context) {
            if (!_isRunning.value) return
            val intent = Intent(context.applicationContext, GfnQueueKeeperService::class.java).apply {
                action = ACTION_RIG_READY
            }
            runCatching {
                context.applicationContext.startService(intent)
            }
        }

        fun stop(context: Context) {
            if (!_isRunning.value) return
            val intent = Intent(context.applicationContext, GfnQueueKeeperService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching {
                context.applicationContext.startService(intent)
            }
        }
    }

    private var isForegroundStarted = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                _isRunning.value = false
                _gamersAhead.value = -1
                isForegroundStarted = false
                runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_RIG_READY -> {
                showRigReadyNotification()
                _isRunning.value = false
                _gamersAhead.value = -1
                isForegroundStarted = false
                runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                val ahead = intent?.getIntExtra(EXTRA_GAMERS_AHEAD, -1) ?: -1
                val statusText = intent?.getStringExtra(EXTRA_STATUS_TEXT).orEmpty()
                _gamersAhead.value = ahead
                _isRunning.value = true
                promoteOrUpdateForeground(ahead, statusText)
                return START_STICKY
            }
        }
    }

    private fun promoteOrUpdateForeground(gamersAhead: Int, statusText: String) {
        val notification = buildQueueNotification(gamersAhead, statusText)
        if (!isForegroundStarted) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            isForegroundStarted = true
        } else {
            getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, notification)
        }
    }

    private fun buildQueueNotification(gamersAhead: Int, statusText: String): Notification {
        val returnIntent = Intent(this, XenosWebPlayerActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
        val returnPi = PendingIntent.getActivity(
            this,
            101,
            returnIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopPi = PendingIntent.getService(
            this,
            102,
            Intent(this, GfnQueueKeeperService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val title = when {
            gamersAhead > 1 -> "GeForce NOW Queue • $gamersAhead gamers ahead"
            gamersAhead == 1 -> "GeForce NOW Queue • 1 gamer ahead"
            gamersAhead == 0 -> "GeForce NOW Queue • You're next!"
            else -> "GeForce NOW Queue • Waiting in background"
        }
        val body = if (statusText.isNotBlank()) {
            "$statusText • Keeping session alive. Tap to return."
        } else {
            "Keeping GeForce NOW alive in the background. Tap to return to your game."
        }

        return NotificationCompat.Builder(this, CHANNEL_QUEUE)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(returnPi)
            .addAction(0, "Return to Game", returnPi)
            .addAction(0, "Stop", stopPi)
            .build()
    }

    private fun showRigReadyNotification() {
        val returnIntent = Intent(this, XenosWebPlayerActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
        val returnPi = PendingIntent.getActivity(
            this,
            103,
            returnIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notif = NotificationCompat.Builder(this, CHANNEL_READY)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Your GeForce NOW Rig is Ready!")
            .setContentText("Queue finished — tap now to jump straight into your game.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(returnPi)
            .build()
        getSystemService(NotificationManager::class.java)?.notify(READY_NOTIFICATION_ID, notif)
    }

    private fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            val queueChannel = NotificationChannel(
                CHANNEL_QUEUE,
                "GeForce NOW Background Queue",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows live GeForce NOW queue position while keeping your session alive in the background."
            }
            val readyChannel = NotificationChannel(
                CHANNEL_READY,
                "GeForce NOW Rig Ready Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts you when your GeForce NOW queue completes and your game starts."
            }
            nm.createNotificationChannel(queueChannel)
            nm.createNotificationChannel(readyChannel)
        }
    }

    override fun onDestroy() {
        _isRunning.value = false
        _gamersAhead.value = -1
        isForegroundStarted = false
        super.onDestroy()
    }
}
