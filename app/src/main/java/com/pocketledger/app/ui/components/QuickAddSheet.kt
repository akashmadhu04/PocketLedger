package com.pocketledger.app.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketledger.app.core.AccountingEngine
import com.pocketledger.app.core.DateUtil
import com.pocketledger.app.core.MoneyMath
import com.pocketledger.app.data.local.*
import com.pocketledger.app.ui.theme.AppIcons
import com.pocketledger.app.ui.theme.tnum

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddSheet(
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    currencyCode: String,
    defaultAccountId: Long,
    onCopyReceipt: (Uri) -> String?,
    onDismiss: () -> Unit,
    onSave: (TransactionEntity, List<TransactionSplitEntity>, List<String>) -> Unit,
    onSaveRecurring: (RecurringRuleEntity) -> Unit
) {
    var txType by remember { mutableStateOf(TxTypes.EXPENSE) }
    var amountText by remember { mutableStateOf("") }
    var payee by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var dateIso by remember { mutableStateOf(DateUtil.todayIso()) }
    var selectedAccountId by remember {
        mutableStateOf(accounts.firstOrNull { it.id == defaultAccountId }?.id ?: accounts.firstOrNull()?.id ?: 1L)
    }
    var toAccountId by remember {
        mutableStateOf(accounts.firstOrNull { it.id != selectedAccountId }?.id ?: 2L)
    }
    val relevantCats = remember(categories, txType) {
        if (txType == TxTypes.INCOME) categories.filter { it.groupType == CategoryGroups.INCOME }
        else categories.filter { it.groupType != CategoryGroups.INCOME }
    }
    var selectedCatId by remember(relevantCats) { mutableStateOf(relevantCats.firstOrNull()?.id ?: 2L) }
    var showMore by remember { mutableStateOf(false) }

    // Progressive disclosure advanced fields
    var isReimbursable by remember { mutableStateOf(false) }
    var tagInput by remember { mutableStateOf("") }
    var odometerInput by remember { mutableStateOf("") }
    var receiptPath by remember { mutableStateOf<String?>(null) }
    var saveAsRecurring by remember { mutableStateOf(false) }
    var isSplit by remember { mutableStateOf(false) }
    val splitAmounts = remember { mutableStateMapOf<Long, String>() }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) receiptPath = onCopyReceipt(uri)
    }

    // Smart payee -> category auto-suggestion
    LaunchedEffect(payee, txType) {
        if (txType != TxTypes.TRANSFER && payee.length >= 3) {
            val sugName = AccountingEngine.suggestCategoryName(payee)
            if (sugName != null) {
                relevantCats.firstOrNull { it.name.equals(sugName, true) }?.let { selectedCatId = it.id }
            }
        }
    }

    val parsedMinor = MoneyMath.parseToMinor(amountText) ?: 0L
    val symbol = MoneyMath.optionFor(currencyCode).symbol

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Segmented Expense / Income / Transfer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(TxTypes.EXPENSE to "Expense", TxTypes.INCOME to "Income", TxTypes.TRANSFER to "Transfer")
                    .forEach { (key, label) ->
                        val active = txType == key
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { txType = key; errorMsg = null },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
            }

            // Tabular Numeral Amount Display
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.background)
                    .padding(vertical = 14.dp, horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$symbol${if (amountText.isEmpty()) "0.00" else amountText}",
                    style = MaterialTheme.typography.headlineLarge.tnum().copy(fontSize = 34.sp),
                    color = if (amountText.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
            }

            // Payee / Note
            OutlinedTextField(
                value = payee,
                onValueChange = { payee = it },
                label = { Text(if (txType == TxTypes.TRANSFER) "Transfer note" else "Payee / Merchant") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Account chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(accounts) { a ->
                    FilterChip(
                        selected = selectedAccountId == a.id,
                        onClick = { selectedAccountId = a.id },
                        label = { Text(a.name) }
                    )
                }
            }

            if (txType == TxTypes.TRANSFER) {
                Text("To account", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(accounts.filter { it.id != selectedAccountId }) { a ->
                        FilterChip(
                            selected = toAccountId == a.id,
                            onClick = { toAccountId = a.id },
                            label = { Text(a.name) }
                        )
                    }
                }
            } else if (!isSplit) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(relevantCats) { c ->
                        FilterChip(
                            selected = selectedCatId == c.id,
                            onClick = { selectedCatId = c.id },
                            label = { Text(c.name) }
                        )
                    }
                }
            }

            // Progressive Disclosure toggle ("More details")
            TextButton(
                onClick = { showMore = !showMore },
                modifier = Modifier.align(Alignment.Start)
            ) {
                Icon(
                    if (showMore) AppIcons.ExpandLess else AppIcons.ExpandMore,
                    contentDescription = null, modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(if (showMore) "Hide details" else "More details (splits, tags, receipt, recurring)")
            }

            AnimatedVisibility(visible = showMore) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = dateIso,
                        onValueChange = { dateIso = it },
                        label = { Text("Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tagInput,
                        onValueChange = { tagInput = it },
                        label = { Text("Tags / Trip / Project (comma separated)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (txType == TxTypes.EXPENSE) {
                        OutlinedTextField(
                            value = odometerInput,
                            onValueChange = { odometerInput = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Vehicle odometer km (optional)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Reimbursable / Pending return", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = isReimbursable, onCheckedChange = { isReimbursable = it })
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Split across categories", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = isSplit, onCheckedChange = { isSplit = it })
                        }
                        if (isSplit) {
                            val splitSum = splitAmounts.values.mapNotNull { MoneyMath.parseToMinor(it) }.sum()
                            Text(
                                text = "Split total: ${MoneyMath.formatMinor(splitSum, currencyCode)} / ${MoneyMath.formatMinor(parsedMinor, currencyCode)}",
                                style = MaterialTheme.typography.bodySmall.tnum(),
                                color = if (splitSum == parsedMinor && parsedMinor > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                            )
                            relevantCats.take(4).forEach { cat ->
                                OutlinedTextField(
                                    value = splitAmounts[cat.id] ?: "",
                                    onValueChange = { splitAmounts[cat.id] = it },
                                    label = { Text(cat.name) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Repeat monthly (bill/subscription)", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = saveAsRecurring, onCheckedChange = { saveAsRecurring = it })
                        }
                        OutlinedButton(
                            onClick = {
                                receiptPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(AppIcons.ReceiptLong, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (receiptPath != null) "Receipt attached ✓" else "Attach receipt photo (local)")
                        }
                    }
                }
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            // Custom Tabular Numeric Keypad (zero OS keyboard jump, 48dp+ touch targets)
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf(".", "0", "⌫")
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rows.forEach { r ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        r.forEach { key ->
                            FilledTonalButton(
                                onClick = {
                                    errorMsg = null
                                    amountText = when (key) {
                                        "⌫" -> amountText.dropLast(1)
                                        "." -> if (amountText.contains(".")) amountText else if (amountText.isEmpty()) "0." else "$amountText."
                                        else -> {
                                            val dotIdx = amountText.indexOf('.')
                                            if (dotIdx >= 0 && amountText.length - dotIdx > 2) amountText
                                            else if (amountText == "0") key
                                            else amountText + key
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(key, style = MaterialTheme.typography.titleMedium.tnum())
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val amt = MoneyMath.parseToMinor(amountText)
                    if (amt == null || amt <= 0L) {
                        errorMsg = "Enter an amount greater than 0."
                        return@Button
                    }
                    val splits = if (isSplit && txType == TxTypes.EXPENSE) {
                        splitAmounts.mapNotNull { (cid, txt) ->
                            val sm = MoneyMath.parseToMinor(txt) ?: 0L
                            if (sm > 0L) TransactionSplitEntity(transactionId = 0, categoryId = cid, amountMinor = sm) else null
                        }
                    } else emptyList()

                    if (isSplit && txType == TxTypes.EXPENSE && !AccountingEngine.splitsBalance(amt, splits.map { it.amountMinor })) {
                        errorMsg = "Split amounts must add up to exactly ${MoneyMath.formatMinor(amt, currencyCode)}."
                        return@Button
                    }
                    val tags = tagInput.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    val tx = TransactionEntity(
                        accountId = selectedAccountId,
                        toAccountId = if (txType == TxTypes.TRANSFER) toAccountId else null,
                        categoryId = if (txType == TxTypes.TRANSFER || isSplit) null else selectedCatId,
                        type = txType,
                        amountMinor = amt,
                        dateIso = if (dateIso.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) dateIso else DateUtil.todayIso(),
                        payee = payee.trim().ifBlank {
                            if (txType == TxTypes.TRANSFER) "Internal Transfer"
                            else relevantCats.firstOrNull { it.id == selectedCatId }?.name ?: "Entry"
                        },
                        note = note.trim(),
                        isReimbursable = isReimbursable && txType == TxTypes.EXPENSE,
                        receiptPath = receiptPath,
                        odometerKm = odometerInput.toIntOrNull()
                    )
                    onSave(tx, splits, tags)
                    if (saveAsRecurring && txType == TxTypes.EXPENSE && !isSplit) {
                        val day = DateUtil.parseIso(tx.dateIso).dayOfMonth
                        onSaveRecurring(
                            RecurringRuleEntity(
                                title = tx.payee,
                                type = tx.type,
                                accountId = tx.accountId,
                                categoryId = selectedCatId,
                                amountMinor = amt,
                                frequency = "MONTHLY",
                                dayOfMonth = day,
                                nextDueDateIso = DateUtil.nextRecurringDate(tx.dateIso, "MONTHLY", day),
                                autoPost = false
                            )
                        )
                    }
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(AppIcons.Check, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Save ${if (txType == TxTypes.TRANSFER) "Transfer" else txType.lowercase().replaceFirstChar { it.uppercase() }}")
            }
        }
    }
}
