package com.pocketledger.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pocketledger.app.core.DateUtil
import com.pocketledger.app.core.DebtAndAdvisorEngine
import com.pocketledger.app.core.MoneyMath
import com.pocketledger.app.data.local.CreditCardEntity
import com.pocketledger.app.data.local.IouRecordEntity
import com.pocketledger.app.data.local.LoanAccountEntity
import com.pocketledger.app.ui.theme.AppIcons
import com.pocketledger.app.ui.theme.CalmAmber
import com.pocketledger.app.ui.theme.SoftGreen
import com.pocketledger.app.ui.theme.tnum

@Composable
fun DuesAndAdvisorScreen(
    ious: List<IouRecordEntity>,
    loans: List<LoanAccountEntity>,
    creditCards: List<CreditCardEntity>,
    monthlyIncomeMinor: Long,
    currencyCode: String,
    hideBalances: Boolean,
    onSaveIou: (IouRecordEntity) -> Unit,
    onRecordIouPayment: (IouRecordEntity, Long) -> Unit,
    onDeleteIou: (IouRecordEntity) -> Unit,
    onSaveLoan: (LoanAccountEntity) -> Unit,
    onPayLoanInstallment: (LoanAccountEntity, Long) -> Unit,
    onDeleteLoan: (LoanAccountEntity) -> Unit,
    onSaveCreditCard: (CreditCardEntity) -> Unit,
    onPayCreditCard: (CreditCardEntity, Long) -> Unit,
    onDeleteCreditCard: (CreditCardEntity) -> Unit
) {
    val ctx = LocalContext.current
    var tab by remember { mutableIntStateOf(0) } // 0=People/IOUs, 1=Loans/EMIs, 2=Cards, 3=Advisor
    var showAddIou by remember { mutableStateOf(false) }
    var iouForPayment by remember { mutableStateOf<IouRecordEntity?>(null) }
    var showAddLoan by remember { mutableStateOf(false) }
    var loanForSchedule by remember { mutableStateOf<LoanAccountEntity?>(null) }
    var showAddCard by remember { mutableStateOf(false) }
    var cardForPayment by remember { mutableStateOf<CreditCardEntity?>(null) }

    val activeIous = remember(ious) { ious.filter { !it.isSettled && it.settledMinor < it.amountMinor } }
    val recvTotal = remember(activeIous) { activeIous.filter { it.direction == "RECEIVABLE" }.sumOf { it.amountMinor - it.settledMinor } }
    val payTotal = remember(activeIous) { activeIous.filter { it.direction == "PAYABLE" }.sumOf { it.amountMinor - it.settledMinor } }

    val debtItems = remember(loans, creditCards) {
        buildList {
            loans.filter { !it.isClosed && it.remainingPrincipalMinor > 0L }.forEach { l ->
                val emi = DebtAndAdvisorEngine.computeStandardEmiMinor(l.principalMinor, l.annualRateBps, l.tenureMonths)
                add(DebtAndAdvisorEngine.DebtItem(l.name, l.remainingPrincipalMinor, l.annualRateBps, emi, false))
            }
            creditCards.filter { it.balanceMinor > 0L }.forEach { c ->
                val minDue = maxOf(20_000L, (c.balanceMinor * c.minDuePct) / 100L)
                add(DebtAndAdvisorEngine.DebtItem(c.name, c.balanceMinor, c.aprBps, minDue, true))
            }
        }
    }
    val monthlyEmiTotal = remember(loans) {
        loans.filter { !it.isClosed && it.remainingPrincipalMinor > 0L }
            .sumOf { DebtAndAdvisorEngine.computeStandardEmiMinor(it.principalMinor, it.annualRateBps, it.tenureMonths) }
    }

    val adviceCards = remember(activeIous, debtItems, monthlyIncomeMinor, monthlyEmiTotal, currencyCode, hideBalances) {
        val snapIous = activeIous.map {
            DebtAndAdvisorEngine.IouSnapshotItem(
                personName = it.personName,
                direction = it.direction,
                kind = it.kind,
                pendingMinor = (it.amountMinor - it.settledMinor).coerceAtLeast(0L),
                dueDateIso = it.dueDateIso,
                note = it.note
            )
        }
        DebtAndAdvisorEngine.buildFriendAdvice(snapIous, debtItems, monthlyIncomeMinor, monthlyEmiTotal, currencyCode, hideBalances)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Compact Summary Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Dues & Advisor", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Returns, IOUs, EMIs, cards & friendly guidance",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Top Net Strip
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            KpiMiniCard(
                modifier = Modifier.weight(1f),
                label = "COMING BACK",
                value = MoneyMath.formatMinor(recvTotal, currencyCode, hideBalances),
                subtitle = "${activeIous.count { it.direction == "RECEIVABLE" }} pending"
            )
            KpiMiniCard(
                modifier = Modifier.weight(1f),
                label = "TO RETURN",
                value = MoneyMath.formatMinor(payTotal, currencyCode, hideBalances),
                subtitle = "${activeIous.count { it.direction == "PAYABLE" }} pending"
            )
        }
        Spacer(Modifier.height(10.dp))

        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("People") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("EMIs") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Cards") })
            Tab(selected = tab == 3, onClick = { tab = 3 }, text = { Text("Advisor") })
        }

        when (tab) {
            // TAB 0: FRIENDS, OFFICE RETURNS & PAYABLES
            0 -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Receivables & Payables", style = MaterialTheme.typography.titleMedium)
                        FilledTonalButton(onClick = { showAddIou = true }) { Text("+ Add entry") }
                    }
                }
                if (ious.isEmpty()) {
                    item {
                        Text(
                            "Track money you paid for friends, office reimbursements waiting to return, or amounts you need to pay back on a specific date.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(ious, key = { it.id }) { item ->
                    val pending = (item.amountMinor - item.settledMinor).coerceAtLeast(0L)
                    val isRecv = item.direction == "RECEIVABLE"
                    val days = if (item.dueDateIso.isNotBlank()) DateUtil.daysUntil(item.dueDateIso) else null
                    val statusColor = when {
                        item.isSettled || pending == 0L -> SoftGreen
                        days != null && days < 0L -> MaterialTheme.colorScheme.error
                        days != null && days <= 3L -> CalmAmber
                        isRecv -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.personName, style = MaterialTheme.typography.titleMedium)
                                    val dirLabel = if (isRecv) "Will return to me" else "I need to return"
                                    Text("$dirLabel · ${item.kind}", style = MaterialTheme.typography.labelSmall, color = statusColor)
                                }
                                Text(
                                    MoneyMath.formatMinor(if (item.isSettled) item.amountMinor else pending, currencyCode, hideBalances),
                                    style = MaterialTheme.typography.titleMedium.tnum(),
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor
                                )
                            }
                            if (item.settledMinor > 0L && !item.isSettled) {
                                val frac = (item.settledMinor.toFloat() / item.amountMinor.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                                LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth().height(6.dp))
                                Text(
                                    "Settled ${MoneyMath.formatMinor(item.settledMinor, currencyCode, hideBalances)} of ${MoneyMath.formatMinor(item.amountMinor, currencyCode, hideBalances)}",
                                    style = MaterialTheme.typography.bodySmall.tnum(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (item.dueDateIso.isNotBlank() && !item.isSettled) {
                                val dueTxt = when {
                                    days == null -> "Due ${item.dueDateIso}"
                                    days < 0L -> "Overdue by ${-days}d (${item.dueDateIso})"
                                    days == 0L -> "Expected today (${item.dueDateIso})"
                                    else -> "In ${days}d (${item.dueDateIso})"
                                }
                                Text(dueTxt, style = MaterialTheme.typography.bodySmall, color = statusColor)
                            }
                            if (item.note.isNotBlank()) {
                                Text(item.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (!item.isSettled && pending > 0L) {
                                    OutlinedButton(onClick = { iouForPayment = item }) {
                                        Text(if (isRecv) "Record Return" else "Record Paid")
                                    }
                                    if (isRecv) {
                                        IconButton(onClick = {
                                            val reason = if (item.note.isNotBlank()) " for ${item.note}" else ""
                                            val txt = "Hey ${item.personName}, just a friendly reminder about ${MoneyMath.formatMinor(pending, currencyCode)}$reason whenever convenient. Thanks!"
                                            val share = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, txt)
                                            }
                                            runCatching { ctx.startActivity(Intent.createChooser(share, "Send polite reminder")) }
                                        }) {
                                            Icon(AppIcons.Share, contentDescription = "Share polite reminder")
                                        }
                                    }
                                }
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = { onDeleteIou(item) }) {
                                    Text("Delete", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            // TAB 1: LOANS & EMIs + INTEREST + PREPAYMENT SIMULATOR
            1 -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("Loans & EMIs", style = MaterialTheme.typography.titleMedium)
                            Text("Monthly total: ${MoneyMath.formatMinor(monthlyEmiTotal, currencyCode, hideBalances)}", style = MaterialTheme.typography.bodySmall.tnum(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        FilledTonalButton(onClick = { showAddLoan = true }) { Text("+ Add loan") }
                    }
                }
                items(loans, key = { it.id }) { loan ->
                    val plan = remember(loan) {
                        DebtAndAdvisorEngine.computeEmiPlan(loan.principalMinor, loan.annualRateBps, loan.tenureMonths)
                    }
                    val boosted = remember(loan) {
                        DebtAndAdvisorEngine.computeEmiPlan(loan.remainingPrincipalMinor, loan.annualRateBps, (loan.tenureMonths - loan.paidMonths).coerceAtLeast(1), extraMonthlyMinor = 200_000L)
                    }
                    val progress = (loan.paidMonths.toFloat() / loan.tenureMonths.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text(loan.name, style = MaterialTheme.typography.titleMedium)
                                    Text("${loan.lender.ifBlank { "Loan" }} · ${DebtAndAdvisorEngine.formatRateBps(loan.annualRateBps)} p.a. · Due day ${loan.dueDayOfMonth}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(MoneyMath.formatMinor(plan.monthlyEmiMinor, currencyCode, hideBalances), style = MaterialTheme.typography.titleMedium.tnum(), color = MaterialTheme.colorScheme.primary)
                            }
                            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(7.dp), color = SoftGreen)
                            Text(
                                "Left: ${MoneyMath.formatMinor(loan.remainingPrincipalMinor, currencyCode, hideBalances)} · ${loan.paidMonths}/${loan.tenureMonths} EMIs · Total int: ${MoneyMath.formatMinor(plan.totalInterestMinor, currencyCode, hideBalances)}",
                                style = MaterialTheme.typography.bodySmall.tnum()
                            )
                            if (boosted.interestSavedMinor > 0L && !loan.isClosed) {
                                Text(
                                    "Tip: +${MoneyMath.formatMinor(200_000L, currencyCode)}/mo saves ${MoneyMath.formatMinor(boosted.interestSavedMinor, currencyCode, hideBalances)} & closes ${boosted.monthsSaved} mo early!",
                                    style = MaterialTheme.typography.labelSmall.tnum(),
                                    color = SoftGreen
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!loan.isClosed) {
                                    OutlinedButton(onClick = { onPayLoanInstallment(loan, 0L) }) { Text("Log EMI Paid") }
                                }
                                TextButton(onClick = { loanForSchedule = loan }) { Text("Schedule / Calc") }
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = { onDeleteLoan(loan) }) { Text("Del", color = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                }
            }

            // TAB 2: CREDIT CARDS & MINIMUM-DUE TRAP
            2 -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Credit Cards & APR", style = MaterialTheme.typography.titleMedium)
                        FilledTonalButton(onClick = { showAddCard = true }) { Text("+ Add card") }
                    }
                }
                items(creditCards, key = { it.id }) { card ->
                    val a = remember(card) {
                        DebtAndAdvisorEngine.analyzeCreditCard(card.creditLimitMinor, card.balanceMinor, card.aprBps, card.minDuePct)
                    }
                    val utilCol = when {
                        a.utilizationPct >= 50 -> MaterialTheme.colorScheme.error
                        a.utilizationPct >= 30 -> CalmAmber
                        else -> SoftGreen
                    }
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text(card.name, style = MaterialTheme.typography.titleMedium)
                                    Text("APR ${DebtAndAdvisorEngine.formatRateBps(card.aprBps)} p.a. · Bill day ${card.billingCycleDay} · Due day ${card.dueDayOfMonth}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("${a.utilizationPct}% used", style = MaterialTheme.typography.labelMedium.tnum(), color = utilCol)
                            }
                            LinearProgressIndicator(
                                progress = { (a.utilizationPct / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(8.dp),
                                color = utilCol
                            )
                            Text(
                                "Balance ${MoneyMath.formatMinor(card.balanceMinor, currencyCode, hideBalances)} of ${MoneyMath.formatMinor(card.creditLimitMinor, currencyCode, hideBalances)}",
                                style = MaterialTheme.typography.bodySmall.tnum()
                            )
                            if (card.balanceMinor > 0L) {
                                Text(
                                    "Monthly interest if unpaid: ${MoneyMath.formatMinor(a.monthlyInterestMinor, currencyCode, hideBalances)} · Min due: ${MoneyMath.formatMinor(a.minDueMinor, currencyCode, hideBalances)}",
                                    style = MaterialTheme.typography.bodySmall.tnum(),
                                    color = CalmAmber
                                )
                                Text(
                                    "Min-due trap: ${if (a.minDueCapped) "120+" else "${a.minDueMonthsToClear}"} months & ${MoneyMath.formatMinor(a.minDueTotalInterestMinor, currencyCode, hideBalances)} interest vs ${a.plannedMonthsToClear} mo paying 2× min due!",
                                    style = MaterialTheme.typography.labelSmall.tnum(),
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (card.balanceMinor > 0L) {
                                    OutlinedButton(onClick = { cardForPayment = card }) { Text("Log Payment") }
                                }
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = { onDeleteCreditCard(card) }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                }
            }

            // TAB 3: FRIEND-STYLE ADVISOR
            3 -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(AppIcons.Sparkle, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(
                                "Honest, judgment-free advice computed 100% locally on your phone from your dues, EMIs, and cards.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
                items(adviceCards, key = { it.id }) { card ->
                    val accent = when (card.tone) {
                        "ALERT" -> CalmAmber
                        "WIN" -> SoftGreen
                        else -> MaterialTheme.colorScheme.primary
                    }
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(card.title, style = MaterialTheme.typography.titleMedium, color = accent)
                            Text(card.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                            card.shareReminderText?.let { msg ->
                                OutlinedButton(onClick = {
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, msg)
                                    }
                                    runCatching { ctx.startActivity(Intent.createChooser(share, "Send polite reminder")) }
                                }) {
                                    Icon(AppIcons.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Send polite reminder")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // ---- Add IOU Dialog ----
    if (showAddIou) {
        var person by remember { mutableStateOf("") }
        var amtTxt by remember { mutableStateOf("") }
        var dir by remember { mutableStateOf("RECEIVABLE") }
        var kind by remember { mutableStateOf("FRIEND") }
        var dueTxt by remember { mutableStateOf(DateUtil.parseIso(DateUtil.todayIso()).plusDays(7).toString()) }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddIou = false },
            title = { Text("Add Receivable / Payable") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = dir == "RECEIVABLE", onClick = { dir = "RECEIVABLE" }, label = { Text("Will return to me") })
                        FilterChip(selected = dir == "PAYABLE", onClick = { dir = "PAYABLE" }, label = { Text("I owe") })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("FRIEND", "OFFICE", "SPLIT", "LENT").forEach { k ->
                            FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(k) })
                        }
                    }
                    OutlinedTextField(value = person, onValueChange = { person = it }, label = { Text("Person / Office") }, singleLine = true)
                    OutlinedTextField(value = amtTxt, onValueChange = { amtTxt = it }, label = { Text("Amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = dueTxt, onValueChange = { dueTxt = it }, label = { Text("Expected return date (YYYY-MM-DD)") }, singleLine = true)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Reason / receipt note") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val m = MoneyMath.parseToMinor(amtTxt) ?: 0L
                    if (person.isNotBlank() && m > 0L) {
                        onSaveIou(
                            IouRecordEntity(
                                personName = person.trim(), direction = dir, kind = kind,
                                amountMinor = m, dateIso = DateUtil.todayIso(),
                                dueDateIso = if (dueTxt.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) dueTxt else "",
                                note = note.trim()
                            )
                        )
                        showAddIou = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddIou = false }) { Text("Cancel") } }
        )
    }

    // ---- Record Partial / Full IOU Payment ----
    iouForPayment?.let { item ->
        val pending = (item.amountMinor - item.settledMinor).coerceAtLeast(0L)
        var payTxt by remember { mutableStateOf((pending / 100L).toString()) }
        AlertDialog(
            onDismissRequest = { iouForPayment = null },
            title = { Text("${if (item.direction == "RECEIVABLE") "Return from" else "Pay"} ${item.personName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Pending: ${MoneyMath.formatMinor(pending, currencyCode)}", style = MaterialTheme.typography.bodySmall.tnum())
                    OutlinedTextField(value = payTxt, onValueChange = { payTxt = it }, label = { Text("Amount received / paid") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val m = MoneyMath.parseToMinor(payTxt) ?: 0L
                    if (m > 0L) {
                        onRecordIouPayment(item, m)
                        iouForPayment = null
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { iouForPayment = null }) { Text("Cancel") } }
        )
    }

    // ---- Add Loan / EMI Dialog ----
    if (showAddLoan) {
        var name by remember { mutableStateOf("") }
        var lender by remember { mutableStateOf("") }
        var princTxt by remember { mutableStateOf("") }
        var rateTxt by remember { mutableStateOf("10.5") }
        var tenureTxt by remember { mutableStateOf("24") }
        val liveEmi = DebtAndAdvisorEngine.computeStandardEmiMinor(
            MoneyMath.parseToMinor(princTxt) ?: 0L,
            DebtAndAdvisorEngine.parseRateToBps(rateTxt),
            tenureTxt.toIntOrNull() ?: 0
        )
        AlertDialog(
            onDismissRequest = { showAddLoan = false },
            title = { Text("Add Loan / EMI") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Loan name (e.g. Bike, Phone EMI)") }, singleLine = true)
                    OutlinedTextField(value = lender, onValueChange = { lender = it }, label = { Text("Bank / Lender") }, singleLine = true)
                    OutlinedTextField(value = princTxt, onValueChange = { princTxt = it }, label = { Text("Principal amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = rateTxt, onValueChange = { rateTxt = it }, label = { Text("Rate % p.a.") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = tenureTxt, onValueChange = { tenureTxt = it.filter(Char::isDigit) }, label = { Text("Months") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    if (liveEmi > 0L) {
                        Text("Calculated EMI: ${MoneyMath.formatMinor(liveEmi, currencyCode)}/mo", style = MaterialTheme.typography.labelMedium.tnum(), color = SoftGreen)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val p = MoneyMath.parseToMinor(princTxt) ?: 0L
                    val t = tenureTxt.toIntOrNull() ?: 0
                    if (name.isNotBlank() && p > 0L && t > 0) {
                        onSaveLoan(
                            LoanAccountEntity(
                                name = name.trim(), lender = lender.trim(),
                                principalMinor = p, remainingPrincipalMinor = p,
                                annualRateBps = DebtAndAdvisorEngine.parseRateToBps(rateTxt),
                                tenureMonths = t, startDateIso = DateUtil.todayIso()
                            )
                        )
                        showAddLoan = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddLoan = false }) { Text("Cancel") } }
        )
    }

    // ---- Loan Amortization & Prepayment What-If Dialog ----
    loanForSchedule?.let { loan ->
        var extraTxt by remember { mutableStateOf("2000") }
        val extraMinor = MoneyMath.parseToMinor(extraTxt) ?: 0L
        val plan = remember(loan, extraMinor) {
            DebtAndAdvisorEngine.computeEmiPlan(
                loan.remainingPrincipalMinor, loan.annualRateBps,
                (loan.tenureMonths - loan.paidMonths).coerceAtLeast(1),
                extraMonthlyMinor = extraMinor
            )
        }
        AlertDialog(
            onDismissRequest = { loanForSchedule = null },
            title = { Text("${loan.name} · Calculator") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = extraTxt, onValueChange = { extraTxt = it }, label = { Text("What-if extra payment / month") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    Text("Interest saved: ${MoneyMath.formatMinor(plan.interestSavedMinor, currencyCode)}", style = MaterialTheme.typography.labelMedium.tnum(), color = SoftGreen)
                    Text("Closes ${plan.monthsSaved} month(s) early (${plan.monthsToClose} left)", style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    Text("Next installments (Principal vs Interest):", style = MaterialTheme.typography.labelSmall)
                    plan.schedule.take(5).forEach { row ->
                        Text(
                            "M${row.monthNumber}: Prin ${MoneyMath.formatMinor(row.principalMinor, currencyCode)} · Int ${MoneyMath.formatMinor(row.interestMinor, currencyCode)}",
                            style = MaterialTheme.typography.bodySmall.tnum()
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { loanForSchedule = null }) { Text("Close") } }
        )
    }

    // ---- Add Credit Card Dialog ----
    if (showAddCard) {
        var name by remember { mutableStateOf("") }
        var limitTxt by remember { mutableStateOf("100000") }
        var balTxt by remember { mutableStateOf("0") }
        var aprTxt by remember { mutableStateOf("36") }
        AlertDialog(
            onDismissRequest = { showAddCard = false },
            title = { Text("Add Credit Card") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Card name (e.g. HDFC Millennia)") }, singleLine = true)
                    OutlinedTextField(value = limitTxt, onValueChange = { limitTxt = it }, label = { Text("Credit limit") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = balTxt, onValueChange = { balTxt = it }, label = { Text("Current statement balance") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = aprTxt, onValueChange = { aprTxt = it }, label = { Text("Annual APR % (usually 36-42)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val lim = MoneyMath.parseToMinor(limitTxt) ?: 0L
                    val bal = MoneyMath.parseToMinor(balTxt) ?: 0L
                    if (name.isNotBlank() && lim > 0L) {
                        onSaveCreditCard(
                            CreditCardEntity(
                                name = name.trim(), creditLimitMinor = lim,
                                balanceMinor = bal, aprBps = DebtAndAdvisorEngine.parseRateToBps(aprTxt)
                            )
                        )
                        showAddCard = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddCard = false }) { Text("Cancel") } }
        )
    }

    // ---- Pay Credit Card Dialog ----
    cardForPayment?.let { card ->
        var payTxt by remember { mutableStateOf((card.balanceMinor / 100L).toString()) }
        AlertDialog(
            onDismissRequest = { cardForPayment = null },
            title = { Text("Pay ${card.name}") },
            text = {
                OutlinedTextField(value = payTxt, onValueChange = { payTxt = it }, label = { Text("Payment amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    val m = MoneyMath.parseToMinor(payTxt) ?: 0L
                    if (m > 0L) {
                        onPayCreditCard(card, m)
                        cardForPayment = null
                    }
                }) { Text("Record Payment") }
            },
            dismissButton = { TextButton(onClick = { cardForPayment = null }) { Text("Cancel") } }
        )
    }
}
