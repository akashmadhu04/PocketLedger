package com.pocketledger.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pocketledger.app.core.AccountingEngine
import com.pocketledger.app.core.DateUtil
import com.pocketledger.app.core.MoneyMath
import com.pocketledger.app.data.local.*
import com.pocketledger.app.ui.theme.AppIcons
import com.pocketledger.app.ui.theme.CalmAmber
import com.pocketledger.app.ui.theme.SoftGreen
import com.pocketledger.app.ui.theme.tnum
import com.pocketledger.app.ui.viewmodel.CategoryStat

@Composable
fun BudgetsScreen(
    monthIso: String,
    categoryStats: List<CategoryStat>,
    recurringRules: List<RecurringRuleEntity>,
    goals: List<GoalEntity>,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    currencyCode: String,
    hideBalances: Boolean,
    onSaveBudget: (Long, Long, String) -> Unit,
    onCoverOverspending: (Long, Long, Long) -> Unit,
    onSaveRecurring: (RecurringRuleEntity) -> Unit,
    onPostRecurringNow: (RecurringRuleEntity) -> Unit,
    onDeleteRecurring: (RecurringRuleEntity) -> Unit,
    onSaveGoal: (GoalEntity) -> Unit,
    onContributeGoal: (GoalEntity, Long) -> Unit
) {
    var tabIdx by remember { mutableIntStateOf(0) }
    var editEnv by remember { mutableStateOf<CategoryStat?>(null) }
    var coverTarget by remember { mutableStateOf<CategoryStat?>(null) }
    var showNewGoal by remember { mutableStateOf(false) }
    var showNewRule by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tabIdx) {
            Tab(selected = tabIdx == 0, onClick = { tabIdx = 0 }, text = { Text("Envelopes") })
            Tab(selected = tabIdx == 1, onClick = { tabIdx = 1 }, text = { Text("Recurring") })
            Tab(selected = tabIdx == 2, onClick = { tabIdx = 2 }, text = { Text("Goals") })
        }

        when (tabIdx) {
            0 -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(
                        "Zero-Based Envelopes · ${DateUtil.monthDisplay(monthIso)}",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(categoryStats, key = { it.category.id }) { st ->
                    val ratio = if (st.budgetMinor > 0) (st.spentMinor.toFloat() / st.budgetMinor.toFloat()).coerceIn(0f, 1f) else 0f
                    val pct = if (st.budgetMinor > 0) MoneyMath.percentInt(st.spentMinor, st.budgetMinor) else 0
                    val isOver = st.budgetMinor > 0 && st.spentMinor > st.budgetMinor
                    val isWarn = !isOver && pct >= 80
                    val barCol = when {
                        isOver -> MaterialTheme.colorScheme.error
                        isWarn -> CalmAmber
                        else -> MaterialTheme.colorScheme.primary
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(st.category.name, style = MaterialTheme.typography.titleMedium)
                                    Text(st.bucket, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = { editEnv = st }) {
                                    Text(if (st.budgetMinor > 0) "Edit" else "Set cap")
                                }
                            }
                            if (st.budgetMinor > 0) {
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier.fillMaxWidth().height(8.dp),
                                    color = barCol,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "${MoneyMath.formatMinor(st.spentMinor, currencyCode, hideBalances)} / ${MoneyMath.formatMinor(st.budgetMinor, currencyCode, hideBalances)}",
                                        style = MaterialTheme.typography.bodySmall.tnum()
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            if (isOver) AppIcons.WarningAmber else AppIcons.CheckCircle,
                                            contentDescription = null, tint = barCol, modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            AccountingEngine.budgetStatusCopy(st.spentMinor, st.budgetMinor, currencyCode, hideBalances),
                                            style = MaterialTheme.typography.labelSmall.tnum(),
                                            color = barCol
                                        )
                                    }
                                }
                                if (isOver) {
                                    OutlinedButton(onClick = { coverTarget = st }) {
                                        Text("Cover overspending from another envelope")
                                    }
                                }
                            } else {
                                Text(
                                    "Spent ${MoneyMath.formatMinor(st.spentMinor, currencyCode, hideBalances)} · No envelope cap set",
                                    style = MaterialTheme.typography.bodySmall.tnum(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            1 -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Bills & Subscriptions", style = MaterialTheme.typography.titleMedium)
                        FilledTonalButton(onClick = { showNewRule = true }) { Text("+ Add rule") }
                    }
                }
                items(recurringRules, key = { it.id }) { rule ->
                    val annual = AccountingEngine.annualizedCostMinor(rule.amountMinor, rule.frequency)
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(rule.title, style = MaterialTheme.typography.titleMedium)
                                Text(MoneyMath.formatMinor(rule.amountMinor, currencyCode, hideBalances), style = MaterialTheme.typography.titleMedium.tnum())
                            }
                            Text(
                                "${rule.frequency} · Day ${rule.dayOfMonth} (next ${rule.nextDueDateIso}) · ${if (rule.autoPost) "Auto-post" else "Confirm-to-post"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Annualized cost: ${MoneyMath.formatMinor(annual, currencyCode, hideBalances)}/yr",
                                style = MaterialTheme.typography.labelSmall.tnum(),
                                color = CalmAmber
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { onPostRecurringNow(rule) }) { Text("Post now") }
                                TextButton(onClick = { onDeleteRecurring(rule) }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                }
                if (recurringRules.isEmpty()) {
                    item { Text("No recurring bills or subscriptions yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }

            2 -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Savings & Debt Payoff", style = MaterialTheme.typography.titleMedium)
                        FilledTonalButton(onClick = { showNewGoal = true }) { Text("+ New goal") }
                    }
                }
                items(goals, key = { it.id }) { g ->
                    val ratio = if (g.targetMinor > 0) (g.currentMinor.toFloat() / g.targetMinor.toFloat()).coerceIn(0f, 1f) else 0f
                    val pct = MoneyMath.percentInt(g.currentMinor, g.targetMinor)
                    val rem = (g.targetMinor - g.currentMinor).coerceAtLeast(0L)
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(g.name, style = MaterialTheme.typography.titleMedium)
                                Text(if (g.type == "DEBT_EMI") "DEBT" else "SAVINGS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier.fillMaxWidth().height(8.dp),
                                color = SoftGreen,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            Text(
                                "${MoneyMath.formatMinor(g.currentMinor, currencyCode, hideBalances)} of ${MoneyMath.formatMinor(g.targetMinor, currencyCode, hideBalances)} ($pct%) · ${MoneyMath.formatMinor(rem, currencyCode, hideBalances)} to go",
                                style = MaterialTheme.typography.bodySmall.tnum()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { onContributeGoal(g, 100_000L) }) { Text("+ ${MoneyMath.formatMinor(100_000L, currencyCode)}") }
                                OutlinedButton(onClick = { onContributeGoal(g, 500_000L) }) { Text("+ ${MoneyMath.formatMinor(500_000L, currencyCode)}") }
                            }
                        }
                    }
                }
            }
        }
    }

    editEnv?.let { st ->
        var amtTxt by remember { mutableStateOf(if (st.budgetMinor > 0) (st.budgetMinor / 100L).toString() else "") }
        var bucket by remember { mutableStateOf(st.bucket) }
        AlertDialog(
            onDismissRequest = { editEnv = null },
            title = { Text("Budget: ${st.category.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amtTxt, onValueChange = { amtTxt = it },
                        label = { Text("Monthly envelope cap") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("NEEDS", "WANTS", "SINKING").forEach { b ->
                            FilterChip(selected = bucket == b, onClick = { bucket = b }, label = { Text(b) })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val m = MoneyMath.parseToMinor(amtTxt) ?: 0L
                    onSaveBudget(st.category.id, m, bucket)
                    editEnv = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editEnv = null }) { Text("Cancel") } }
        )
    }

    coverTarget?.let { target ->
        val deficit = (target.spentMinor - target.budgetMinor).coerceAtLeast(0L)
        val donors = categoryStats.filter { it.category.id != target.category.id && (it.budgetMinor - it.spentMinor) > 0L }
        AlertDialog(
            onDismissRequest = { coverTarget = null },
            title = { Text("Cover ${target.category.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Move ${MoneyMath.formatMinor(deficit, currencyCode)} calmly from another envelope with room to spare:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (donors.isEmpty()) {
                        Text("No envelopes currently have surplus balance.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        donors.forEach { d ->
                            val avail = d.budgetMinor - d.spentMinor
                            val moveAmt = minOf(avail, deficit)
                            OutlinedButton(
                                onClick = {
                                    onCoverOverspending(d.category.id, target.category.id, moveAmt)
                                    coverTarget = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Move ${MoneyMath.formatMinor(moveAmt, currencyCode)} from ${d.category.name}")
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { coverTarget = null }) { Text("Close") } }
        )
    }

    if (showNewGoal) {
        var name by remember { mutableStateOf("") }
        var targetTxt by remember { mutableStateOf("50000") }
        var type by remember { mutableStateOf("SAVINGS") }
        AlertDialog(
            onDismissRequest = { showNewGoal = false },
            title = { Text("New Goal / Debt") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(value = targetTxt, onValueChange = { targetTxt = it }, label = { Text("Target amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = type == "SAVINGS", onClick = { type = "SAVINGS" }, label = { Text("Savings") })
                        FilterChip(selected = type == "DEBT_EMI", onClick = { type = "DEBT_EMI" }, label = { Text("Debt / EMI") })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val tm = MoneyMath.parseToMinor(targetTxt) ?: 0L
                    if (name.isNotBlank() && tm > 0L) {
                        onSaveGoal(GoalEntity(name = name.trim(), type = type, targetMinor = tm, monthlyTargetMinor = tm / 10L))
                        showNewGoal = false
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewGoal = false }) { Text("Cancel") } }
        )
    }

    if (showNewRule) {
        var title by remember { mutableStateOf("") }
        var amtTxt by remember { mutableStateOf("") }
        var dayTxt by remember { mutableStateOf("28") }
        var autoPost by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showNewRule = false },
            title = { Text("New Recurring Bill / Sub") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title (e.g. Broadband)") }, singleLine = true)
                    OutlinedTextField(value = amtTxt, onValueChange = { amtTxt = it }, label = { Text("Amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = dayTxt, onValueChange = { dayTxt = it.filter(Char::isDigit) }, label = { Text("Day of month (1-31, clamped)") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Auto-post on due date", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = autoPost, onCheckedChange = { autoPost = it })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val am = MoneyMath.parseToMinor(amtTxt) ?: 0L
                    val dm = (dayTxt.toIntOrNull() ?: 1).coerceIn(1, 31)
                    if (title.isNotBlank() && am > 0L) {
                        val ym = monthIso.split("-")
                        val next = DateUtil.clampDayOfMonth(ym[0].toInt(), ym[1].toInt(), dm).toString()
                        val defAcct = accounts.firstOrNull()?.id ?: 1L
                        val defCat = categories.firstOrNull { it.groupType == CategoryGroups.FIXED_BILL }?.id ?: 2L
                        onSaveRecurring(
                            RecurringRuleEntity(
                                title = title.trim(), accountId = defAcct, categoryId = defCat,
                                amountMinor = am, frequency = "MONTHLY", dayOfMonth = dm,
                                nextDueDateIso = next, autoPost = autoPost
                            )
                        )
                        showNewRule = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showNewRule = false }) { Text("Cancel") } }
        )
    }
}
