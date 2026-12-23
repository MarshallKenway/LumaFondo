package com.example.engine

import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.LumaFondoApp
import java.util.concurrent.TimeUnit

class WallpaperRotationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? LumaFondoApp ?: return Result.failure()
        val settings = app.repository.getCurrentSettings()
        if (!settings.autoRotateEnabled) {
            return Result.success()
        }
        if (settings.onlyWhileScreenOn) {
            val powerManager = applicationContext.getSystemService(PowerManager::class.java)
            val keyguardManager = applicationContext.getSystemService(KeyguardManager::class.java)
            val isInteractive = powerManager?.isInteractive ?: true
            val isLocked = keyguardManager?.isKeyguardLocked ?: false
            if (!isInteractive || isLocked) {
                return Result.success()
            }
        }
        val locationStale = System.currentTimeMillis() - settings.lastLocationTimestamp >= 30L * 60L * 1000L
        val outcome = app.repository.runAutomaticChange(
            refreshLocation = !settings.powerSaverDisableGps && locationStale
        )
        return if (outcome.isSuccess) Result.success() else Result.retry()
    }
}

object RotationScheduler {
    private const val WORK_NAME = "lumafondo_auto_rotation"

    fun syncSchedule(
        context: Context,
        enabled: Boolean,
        intervalSeconds: Long,
        onlyWhileScreenOn: Boolean
    ) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled || intervalSeconds <= 0L) {
            workManager.cancelUniqueWork(WORK_NAME)
            ScreenWatchService.stop(context)
            return
        }

        if (onlyWhileScreenOn) {
            // Exact interval ONLY while screen is on and unlocked; zero wakeups while locked
            workManager.cancelUniqueWork(WORK_NAME)
            ScreenWatchService.start(context)
        } else {
            // Background periodic schedule via WorkManager (OS minimum: 15 min)
            ScreenWatchService.stop(context)
            val safeMinutes = ((intervalSeconds + 59L) / 60L).coerceAtLeast(15L)
            val request = PeriodicWorkRequestBuilder<WallpaperRotationWorker>(
                safeMinutes,
                TimeUnit.MINUTES
            ).build()
            workManager.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
