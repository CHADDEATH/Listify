package com.listify.musicplayer.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.listify.musicplayer.ListifyApplication
import java.util.concurrent.TimeUnit

class AutoScanWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? ListifyApplication ?: return Result.failure()
        val settings = app.container.database.settingsDao().getSettings()
        if (settings?.autoScanEnabled == false) return Result.success()
        app.container.scanner.scanLibrary()
        return Result.success()
    }
}

class AutoBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? ListifyApplication ?: return Result.failure()
        val settings = app.container.database.settingsDao().getSettings()
        if (settings?.autoBackupEnabled == false) return Result.success()
        app.container.backupManager.createBackup()
        return Result.success()
    }
}

object WorkScheduler {
    private const val AUTO_SCAN_WORK = "listify_auto_scan"
    private const val AUTO_BACKUP_WORK = "listify_auto_backup"

    fun schedulePeriodicJobs(context: Context) {
        val wm = WorkManager.getInstance(context)
        val scanRequest = PeriodicWorkRequestBuilder<AutoScanWorker>(6, TimeUnit.HOURS).build()
        wm.enqueueUniquePeriodicWork(
            AUTO_SCAN_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            scanRequest
        )

        val backupRequest = PeriodicWorkRequestBuilder<AutoBackupWorker>(24, TimeUnit.HOURS).build()
        wm.enqueueUniquePeriodicWork(
            AUTO_BACKUP_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            backupRequest
        )
    }
}
