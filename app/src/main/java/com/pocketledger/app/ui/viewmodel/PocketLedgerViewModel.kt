package com.pocketledger.app.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pocketledger.app.PocketLedgerApp
import com.pocketledger.app.core.AccountingEngine
import com.pocketledger.app.core.DateUtil
import com.pocketledger.app.data.backup.BackupManager
import com.pocketledger.app.data.local.*
import com.pocketledger.app.data.prefs.AppPrefs
import com.pocketledger.app.security.PinHasher
import com.pocketledger.app.widget.SafeToSpendWidgetProvider
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class AccountBalance(val account: AccountEntity, val balanceMinor: Long)
data class CategoryStat(val category: CategoryEntity, val spentMinor: Long, val budgetMinor: Long, val bucket: String)
data class TagSummary(val tag: TagEntity, val totalMinor: Long, val count: Int, val maxOdometerKm: Int?)

data class DashboardSnapshot(
    val monthIso: String = DateUtil.currentMonthIso(),
    val incomeMinor: Long = 0L,
    val committedBillsMinor: Long = 0L,
    val variableSpentMinor: Long = 0L,
    val sinkingSpentMinor: Long = 0L,
    val totalSpentMinor: Long = 0L,
    val savingsGoalsMinor: Long = 0L,
    val pendingReimbursableMinor: Long = 0L,
    val safeToSpend: AccountingEngine.SafeToSpendResult = AccountingEngine.SafeToSpendResult(0, 0, 1, false),
    val savingsRatePct: Int = 0,
    val dailyAvgMinor: Long = 0L,
    val billsPaidCount: Int = 0,
    val billsTotalCount: Int = 0,
    val topWatchCategory: CategoryStat? = null,
    val categoryStats: List<CategoryStat> = emptyList(),
    val dailyCumulativeSpend: List<Long> = emptyList(),
    val accountBalances: List<AccountBalance> = emptyList(),
    val tagSummaries: List<TagSummary> = emptyList()
)

class PocketLedgerViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as PocketLedgerApp
    val repo = app.repository

    private val _selectedMonth = MutableStateFlow(DateUtil.currentMonthIso())
    val selectedMonth: StateFlow<String> = _selectedMonth.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<Pair<String, Long?>>(extraBufferCapacity = 4)
    val snackbarMessage: SharedFlow<Pair<String, Long?>> = _snackbarMessage.asSharedFlow()

    val prefs: StateFlow<AppPrefs> = repo.prefs.prefsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPrefs())

    val accounts = repo.accounts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val categories = repo.categories.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allTransactions = repo.allTransactions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val recurringRules = repo.recurringRules.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val goals = repo.goals.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val tags = repo.tags.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val tagLinks = repo.tagLinks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val pendingInbox = repo.pendingInbox.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val pendingCount = repo.pendingCount.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val auditLogs = repo.auditLogs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val iouRecords = repo.iouRecords.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val loans = repo.loans.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val creditCards = repo.creditCards.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val monthBudgets = _selectedMonth.flatMapLatest { m -> repo.budgetsForMonth(m) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val monthWithSplits = _selectedMonth.flatMapLatest { m -> repo.monthWithSplits(m) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dashboard: StateFlow<DashboardSnapshot> = combine(
        _selectedMonth, accounts, categories, allTransactions, monthWithSplits, monthBudgets, recurringRules, goals, tags, tagLinks
    ) { args ->
        @Suppress("UNCHECKED_CAST")
        val m = args[0] as String
        @Suppress("UNCHECKED_CAST")
        val accts = args[1] as List<AccountEntity>
        @Suppress("UNCHECKED_CAST")
        val cats = args[2] as List<CategoryEntity>
        @Suppress("UNCHECKED_CAST")
        val allTxs = args[3] as List<TransactionEntity>
        @Suppress("UNCHECKED_CAST")
        val mSplits = args[4] as List<TransactionWithDetails>
        @Suppress("UNCHECKED_CAST")
        val envs = args[5] as List<BudgetEnvelopeEntity>
        @Suppress("UNCHECKED_CAST")
        val rules = args[6] as List<RecurringRuleEntity>
        @Suppress("UNCHECKED_CAST")
        val goalList = args[7] as List<GoalEntity>
        @Suppress("UNCHECKED_CAST")
        val tagList = args[8] as List<TagEntity>
        @Suppress("UNCHECKED_CAST")
        val links = args[9] as List<TransactionTagCrossRef>

        computeSnapshot(m, accts, cats, allTxs, mSplits, envs, rules, goalList, tagList, links)
    }.onEach { snap ->
        try {
            repo.prefs.setCachedSafeToSpend(snap.safeToSpend.dailySafeToSpendMinor)
        } catch (_: Exception) {
        }
        try {
            SafeToSpendWidgetProvider.refreshNow(app)
        } catch (_: Exception) {
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardSnapshot())

    private fun computeSnapshot(
        monthIso: String,
        accts: List<AccountEntity>,
        cats: List<CategoryEntity>,
        allTxs: List<TransactionEntity>,
        mSplits: List<TransactionWithDetails>,
        envs: List<BudgetEnvelopeEntity>,
        rules: List<RecurringRuleEntity>,
        goalList: List<GoalEntity>,
        tagList: List<TagEntity>,
        links: List<TransactionTagCrossRef>
    ): DashboardSnapshot {
        val catMap = cats.associateBy { it.id }
        val balMap = accts.associate { it.id to it.openingBalanceMinor }.toMutableMap()
        allTxs.forEach { t ->
            when (t.type) {
                TxTypes.INCOME -> balMap[t.accountId] = (balMap[t.accountId] ?: 0L) + t.amountMinor
                TxTypes.EXPENSE -> balMap[t.accountId] = (balMap[t.accountId] ?: 0L) - t.amountMinor
                TxTypes.TRANSFER -> {
                    balMap[t.accountId] = (balMap[t.accountId] ?: 0L) - t.amountMinor
                    if (t.toAccountId != null) {
                        balMap[t.toAccountId] = (balMap[t.toAccountId] ?: 0L) + t.amountMinor
                    }
                }
            }
        }
        val acctBalances = accts.map { AccountBalance(it, balMap[it.id] ?: 0L) }

        var income = 0L
        var committedSpent = 0L
        var variableSpent = 0L
        var sinkingSpent = 0L
        var pendingReimb = 0L
        val catSpent = mutableMapOf<Long, Long>()
        val daysInM = DateUtil.daysInMonth(monthIso)
        val dayBuckets = LongArray(daysInM)

        mSplits.forEach { twd ->
            val t = twd.transaction
            if (t.type == TxTypes.INCOME) {
                income += t.amountMinor
            } else if (t.type == TxTypes.EXPENSE) {
                val netExpense = (t.amountMinor - t.reimbursedAmountMinor).coerceAtLeast(0L)
                if (t.isReimbursable && t.reimbursedAmountMinor < t.amountMinor) {
                    pendingReimb += (t.amountMinor - t.reimbursedAmountMinor)
                    return@forEach // Excluded from personal analytics until settled
                }
                val dayIdx = (DateUtil.parseIso(t.dateIso).dayOfMonth - 1).coerceIn(0, daysInM - 1)
                dayBuckets[dayIdx] += netExpense

                if (t.isSplit && twd.splits.isNotEmpty()) {
                    twd.splits.forEach { sp ->
                        catSpent[sp.categoryId] = (catSpent[sp.categoryId] ?: 0L) + sp.amountMinor
                        when (catMap[sp.categoryId]?.groupType) {
                            CategoryGroups.FIXED_BILL -> committedSpent += sp.amountMinor
                            CategoryGroups.SINKING_FUND -> sinkingSpent += sp.amountMinor
                            else -> variableSpent += sp.amountMinor
                        }
                    }
                } else {
                    t.categoryId?.let { cid ->
                        catSpent[cid] = (catSpent[cid] ?: 0L) + netExpense
                        when (catMap[cid]?.groupType) {
                            CategoryGroups.FIXED_BILL -> committedSpent += netExpense
                            CategoryGroups.SINKING_FUND -> sinkingSpent += netExpense
                            else -> variableSpent += netExpense
                        }
                    }
                }
            }
        }

        val activeBills = rules.filter { it.isActive && it.type == TxTypes.EXPENSE }
        val billsPaid = activeBills.count { it.lastPostedDateIso?.startsWith(monthIso) == true }
        val unpaidBillsMinor = activeBills.filter { it.lastPostedDateIso?.startsWith(monthIso) != true }.sumOf { it.amountMinor }
        val goalsMonthlyMinor = goalList.sumOf { it.monthlyTargetMinor }

        val daysLeft = DateUtil.daysRemainingInMonth(monthIso)
        val sts = AccountingEngine.computeSafeToSpend(
            incomeMinor = income,
            committedBillsMinor = committedSpent + unpaidBillsMinor,
            savingsGoalsMinor = goalsMonthlyMinor,
            variableSpentMinor = variableSpent + sinkingSpent,
            daysLeft = daysLeft
        )

        val totalSpent = committedSpent + variableSpent + sinkingSpent
        val curDay = DateUtil.currentDayOfMonth(monthIso).coerceAtLeast(1)
        val dailyAvg = totalSpent / curDay

        val cumulative = mutableListOf<Long>()
        var running = 0L
        for (i in 0 until daysInM) {
            running += dayBuckets[i]
            cumulative.add(running)
        }

        val envMap = envs.associateBy { it.categoryId }
        val catStats = cats.filter { it.groupType != CategoryGroups.INCOME }.map { c ->
            val env = envMap[c.id]
            CategoryStat(
                category = c,
                spentMinor = catSpent[c.id] ?: 0L,
                budgetMinor = (env?.allocatedMinor ?: 0L) + (env?.rolloverMinor ?: 0L),
                bucket = env?.bucket ?: if (c.groupType == CategoryGroups.FIXED_BILL) "NEEDS" else if (c.groupType == CategoryGroups.SINKING_FUND) "SINKING" else "WANTS"
            )
        }.sortedByDescending { it.spentMinor }

        val topWatch = catStats.filter { it.budgetMinor > 0L && it.spentMinor > 0L }
            .maxByOrNull { (it.spentMinor * 100L) / it.budgetMinor }
            ?: catStats.firstOrNull { it.spentMinor > 0L }

        // Tag / Trip / Vehicle summaries
        val txById = allTxs.associateBy { it.id }
        val tagSums = tagList.map { tg ->
            val matched = links.filter { it.tagId == tg.id }.mapNotNull { txById[it.transactionId] }.filter { it.type == TxTypes.EXPENSE }
            TagSummary(tg, matched.sumOf { it.amountMinor }, matched.size, matched.mapNotNull { it.odometerKm }.maxOrNull())
        }.filter { it.count > 0 }.sortedByDescending { it.totalMinor }

        return DashboardSnapshot(
            monthIso = monthIso,
            incomeMinor = income,
            committedBillsMinor = committedSpent,
            variableSpentMinor = variableSpent,
            sinkingSpentMinor = sinkingSpent,
            totalSpentMinor = totalSpent,
            savingsGoalsMinor = goalsMonthlyMinor,
            pendingReimbursableMinor = pendingReimb,
            safeToSpend = sts,
            savingsRatePct = AccountingEngine.savingsRatePercent(income, totalSpent),
            dailyAvgMinor = dailyAvg,
            billsPaidCount = billsPaid,
            billsTotalCount = activeBills.size,
            topWatchCategory = topWatch,
            categoryStats = catStats,
            dailyCumulativeSpend = cumulative,
            accountBalances = acctBalances,
            tagSummaries = tagSums
        )
    }

    fun shiftMonth(delta: Long) { _selectedMonth.value = DateUtil.shiftMonth(_selectedMonth.value, delta) }

    fun saveTransaction(tx: TransactionEntity, splits: List<TransactionSplitEntity> = emptyList(), tags: List<String> = emptyList()) {
        viewModelScope.launch {
            try {
                repo.saveTransaction(tx, splits, tags)
                _snackbarMessage.emit("Saved" to null)
            } catch (e: Exception) {
                _snackbarMessage.emit((e.message ?: "Could not save") to null)
            }
        }
    }

    fun deleteTransactionWithUndo(id: Long) {
        viewModelScope.launch {
            repo.softDeleteTransaction(id)
            _snackbarMessage.emit("Transaction removed" to id)
        }
    }

    fun restoreTransaction(id: Long) {
        viewModelScope.launch { repo.restoreTransaction(id) }
    }

    fun markReimbursed(id: Long) {
        viewModelScope.launch {
            repo.markReimbursed(id)
            _snackbarMessage.emit("Marked reimbursed" to null)
        }
    }

    fun copyReceipt(uri: Uri): String? = repo.copyReceiptToPrivateStorage(uri)

    fun saveAccount(a: AccountEntity) { viewModelScope.launch { repo.saveAccount(a) } }

    fun saveBudget(categoryId: Long, allocatedMinor: Long, bucket: String) {
        viewModelScope.launch { repo.upsertBudgetEnvelope(_selectedMonth.value, categoryId, allocatedMinor, bucket) }
    }

    fun coverOverspending(fromCatId: Long, toCatId: Long, amountMinor: Long) {
        viewModelScope.launch {
            repo.coverOverspending(_selectedMonth.value, fromCatId, toCatId, amountMinor)
            _snackbarMessage.emit("Budget adjusted" to null)
        }
    }

    fun saveRecurring(r: RecurringRuleEntity) { viewModelScope.launch { repo.saveRecurringRule(r) } }
    fun deleteRecurring(r: RecurringRuleEntity) { viewModelScope.launch { repo.deleteRecurringRule(r) } }
    fun postRecurringNow(r: RecurringRuleEntity) {
        viewModelScope.launch {
            repo.postRecurringRule(r)
            _snackbarMessage.emit("Posted ${r.title}" to null)
        }
    }

    fun saveGoal(g: GoalEntity) { viewModelScope.launch { repo.saveGoal(g) } }
    fun contributeGoal(g: GoalEntity, addMinor: Long) { viewModelScope.launch { repo.contributeGoal(g, addMinor) } }
    fun deleteGoal(g: GoalEntity) { viewModelScope.launch { repo.deleteGoal(g) } }

    fun parseAndQueueSms(raw: String) {
        viewModelScope.launch {
            val ok = repo.queueRawSmsAlert(raw)
            _snackbarMessage.emit((if (ok) "Added to Pending Review" else "No amount detected in alert") to null)
        }
    }

    fun approveInbox(item: PendingInboxEntity, accountId: Long, catId: Long?) {
        viewModelScope.launch {
            repo.approvePendingItem(item, accountId, catId)
            _snackbarMessage.emit("Approved & logged" to null)
        }
    }

    fun dismissInbox(item: PendingInboxEntity) {
        viewModelScope.launch { repo.dismissPendingItem(item) }
    }

    fun loadSampleData() {
        viewModelScope.launch {
            repo.loadSampleWorkspace()
            _snackbarMessage.emit("Loaded sample month!" to null)
        }
    }

    fun clearData() {
        viewModelScope.launch {
            repo.clearAllUserData()
            _snackbarMessage.emit("Cleared all records" to null)
        }
    }

    fun setCurrency(code: String) { viewModelScope.launch { repo.prefs.setCurrency(code) } }
    fun setThemeMode(mode: String) { viewModelScope.launch { repo.prefs.setThemeMode(mode) } }
    fun setDynamicColor(enabled: Boolean) { viewModelScope.launch { repo.prefs.setDynamicColor(enabled) } }
    fun toggleHideBalances() { viewModelScope.launch { repo.prefs.setHideBalances(!prefs.value.hideBalances) } }
    fun setBiometric(enabled: Boolean) { viewModelScope.launch { repo.prefs.setBiometric(enabled) } }
    fun setSmsParserEnabled(enabled: Boolean) { viewModelScope.launch { repo.prefs.setSmsParserEnabled(enabled) } }
    fun setAutoBackupEnabled(enabled: Boolean) { viewModelScope.launch { repo.prefs.setAutoBackupEnabled(enabled) } }

    fun setPin(pin: String) {
        viewModelScope.launch {
            if (pin.isEmpty()) repo.prefs.setPin("", "")
            else {
                val (h, s) = PinHasher.hashPin(pin)
                repo.prefs.setPin(h, s)
            }
            _snackbarMessage.emit((if (pin.isEmpty()) "PIN removed" else "PIN lock enabled") to null)
        }
    }

    fun writeJsonBackupToUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val json = BackupManager.buildJsonSnapshot(repo.db)
                app.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                repo.prefs.setLastBackupEpochMs(System.currentTimeMillis())
                _snackbarMessage.emit("JSON backup saved" to null)
            } catch (e: Exception) {
                _snackbarMessage.emit("Backup failed: ${e.message}" to null)
            }
        }
    }

    fun restoreJsonFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val raw = app.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                val count = BackupManager.restoreJsonSnapshot(repo.db, raw)
                _snackbarMessage.emit("Restored $count transactions" to null)
            } catch (e: Exception) {
                _snackbarMessage.emit("Restore failed: ${e.message}" to null)
            }
        }
    }

    fun writeCsvExportToUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val csv = BackupManager.buildCsvExport(repo.db, _selectedMonth.value, prefs.value.currencyCode)
                app.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray(Charsets.UTF_8)) }
                _snackbarMessage.emit("CSV exported for ${_selectedMonth.value}" to null)
            } catch (e: Exception) {
                _snackbarMessage.emit("CSV export failed: ${e.message}" to null)
            }
        }
    }

    // ---- IOUs, Loans/EMIs & Credit Cards ----
    fun saveIou(item: IouRecordEntity) {
        viewModelScope.launch {
            repo.saveIou(item)
            _snackbarMessage.emit("Saved ${item.personName}" to null)
        }
    }

    fun recordIouPayment(item: IouRecordEntity, addMinor: Long) {
        viewModelScope.launch {
            repo.recordIouPayment(item, addMinor)
            _snackbarMessage.emit("Updated ${item.personName}" to null)
        }
    }

    fun deleteIou(item: IouRecordEntity) {
        viewModelScope.launch {
            repo.deleteIou(item)
            _snackbarMessage.emit("Removed record" to null)
        }
    }

    fun saveLoan(loan: LoanAccountEntity) {
        viewModelScope.launch {
            repo.saveLoan(loan)
            _snackbarMessage.emit("Saved ${loan.name}" to null)
        }
    }

    fun payLoanInstallment(loan: LoanAccountEntity, extraPrincipalMinor: Long = 0L) {
        viewModelScope.launch {
            repo.recordLoanInstallment(loan, extraPrincipalMinor)
            _snackbarMessage.emit("Recorded EMI for ${loan.name}" to null)
        }
    }

    fun deleteLoan(loan: LoanAccountEntity) {
        viewModelScope.launch {
            repo.deleteLoan(loan)
            _snackbarMessage.emit("Removed ${loan.name}" to null)
        }
    }

    fun saveCreditCard(card: CreditCardEntity) {
        viewModelScope.launch {
            repo.saveCreditCard(card)
            _snackbarMessage.emit("Saved ${card.name}" to null)
        }
    }

    fun payCreditCard(card: CreditCardEntity, amountMinor: Long) {
        viewModelScope.launch {
            repo.payCreditCard(card, amountMinor)
            _snackbarMessage.emit("Payment logged on ${card.name}" to null)
        }
    }

    fun deleteCreditCard(card: CreditCardEntity) {
        viewModelScope.launch {
            repo.deleteCreditCard(card)
            _snackbarMessage.emit("Removed ${card.name}" to null)
        }
    }
}
