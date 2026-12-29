package com.pocketledger.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.pocketledger.app.MainActivity
import com.pocketledger.app.R
import com.pocketledger.app.core.MoneyMath
import com.pocketledger.app.data.prefs.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Home Screen Widget showing live Safe-to-Spend balance + 1-tap Quick Add. */
class SafeToSpendWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAll(context, manager, appWidgetIds)
    }

    companion object {
        fun refreshNow(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, SafeToSpendWidgetProvider::class.java))
            if (ids.isNotEmpty()) updateAll(context, mgr, ids)
        }

        private fun updateAll(context: Context, manager: AppWidgetManager, ids: IntArray) {
            CoroutineScope(Dispatchers.IO).launch {
                val p = UserPreferences(context).prefsFlow.first()
                val text = MoneyMath.formatMinor(p.cachedSafeToSpendMinor, p.currencyCode, p.hideBalances)
                ids.forEach { wid ->
                    val views = RemoteViews(context.packageName, R.layout.widget_safe_to_spend)
                    views.setTextViewText(R.id.widget_amount, text)
                    views.setTextViewText(
                        R.id.widget_sub,
                        if (p.cachedSafeToSpendMinor < 0L) "Check budget pacing" else "Safe to spend today · Offline"
                    )
                    val addIntent = Intent(context, MainActivity::class.java).apply {
                        putExtra("open_quick_add", true)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    val pi = PendingIntent.getActivity(
                        context, wid, addIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_add_btn, pi)
                    views.setOnClickPendingIntent(R.id.widget_root, pi)
                    manager.updateAppWidget(wid, views)
                }
            }
        }
    }
}
