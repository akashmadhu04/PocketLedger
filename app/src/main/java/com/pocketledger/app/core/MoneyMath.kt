package com.pocketledger.app.core

import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.math.abs

/**
 * Strictly integer-based monetary arithmetic (paise / cents stored as Long).
 * Never uses Float or Double for balances, totals, or splits.
 */
object MoneyMath {
    data class CurrencyOption(val code: String, val symbol: String, val locale: Locale, val label: String)

    val SUPPORTED_CURRENCIES = listOf(
        CurrencyOption("INR", "₹", Locale("en", "IN"), "Indian Rupee (₹)"),
        CurrencyOption("USD", "$", Locale.US, "US Dollar ($)"),
        CurrencyOption("EUR", "€", Locale.GERMANY, "Euro (€)"),
        CurrencyOption("GBP", "£", Locale.UK, "British Pound (£)"),
        CurrencyOption("AED", "AED ", Locale("en", "AE"), "UAE Dirham (AED)"),
        CurrencyOption("SGD", "S$", Locale("en", "SG"), "Singapore Dollar (S$)")
    )

    fun optionFor(code: String): CurrencyOption =
        SUPPORTED_CURRENCIES.firstOrNull { it.code.equals(code, ignoreCase = true) }
            ?: SUPPORTED_CURRENCIES.first()

    /** Format minor units (paise/cents) using locale-aware grouping (e.g. ₹1,00,000.00). */
    fun formatMinor(
        minor: Long,
        currencyCode: String = "INR",
        hideBalance: Boolean = false,
        showSign: Boolean = false
    ): String {
        if (hideBalance) return "${optionFor(currencyCode).symbol}•••••"
        val opt = optionFor(currencyCode)
        val isNeg = minor < 0L
        val absMinor = abs(minor)
        val whole = absMinor / 100L
        val frac = absMinor % 100L

        val formattedWhole = if (opt.code == "INR") {
            formatIndianGrouping(whole)
        } else {
            val nf = NumberFormat.getIntegerInstance(opt.locale)
            nf.format(whole)
        }
        val sign = when {
            isNeg -> "−"
            showSign && minor > 0L -> "+"
            else -> ""
        }
        val sym = try {
            if (opt.code == "INR") "₹" else opt.symbol.ifBlank { Currency.getInstance(opt.code).symbol }
        } catch (_: Exception) {
            opt.symbol
        }
        return "$sign$sym$formattedWhole.${frac.toString().padStart(2, '0')}"
    }

    /** Exact Indian 3-2-2 digit grouping using Long strings only. */
    private fun formatIndianGrouping(value: Long): String {
        val s = value.toString()
        if (s.length <= 3) return s
        val last3 = s.takeLast(3)
        var rest = s.dropLast(3)
        val groups = mutableListOf<String>()
        while (rest.length > 2) {
            groups.add(0, rest.takeLast(2))
            rest = rest.dropLast(2)
        }
        if (rest.isNotEmpty()) groups.add(0, rest)
        return groups.joinToString(",") + "," + last3
    }

    /**
     * Parses a user-entered decimal string (e.g. "1,250.5", "499", "0.99") directly into
     * minor units (Long paise/cents) without any floating-point conversion.
     */
    fun parseToMinor(raw: String): Long? {
        val cleaned = raw.trim()
            .replace(",", "")
            .replace("₹", "")
            .replace("$", "")
            .replace("€", "")
            .replace("£", "")
            .replace(" ", "")
        if (cleaned.isEmpty()) return null
        val isNeg = cleaned.startsWith("-")
        val unsigned = if (isNeg || cleaned.startsWith("+")) cleaned.drop(1) else cleaned
        if (!unsigned.matches(Regex("^\\d+(\\.\\d{0,2})?$"))) return null
        val parts = unsigned.split(".")
        val whole = parts[0].toLongOrNull() ?: return null
        val fracStr = if (parts.size == 2) parts[1].padEnd(2, '0') else "00"
        val frac = fracStr.toLongOrNull() ?: return null
        val total = Math.addExact(Math.multiplyExact(whole, 100L), frac)
        return if (isNeg) -total else total
    }

    /** Integer basis-points percentage (returns 0..1000+ as Int rounded half-up). */
    fun percentInt(partMinor: Long, totalMinor: Long): Int {
        if (totalMinor <= 0L) return 0
        return ((partMinor * 100L + (totalMinor / 2L)) / totalMinor).toInt()
    }
}
