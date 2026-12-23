package com.example.engine

import android.content.Context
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
        val outcome = app.repository.runAutomaticChange(refreshLocation = true)
        return if (outcome.isSuccess) Result.success() else Result.retry()
    }
}

object RotationScheduler {
    private const val WORK_NAME = "lumafondo_auto_rotation"

    fun syncSchedule(context: Context, enabled: Boolean, intervalMinutes: Long) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled || intervalMinutes <= 0L) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }
        val safeMinutes = intervalMinutes.coerceAtLeast(15L)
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
