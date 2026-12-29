package com.pocketledger.app

import com.pocketledger.app.core.DebtAndAdvisorEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DebtAndAdvisorTest {

    @Test
    fun standardEmiMatchesReducingBalanceAndClosesAtZero() {
        // ₹5,00,000 @ 9.50% p.a. for 48 months -> ~₹12,561.50/mo
        val plan = DebtAndAdvisorEngine.computeEmiPlan(50_000_000L, 950, 48)
        assertEquals(48, plan.monthsToClose)
        assertTrue("Expected EMI near 1256150 paise, got ${plan.monthlyEmiMinor}", plan.monthlyEmiMinor in 1_255_000L..1_257_000L)
        assertEquals(0L, plan.schedule.last().closingMinor)
        assertTrue(plan.totalInterestMinor > 0L)
    }

    @Test
    fun zeroInterestNoCostEmiSplitsPrincipalCleanly() {
        val plan = DebtAndAdvisorEngine.computeEmiPlan(1_200_000L, 0, 6)
        assertEquals(200_000L, plan.monthlyEmiMinor)
        assertEquals(0L, plan.totalInterestMinor)
        assertEquals(6, plan.monthsToClose)
        assertEquals(0L, plan.schedule.last().closingMinor)
    }

    @Test
    fun extraMonthlyPrepaymentSavesInterestAndMonths() {
        val boosted = DebtAndAdvisorEngine.computeEmiPlan(50_000_000L, 1050, 48, extraMonthlyMinor = 250_000L)
        assertTrue(boosted.interestSavedMinor > 0L)
        assertTrue(boosted.monthsSaved > 0)
        assertTrue(boosted.monthsToClose < 48)
    }

    @Test
    fun creditCardMinDueTrapAnalysisWorks() {
        val a = DebtAndAdvisorEngine.analyzeCreditCard(
            creditLimitMinor = 10_000_000L,
            balanceMinor = 3_000_000L,
            aprBps = 4200,
            minDuePct = 5
        )
        assertEquals(30, a.utilizationPct)
        assertTrue(a.monthlyInterestMinor > 100_000L) // ₹1,050/mo on ₹30,000 @ 42% APR
        assertTrue(a.minDueTotalInterestMinor > a.plannedTotalInterestMinor)
        assertTrue(a.minDueMonthsToClear > a.plannedMonthsToClear)
    }

    @Test
    fun avalancheSavesMoreOrEqualInterestThanSnowball() {
        val debts = listOf(
            DebtAndAdvisorEngine.DebtItem("Credit Card", 3_000_000L, 4200, 150_000L, true),
            DebtAndAdvisorEngine.DebtItem("Phone EMI", 1_500_000L, 1200, 150_000L, false)
        )
        val cmp = DebtAndAdvisorEngine.comparePayoffStrategies(debts, extraMonthlyMinor = 200_000L)!!
        assertEquals("Credit Card", cmp.avalancheFirstTarget)
        assertEquals("Phone EMI", cmp.snowballFirstTarget)
        assertTrue(cmp.avalancheInterestMinor <= cmp.snowballInterestMinor)
    }

    @Test
    fun friendAdvisorProducesOverdueNudgeAndCardPairing() {
        val overdue = LocalDate.now().minusDays(4).toString()
        val ious = listOf(
            DebtAndAdvisorEngine.IouSnapshotItem("Rohan", "RECEIVABLE", "FRIEND", 250_000L, overdue, "Goa hotel"),
            DebtAndAdvisorEngine.IouSnapshotItem("Employer", "RECEIVABLE", "OFFICE", 400_000L, "", "Cab bills")
        )
        val debts = listOf(
            DebtAndAdvisorEngine.DebtItem("HDFC Card", 3_000_000L, 4200, 150_000L, true)
        )
        val cards = DebtAndAdvisorEngine.buildFriendAdvice(ious, debts, 9_500_000L, 1_250_000L, "INR", false)
        assertTrue(cards.any { it.shareReminderText?.contains("Rohan") == true })
        assertTrue(cards.any { it.id == "office_claim" })
        assertTrue(cards.any { it.id == "pair_return_debt" })
    }
}
