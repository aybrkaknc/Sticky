package com.aybrkaknc.sticky.drive

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.aybrkaknc.sticky.DependencyGraph
import java.util.concurrent.TimeUnit

class DriveSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        DependencyGraph.awaitInitialization()
        if (!DrivePreferences.connected || !DrivePreferences.autoBackup) return Result.success()

        return try {
            val token = DriveAuth.silentToken(applicationContext)
            if (token == null) DrivePreferences.lastError = "reauthorize"
            else DriveBackup.syncAll(applicationContext, token)
            Result.success()
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            DrivePreferences.lastError = e.message.orEmpty()
            Result.retry()
        }
    }
}

object DriveScheduler {
    private const val WORK_NAME = "drive-sync"

    /** Applies the current preferences: schedules the daily sync, or cancels it when auto backup is off. */
    fun update(context: Context) {
        val manager = WorkManager.getInstance(context)
        if (!DrivePreferences.connected || !DrivePreferences.autoBackup) {
            manager.cancelUniqueWork(WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<DriveSyncWorker>(1, TimeUnit.DAYS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(if (DrivePreferences.useMobileData) NetworkType.CONNECTED else NetworkType.UNMETERED)
                    .setRequiresBatteryNotLow(true)
                    .build()
            )
            .build()
        manager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}
