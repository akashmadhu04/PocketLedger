package com.pocketledger.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pocketledger.app.core.DateUtil
import com.pocketledger.app.core.MoneyMath
import com.pocketledger.app.data.local.*
import com.pocketledger.app.ui.theme.AppIcons
import com.pocketledger.app.ui.theme.tnum

@Composable
fun LedgerScreen(
    monthIso: String,
    transactions: List<TransactionWithDetails>,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    currencyCode: String,
    hideBalances: Boolean,
    onShiftMonth: (Long) -> Unit,
    onDeleteWithUndo: (Long) -> Unit,
    onMarkReimbursed: (Long) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filterChip by remember { mutableStateOf("All") }
    var selectedTx by remember { mutableStateOf<TransactionWithDetails?>(null) }
    var pendingDeleteId by remember { mutableStateOf<Long?>(null) }

    val catMap = remember(categories) { categories.associateBy { it.id } }
    val acctMap = remember(accounts) { accounts.associateBy { it.id } }

    val filtered = remember(transactions, query, filterChip, catMap, acctMap) {
        transactions.filter { twd ->
            val t = twd.transaction
            val chipOk = when (filterChip) {
                "Expense" -> t.type == TxTypes.EXPENSE
                "Income" -> t.type == TxTypes.INCOME
                "Transfer" -> t.type == TxTypes.TRANSFER
                "Reimbursable" -> t.isReimbursable && t.reimbursedAmountMinor < t.amountMinor
                "Split" -> t.isSplit
                else -> true
            }
            val q = query.trim().lowercase()
            val qOk = q.isEmpty() || listOf(
                t.payee, t.note, t.paymentMode,
                catMap[t.categoryId]?.name.orEmpty(),
                acctMap[t.accountId]?.name.orEmpty()
            ).any { it.lowercase().contains(q) }
            chipOk && qOk
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Ledger", style = MaterialTheme.typography.headlineSmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onShiftMonth(-1) }) { Icon(AppIcons.ChevronLeft, contentDescription = "Previous month") }
                Text(DateUtil.monthDisplay(monthIso).take(3) + " " + monthIso.take(4), style = MaterialTheme.typography.labelMedium)
                IconButton(onClick = { onShiftMonth(1) }) { Icon(AppIcons.ChevronRight, contentDescription = "Next month") }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            leadingIcon = { Icon(AppIcons.Search, contentDescription = null) },
            placeholder = { Text("Search payee, category, account, note...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )
        Spacer(Modifier.height(8.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("All", "Expense", "Income", "Transfer", "Reimbursable", "Split")) { label ->
                FilterChip(selected = filterChip == label, onClick = { filterChip = label }, label = { Text(label) })
            }
        }
        Spacer(Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No matching transactions for this filter.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.transaction.id }) { twd ->
                    val t = twd.transaction
                    val catName = when {
                        t.isSplit -> "Split (${twd.splits.size})"
                        t.type == TxTypes.TRANSFER -> "Transfer → ${acctMap[t.toAccountId]?.name ?: "Account"}"
                        else -> catMap[t.categoryId]?.name ?: "Uncategorized"
                    }
                    TransactionRowCard(
                        tx = t,
                        categoryName = catName,
                        currencyCode = currencyCode,
                        hideBalances = hideBalances,
                        onClick = { selectedTx = twd }
                    )
                }
            }
        }
    }

    // Detail dialog with intentional friction on delete & 1-tap Mark Reimbursed
    selectedTx?.let { twd ->
        val t = twd.transaction
        AlertDialog(
            onDismissRequest = { selectedTx = null },
            title = { Text(t.payee.ifBlank { "Transaction Details" }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        MoneyMath.formatMinor(t.amountMinor, currencyCode, hideBalances),
                        style = MaterialTheme.typography.headlineSmall.tnum()
                    )
                    Text("Date: ${t.dateIso} · Account: ${acctMap[t.accountId]?.name ?: "—"}")
                    if (t.note.isNotBlank()) Text("Note: ${t.note}")
                    if (t.odometerKm != null) Text("Odometer: ${t.odometerKm} km")
                    if (t.receiptPath != null) Text("Receipt photo attached locally ✓")
                    if (t.isSplit && twd.splits.isNotEmpty()) {
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        Text("Split Breakdown", style = MaterialTheme.typography.labelMedium)
                        twd.splits.forEach { sp ->
                            Text(
                                "• ${catMap[sp.categoryId]?.name ?: "Category"}: ${MoneyMath.formatMinor(sp.amountMinor, currencyCode, hideBalances)}",
                                style = MaterialTheme.typography.bodySmall.tnum()
                            )
                        }
                    }
                    if (t.isReimbursable && t.reimbursedAmountMinor < t.amountMinor) {
                        TextButton(onClick = {
                            onMarkReimbursed(t.id)
                            selectedTx = null
                        }) {
                            Icon(AppIcons.CheckCircle, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Mark as Reimbursed")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedTx = null }) { Text("Close") }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingDeleteId = t.id
                    selectedTx = null
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }

    // Calm loss-aversion delete confirmation (still soft-deleted with Undo Snackbar)
    pendingDeleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text("Remove this record?") },
            text = { Text("Removing it recalculates monthly totals and Safe-to-Spend. You can still tap Undo right after.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteWithUndo(id)
                    pendingDeleteId = null
                }) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) { Text("Cancel") }
            }
        )
    }
}
