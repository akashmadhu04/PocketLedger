package com.pocketledger.app

import com.pocketledger.app.core.AccountingEngine
import com.pocketledger.app.core.DateUtil
import com.pocketledger.app.core.MoneyMath
import com.pocketledger.app.core.SmsTransactionParser
import com.pocketledger.app.security.PinHasher
import org.junit.Assert.*
import org.junit.Test

class AccountingAndParserTest {

    @Test
    fun indianCurrencyFormattingUsesExactLongGrouping() {
        assertEquals("₹1,00,000.00", MoneyMath.formatMinor(10_000_000L, "INR"))
        assertEquals("₹12,34,567.89", MoneyMath.formatMinor(123_456_789L, "INR"))
        assertEquals("₹499.00", MoneyMath.formatMinor(49_900L, "INR"))
        assertEquals("−₹250.50", MoneyMath.formatMinor(-25_050L, "INR"))
        assertEquals("₹•••••", MoneyMath.formatMinor(10_000_000L, "INR", hideBalance = true))
        assertEquals("$1,250.05", MoneyMath.formatMinor(125_005L, "USD"))
    }

    @Test
    fun parseToMinorAvoidsFloatingPointDrift() {
        assertEquals(125_050L, MoneyMath.parseToMinor("1,250.5"))
        assertEquals(1999L, MoneyMath.parseToMinor("₹19.99"))
        assertEquals(500_000L, MoneyMath.parseToMinor("5000"))
        assertEquals(99L, MoneyMath.parseToMinor("0.99"))
        assertNull(MoneyMath.parseToMinor("abc"))
        assertNull(MoneyMath.parseToMinor("12.345"))
    }

    @Test
    fun recurringDateClamps29To31Gracefully() {
        assertEquals("2026-02-28", DateUtil.clampDayOfMonth(2026, 2, 31).toString())
        assertEquals("2028-02-29", DateUtil.clampDayOfMonth(2028, 2, 31).toString())
        assertEquals("2026-04-30", DateUtil.clampDayOfMonth(2026, 4, 31).toString())
        assertEquals("2026-02-28", DateUtil.nextRecurringDate("2026-01-31", "MONTHLY", 31))
        assertEquals("2026-03-31", DateUtil.nextRecurringDate("2026-02-28", "MONTHLY", 31))
    }

    @Test
    fun safeToSpendAndSplitInvariants() {
        val sts = AccountingEngine.computeSafeToSpend(
            incomeMinor = 9_500_000L,
            committedBillsMinor = 3_000_000L,
            savingsGoalsMinor = 2_000_000L,
            variableSpentMinor = 1_500_000L,
            daysLeft = 10
        )
        assertEquals(3_000_000L, sts.totalRemainingMinor)
        assertEquals(300_000L, sts.dailySafeToSpendMinor)
        assertFalse(sts.isDeficit)

        assertEquals(5_988_00L, AccountingEngine.annualizedCostMinor(49_900L, "MONTHLY"))
        assertTrue(AccountingEngine.splitsBalance(320_000L, listOf(230_000L, 90_000L)))
        assertFalse(AccountingEngine.splitsBalance(320_000L, listOf(200_000L, 90_000L)))
        assertEquals(50, AccountingEngine.savingsRatePercent(10_000_000L, 5_000_000L))
    }

    @Test
    fun payeeCategorySuggesterMatchesIndianMerchants() {
        assertEquals("Food & Dining", AccountingEngine.suggestCategoryName("Swiggy Instamart"))
        assertEquals("Transport & Fuel", AccountingEngine.suggestCategoryName("HPCL Petrol Bunk"))
        assertEquals("Housing & Bills", AccountingEngine.suggestCategoryName("BESCOM Electricity"))
        assertEquals("Subscriptions & Tech", AccountingEngine.suggestCategoryName("Spotify Premium"))
    }

    @Test
    fun offlineSmsParserExtractsAmountTypePayeeAndAccount() {
        val debit = SmsTransactionParser.parse(
            "Rs.485.00 debited from A/c XX4821 to Swiggy Instamart on 29-12-26. Avl Bal Rs.42,100.00"
        )
        assertNotNull(debit)
        assertEquals(48_500L, debit!!.amountMinor)
        assertEquals("EXPENSE", debit.type)
        assertEquals("XX4821", debit.accountHint)
        assertTrue(debit.payee.contains("Swiggy", ignoreCase = true))

        val credit = SmsTransactionParser.parse(
            "Your A/c XX9912 is credited with INR 95,000.00 from ACME Payroll on 01-12-26."
        )
        assertNotNull(credit)
        assertEquals(9_500_000L, credit!!.amountMinor)
        assertEquals("INCOME", credit.type)

        assertNull(SmsTransactionParser.parse("Your OTP is 492012. Do not share."))
    }

    @Test
    fun pinHasherUsesSaltedPbkdf2() {
        val (h1, s1) = PinHasher.hashPin("2468")
        val (h2, s2) = PinHasher.hashPin("2468")
        assertNotEquals(s1, s2)
        assertNotEquals(h1, h2)
        assertTrue(PinHasher.verify("2468", h1, s1))
        assertFalse(PinHasher.verify("1357", h1, s1))
    }
}
