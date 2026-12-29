package com.pocketledger.app.data.repository

import android.content.Context
import android.net.Uri
import com.pocketledger.app.core.AccountingEngine
import com.pocketledger.app.core.DateUtil
import com.pocketledger.app.core.MoneyMath
import com.pocketledger.app.core.SmsTransactionParser
import com.pocketledger.app.data.local.*
import com.pocketledger.app.data.prefs.UserPreferences
import kotlinx.coroutines.flow.Flow
import java.io.File

class PocketLedgerRepository(
    private val context: Context,
    val db: PocketLedgerDatabase,
    val prefs: UserPreferences
) {
    val accounts: Flow<List<AccountEntity>> = db.accountDao().observeActive()
    val categories: Flow<List<CategoryEntity>> = db.categoryDao().observeAll()
    val allTransactions: Flow<List<TransactionEntity>> = db.transactionDao().observeAllActive()
    val recurringRules: Flow<List<RecurringRuleEntity>> = db.recurringDao().observeAll()
    val goals: Flow<List<GoalEntity>> = db.goalDao().observeAll()
    val tags: Flow<List<TagEntity>> = db.tagDao().observeAll()
    val tagLinks: Flow<List<TransactionTagCrossRef>> = db.tagDao().observeAllLinks()
    val pendingInbox: Flow<List<PendingInboxEntity>> = db.pendingInboxDao().observePending()
    val pendingCount: Flow<Int> = db.pendingInboxDao().observePendingCount()
    val auditLogs: Flow<List<AuditLogEntity>> = db.auditLogDao().observeRecent()
    val iouRecords: Flow<List<IouRecordEntity>> = db.iouDao().observeAll()
    val loans: Flow<List<LoanAccountEntity>> = db.loanDao().observeAll()
    val creditCards: Flow<List<CreditCardEntity>> = db.creditCardDao().observeAll()

    fun budgetsForMonth(monthIso: String): Flow<List<BudgetEnvelopeEntity>> =
        db.budgetDao().observeForMonth(monthIso)

    fun budgetTransfersForMonth(monthIso: String): Flow<List<BudgetTransferEntity>> =
        db.budgetDao().observeTransfersForMonth(monthIso)

    fun monthWithSplits(monthIso: String): Flow<List<TransactionWithDetails>> =
        db.transactionDao().observeMonthWithSplits("$monthIso%")

    /** Saves a transaction with optional balanced splits and tags, writing an immutable audit entry. */
    suspend fun saveTransaction(
        tx: TransactionEntity,
        splits: List<TransactionSplitEntity> = emptyList(),
        tagNames: List<String> = emptyList()
    ): Long {
        require(tx.amountMinor > 0L) { "Amount must be positive" }
        val isSplit = splits.isNotEmpty()
        if (isSplit) {
            require(AccountingEngine.splitsBalance(tx.amountMinor, splits.map { it.amountMinor })) {
                "Split amounts must equal total receipt amount"
            }
        }
        val toSave = tx.copy(
            isSplit = isSplit,
            categoryId = if (isSplit || tx.type == TxTypes.TRANSFER) null else tx.categoryId,
            updatedAtEpochMs = System.currentTimeMillis()
        )
        val id = if (tx.id == 0L) {
            db.transactionDao().insert(toSave)
        } else {
            db.transactionDao().update(toSave)
            tx.id
        }
        db.transactionDao().deleteSplitsFor(id)
        if (isSplit) {
            db.transactionDao().insertSplits(splits.map { it.copy(id = 0, transactionId = id) })
        }
        db.tagDao().unlinkAll(id)
        tagNames.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.forEach { name ->
            val existing = db.tagDao().findByName(name)
            val tid = existing?.id ?: db.tagDao().insert(TagEntity(name = name))
            if (tid > 0L) db.tagDao().linkTag(TransactionTagCrossRef(id, tid))
        }
        prefs.setLastUsedAccountId(tx.accountId)
        db.auditLogDao().insert(
            AuditLogEntity(
                entityType = "TRANSACTION",
                entityId = id,
                action = if (tx.id == 0L) "CREATE" else "UPDATE",
                summary = "${tx.type} ${MoneyMath.formatMinor(tx.amountMinor)} · ${tx.payee.ifBlank { tx.note.ifBlank { "Entry" } }}"
            )
        )
        return id
    }

    suspend fun softDeleteTransaction(id: Long) {
        val tx = db.transactionDao().getById(id) ?: return
        db.transactionDao().softDelete(id)
        db.auditLogDao().insert(
            AuditLogEntity(
                entityType = "TRANSACTION",
                entityId = id,
                action = "DELETE",
                summary = "Soft-deleted ${MoneyMath.formatMinor(tx.amountMinor)} · ${tx.payee}"
            )
        )
    }

    suspend fun restoreTransaction(id: Long) {
        db.transactionDao().restore(id)
        db.auditLogDao().insert(
            AuditLogEntity(entityType = "TRANSACTION", entityId = id, action = "RESTORE", summary = "Restored transaction #$id")
        )
    }

    suspend fun markReimbursed(id: Long) {
        val tx = db.transactionDao().getById(id) ?: return
        db.transactionDao().update(tx.copy(reimbursedAmountMinor = tx.amountMinor, updatedAtEpochMs = System.currentTimeMillis()))
        db.auditLogDao().insert(
            AuditLogEntity(entityType = "TRANSACTION", entityId = id, action = "UPDATE", summary = "Marked reimbursed: ${tx.payee}")
        )
    }

    /** Copies a picked receipt photo into app-private storage (zero broad storage permission). */
    fun copyReceiptToPrivateStorage(sourceUri: Uri): String? {
        return try {
            val dir = File(context.filesDir, "receipts").apply { mkdirs() }
            val target = File(dir, "rcpt_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            target.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveAccount(account: AccountEntity): Long = db.accountDao().upsert(account)

    suspend fun upsertBudgetEnvelope(monthIso: String, categoryId: Long, allocatedMinor: Long, bucket: String) {
        val existing = db.budgetDao().getEnvelope(monthIso, categoryId)
        db.budgetDao().upsert(
            (existing ?: BudgetEnvelopeEntity(monthIso = monthIso, categoryId = categoryId, bucket = bucket))
                .copy(allocatedMinor = allocatedMinor.coerceAtLeast(0L), bucket = bucket)
        )
    }

    /** Calm "Cover Overspending" move between two envelopes with full audit record. */
    suspend fun coverOverspending(monthIso: String, fromCategoryId: Long, toCategoryId: Long, amountMinor: Long) {
        if (fromCategoryId == toCategoryId || amountMinor <= 0L) return
        val fromEnv = db.budgetDao().getEnvelope(monthIso, fromCategoryId)
            ?: BudgetEnvelopeEntity(monthIso = monthIso, categoryId = fromCategoryId, allocatedMinor = 0L)
        val toEnv = db.budgetDao().getEnvelope(monthIso, toCategoryId)
            ?: BudgetEnvelopeEntity(monthIso = monthIso, categoryId = toCategoryId, allocatedMinor = 0L)
        db.budgetDao().upsert(fromEnv.copy(allocatedMinor = (fromEnv.allocatedMinor - amountMinor).coerceAtLeast(0L)))
        db.budgetDao().upsert(toEnv.copy(allocatedMinor = toEnv.allocatedMinor + amountMinor))
        db.budgetDao().insertTransfer(
            BudgetTransferEntity(monthIso = monthIso, fromCategoryId = fromCategoryId, toCategoryId = toCategoryId, amountMinor = amountMinor)
        )
        db.auditLogDao().insert(
            AuditLogEntity(
                entityType = "BUDGET",
                entityId = toCategoryId,
                action = "COVER_BUDGET",
                summary = "Moved ${MoneyMath.formatMinor(amountMinor)} in $monthIso"
            )
        )
    }

    suspend fun saveRecurringRule(rule: RecurringRuleEntity): Long = db.recurringDao().upsert(rule)
    suspend fun deleteRecurringRule(rule: RecurringRuleEntity) = db.recurringDao().delete(rule)

    /** Posts a recurring rule immediately and advances nextDueDateIso with 29th-31st clamping. */
    suspend fun postRecurringRule(rule: RecurringRuleEntity, onDateIso: String = rule.nextDueDateIso): Long {
        val txId = saveTransaction(
            TransactionEntity(
                accountId = rule.accountId,
                categoryId = rule.categoryId,
                type = rule.type,
                amountMinor = rule.amountMinor,
                dateIso = onDateIso,
                payee = rule.title,
                note = "Recurring (${rule.frequency})",
                recurringRuleId = rule.id
            )
        )
        val next = DateUtil.nextRecurringDate(onDateIso, rule.frequency, rule.dayOfMonth)
        db.recurringDao().upsert(rule.copy(nextDueDateIso = next, lastPostedDateIso = onDateIso))
        return txId
    }

    suspend fun saveGoal(goal: GoalEntity): Long = db.goalDao().upsert(goal)
    suspend fun contributeGoal(goal: GoalEntity, addMinor: Long) {
        db.goalDao().upsert(goal.copy(currentMinor = (goal.currentMinor + addMinor).coerceAtLeast(0L)))
    }
    suspend fun deleteGoal(goal: GoalEntity) = db.goalDao().delete(goal)

    /** Queues an offline-parsed bank/UPI SMS alert into Pending Review Inbox. */
    suspend fun queueRawSmsAlert(rawText: String): Boolean {
        val parsed = SmsTransactionParser.parse(rawText) ?: return false
        val cats = db.categoryDao().getAll()
        val sugName = AccountingEngine.suggestCategoryName(parsed.payee)
        val sugCatId = cats.firstOrNull { it.name.equals(sugName, true) }?.id
            ?: cats.firstOrNull { it.groupType == (if (parsed.type == TxTypes.INCOME) CategoryGroups.INCOME else CategoryGroups.VARIABLE) }?.id
        db.pendingInboxDao().insert(
            PendingInboxEntity(
                source = "SMS",
                rawText = rawText.trim(),
                suggestedAmountMinor = parsed.amountMinor,
                suggestedType = parsed.type,
                suggestedPayee = parsed.payee,
                suggestedAccountHint = parsed.accountHint,
                suggestedCategoryId = sugCatId,
                detectedDateIso = parsed.dateIso
            )
        )
        return true
    }

    suspend fun approvePendingItem(item: PendingInboxEntity, accountId: Long, categoryId: Long?) {
        if (item.recurringRuleId != null) {
            val rule = db.recurringDao().getAll().firstOrNull { it.id == item.recurringRuleId }
            if (rule != null) postRecurringRule(rule, item.detectedDateIso)
        } else {
            saveTransaction(
                TransactionEntity(
                    accountId = accountId,
                    categoryId = categoryId ?: item.suggestedCategoryId,
                    type = item.suggestedType,
                    amountMinor = item.suggestedAmountMinor,
                    dateIso = item.detectedDateIso,
                    payee = item.suggestedPayee,
                    note = "Approved from ${item.source} inbox"
                )
            )
        }
        db.pendingInboxDao().updateStatus(item.id, "APPROVED")
    }

    suspend fun dismissPendingItem(item: PendingInboxEntity) {
        db.pendingInboxDao().updateStatus(item.id, "DISMISSED")
    }

    /** Optional realistic sample month so new users can explore Safe-to-Spend & charts instantly. */
    suspend fun loadSampleWorkspace() {
        PocketLedgerDatabase.seedDefaults(db)
        val m = DateUtil.currentMonthIso()
        val d = { day: Int -> DateUtil.clampDayOfMonth(m.take(4).toInt(), m.takeLast(2).toInt(), day).toString() }

        // Opening balances
        db.accountDao().upsert(AccountEntity(id = 1, name = "Primary Bank", type = AccountTypes.BANK, openingBalanceMinor = 4_250_000L, colorHex = "#26A69A", sortOrder = 1))
        db.accountDao().upsert(AccountEntity(id = 2, name = "UPI Wallet", type = AccountTypes.UPI_WALLET, openingBalanceMinor = 650_000L, colorHex = "#66BB6A", sortOrder = 2))
        db.accountDao().upsert(AccountEntity(id = 3, name = "Cash", type = AccountTypes.CASH, openingBalanceMinor = 320_000L, colorHex = "#FFB74D", sortOrder = 3))
        db.accountDao().upsert(AccountEntity(id = 4, name = "Credit Card", type = AccountTypes.CREDIT_CARD, openingBalanceMinor = 0L, creditLimitMinor = 10_000_000L, billingCycleDay = 15, colorHex = "#7E57C2", sortOrder = 4))

        // Monthly income & realistic expenses
        saveTransaction(TransactionEntity(accountId = 1, categoryId = 1, type = TxTypes.INCOME, amountMinor = 9_500_000L, dateIso = d(1), payee = "Monthly Salary", paymentMode = "NEFT"))
        saveTransaction(TransactionEntity(accountId = 1, categoryId = 2, type = TxTypes.EXPENSE, amountMinor = 2_400_000L, dateIso = d(2), payee = "Apartment Rent", paymentMode = "UPI"))
        saveTransaction(TransactionEntity(accountId = 2, categoryId = 3, type = TxTypes.EXPENSE, amountMinor = 148_500L, dateIso = d(4), payee = "DMart Groceries", paymentMode = "UPI"))
        saveTransaction(TransactionEntity(accountId = 2, categoryId = 4, type = TxTypes.EXPENSE, amountMinor = 215_000L, dateIso = d(6), payee = "HPCL Petrol Bunk", paymentMode = "UPI", odometerKm = 18420), tagNames = listOf("Vehicle-Fuel"))
        saveTransaction(TransactionEntity(accountId = 4, categoryId = 5, type = TxTypes.EXPENSE, amountMinor = 429_900L, dateIso = d(9), payee = "Amazon Home Desk", paymentMode = "Card"))
        saveTransaction(TransactionEntity(accountId = 2, categoryId = 3, type = TxTypes.EXPENSE, amountMinor = 68_500L, dateIso = d(11), payee = "Swiggy Dinner", paymentMode = "UPI"))
        saveTransaction(TransactionEntity(accountId = 1, categoryId = 6, type = TxTypes.EXPENSE, amountMinor = 195_000L, dateIso = d(14), payee = "Apollo Clinic Checkup", paymentMode = "UPI"))
        saveTransaction(TransactionEntity(accountId = 2, categoryId = 3, type = TxTypes.EXPENSE, amountMinor = 124_000L, dateIso = d(16), payee = "Team Lunch (Reimbursable)", isReimbursable = true, reimbursedFrom = "Employer"))
        saveTransaction(TransactionEntity(accountId = 1, toAccountId = 2, type = TxTypes.TRANSFER, amountMinor = 500_000L, dateIso = d(12), payee = "Top-up UPI Wallet", note = "Internal transfer"))
        saveTransaction(
            TransactionEntity(accountId = 4, categoryId = null, type = TxTypes.EXPENSE, amountMinor = 320_000L, dateIso = d(18), payee = "BigBasket + Pharmacy Split"),
            splits = listOf(
                TransactionSplitEntity(transactionId = 0, categoryId = 3, amountMinor = 230_000L, note = "Groceries"),
                TransactionSplitEntity(transactionId = 0, categoryId = 6, amountMinor = 90_000L, note = "Vitamins")
            )
        )

        // Envelope budgets
        upsertBudgetEnvelope(m, 2, 2_800_000L, "NEEDS")
        upsertBudgetEnvelope(m, 3, 900_000L, "NEEDS")
        upsertBudgetEnvelope(m, 4, 450_000L, "NEEDS")
        upsertBudgetEnvelope(m, 5, 400_000L, "WANTS")
        upsertBudgetEnvelope(m, 6, 300_000L, "NEEDS")
        upsertBudgetEnvelope(m, 7, 150_000L, "WANTS")
        upsertBudgetEnvelope(m, 8, 500_000L, "SINKING")

        // Recurring bills & subscriptions
        saveRecurringRule(RecurringRuleEntity(title = "Broadband Fiber", accountId = 1, categoryId = 2, amountMinor = 99_900L, frequency = "MONTHLY", dayOfMonth = 25, nextDueDateIso = d(25), autoPost = false))
        saveRecurringRule(RecurringRuleEntity(title = "Music Streaming", accountId = 4, categoryId = 7, amountMinor = 11_900L, frequency = "MONTHLY", dayOfMonth = 31, nextDueDateIso = d(31), autoPost = true))
        saveRecurringRule(RecurringRuleEntity(title = "Electricity Bill", accountId = 1, categoryId = 2, amountMinor = 185_000L, frequency = "MONTHLY", dayOfMonth = 28, nextDueDateIso = d(28), autoPost = false))

        // Goals
        saveGoal(GoalEntity(name = "Emergency Fund (6 mo)", type = "SAVINGS", targetMinor = 30_000_000L, currentMinor = 14_200_000L, monthlyTargetMinor = 1_500_000L, targetDateIso = "2027-10-01"))
        saveGoal(GoalEntity(name = "Laptop Upgrade Fund", type = "SAVINGS", targetMinor = 9_500_000L, currentMinor = 5_100_000L, monthlyTargetMinor = 500_000L, targetDateIso = "2027-08-01"))
        saveGoal(GoalEntity(name = "Two-Wheeler EMI", type = "DEBT_EMI", targetMinor = 8_000_000L, currentMinor = 5_600_000L, monthlyTargetMinor = 400_000L, targetDateIso = "2027-06-01"))

        // Queue one sample SMS alert so user can test Pending Review
        queueRawSmsAlert("Rs.485.00 debited from A/c XX4821 to Swiggy Instamart on 29-12-26. Avl Bal Rs.42,100.00")

        // Sample Friend / Office Receivables & Payables
        saveIou(IouRecordEntity(personName = "Rohan", direction = "RECEIVABLE", kind = "FRIEND", amountMinor = 250_000L, settledMinor = 50_000L, dateIso = d(8), dueDateIso = DateUtil.parseIso(DateUtil.todayIso()).minusDays(4).toString(), note = "Goa trip hotel split"))
        saveIou(IouRecordEntity(personName = "Employer (Travel)", direction = "RECEIVABLE", kind = "OFFICE", amountMinor = 420_000L, dateIso = d(12), dueDateIso = d(30), note = "Client visit cab & dinner receipt #402"))
        saveIou(IouRecordEntity(personName = "Arjun", direction = "PAYABLE", kind = "BORROWED", amountMinor = 150_000L, dateIso = d(15), dueDateIso = DateUtil.parseIso(DateUtil.todayIso()).plusDays(2).toString(), note = "Concert tickets"))

        // Sample Loan / EMI & Credit Card
        saveLoan(LoanAccountEntity(name = "Car Loan EMI", lender = "HDFC Bank", principalMinor = 50_000_000L, remainingPrincipalMinor = 34_800_000L, annualRateBps = 950, tenureMonths = 48, paidMonths = 16, dueDayOfMonth = 7, startDateIso = "2025-08-07"))
        saveCreditCard(CreditCardEntity(name = "HDFC Millennia", issuer = "HDFC", creditLimitMinor = 15_000_000L, balanceMinor = 2_850_000L, aprBps = 4200, minDuePct = 5, billingCycleDay = 15, dueDayOfMonth = 4))
    }

    // ---- IOUs: Receivables (will return to me) & Payables (I need to return) ----
    suspend fun saveIou(item: IouRecordEntity): Long {
        val settled = item.settledMinor >= item.amountMinor
        val id = db.iouDao().upsert(item.copy(isSettled = settled))
        db.auditLogDao().insert(
            AuditLogEntity(
                entityType = "IOU",
                entityId = id,
                action = if (item.id == 0L) "CREATE" else "UPDATE",
                summary = "${item.direction} ${item.personName} ${MoneyMath.formatMinor(item.amountMinor)}"
            )
        )
        return id
    }

    suspend fun recordIouPayment(item: IouRecordEntity, addMinor: Long) {
        if (addMinor <= 0L) return
        val newSettled = (item.settledMinor + addMinor).coerceAtMost(item.amountMinor)
        val isDone = newSettled >= item.amountMinor
        db.iouDao().upsert(item.copy(settledMinor = newSettled, isSettled = isDone))
        db.auditLogDao().insert(
            AuditLogEntity(
                entityType = "IOU",
                entityId = item.id,
                action = "UPDATE",
                summary = "${if (isDone) "Settled" else "Partial return"} ${item.personName} +${MoneyMath.formatMinor(addMinor)}"
            )
        )
    }

    suspend fun deleteIou(item: IouRecordEntity) = db.iouDao().delete(item)

    // ---- Loans & EMIs ----
    suspend fun saveLoan(loan: LoanAccountEntity): Long = db.loanDao().upsert(loan)

    suspend fun recordLoanInstallment(loan: LoanAccountEntity, extraPrincipalMinor: Long = 0L) {
        val emi = com.pocketledger.app.core.DebtAndAdvisorEngine.computeStandardEmiMinor(
            loan.principalMinor, loan.annualRateBps, loan.tenureMonths
        )
        val monthlyInt = java.math.BigDecimal(loan.remainingPrincipalMinor)
            .multiply(java.math.BigDecimal(loan.annualRateBps).divide(java.math.BigDecimal(10_000), java.math.MathContext.DECIMAL128))
            .divide(java.math.BigDecimal(12), 0, java.math.RoundingMode.HALF_UP).toLong()
        val principalReduction = (emi - monthlyInt).coerceAtLeast(0L) + extraPrincipalMinor.coerceAtLeast(0L)
        val newRem = (loan.remainingPrincipalMinor - principalReduction).coerceAtLeast(0L)
        db.loanDao().upsert(
            loan.copy(
                remainingPrincipalMinor = newRem,
                paidMonths = (loan.paidMonths + 1).coerceAtMost(loan.tenureMonths),
                isClosed = newRem == 0L
            )
        )
        db.auditLogDao().insert(
            AuditLogEntity(
                entityType = "LOAN",
                entityId = loan.id,
                action = "UPDATE",
                summary = "Paid EMI on ${loan.name} · Remaining ${MoneyMath.formatMinor(newRem)}"
            )
        )
    }

    suspend fun deleteLoan(loan: LoanAccountEntity) = db.loanDao().delete(loan)

    // ---- Credit Cards ----
    suspend fun saveCreditCard(card: CreditCardEntity): Long = db.creditCardDao().upsert(card)

    suspend fun payCreditCard(card: CreditCardEntity, amountMinor: Long) {
        if (amountMinor <= 0L) return
        val newBal = (card.balanceMinor - amountMinor).coerceAtLeast(0L)
        db.creditCardDao().upsert(card.copy(balanceMinor = newBal))
        db.auditLogDao().insert(
            AuditLogEntity(
                entityType = "CARD",
                entityId = card.id,
                action = "UPDATE",
                summary = "Paid ${MoneyMath.formatMinor(amountMinor)} on ${card.name}"
            )
        )
    }

    suspend fun deleteCreditCard(card: CreditCardEntity) = db.creditCardDao().delete(card)

    suspend fun clearAllUserData() {
        db.transactionDao().clearAll()
        db.budgetDao().clearAll()
        db.recurringDao().clearAll()
        db.goalDao().clearAll()
        db.iouDao().clearAll()
        db.loanDao().clearAll()
        db.creditCardDao().clearAll()
    }
}
