package com.example

import android.app.Application
import com.example.diagnostics.CrashReportManager
import com.example.diagnostics.CrashUploadWorker
import com.example.diagnostics.GitHubAutoIssueReporter

/**
 * Installs crash capture before any Activity, ViewModel, or Service starts so even
 * cold-launch failures are saved locally and uploaded via WorkManager before the UI renders.
 */
class MiRadioApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        runCatching {
            CrashReportManager.install(this)
            if (GitHubAutoIssueReporter.hasPendingIssues(this)) {
                CrashUploadWorker.enqueue(this, replaceExisting = false)
            }
        }
    }
}
