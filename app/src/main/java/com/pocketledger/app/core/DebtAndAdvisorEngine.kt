package com.pocketledger.app.core

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-Kotlin, BigDecimal-accurate (rounded strictly to Long minor units) engine for:
 * - Reducing-balance Loan & EMI amortization + Prepayment "What-If" savings
 * - Credit Card utilization, monthly APR cost, and Minimum-Due Trap comparison
 * - Snowball vs Avalanche payoff comparison
 * - Calm, human, friend-style offline financial advisor insights
 */
object DebtAndAdvisorEngine {

    private val MC = MathContext.DECIMAL128
    private val BD_12 = BigDecimal(12)
    private val BD_100 = BigDecimal(100)
    private val BD_10000 = BigDecimal(10_000)

    data class AmortizationRow(
        val monthNumber: Int,
        val openingMinor: Long,
        val emiMinor: Long,
        val interestMinor: Long,
        val principalMinor: Long,
        val extraMinor: Long,
        val closingMinor: Long
    )

    data class EmiPlan(
        val monthlyEmiMinor: Long,
        val totalInterestMinor: Long,
        val totalPayableMinor: Long,
        val monthsToClose: Int,
        val schedule: List<AmortizationRow>,
        val interestSavedMinor: Long = 0L,
        val monthsSaved: Int = 0
    )

    data class CreditCardAnalysis(
        val utilizationPct: Int,
        val monthlyInterestMinor: Long,
        val annualCostMinor: Long,
        val minDueMinor: Long,
        val minDueMonthsToClear: Int,
        val minDueTotalInterestMinor: Long,
        val minDueCapped: Boolean,
        val plannedMonthsToClear: Int,
        val plannedTotalInterestMinor: Long
    )

    data class DebtItem(
        val name: String,
        val balanceMinor: Long,
        val annualRateBps: Int,
        val minMonthlyMinor: Long,
        val isCard: Boolean
    )

    data class StrategyComparison(
        val avalancheMonths: Int,
        val avalancheInterestMinor: Long,
        val avalancheFirstTarget: String,
        val snowballMonths: Int,
        val snowballInterestMinor: Long,
        val snowballFirstTarget: String,
        val interestSavedWithAvalancheMinor: Long
    )

    data class IouSnapshotItem(
        val personName: String,
        val direction: String,      // "RECEIVABLE" or "PAYABLE"
        val kind: String,           // "FRIEND", "OFFICE", "LENT", "BORROWED", "SPLIT"
        val pendingMinor: Long,
        val dueDateIso: String,
        val note: String
    )

    data class AdviceCard(
        val id: String,
        val tone: String,           // "ALERT", "TIP", "WIN"
        val title: String,
        val body: String,
        val shareReminderText: String? = null
    )

    /** Exact reducing-balance EMI calculation (handles 0% No-Cost EMI cleanly). */
    fun computeStandardEmiMinor(principalMinor: Long, annualRateBps: Int, tenureMonths: Int): Long {
        if (principalMinor <= 0L || tenureMonths <= 0) return 0L
        if (annualRateBps <= 0) {
            return (principalMinor + tenureMonths - 1) / tenureMonths
        }
        val p = BigDecimal(principalMinor)
        val r = BigDecimal(annualRateBps).divide(BD_10000, MC).divide(BD_12, MC)
        val onePlusR = BigDecimal.ONE.add(r, MC)
        val powN = onePlusR.pow(tenureMonths, MC)
        val num = p.multiply(r, MC).multiply(powN, MC)
        val den = powN.subtract(BigDecimal.ONE, MC)
        return num.divide(den, 0, RoundingMode.HALF_UP).toLong()
    }

    /** Builds full reducing-balance schedule with optional monthly extra or one-time lump sum. */
    fun computeEmiPlan(
        principalMinor: Long,
        annualRateBps: Int,
        tenureMonths: Int,
        extraMonthlyMinor: Long = 0L,
        lumpSumMinor: Long = 0L
    ): EmiPlan {
        if (principalMinor <= 0L || tenureMonths <= 0) {
            return EmiPlan(0, 0, 0, 0, emptyList())
        }
        val baseEmi = computeStandardEmiMinor(principalMinor, annualRateBps, tenureMonths)
        val basePlan = simulateSchedule(principalMinor, annualRateBps, baseEmi, 0L, 0L, maxMonths = tenureMonths + 12)
        if (extraMonthlyMinor <= 0L && lumpSumMinor <= 0L) return basePlan

        val boosted = simulateSchedule(
            principalMinor,
            annualRateBps,
            baseEmi,
            extraMonthlyMinor.coerceAtLeast(0L),
            lumpSumMinor.coerceAtLeast(0L),
            maxMonths = tenureMonths + 12
        )
        return boosted.copy(
            interestSavedMinor = (basePlan.totalInterestMinor - boosted.totalInterestMinor).coerceAtLeast(0L),
            monthsSaved = (basePlan.monthsToClose - boosted.monthsToClose).coerceAtLeast(0)
        )
    }

    private fun simulateSchedule(
        principalMinor: Long,
        annualRateBps: Int,
        fixedEmiMinor: Long,
        extraMonthlyMinor: Long,
        lumpSumMinor: Long,
        maxMonths: Int
    ): EmiPlan {
        val monthlyRate = if (annualRateBps > 0) {
            BigDecimal(annualRateBps).divide(BD_10000, MC).divide(BD_12, MC)
        } else BigDecimal.ZERO

        var balance = (principalMinor - lumpSumMinor).coerceAtLeast(0L)
        val rows = mutableListOf<AmortizationRow>()
        var totalInterest = 0L
        var totalPaid = lumpSumMinor.coerceAtMost(principalMinor)
        var month = 0

        while (balance > 0L && month < maxMonths) {
            month++
            val interest = if (monthlyRate > BigDecimal.ZERO) {
                BigDecimal(balance).multiply(monthlyRate, MC).setScale(0, RoundingMode.HALF_UP).toLong()
            } else 0L

            val requiredPrincipal = (fixedEmiMinor - interest).coerceAtLeast(0L)
            val isLast = requiredPrincipal + extraMonthlyMinor >= balance || month == maxMonths
            val principalPaid: Long
            val extraPaid: Long
            val emiThisMonth: Long
            if (isLast && balance <= requiredPrincipal + extraMonthlyMinor) {
                principalPaid = min(balance, requiredPrincipal)
                extraPaid = (balance - principalPaid).coerceAtLeast(0L)
                emiThisMonth = interest + principalPaid
            } else {
                principalPaid = min(balance, requiredPrincipal)
                extraPaid = min(balance - principalPaid, extraMonthlyMinor)
                emiThisMonth = interest + principalPaid
            }
            val closing = (balance - principalPaid - extraPaid).coerceAtLeast(0L)
            rows.add(
                AmortizationRow(
                    monthNumber = month,
                    openingMinor = balance,
                    emiMinor = emiThisMonth,
                    interestMinor = interest,
                    principalMinor = principalPaid,
                    extraMinor = extraPaid,
                    closingMinor = closing
                )
            )
            totalInterest += interest
            totalPaid += interest + principalPaid + extraPaid
            balance = closing
        }

        return EmiPlan(
            monthlyEmiMinor = fixedEmiMinor,
            totalInterestMinor = totalInterest,
            totalPayableMinor = totalPaid,
            monthsToClose = rows.size,
            schedule = rows
        )
    }

    /** Credit card utilization, APR interest cost, and Minimum-Due Trap simulator. */
    fun analyzeCreditCard(
        creditLimitMinor: Long,
        balanceMinor: Long,
        aprBps: Int,
        minDuePct: Int = 5,
        minDueFloorMinor: Long = 20_000L, // ₹200 default floor
        plannedPaymentMinor: Long = 0L
    ): CreditCardAnalysis {
        val utilPct = if (creditLimitMinor > 0L) MoneyMath.percentInt(balanceMinor, creditLimitMinor) else 0
        if (balanceMinor <= 0L) {
            return CreditCardAnalysis(utilPct, 0, 0, 0, 0, 0, false, 0, 0)
        }
        val monthlyRate = BigDecimal(aprBps.coerceAtLeast(0)).divide(BD_10000, MC).divide(BD_12, MC)
        val monthlyInt = BigDecimal(balanceMinor).multiply(monthlyRate, MC).setScale(0, RoundingMode.HALF_UP).toLong()
        val annualApprox = monthlyInt * 12L
        val pctDue = BigDecimal(balanceMinor).multiply(BigDecimal(minDuePct.coerceIn(1, 100)), MC)
            .divide(BD_100, 0, RoundingMode.HALF_UP).toLong()
        val minDue = min(balanceMinor, max(minDueFloorMinor, pctDue))

        // Simulate paying ONLY minimum due each month (max 120 months)
        val minSim = simulateCardPayoff(balanceMinor, aprBps, minDuePct, minDueFloorMinor, fixedPayment = null)
        // Simulate paying planned fixed amount (or 2x minimum due if not provided)
        val targetPay = if (plannedPaymentMinor > monthlyInt) plannedPaymentMinor else max(minDue * 2L, monthlyInt + 10_000L)
        val plannedSim = simulateCardPayoff(balanceMinor, aprBps, minDuePct, minDueFloorMinor, fixedPayment = targetPay)

        return CreditCardAnalysis(
            utilizationPct = utilPct,
            monthlyInterestMinor = monthlyInt,
            annualCostMinor = annualApprox,
            minDueMinor = minDue,
            minDueMonthsToClear = minSim.first,
            minDueTotalInterestMinor = minSim.second,
            minDueCapped = minSim.third,
            plannedMonthsToClear = plannedSim.first,
            plannedTotalInterestMinor = plannedSim.second
        )
    }

    private fun simulateCardPayoff(
        startBalanceMinor: Long,
        aprBps: Int,
        minDuePct: Int,
        minDueFloorMinor: Long,
        fixedPayment: Long?
    ): Triple<Int, Long, Boolean> {
        val monthlyRate = BigDecimal(aprBps.coerceAtLeast(0)).divide(BD_10000, MC).divide(BD_12, MC)
        var bal = startBalanceMinor
        var totalInterest = 0L
        var months = 0
        val cap = 120
        while (bal > 0L && months < cap) {
            months++
            val interest = BigDecimal(bal).multiply(monthlyRate, MC).setScale(0, RoundingMode.HALF_UP).toLong()
            val afterInt = bal + interest
            val payment = if (fixedPayment != null) {
                min(afterInt, max(fixedPayment, interest + 1L))
            } else {
                val pctDue = BigDecimal(afterInt).multiply(BigDecimal(minDuePct.coerceIn(1, 100)), MC)
                    .divide(BD_100, 0, RoundingMode.HALF_UP).toLong()
                min(afterInt, max(minDueFloorMinor, pctDue))
            }
            totalInterest += interest
            bal = (afterInt - payment).coerceAtLeast(0L)
        }
        return Triple(months, totalInterest, bal > 0L)
    }

    /** Compares Avalanche (highest APR first) vs Snowball (smallest balance first). */
    fun comparePayoffStrategies(items: List<DebtItem>, extraMonthlyMinor: Long): StrategyComparison? {
        val active = items.filter { it.balanceMinor > 0L }
        if (active.isEmpty()) return null
        val avOrder = active.sortedByDescending { it.annualRateBps }
        val snOrder = active.sortedBy { it.balanceMinor }
        val av = simulateMultiDebt(avOrder, extraMonthlyMinor.coerceAtLeast(0L))
        val sn = simulateMultiDebt(snOrder, extraMonthlyMinor.coerceAtLeast(0L))
        return StrategyComparison(
            avalancheMonths = av.first,
            avalancheInterestMinor = av.second,
            avalancheFirstTarget = avOrder.first().name,
            snowballMonths = sn.first,
            snowballInterestMinor = sn.second,
            snowballFirstTarget = snOrder.first().name,
            interestSavedWithAvalancheMinor = (sn.second - av.second).coerceAtLeast(0L)
        )
    }

    private fun simulateMultiDebt(ordered: List<DebtItem>, extraMonthlyMinor: Long): Pair<Int, Long> {
        val bals = ordered.map { it.balanceMinor }.toLongArray()
        val rates = ordered.map {
            BigDecimal(it.annualRateBps.coerceAtLeast(0)).divide(BD_10000, MC).divide(BD_12, MC)
        }
        val mins = ordered.map { it.minMonthlyMinor.coerceAtLeast(100L) }
        var totalInterest = 0L
        var months = 0
        val cap = 180
        while (bals.any { it > 0L } && months < cap) {
            months++
            var freedPool = extraMonthlyMinor
            // 1. Add interest & apply minimums
            for (i in bals.indices) {
                if (bals[i] <= 0L) {
                    freedPool += mins[i] // Snowball/avalanche rollover of paid-off minimum!
                    continue
                }
                val interest = BigDecimal(bals[i]).multiply(rates[i], MC).setScale(0, RoundingMode.HALF_UP).toLong()
                totalInterest += interest
                val due = bals[i] + interest
                val pay = min(due, mins[i])
                bals[i] = due - pay
                if (bals[i] == 0L) freedPool += (mins[i] - pay).coerceAtLeast(0L)
            }
            // 2. Direct extra + rolled-over minimums to priority debt
            for (i in bals.indices) {
                if (freedPool <= 0L) break
                if (bals[i] <= 0L) continue
                val extra = min(bals[i], freedPool)
                bals[i] -= extra
                freedPool -= extra
            }
        }
        return months to totalInterest
    }

    /** Generates warm, practical, judgment-free friend-style advice cards strictly offline. */
    fun buildFriendAdvice(
        ious: List<IouSnapshotItem>,
        debts: List<DebtItem>,
        monthlyIncomeMinor: Long,
        monthlyEmiTotalMinor: Long,
        currencyCode: String,
        hideBalance: Boolean
    ): List<AdviceCard> {
        val fmt = { v: Long -> MoneyMath.formatMinor(v, currencyCode, hideBalance) }
        val cards = mutableListOf<AdviceCard>()

        val recvTotal = ious.filter { it.direction == "RECEIVABLE" }.sumOf { it.pendingMinor }
        val payTotal = ious.filter { it.direction == "PAYABLE" }.sumOf { it.pendingMinor }
        val officePending = ious.filter { it.direction == "RECEIVABLE" && it.kind == "OFFICE" }.sumOf { it.pendingMinor }

        // 1. Net IOU Position
        if (recvTotal > 0L || payTotal > 0L) {
            val net = recvTotal - payTotal
            val msg = when {
                net > 0L -> "People/office owe you ${fmt(recvTotal)} and you owe ${fmt(payTotal)}. Net ${fmt(net)} is coming back to your pocket."
                net < 0L -> "You owe ${fmt(payTotal)} and ${fmt(recvTotal)} is coming back. Keep ${fmt(-net)} aside so clearing everyone stays stress-free."
                else -> "Everything balances out evenly right now (${fmt(recvTotal)} both ways)!"
            }
            cards.add(AdviceCard("net_iou", if (net < 0L) "TIP" else "WIN", "Your Money-With-People Balance", msg))
        }

        // 2. Overdue Receivables (with polite copy/share nudge!)
        ious.filter { it.direction == "RECEIVABLE" && it.dueDateIso.isNotBlank() && it.pendingMinor > 0L }
            .sortedBy { it.dueDateIso }
            .forEach { item ->
                val days = DateUtil.daysUntil(item.dueDateIso)
                if (days < 0L) {
                    val overdueDays = -days
                    val reason = if (item.note.isNotBlank()) " for ${item.note}" else ""
                    val nudge = "Hey ${item.personName}, just a quick friendly reminder about the ${fmt(item.pendingMinor)}$reason whenever it's convenient for you. Thanks! 😊"
                    cards.add(
                        AdviceCard(
                            id = "overdue_${item.personName}_${item.dueDateIso}",
                            tone = "ALERT",
                            title = "${item.personName} is $overdueDays day${if (overdueDays == 1L) "" else "s"} past due",
                            body = "${fmt(item.pendingMinor)}$reason was expected on ${item.dueDateIso}. A calm nudge keeps things awkward-free.",
                            shareReminderText = nudge
                        )
                    )
                }
            }

        // 3. Payables due soon (within 3 days)
        ious.filter { it.direction == "PAYABLE" && it.dueDateIso.isNotBlank() && it.pendingMinor > 0L }
            .forEach { item ->
                val days = DateUtil.daysUntil(item.dueDateIso)
                if (days <= 3L) {
                    val whenTxt = when {
                        days < 0L -> "${-days} day(s) overdue"
                        days == 0L -> "due today"
                        else -> "due in $days day(s)"
                    }
                    cards.add(
                        AdviceCard(
                            id = "pay_${item.personName}_${item.dueDateIso}",
                            tone = "ALERT",
                            title = "Return ${fmt(item.pendingMinor)} to ${item.personName} ($whenTxt)",
                            body = "Paying back on time builds trust and avoids juggling favors later."
                        )
                    )
                }
            }

        // 4. Office Reimbursements nudge
        if (officePending > 0L) {
            cards.add(
                AdviceCard(
                    id = "office_claim",
                    tone = "TIP",
                    title = "Claim ${fmt(officePending)} in office expenses",
                    body = "Don't leave your own money stuck at work — batch your receipts and submit them before the payroll cutoff."
                )
            )
        }

        // 5. High-APR Credit Card Alert
        val highAprCard = debts.filter { it.isCard && it.balanceMinor > 0L && it.annualRateBps >= 2000 }
            .maxByOrNull { it.annualRateBps }
        if (highAprCard != null) {
            val monthlyCost = BigDecimal(highAprCard.balanceMinor)
                .multiply(BigDecimal(highAprCard.annualRateBps).divide(BD_10000, MC).divide(BD_12, MC), MC)
                .setScale(0, RoundingMode.HALF_UP).toLong()
            cards.add(
                AdviceCard(
                    id = "cc_apr_${highAprCard.name}",
                    tone = "ALERT",
                    title = "Watch ${highAprCard.name} (${formatRateBps(highAprCard.annualRateBps)} APR)",
                    body = "Carrying ${fmt(highAprCard.balanceMinor)} forward costs roughly ${fmt(monthlyCost)}/mo in interest. Paying this off before the due date beats almost any investment return."
                )
            )
        }

        // 6. Smart pairing: Use incoming returns to kill highest-APR debt!
        if (recvTotal > 0L && highAprCard != null) {
            val applyAmt = min(recvTotal, highAprCard.balanceMinor)
            val savedYr = BigDecimal(applyAmt)
                .multiply(BigDecimal(highAprCard.annualRateBps).divide(BD_10000, MC), MC)
                .setScale(0, RoundingMode.HALF_UP).toLong()
            cards.add(
                AdviceCard(
                    id = "pair_return_debt",
                    tone = "WIN",
                    title = "Friend Move: Route returns to ${highAprCard.name}",
                    body = "When your pending ${fmt(recvTotal)} returns come back, putting ${fmt(applyAmt)} straight onto ${highAprCard.name} saves ~${fmt(savedYr)}/year in interest!"
                )
            )
        }

        // 7. EMI-to-Income Comfort Check
        if (monthlyIncomeMinor > 0L && monthlyEmiTotalMinor > 0L) {
            val emiPct = MoneyMath.percentInt(monthlyEmiTotalMinor, monthlyIncomeMinor)
            val (tone, title, body) = when {
                emiPct <= 30 -> Triple("WIN", "Healthy EMI load ($emiPct% of income)", "Your EMIs (${fmt(monthlyEmiTotalMinor)}/mo) sit comfortably under the 30% rule — plenty of breathing room.")
                emiPct <= 40 -> Triple("TIP", "EMI load getting snug ($emiPct% of income)", "Above 30% starts tightening cashflow. Consider pausing new EMIs until one closes.")
                else -> Triple("ALERT", "Heavy EMI load ($emiPct% of income)", "EMIs eat over 40% of your income. Prioritize closing the highest-interest debt or smallest balance to free up cashflow.")
            }
            cards.add(AdviceCard("emi_ratio", tone, title, body))
        }

        // 8. Snowball vs Avalanche recommendation
        if (debts.count { it.balanceMinor > 0L } >= 2) {
            comparePayoffStrategies(debts, 200_000L)?.let { cmp ->
                val body = if (cmp.interestSavedWithAvalancheMinor > 0L) {
                    "Avalanche (hit ${cmp.avalancheFirstTarget} first) saves ${fmt(cmp.interestSavedWithAvalancheMinor)} more interest. If you prefer a quick psychological win, Snowball closes ${cmp.snowballFirstTarget} first."
                } else {
                    "Start with ${cmp.snowballFirstTarget} — smallest balance closes fastest and frees up monthly cashflow."
                }
                cards.add(AdviceCard("strategy", "TIP", "Best order to clear your balances", body))
            }
        }

        if (cards.isEmpty()) {
            cards.add(
                AdviceCard(
                    id = "all_clear",
                    tone = "WIN",
                    title = "Zero pending dues — smooth sailing!",
                    body = "Log any money you lend to friends, office claims, EMIs, or card bills here and I'll help keep track calmly."
                )
            )
        }
        return cards
    }

    fun formatRateBps(bps: Int): String {
        val whole = bps / 100
        val frac = bps % 100
        return if (frac == 0) "$whole%" else "$whole.${frac.toString().padStart(2, '0').trimEnd('0')}%"
    }

    /** Parses percentage string like "10.5" or "36" strictly into basis points Int (1050 / 3600). */
    fun parseRateToBps(raw: String): Int {
        val cleaned = raw.trim().replace("%", "")
        if (cleaned.isEmpty()) return 0
        val parts = cleaned.split(".")
        val whole = parts[0].toIntOrNull() ?: return 0
        val frac = if (parts.size >= 2) parts[1].take(2).padEnd(2, '0').toIntOrNull() ?: 0 else 0
        return (whole * 100 + frac).coerceIn(0, 10_000)
    }
}
