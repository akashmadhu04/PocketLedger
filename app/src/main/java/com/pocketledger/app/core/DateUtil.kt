package com.pocketledger.app.core

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Timezone-safe local ISO-8601 date utilities (no UTC off-by-one bugs).
 * Includes graceful 29th-31st month-end clamping for recurring bills.
 */
object DateUtil {
    private val ISO_DATE: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun todayIso(): String = LocalDate.now().format(ISO_DATE)

    fun currentMonthIso(): String = YearMonth.now().toString() // YYYY-MM

    fun parseIso(iso: String): LocalDate = try {
        LocalDate.parse(iso.take(10), ISO_DATE)
    } catch (_: Exception) {
        LocalDate.now()
    }

    fun monthOf(dateIso: String): String = dateIso.take(7)

    fun shiftMonth(monthIso: String, deltaMonths: Long): String =
        YearMonth.parse(monthIso).plusMonths(deltaMonths).toString()

    fun monthDisplay(monthIso: String): String {
        val ym = YearMonth.parse(monthIso)
        return "${ym.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${ym.year}"
    }

    fun shortDateDisplay(dateIso: String): String {
        val d = parseIso(dateIso)
        val today = LocalDate.now()
        return when (d) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            today.plusDays(1) -> "Tomorrow"
            else -> "${d.dayOfMonth} ${d.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())}"
        }
    }

    fun daysInMonth(monthIso: String): Int = YearMonth.parse(monthIso).lengthOfMonth()

    /** Days remaining in the month inclusive of today (minimum 1 to avoid div-by-zero). */
    fun daysRemainingInMonth(monthIso: String, today: LocalDate = LocalDate.now()): Int {
        val ym = YearMonth.parse(monthIso)
        val cur = YearMonth.from(today)
        return when {
            ym.isBefore(cur) -> 1
            ym.isAfter(cur) -> ym.lengthOfMonth()
            else -> max(1, ym.lengthOfMonth() - today.dayOfMonth + 1)
        }
    }

    fun currentDayOfMonth(monthIso: String, today: LocalDate = LocalDate.now()): Int {
        val ym = YearMonth.parse(monthIso)
        val cur = YearMonth.from(today)
        return when {
            ym.isBefore(cur) -> ym.lengthOfMonth()
            ym.isAfter(cur) -> 1
            else -> today.dayOfMonth
        }
    }

    /** Clamps recurring day 29-31 to the last valid calendar day of the given year/month. */
    fun clampDayOfMonth(year: Int, month: Int, targetDay: Int): LocalDate {
        val ym = YearMonth.of(year, month)
        val clamped = min(max(1, targetDay), ym.lengthOfMonth())
        return ym.atDay(clamped)
    }

    /** Advances a recurring rule date while preserving target day-of-month clamping. */
    fun nextRecurringDate(currentIso: String, frequency: String, targetDayOfMonth: Int): String {
        val d = parseIso(currentIso)
        val next = when (frequency.uppercase(Locale.US)) {
            "DAILY" -> d.plusDays(1)
            "WEEKLY" -> d.plusWeeks(1)
            "YEARLY" -> {
                val nm = d.plusYears(1)
                clampDayOfMonth(nm.year, nm.monthValue, targetDayOfMonth)
            }
            else -> { // MONTHLY
                val nm = YearMonth.from(d).plusMonths(1)
                clampDayOfMonth(nm.year, nm.monthValue, targetDayOfMonth)
            }
        }
        return next.format(ISO_DATE)
    }

    fun daysUntil(targetIso: String, from: LocalDate = LocalDate.now()): Long =
        java.time.temporal.ChronoUnit.DAYS.between(from, parseIso(targetIso))

    fun formatTimestamp(epochMs: Long): String {
        val zdt = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault())
        return zdt.format(DateTimeFormatter.ofPattern("dd MMM, hh:mm a", Locale.getDefault()))
    }
}
