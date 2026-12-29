package com.pocketledger.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pocketledger.app.security.BiometricHelper
import com.pocketledger.app.security.PinHasher
import com.pocketledger.app.ui.components.QuickAddSheet
import com.pocketledger.app.ui.screens.*
import com.pocketledger.app.ui.theme.AppIcons
import com.pocketledger.app.ui.theme.PocketLedgerTheme
import com.pocketledger.app.ui.viewmodel.PocketLedgerViewModel

enum class AppRoute { HOME, LEDGER, DUES, BUDGETS, ANALYTICS, SETTINGS, INBOX }

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Optional local bill reminder permission on Android 13+
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            try {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 201)
            } catch (_: Exception) {
            }
        }

        val openQuickAddFromWidget = intent?.getBooleanExtra("open_quick_add", false) == true

        setContent {
            val vm: PocketLedgerViewModel = viewModel(
                factory = object : androidx.lifecycle.ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                        return PocketLedgerViewModel(application) as T
                    }
                }
            )
            val prefs by vm.prefs.collectAsStateWithLifecycle()
            var unlocked by remember { mutableStateOf(false) }

            val needsLock = (prefs.biometricEnabled || prefs.pinHash.isNotEmpty()) && !unlocked

            PocketLedgerTheme(themeMode = prefs.themeMode, dynamicColor = prefs.dynamicColor) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (needsLock) {
                        LockGateScreen(
                            biometricEnabled = prefs.biometricEnabled && BiometricHelper.canAuthenticate(this),
                            hasPin = prefs.pinHash.isNotEmpty(),
                            onBiometric = {
                                BiometricHelper.authenticate(
                                    activity = this,
                                    onSuccess = { unlocked = true },
                                    onError = {}
                                )
                            },
                            onVerifyPin = { entered ->
                                val ok = PinHasher.verify(entered, prefs.pinHash, prefs.pinSalt)
                                if (ok) unlocked = true
                                ok
                            }
                        )
                    } else {
                        PocketLedgerRoot(vm = vm, initialOpenQuickAdd = openQuickAddFromWidget)
                    }
                }
            }
        }
    }
}

@Composable
private fun LockGateScreen(
    biometricEnabled: Boolean,
    hasPin: Boolean,
    onBiometric: () -> Unit,
    onVerifyPin: (String) -> Boolean
) {
    var pinInput by remember { mutableStateOf("") }
    var err by remember { mutableStateOf(false) }
    LaunchedEffect(biometricEnabled) { if (biometricEnabled) onBiometric() }

    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(AppIcons.Lock, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(12.dp))
        Text("PocketLedger Locked", style = MaterialTheme.typography.headlineSmall)
        Text("All data remains strictly offline on this device.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))
        if (hasPin) {
            OutlinedTextField(
                value = pinInput,
                onValueChange = { pinInput = it.filter(Char::isDigit).take(6); err = false },
                label = { Text("Enter PIN") },
                visualTransformation = PasswordVisualTransformation(),
                isError = err,
                singleLine = true
            )
            if (err) Text("Incorrect PIN", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(12.dp))
            Button(onClick = { err = !onVerifyPin(pinInput) }) { Text("Unlock") }
        }
        if (biometricEnabled) {
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = onBiometric) { Text("Use Biometrics") }
        }
    }
}

@Composable
private fun PocketLedgerRoot(vm: PocketLedgerViewModel, initialOpenQuickAdd: Boolean) {
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val dashboard by vm.dashboard.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val monthWithSplits by vm.monthWithSplits.collectAsStateWithLifecycle()
    val allTxs by vm.allTransactions.collectAsStateWithLifecycle()
    val rules by vm.recurringRules.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    val inbox by vm.pendingInbox.collectAsStateWithLifecycle()
    val pendingCount by vm.pendingCount.collectAsStateWithLifecycle()
    val auditLogs by vm.auditLogs.collectAsStateWithLifecycle()
    val iouRecords by vm.iouRecords.collectAsStateWithLifecycle()
    val loans by vm.loans.collectAsStateWithLifecycle()
    val creditCards by vm.creditCards.collectAsStateWithLifecycle()

    var route by remember { mutableStateOf(AppRoute.HOME) }
    var showQuickAdd by remember { mutableStateOf(initialOpenQuickAdd) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        vm.snackbarMessage.collect { (msg, undoId) ->
            val res = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = if (undoId != null) "Undo" else null,
                duration = SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed && undoId != null) {
                vm.restoreTransaction(undoId)
            }
        }
    }

    val showBottomBar = route in listOf(AppRoute.HOME, AppRoute.LEDGER, AppRoute.DUES, AppRoute.BUDGETS, AppRoute.ANALYTICS)

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (showBottomBar) {
                FloatingActionButton(
                    onClick = { showQuickAdd = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(AppIcons.Add, contentDescription = "Quick Add Expense")
                }
            }
        },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    val tabs = listOf(
                        Triple(AppRoute.HOME, "Home", AppIcons.Home),
                        Triple(AppRoute.LEDGER, "Ledger", AppIcons.ReceiptLong),
                        Triple(AppRoute.DUES, "Dues", AppIcons.Dues),
                        Triple(AppRoute.BUDGETS, "Budgets", AppIcons.Savings),
                        Triple(AppRoute.ANALYTICS, "Stats", AppIcons.Insights)
                    )
                    tabs.forEach { (r, label, icon) ->
                        NavigationBarItem(
                            selected = route == r,
                            onClick = { route = r },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (route) {
                AppRoute.HOME -> HomeScreen(
                    snapshot = dashboard,
                    recentTxs = allTxs,
                    categories = categories,
                    currencyCode = prefs.currencyCode,
                    hideBalances = prefs.hideBalances,
                    pendingCount = pendingCount,
                    onToggleHide = vm::toggleHideBalances,
                    onShiftMonth = vm::shiftMonth,
                    onOpenQuickAdd = { showQuickAdd = true },
                    onOpenInbox = { route = AppRoute.INBOX },
                    onOpenSettings = { route = AppRoute.SETTINGS },
                    onOpenLedger = { route = AppRoute.LEDGER },
                    onLoadSample = vm::loadSampleData
                )

                AppRoute.LEDGER -> LedgerScreen(
                    monthIso = dashboard.monthIso,
                    transactions = monthWithSplits,
                    accounts = accounts,
                    categories = categories,
                    currencyCode = prefs.currencyCode,
                    hideBalances = prefs.hideBalances,
                    onShiftMonth = vm::shiftMonth,
                    onDeleteWithUndo = vm::deleteTransactionWithUndo,
                    onMarkReimbursed = vm::markReimbursed
                )

                AppRoute.DUES -> DuesAndAdvisorScreen(
                    ious = iouRecords,
                    loans = loans,
                    creditCards = creditCards,
                    monthlyIncomeMinor = dashboard.incomeMinor,
                    currencyCode = prefs.currencyCode,
                    hideBalances = prefs.hideBalances,
                    onSaveIou = vm::saveIou,
                    onRecordIouPayment = vm::recordIouPayment,
                    onDeleteIou = vm::deleteIou,
                    onSaveLoan = vm::saveLoan,
                    onPayLoanInstallment = vm::payLoanInstallment,
                    onDeleteLoan = vm::deleteLoan,
                    onSaveCreditCard = vm::saveCreditCard,
                    onPayCreditCard = vm::payCreditCard,
                    onDeleteCreditCard = vm::deleteCreditCard
                )

                AppRoute.BUDGETS -> BudgetsScreen(
                    monthIso = dashboard.monthIso,
                    categoryStats = dashboard.categoryStats,
                    recurringRules = rules,
                    goals = goals,
                    accounts = accounts,
                    categories = categories,
                    currencyCode = prefs.currencyCode,
                    hideBalances = prefs.hideBalances,
                    onSaveBudget = vm::saveBudget,
                    onCoverOverspending = vm::coverOverspending,
                    onSaveRecurring = vm::saveRecurring,
                    onPostRecurringNow = vm::postRecurringNow,
                    onDeleteRecurring = vm::deleteRecurring,
                    onSaveGoal = vm::saveGoal,
                    onContributeGoal = vm::contributeGoal
                )

                AppRoute.ANALYTICS -> AnalyticsScreen(
                    snapshot = dashboard,
                    currencyCode = prefs.currencyCode,
                    hideBalances = prefs.hideBalances
                )

                AppRoute.INBOX -> PendingInboxScreen(
                    items = inbox,
                    accounts = accounts,
                    categories = categories,
                    currencyCode = prefs.currencyCode,
                    onParseSms = vm::parseAndQueueSms,
                    onApprove = vm::approveInbox,
                    onDismiss = vm::dismissInbox,
                    onBack = { route = AppRoute.HOME }
                )

                AppRoute.SETTINGS -> SettingsScreen(
                    prefs = prefs,
                    auditLogs = auditLogs,
                    onSetCurrency = vm::setCurrency,
                    onSetTheme = vm::setThemeMode,
                    onSetDynamicColor = vm::setDynamicColor,
                    onSetBiometric = vm::setBiometric,
                    onSetPin = vm::setPin,
                    onSetSmsParser = vm::setSmsParserEnabled,
                    onSetAutoBackup = vm::setAutoBackupEnabled,
                    onExportJson = vm::writeJsonBackupToUri,
                    onImportJson = vm::restoreJsonFromUri,
                    onExportCsv = vm::writeCsvExportToUri,
                    onLoadSample = vm::loadSampleData,
                    onClearAll = vm::clearData,
                    onBack = { route = AppRoute.HOME }
                )
            }
        }
    }

    if (showQuickAdd) {
        QuickAddSheet(
            accounts = accounts,
            categories = categories,
            currencyCode = prefs.currencyCode,
            defaultAccountId = prefs.lastUsedAccountId,
            onCopyReceipt = vm::copyReceipt,
            onDismiss = { showQuickAdd = false },
            onSave = vm::saveTransaction,
            onSaveRecurring = vm::saveRecurring
        )
    }
}
