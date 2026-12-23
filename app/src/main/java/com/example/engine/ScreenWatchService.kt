package com.example.engine

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.LumaFondoApp
import com.example.MainActivity
import com.example.R
import com.example.data.model.RotationInterval
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Lightweight screen-on slideshow service.
 * Advances the wallpaper on the exact interval selected by the user ONLY while the screen
 * is interactive and unlocked, and stops immediately when the screen turns off or locks.
 */
class ScreenWatchService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var receiverRegistered = false
    private var timerJob: Job? = null
    private var activeIntervalSeconds: Long = -1L
    private var lastNotificationText: String? = null
    private var lastEventSyncMs: Long = 0L

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                Intent.ACTION_SCREEN_OFF -> cancelTimer()
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (now - lastEventSyncMs >= 1_000L) {
                        lastEventSyncMs = now
                        syncState()
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForegroundSafely("Iniciando rotación...")
        registerScreenReceiver()
        syncState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundSafely("Rotación con pantalla encendida")
        registerScreenReceiver()
        syncState()
        return START_STICKY
    }

    override fun onDestroy() {
        cancelTimer()
        unregisterScreenReceiver()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun syncState() {
        val app = applicationContext as? LumaFondoApp ?: return
        serviceScope.launch {
            val settings = app.repository.getCurrentSettings()
            if (!settings.autoRotateEnabled ||
                !settings.onlyWhileScreenOn ||
                settings.rotationIntervalSeconds <= 0L
            ) {
                cancelTimer()
                stopSelf()
                return@launch
            }

            val intervalLabel = RotationInterval.fromSeconds(settings.rotationIntervalSeconds).label
            val isActiveNow = isScreenOnAndUnlocked()
            val statusText = if (isActiveNow) {
                "Cambia cada $intervalLabel · pantalla encendida"
            } else {
                "Pausada mientras la pantalla está bloqueada"
            }
            updateNotification(statusText)

            if (isActiveNow) {
                startOrRestartTimer(app, settings.rotationIntervalSeconds)
            } else {
                cancelTimer()
            }
        }
    }

    private fun startOrRestartTimer(app: LumaFondoApp, intervalSeconds: Long) {
        val safeSeconds = intervalSeconds.coerceAtLeast(60L)
        if (timerJob?.isActive == true && activeIntervalSeconds == safeSeconds) return
        cancelTimer()
        activeIntervalSeconds = safeSeconds
        timerJob = serviceScope.launch {
            val delayMs = safeSeconds * 1_000L
            while (isActive) {
                delay(delayMs)
                val settings = app.repository.getCurrentSettings()
                if (!settings.autoRotateEnabled || !settings.onlyWhileScreenOn) {
                    stopSelf()
                    break
                }
                if (!isScreenOnAndUnlocked()) {
                    break
                }
                if (settings.rotationIntervalSeconds.coerceAtLeast(60L) != safeSeconds) {
                    startOrRestartTimer(app, settings.rotationIntervalSeconds)
                    break
                }
                // Never wake the GPS radio on short screen-on timer ticks to avoid heating and battery drain
                app.repository.runAutomaticChange(refreshLocation = false)
            }
        }
    }

    private fun cancelTimer() {
        timerJob?.cancel()
        timerJob = null
        activeIntervalSeconds = -1L
    }

    private fun isScreenOnAndUnlocked(): Boolean {
        val powerManager = getSystemService(PowerManager::class.java)
        val keyguardManager = getSystemService(KeyguardManager::class.java)
        val isInteractive = powerManager?.isInteractive ?: true
        val isLocked = keyguardManager?.isKeyguardLocked ?: false
        return isInteractive && !isLocked
    }

    private fun startForegroundSafely(contentText: String) {
        val notification = buildNotification(contentText)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
            stopSelf()
        }
    }

    private fun updateNotification(contentText: String) {
        if (contentText == lastNotificationText) return
        lastNotificationText = contentText
        try {
            val manager = getSystemService(NotificationManager::class.java)
            manager?.notify(NOTIFICATION_ID, buildNotification(contentText))
        } catch (_: Exception) {
        }
    }

    private fun registerScreenReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        try {
            ContextCompat.registerReceiver(
                this,
                screenReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        } catch (_: Exception) {
            receiverRegistered = false
        }
    }

    private fun unregisterScreenReceiver() {
        if (!receiverRegistered) return
        try {
            unregisterReceiver(screenReceiver)
        } catch (_: Exception) {
        } finally {
            receiverRegistered = false
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Rotación con pantalla encendida",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Mantiene activa la rotación por intervalo solo mientras la pantalla está encendida"
                setShowBadge(false)
                enableVibration(false)
                enableLights(false)
                setSound(null, null)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(contentText: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("LumaFondo · Rotación activa")
            .setContentText(contentText)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setSilent(true)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "lumafondo_screen_watch"
        private const val NOTIFICATION_ID = 4102

        fun start(context: Context) {
            val intent = Intent(context, ScreenWatchService::class.java)
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, ScreenWatchService::class.java)
            try {
                context.stopService(intent)
            } catch (_: Exception) {
            }
        }
    }
}
