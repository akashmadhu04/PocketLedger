package com.pocketledger.app.core

import java.util.Locale
import kotlin.math.max

/**
 * Pure accounting and behavioral finance calculations — all in Long minor units.
 */
object AccountingEngine {

    data class SafeToSpendResult(
        val totalRemainingMinor: Long,
        val dailySafeToSpendMinor: Long,
        val daysLeft: Int,
        val isDeficit: Boolean
    )

    /**
     * Safe-to-Spend = (Income - Committed Fixed Bills - Savings Goal Allocations - Net Variable Spend)
     * divided by remaining days in the month.
     * Note: Internal transfers and unreimbursed work/friend IOUs are excluded by the caller.
     */
    fun computeSafeToSpend(
        incomeMinor: Long,
        committedBillsMinor: Long,
        savingsGoalsMinor: Long,
        variableSpentMinor: Long,
        daysLeft: Int
    ): SafeToSpendResult {
        val safeDays = max(1, daysLeft)
        val remaining = incomeMinor - committedBillsMinor - savingsGoalsMinor - variableSpentMinor
        val daily = remaining / safeDays
        return SafeToSpendResult(
            totalRemainingMinor = remaining,
            dailySafeToSpendMinor = daily,
            daysLeft = safeDays,
            isDeficit = remaining < 0L
        )
    }

    /** Savings Rate % = (Income - Net Expense) / Income * 100. */
    fun savingsRatePercent(incomeMinor: Long, netExpenseMinor: Long): Int {
        if (incomeMinor <= 0L) return 0
        val saved = incomeMinor - netExpenseMinor
        return MoneyMath.percentInt(saved, incomeMinor)
    }

    /** Annualized cost preview for subscriptions & recurring rules (e.g. ₹499/mo = ₹5,988/yr). */
    fun annualizedCostMinor(amountMinor: Long, frequency: String): Long =
        when (frequency.uppercase(Locale.US)) {
            "DAILY" -> Math.multiplyExact(amountMinor, 365L)
            "WEEKLY" -> Math.multiplyExact(amountMinor, 52L)
            "MONTHLY" -> Math.multiplyExact(amountMinor, 12L)
            "YEARLY" -> amountMinor
            else -> Math.multiplyExact(amountMinor, 12L)
        }

    /** Accounting invariant: sum of split lines must equal parent receipt total exactly. */
    fun splitsBalance(parentAmountMinor: Long, splitAmountsMinor: List<Long>): Boolean =
        splitAmountsMinor.isNotEmpty() && splitAmountsMinor.all { it > 0L } &&
            splitAmountsMinor.sum() == parentAmountMinor

    /** Smart category suggestion based on payee/merchant keywords (offline, zero ML bloat). */
    fun suggestCategoryName(payee: String, knownHistory: Map<String, String> = emptyMap()): String? {
        val p = payee.trim().lowercase(Locale.US)
        if (p.length < 2) return null
        knownHistory.entries.firstOrNull { p.contains(it.key.lowercase(Locale.US)) }?.let { return it.value }
        val rules = listOf(
            listOf("swiggy", "zomato", "blinkit", "zepto", "instamart", "dmart", "bigbasket", "cafe", "coffee", "restaurant", "dominos", "mcdonald") to "Food & Dining",
            listOf("uber", "ola", "rapido", "metro", "irctc", "petrol", "diesel", "hpcl", "iocl", "bpcl", "shell", "fuel", "toll", "fastag") to "Transport & Fuel",
            listOf("rent", "electricity", "bescom", "msedcl", "water", "gas", "airtel", "jio", "broadband", "act fiber", "emi", "maintenance", "lic") to "Housing & Bills",
            listOf("netflix", "spotify", "prime", "youtube", "hotstar", "icloud", "google one", "chatgpt", "notion", "github", "subscription") to "Subscriptions & Tech",
            listOf("apollo", "pharmacy", "medplus", "1mg", "hospital", "clinic", "doctor", "dentist", "gym", "cult") to "Health & Personal",
            listOf("amazon", "flipkart", "myntra", "ajio", "zara", "ikea", "croma", "decathlon") to "Shopping & Lifestyle",
            listOf("salary", "payroll", "stipend", "dividend", "interest credit", "refund", "cashback") to "Salary & Income",
            listOf("insurance", "service", "repair", "tyre", "laptop", "annual") to "Sinking Funds"
        )
        return rules.firstOrNull { (kws, _) ->
            kws.any { kw -> Regex("(?i)\\b${Regex.escape(kw)}\\b").containsMatchIn(p) }
        }?.second
    }

    /** Neutral behavioral framing for envelope budget status (anti-shame). */
    fun budgetStatusCopy(spentMinor: Long, availableMinor: Long, currencyCode: String, hideBalance: Boolean): String {
        val diff = availableMinor - spentMinor
        return when {
            diff < 0L -> "${MoneyMath.formatMinor(-diff, currencyCode, hideBalance)} over — tap to cover"
            diff == 0L -> "Right at your plan"
            else -> "${MoneyMath.formatMinor(diff, currencyCode, hideBalance)} left"
        }
    }
}
