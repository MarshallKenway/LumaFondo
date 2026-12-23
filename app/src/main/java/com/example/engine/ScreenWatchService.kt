package com.example.engine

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
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.LumaFondoApp
import com.example.MainActivity
import com.example.R
import com.example.data.model.RotationTriggerMode
import com.example.data.model.ScreenEventMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Lightweight battery-saving service that reacts exclusively to screen lock (ACTION_SCREEN_OFF)
 * and unlock (ACTION_USER_PRESENT) broadcasts instead of waking the device on periodic timers.
 */
class ScreenWatchService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var receiverRegistered = false
    private var lastTriggerAtMs = 0L

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            if (action != Intent.ACTION_SCREEN_OFF && action != Intent.ACTION_USER_PRESENT) return

            val now = System.currentTimeMillis()
            if (now - lastTriggerAtMs < DEBOUNCE_MS) return

            val app = applicationContext as? LumaFondoApp ?: return
            serviceScope.launch {
                val settings = app.repository.getCurrentSettings()
                if (!settings.autoRotateEnabled ||
                    settings.rotationTriggerMode != RotationTriggerMode.SCREEN_LOCK_UNLOCK
                ) {
                    stopSelf()
                    return@launch
                }

                val shouldFire = when (settings.screenEventMode) {
                    ScreenEventMode.LOCK_ONLY -> action == Intent.ACTION_SCREEN_OFF
                    ScreenEventMode.UNLOCK_ONLY -> action == Intent.ACTION_USER_PRESENT
                    ScreenEventMode.LOCK_AND_UNLOCK -> true
                }
                if (!shouldFire) return@launch

                lastTriggerAtMs = System.currentTimeMillis()
                // Never wake GPS during lock/unlock events to preserve battery life
                app.repository.runAutomaticChange(refreshLocation = false)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForegroundSafely()
        registerScreenReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundSafely()
        registerScreenReceiver()
        return START_STICKY
    }

    override fun onDestroy() {
        unregisterScreenReceiver()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundSafely() {
        val notification = buildNotification()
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

    private fun registerScreenReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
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
                "Cambio por bloqueo/desbloqueo",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Mantiene activo el cambio de fondo al bloquear o desbloquear para ahorrar batería"
                setShowBadge(false)
                enableVibration(false)
                enableLights(false)
                setSound(null, null)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("LumaFondo activo")
            .setContentText("Modo ahorro: cambia solo al bloquear o desbloquear")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setSilent(true)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "lumafondo_screen_watch"
        private const val NOTIFICATION_ID = 4102
        private const val DEBOUNCE_MS = 1_500L

        fun start(context: Context) {
            val intent = Intent(context, ScreenWatchService::class.java)
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Exception) {
                // System may defer starting FGS from certain background contexts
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
