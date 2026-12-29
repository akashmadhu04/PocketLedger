package com.pocketledger.app.workers

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.pocketledger.app.MainActivity
import com.pocketledger.app.R
import com.pocketledger.app.core.DateUtil
import com.pocketledger.app.core.MoneyMath
import com.pocketledger.app.data.backup.BackupManager
import com.pocketledger.app.data.local.PendingInboxEntity
import com.pocketledger.app.data.local.PocketLedgerDatabase
import com.pocketledger.app.data.prefs.UserPreferences
import com.pocketledger.app.data.repository.PocketLedgerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

const val BILL_CHANNEL_ID = "pocketledger_bills"

class BillNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val ruleId = intent.getLongExtra("rule_id", -1L)
        val notifId = intent.getIntExtra("notif_id", 0)
        if (ruleId <= 0L) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.cancel(notifId)
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = PocketLedgerDatabase.getInstance(context)
                val prefs = UserPreferences(context)
                val repo = PocketLedgerRepository(context, db, prefs)
                val rule = db.recurringDao().getAll().firstOrNull { it.id == ruleId }
                if (rule != null) repo.postRecurringRule(rule)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class BackupAndBillWorker(
    appContext: Context,
    params: androidx.work.WorkerParameters
) : androidx.work.CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val db = PocketLedgerDatabase.getInstance(applicationContext)
        val prefs = UserPreferences(applicationContext)
        val p = prefs.prefsFlow.first()
        val repo = PocketLedgerRepository(applicationContext, db, prefs)

        ensureChannel()
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

        db.recurringDao().getActive().forEach { rule ->
            val daysAway = DateUtil.daysUntil(rule.nextDueDateIso)
            if (daysAway <= 0L && rule.autoPost && rule.lastPostedDateIso != rule.nextDueDateIso) {
                repo.postRecurringRule(rule)
            } else if (daysAway <= 0L && !rule.autoPost) {
                if (db.pendingInboxDao().findRecurringPending(rule.id, rule.nextDueDateIso) == null) {
                    db.pendingInboxDao().insert(
                        PendingInboxEntity(
                            source = "RECURRING",
                            rawText = "${rule.title} (${rule.frequency})",
                            suggestedAmountMinor = rule.amountMinor,
                            suggestedType = rule.type,
                            suggestedPayee = rule.title,
                            suggestedCategoryId = rule.categoryId,
                            recurringRuleId = rule.id,
                            detectedDateIso = rule.nextDueDateIso
                        )
                    )
                }
            }
            if ((daysAway == 3L || daysAway == 0L) && nm != null) {
                val notifId = (rule.id.toInt() * 31) + daysAway.toInt()
                val markPaidIntent = Intent(applicationContext, BillNotificationReceiver::class.java).apply {
                    putExtra("rule_id", rule.id)
                    putExtra("notif_id", notifId)
                }
                val markPaidPi = PendingIntent.getBroadcast(
                    applicationContext, notifId, markPaidIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val openPi = PendingIntent.getActivity(
                    applicationContext, notifId + 500,
                    Intent(applicationContext, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val whenText = if (daysAway == 0L) "Due today" else "Due in 3 days"
                val notif = NotificationCompat.Builder(applicationContext, BILL_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_ledger)
                    .setContentTitle("${rule.title} · $whenText")
                    .setContentText("${MoneyMath.formatMinor(rule.amountMinor, p.currencyCode)} · Local bill reminder")
                    .setColor(0xFF26A69A.toInt())
                    .setContentIntent(openPi)
                    .addAction(0, "Mark Paid", markPaidPi)
                    .setAutoCancel(true)
                    .build()
                nm.notify(notifId, notif)
            }
        }

        // Scheduled local auto-backup snapshot
        if (p.autoBackupEnabled) {
            try {
                BackupManager.writeAutoBackup(applicationContext, db)
                prefs.setLastBackupEpochMs(System.currentTimeMillis())
            } catch (_: Exception) {
            }
        }
        return Result.success()
    }

    private fun ensureChannel() {
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val ch = NotificationChannel(
            BILL_CHANNEL_ID, "Bill & Recurring Reminders", NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = "Local offline bill due reminders (3 days before & on due date)" }
        nm.createNotificationChannel(ch)
    }
}
