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
import com.example.core.ServiceSnapshot
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Process-local event bus keeping the UI, ViewModel, and ForegroundService strictly synchronized.
 */
object ServiceStateBus {
    private val _state = MutableStateFlow(ServiceSnapshot())
    val state: StateFlow<ServiceSnapshot> = _state.asStateFlow()

    private val _commands = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val commands: SharedFlow<String> = _commands.asSharedFlow()

    fun update(snapshot: ServiceSnapshot) {
        _state.value = snapshot
    }

    fun emitCommand(action: String) {
        _commands.tryEmit(action)
    }
}

/**
 * Compliant Android Foreground Service (foregroundServiceType="microphone") for user-initiated
 * background assistant listening sessions with persistent notification and Pause/Resume/Stop controls.
 */
class JarvisForegroundService : Service() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                ServiceStateBus.update(ServiceSnapshot(isRunning = false, statusText = "Stopped"))
                ServiceStateBus.emitCommand(ACTION_STOP)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                val status = "Paused — tap Resume to listen"
                ServiceStateBus.update(ServiceSnapshot(isRunning = true, isPaused = true, statusText = status))
                ServiceStateBus.emitCommand(ACTION_PAUSE)
                updateNotification(isPaused = true, subtitle = status)
                return START_NOT_STICKY
            }
            ACTION_RESUME -> {
                val status = intent.getStringExtra(EXTRA_STATUS) ?: "Listening for wake word"
                ServiceStateBus.update(ServiceSnapshot(isRunning = true, isPaused = false, statusText = status))
                ServiceStateBus.emitCommand(ACTION_RESUME)
                updateNotification(isPaused = false, subtitle = status)
                return START_NOT_STICKY
            }
            ACTION_UPDATE_STATUS -> {
                val status = intent.getStringExtra(EXTRA_STATUS) ?: "Active"
                val paused = intent.getBooleanExtra(EXTRA_PAUSED, false)
                ServiceStateBus.update(
                    ServiceSnapshot(isRunning = true, isPaused = paused, statusText = status)
                )
                updateNotification(isPaused = paused, subtitle = status)
                return START_NOT_STICKY
            }
            else -> {
                val status = intent?.getStringExtra(EXTRA_STATUS) ?: "Listening for wake word"
                val notification = buildNotification(isPaused = false, subtitle = status)
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        startForeground(
                            NOTIFICATION_ID,
                            notification,
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                        )
                    } else {
                        startForeground(NOTIFICATION_ID, notification)
                    }
                    ServiceStateBus.update(
                        ServiceSnapshot(isRunning = true, isPaused = false, statusText = status)
                    )
                } catch (_: SecurityException) {
                    ServiceStateBus.update(
                        ServiceSnapshot(isRunning = false, statusText = "Microphone permission required")
                    )
                    ServiceStateBus.emitCommand(ACTION_STOP)
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        ServiceStateBus.update(ServiceSnapshot(isRunning = false, statusText = "Offline"))
        ServiceStateBus.emitCommand(ACTION_STOP)
        super.onDestroy()
    }

    private fun updateNotification(isPaused: Boolean, subtitle: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIFICATION_ID, buildNotification(isPaused, subtitle))
    }

    private fun buildNotification(isPaused: Boolean, subtitle: String): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleAction = if (isPaused) ACTION_RESUME else ACTION_PAUSE
        val toggleLabel = if (isPaused) {
            getString(R.string.notif_action_resume)
        } else {
            getString(R.string.notif_action_pause)
        }
        val toggleIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, JarvisForegroundService::class.java).setAction(toggleAction),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, JarvisForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isPaused) {
            getString(R.string.notif_paused_title)
        } else {
            getString(R.string.notif_listening_title)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_jarvis)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .addAction(0, toggleLabel, toggleIntent)
            .addAction(0, getString(R.string.notif_action_stop), stopIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "jarvis_listening_channel"
        const val NOTIFICATION_ID = 4201
        const val ACTION_START = "com.example.jarvis.ACTION_START"
        const val ACTION_PAUSE = "com.example.jarvis.ACTION_PAUSE"
        const val ACTION_RESUME = "com.example.jarvis.ACTION_RESUME"
        const val ACTION_STOP = "com.example.jarvis.ACTION_STOP"
        const val ACTION_UPDATE_STATUS = "com.example.jarvis.ACTION_UPDATE_STATUS"
        const val EXTRA_STATUS = "extra_status"
        const val EXTRA_PAUSED = "extra_paused"

        fun start(context: Context, statusText: String) {
            val intent = Intent(context, JarvisForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_STATUS, statusText)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun updateStatus(context: Context, statusText: String, isPaused: Boolean = false) {
            if (!ServiceStateBus.state.value.isRunning) return
            val intent = Intent(context, JarvisForegroundService::class.java).apply {
                action = ACTION_UPDATE_STATUS
                putExtra(EXTRA_STATUS, statusText)
                putExtra(EXTRA_PAUSED, isPaused)
            }
            runCatching { context.startService(intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, JarvisForegroundService::class.java).setAction(ACTION_STOP)
            runCatching { context.startService(intent) }
        }
    }
}
