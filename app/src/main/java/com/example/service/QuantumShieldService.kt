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
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Foreground service (dataSync) keeping QryptWeb's privacy session, cookie isolation
 * containers, and encrypted state resilient against aggressive Android background kills.
 */
class QuantumShieldService : Service() {

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_SHIELD -> {
                _isRunning.value = false
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_NUKE_AND_STOP -> {
                _nukeRequestedFromNotification.value = System.currentTimeMillis()
                _isRunning.value = false
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        _isRunning.value = true
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep session alive safely without crashing if user keeps Background Shield armed
        super.onTaskRemoved(rootIntent)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val nukeIntent = Intent(this, QuantumShieldService::class.java).apply {
            action = ACTION_NUKE_AND_STOP
        }
        val nukePending = PendingIntent.getService(
            this,
            102,
            nukeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.shield_notification_title))
            .setContentText(getString(R.string.shield_notification_body))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPending)
            .addAction(0, getString(R.string.shield_action_open), openPending)
            .addAction(0, getString(R.string.shield_action_nuke), nukePending)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "qryptweb_quantum_shield"
        const val NOTIFICATION_ID = 4096
        const val ACTION_START_SHIELD = "com.example.action.START_SHIELD"
        const val ACTION_STOP_SHIELD = "com.example.action.STOP_SHIELD"
        const val ACTION_NUKE_AND_STOP = "com.example.action.NUKE_AND_STOP"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _nukeRequestedFromNotification = MutableStateFlow(0L)
        val nukeRequestedFromNotification: StateFlow<Long> = _nukeRequestedFromNotification.asStateFlow()

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val mgr = context.getSystemService(NotificationManager::class.java)
                val existing = mgr.getNotificationChannel(CHANNEL_ID)
                if (existing == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        "Quantum Background Shield",
                        NotificationManager.IMPORTANCE_LOW,
                    ).apply {
                        description = "Keeps QryptWeb isolated containers and memory guard active in background."
                        setShowBadge(false)
                    }
                    mgr.createNotificationChannel(channel)
                }
            }
        }

        fun start(context: Context) {
            ensureChannel(context)
            val intent = Intent(context, QuantumShieldService::class.java).apply {
                action = ACTION_START_SHIELD
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, QuantumShieldService::class.java).apply {
                action = ACTION_STOP_SHIELD
            }
            runCatching { context.startService(intent) }
        }
    }
}
