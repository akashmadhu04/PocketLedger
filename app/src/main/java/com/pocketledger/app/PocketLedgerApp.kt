package com.pocketledger.app

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.pocketledger.app.data.local.PocketLedgerDatabase
import com.pocketledger.app.data.prefs.UserPreferences
import com.pocketledger.app.data.repository.PocketLedgerRepository
import com.pocketledger.app.workers.BackupAndBillWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class PocketLedgerApp : Application() {
    lateinit var repository: PocketLedgerRepository
        private set

    override fun onCreate() {
        super.onCreate()
        // Never initialize Room/DataStore/WorkManager inside the lightweight :crash viewer process
        if (isCrashProcess()) return

        // Local offline crash log + visible fallback viewer (zero network upload)
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                java.io.File(filesDir, "last_crash.txt").writeText(
                    android.util.Log.getStackTraceString(throwable)
                )
            } catch (_: Exception) {
            }
            try {
                CrashReportActivity.launch(this, throwable)
                android.os.Process.killProcess(android.os.Process.myPid())
                kotlin.system.exitProcess(10)
            } catch (_: Exception) {
                defaultHandler?.uncaughtException(thread, throwable)
            }
        }

        val db = PocketLedgerDatabase.getInstance(this)
        val prefs = UserPreferences(this)
        repository = PocketLedgerRepository(this, db, prefs)

        // Ensure default starter categories & accounts exist immediately
        CoroutineScope(Dispatchers.IO).launch {
            try {
                PocketLedgerDatabase.seedDefaults(db)
            } catch (_: Exception) {
            }
        }

        // Schedule daily offline recurring bill check & rotating local JSON backup
        try {
            val work = PeriodicWorkRequestBuilder<BackupAndBillWorker>(12, TimeUnit.HOURS).build()
            WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                "pocketledger_daily_maintenance",
                ExistingPeriodicWorkPolicy.KEEP,
                work
            )
        } catch (_: Exception) {
        }
    }

    private fun isCrashProcess(): Boolean {
        return if (android.os.Build.VERSION.SDK_INT >= 28) {
            android.app.Application.getProcessName().endsWith(":crash")
        } else {
            val pid = android.os.Process.myPid()
            val am = getSystemService(android.content.Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
            am?.runningAppProcesses?.firstOrNull { it.pid == pid }?.processName?.endsWith(":crash") == true
        }
    }
}
