package com.pocketledger.app

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File

/**
 * Dependency-free fallback crash viewer (runs in its own :crash process) so if an unexpected
 * error ever occurs on a device, the exact exception & stacktrace are shown with a Copy button
 * instead of silently closing.
 */
class CrashReportActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val trace = intent?.getStringExtra(EXTRA_STACKTRACE)
            ?: try {
                File(filesDir, "last_crash.txt").takeIf { it.exists() }?.readText()
            } catch (_: Exception) {
                null
            }
            ?: "No crash trace recorded."

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#121212"))
            setPadding(48, 72, 48, 48)
        }

        val title = TextView(this).apply {
            text = "PocketLedger ran into an error"
            textSize = 20f
            setTextColor(Color.parseColor("#EAEAEA"))
            setTypeface(typeface, Typeface.BOLD)
        }
        root.addView(title)

        val sub = TextView(this).apply {
            text = "Nothing was uploaded. Copy this local report to help fix the issue:"
            textSize = 13f
            setTextColor(Color.parseColor("#A0A0AA"))
            setPadding(0, 12, 0, 24)
        }
        root.addView(sub)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#1E1E1E"))
            setPadding(24, 24, 24, 24)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
        }
        val traceView = TextView(this).apply {
            text = trace
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#FFB4AB"))
            setTextIsSelectable(true)
        }
        scroll.addView(traceView)
        root.addView(scroll)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 28, 0, 0)
        }

        val copyBtn = Button(this).apply {
            text = "Copy Error"
            setBackgroundColor(Color.parseColor("#26A69A"))
            setTextColor(Color.parseColor("#0B1F1C"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = 16
            }
            setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("PocketLedger Crash", trace))
                Toast.makeText(this@CrashReportActivity, "Error copied to clipboard", Toast.LENGTH_SHORT).show()
            }
        }
        btnRow.addView(copyBtn)

        val retryBtn = Button(this).apply {
            text = "Retry App"
            setBackgroundColor(Color.parseColor("#252529"))
            setTextColor(Color.parseColor("#EAEAEA"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                try { File(filesDir, "last_crash.txt").delete() } catch (_: Exception) {}
                val i = Intent(this@CrashReportActivity, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                startActivity(i)
                finish()
            }
        }
        btnRow.addView(retryBtn)

        root.addView(btnRow)
        setContentView(root)
    }

    companion object {
        const val EXTRA_STACKTRACE = "extra_stacktrace"

        fun launch(context: Context, throwable: Throwable) {
            val trace = android.util.Log.getStackTraceString(throwable).take(6000)
            val intent = Intent(context, CrashReportActivity::class.java).apply {
                putExtra(EXTRA_STACKTRACE, trace)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            context.startActivity(intent)
        }
    }
}
