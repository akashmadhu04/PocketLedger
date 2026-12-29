package com.pocketledger.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pocketledger.app.core.DateUtil
import com.pocketledger.app.core.MoneyMath
import com.pocketledger.app.data.local.CategoryEntity
import com.pocketledger.app.data.local.TransactionEntity
import com.pocketledger.app.data.local.TxTypes
import com.pocketledger.app.ui.theme.AppIcons
import com.pocketledger.app.ui.theme.CalmAmber
import com.pocketledger.app.ui.theme.SoftGreen
import com.pocketledger.app.ui.theme.tnum
import com.pocketledger.app.ui.viewmodel.DashboardSnapshot

@Composable
fun HomeScreen(
    snapshot: DashboardSnapshot,
    recentTxs: List<TransactionEntity>,
    categories: List<CategoryEntity>,
    currencyCode: String,
    hideBalances: Boolean,
    pendingCount: Int,
    onToggleHide: () -> Unit,
    onShiftMonth: (Long) -> Unit,
    onOpenQuickAdd: () -> Unit,
    onOpenInbox: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLedger: () -> Unit,
    onLoadSample: () -> Unit
) {
    val catMap = categories.associateBy { it.id }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + Month switcher + Privacy eye + Settings
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("PocketLedger", style = MaterialTheme.typography.headlineSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onShiftMonth(-1) }, modifier = Modifier.size(32.dp)) {
                            Icon(AppIcons.ChevronLeft, contentDescription = "Previous month")
                        }
                        Text(DateUtil.monthDisplay(snapshot.monthIso), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        IconButton(onClick = { onShiftMonth(1) }, modifier = Modifier.size(32.dp)) {
                            Icon(AppIcons.ChevronRight, contentDescription = "Next month")
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleHide) {
                        Icon(
                            if (hideBalances) AppIcons.VisibilityOff else AppIcons.Visibility,
                            contentDescription = "Hide balances"
                        )
                    }
                    BadgedBox(
                        badge = {
                            if (pendingCount > 0) Badge { Text(pendingCount.toString()) }
                        }
                    ) {
                        IconButton(onClick = onOpenInbox) {
                            Icon(AppIcons.Inbox, contentDescription = "Pending review inbox")
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(AppIcons.Settings, contentDescription = "Settings")
                    }
                }
            }
        }

        // Pending Review Banner (SMS / Confirm-to-Post bills)
        if (pendingCount > 0) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenInbox() }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(AppIcons.Inbox, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "$pendingCount item(s) waiting for review",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Text("Review ›", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Empty / First-Run guided state
        if (recentTxs.isEmpty() && snapshot.incomeMinor == 0L && snapshot.totalSpentMinor == 0L) {
            item {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(AppIcons.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                        Text("Welcome to calm, offline money tracking", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Everything stays strictly on your device in SQLite — zero logins, zero ads, zero internet permission.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onOpenQuickAdd) { Text("Log first expense") }
                            OutlinedButton(onClick = onLoadSample) { Text("Load sample month") }
                        }
                    }
                }
            }
        }

        // KPI #1: Safe-to-Spend Hero Card (neutral anti-shame framing)
        item {
            val sts = snapshot.safeToSpend
            val cardColor = if (sts.isDeficit) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface
            val valColor = if (sts.isDeficit) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.primary
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = cardColor)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        "SAFE TO SPEND TODAY",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        MoneyMath.formatMinor(sts.dailySafeToSpendMinor, currencyCode, hideBalances),
                        style = MaterialTheme.typography.headlineLarge.tnum(),
                        color = valColor
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (sts.isDeficit)
                            "${MoneyMath.formatMinor(-sts.totalRemainingMinor, currencyCode, hideBalances)} over monthly plan · adjust in Budgets"
                        else
                            "${MoneyMath.formatMinor(sts.totalRemainingMinor, currencyCode, hideBalances)} left for ${sts.daysLeft} day${if (sts.daysLeft == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall.tnum(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (snapshot.pendingReimbursableMinor > 0L) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Excluded pending return: ${MoneyMath.formatMinor(snapshot.pendingReimbursableMinor, currencyCode, hideBalances)}",
                            style = MaterialTheme.typography.labelSmall.tnum(),
                            color = CalmAmber
                        )
                    }
                }
            }
        }

        // KPIs #2, #3, #4 (Total Spent, Upcoming Bills, Top Watch Category)
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiMiniCard(
                    modifier = Modifier.weight(1f),
                    label = "SPENT THIS MONTH",
                    value = MoneyMath.formatMinor(snapshot.totalSpentMinor, currencyCode, hideBalances),
                    subtitle = "Income ${MoneyMath.formatMinor(snapshot.incomeMinor, currencyCode, hideBalances)}"
                )
                KpiMiniCard(
                    modifier = Modifier.weight(1f),
                    label = "UPCOMING BILLS",
                    value = "${snapshot.billsPaidCount} of ${snapshot.billsTotalCount}",
                    subtitle = if (snapshot.billsTotalCount == 0) "No recurring bills" else "bills paid this month"
                )
            }
        }
        item {
            val watch = snapshot.topWatchCategory
            val pct = if (watch != null && watch.budgetMinor > 0) MoneyMath.percentInt(watch.spentMinor, watch.budgetMinor) else 0
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("TOP WATCH CATEGORY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            watch?.category?.name ?: "No spending logged yet",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (watch != null) {
                            Text(
                                "${MoneyMath.formatMinor(watch.spentMinor, currencyCode, hideBalances)}" +
                                    if (watch.budgetMinor > 0) " of ${MoneyMath.formatMinor(watch.budgetMinor, currencyCode, hideBalances)} ($pct%)" else " spent",
                                style = MaterialTheme.typography.bodySmall.tnum(),
                                color = if (pct >= 100) MaterialTheme.colorScheme.error else if (pct >= 80) CalmAmber else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (watch != null && watch.budgetMinor > 0) {
                        Icon(
                            if (pct >= 100) AppIcons.WarningAmber else if (pct >= 80) AppIcons.TrendingUp else AppIcons.CheckCircle,
                            contentDescription = null,
                            tint = if (pct >= 100) MaterialTheme.colorScheme.error else if (pct >= 80) CalmAmber else SoftGreen
                        )
                    }
                }
            }
        }

        // Accounts strip
        item {
            Text("ACCOUNTS & WALLETS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(snapshot.accountBalances) { ab ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.width(156.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(ab.account.name, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            Text(ab.account.type.replace("_", " "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                MoneyMath.formatMinor(ab.balanceMinor, currencyCode, hideBalances),
                                style = MaterialTheme.typography.titleMedium.tnum(),
                                color = if (ab.balanceMinor < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Recent Activity
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("RECENT ACTIVITY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = onOpenLedger) { Text("View all") }
            }
        }
        items(recentTxs.take(5), key = { it.id }) { tx ->
            TransactionRowCard(
                tx = tx,
                categoryName = catMap[tx.categoryId]?.name ?: if (tx.isSplit) "Split" else if (tx.type == TxTypes.TRANSFER) "Transfer" else "Uncategorized",
                currencyCode = currencyCode,
                hideBalances = hideBalances,
                onClick = onOpenLedger
            )
        }
    }
}

@Composable
fun KpiMiniCard(modifier: Modifier = Modifier, label: String, value: String, subtitle: String) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleMedium.tnum(), fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall.tnum(), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
fun TransactionRowCard(
    tx: TransactionEntity,
    categoryName: String,
    currencyCode: String,
    hideBalances: Boolean,
    onClick: () -> Unit,
    trailingAction: @Composable (() -> Unit)? = null
) {
    val amtColor = when (tx.type) {
        TxTypes.INCOME -> SoftGreen
        TxTypes.TRANSFER -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurface
    }
    val prefix = when (tx.type) {
        TxTypes.INCOME -> "+"
        TxTypes.TRANSFER -> "⇄ "
        else -> "−"
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    when (tx.type) {
                        TxTypes.INCOME -> AppIcons.ArrowDownward
                        TxTypes.TRANSFER -> AppIcons.SwapHoriz
                        else -> if (tx.isSplit) AppIcons.CallSplit else AppIcons.Receipt
                    },
                    contentDescription = null,
                    tint = amtColor,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(tx.payee.ifBlank { categoryName }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                val sub = buildString {
                    append(categoryName)
                    append(" · ")
                    append(DateUtil.shortDateDisplay(tx.dateIso))
                    if (tx.isReimbursable && tx.reimbursedAmountMinor < tx.amountMinor) append(" · Reimb.")
                    if (tx.odometerKm != null) append(" · ${tx.odometerKm} km")
                }
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "$prefix${MoneyMath.formatMinor(tx.amountMinor, currencyCode, hideBalances)}",
                    style = MaterialTheme.typography.bodyMedium.tnum(),
                    fontWeight = FontWeight.Bold,
                    color = amtColor
                )
                trailingAction?.invoke()
            }
        }
    }
}
