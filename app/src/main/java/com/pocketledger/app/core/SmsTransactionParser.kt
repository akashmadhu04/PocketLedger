package com.pocketledger.app.core

import java.util.Locale

/**
 * Strictly local, offline regex parser for Indian bank & UPI transaction alerts
 * (HDFC, ICICI, SBI, Axis, Kotak, PhonePe, GPay, Paytm, generic cards).
 * Never sends SMS text anywhere. Output goes to the Pending Review Inbox.
 */
object SmsTransactionParser {
    data class ParsedAlert(
        val amountMinor: Long,
        val type: String,          // "EXPENSE" or "INCOME"
        val payee: String,
        val accountHint: String,   // e.g. "XX4821"
        val dateIso: String,
        val confidence: Int        // 0..100
    )

    private val AMOUNT_REGEX = Regex(
        """(?i)(?:₹|rs\.?|inr)\s*([\d,]+(?:\.\d{1,2})?)"""
    )
    private val ACCOUNT_REGEX = Regex(
        """(?i)(?:a/c|acct|account|card)\s*(?:no\.?|ending|with)?\s*([xX*]*\d{3,4})"""
    )
    private val DEBIT_WORDS = Regex("""(?i)\b(debited|spent|paid|sent|purchase|withdrawn|txn of|charged)\b""")
    private val CREDIT_WORDS = Regex("""(?i)\b(credited|received|deposited|refund|cashback|reversed)\b""")
    private val PAYEE_PATTERNS = listOf(
        Regex("""(?i)\b(?:to|at|info|via)\s+(?:vpa\s+)?([A-Za-z0-9@._&\-\s]{2,32}?)(?=\s+(?:on|ref|upi|bal|avl|using|from|not\s+you|\.|,))"""),
        Regex("""(?i)\bpaid to\s+([A-Za-z0-9@._&\-\s]{2,32})"""),
        Regex("""(?i)\bfrom\s+([A-Za-z0-9@._&\-\s]{2,32}?)(?=\s+(?:on|ref|upi|bal|\.))""")
    )

    fun parse(rawText: String, fallbackDateIso: String = DateUtil.todayIso()): ParsedAlert? {
        val text = rawText.trim().replace(Regex("\\s+"), " ")
        if (text.length < 8) return null

        val amtMatch = AMOUNT_REGEX.find(text) ?: return null
        val amountMinor = MoneyMath.parseToMinor(amtMatch.groupValues[1]) ?: return null
        if (amountMinor <= 0L) return null

        val isCredit = CREDIT_WORDS.containsMatchIn(text) && !DEBIT_WORDS.containsMatchIn(text)
        val isDebit = DEBIT_WORDS.containsMatchIn(text)
        val type = when {
            isCredit -> "INCOME"
            isDebit -> "EXPENSE"
            else -> "EXPENSE"
        }

        val acctHint = ACCOUNT_REGEX.find(text)?.groupValues?.get(1)?.uppercase(Locale.US) ?: ""
        var payee = ""
        for (pat in PAYEE_PATTERNS) {
            val m = pat.find(text)
            if (m != null) {
                val cand = m.groupValues[1].trim().trimEnd('.', ',', '-')
                if (cand.length >= 2 && !cand.equals("your", true) && !cand.equals("a/c", true)) {
                    payee = cand.take(36)
                    break
                }
            }
        }
        if (payee.isBlank()) {
            payee = if (type == "INCOME") "Bank Credit" else "UPI / Card Payment"
        }

        val conf = 50 + (if (isCredit || isDebit) 25 else 0) + (if (acctHint.isNotEmpty()) 10 else 0) +
            (if (!payee.startsWith("Bank ") && !payee.startsWith("UPI ")) 15 else 0)

        return ParsedAlert(
            amountMinor = amountMinor,
            type = type,
            payee = payee,
            accountHint = acctHint,
            dateIso = fallbackDateIso,
            confidence = conf.coerceAtMost(100)
        )
    }
}
