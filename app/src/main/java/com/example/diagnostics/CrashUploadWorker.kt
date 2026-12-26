package com.example.diagnostics

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * Reliable background uploader backed by WorkManager so saved crash reports are POSTed
 * to GitHub even if the main UI closes or crashes rapidly right after launch.
 */
class CrashUploadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return runCatching {
            val ctx = applicationContext
            CrashReportManager.install(ctx)
            if (!GitHubAutoIssueReporter.isConfigured(ctx)) {
                return Result.success()
            }
            if (!CrashReportManager.captureEnabled.value) {
                return Result.success()
            }
            val allSent = GitHubAutoIssueReporter.flushPendingSynchronously(ctx)
            when {
                allSent -> Result.success()
                runAttemptCount < MAX_RETRY_ATTEMPTS -> Result.retry()
                else -> Result.failure()
            }
        }.getOrElse {
            if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "mi_radio_crash_upload"
        private const val MAX_RETRY_ATTEMPTS = 4

        fun enqueue(context: Context, replaceExisting: Boolean = false) {
            val ctx = context.applicationContext
            runCatching {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
                val request = OneTimeWorkRequestBuilder<CrashUploadWorker>()
                    .setConstraints(constraints)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15L, TimeUnit.SECONDS)
                    .build()
                val policy = if (replaceExisting) {
                    ExistingWorkPolicy.REPLACE
                } else {
                    ExistingWorkPolicy.KEEP
                }
                WorkManager.getInstance(ctx).enqueueUniqueWork(
                    UNIQUE_WORK_NAME,
                    policy,
                    request,
                )
            }
        }
    }
}
