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

    /**
     * Schedules the daily sync, or cancels it when auto backup is off. Preference writes land later,
     * so a caller that has just changed one passes the new value.
     */
    fun update(
        context: Context,
        connected: Boolean = DrivePreferences.connected,
        autoBackup: Boolean = DrivePreferences.autoBackup,
        useMobileData: Boolean = DrivePreferences.useMobileData
    ) {
        val manager = WorkManager.getInstance(context)
        if (!connected || !autoBackup) {
            manager.cancelUniqueWork(WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<DriveSyncWorker>(1, TimeUnit.DAYS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(if (useMobileData) NetworkType.CONNECTED else NetworkType.UNMETERED)
                    .setRequiresBatteryNotLow(true)
                    .build()
            )
            .build()
        manager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}
