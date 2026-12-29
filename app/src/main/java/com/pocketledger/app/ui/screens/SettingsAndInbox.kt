package com.pocketledger.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import com.pocketledger.app.data.prefs.AppPrefs
import com.pocketledger.app.ui.theme.AppIcons
import com.pocketledger.app.ui.theme.tnum

@Composable
fun PendingInboxScreen(
    items: List<PendingInboxEntity>,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    currencyCode: String,
    onParseSms: (String) -> Unit,
    onApprove: (PendingInboxEntity, Long, Long?) -> Unit,
    onDismiss: (PendingInboxEntity) -> Unit,
    onBack: () -> Unit
) {
    var rawSms by remember { mutableStateOf("") }
    val defAcct = accounts.firstOrNull()?.id ?: 1L
    val catMap = categories.associateBy { it.id }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(AppIcons.ArrowBack, contentDescription = "Back") }
            Text("Pending Review Inbox", style = MaterialTheme.typography.headlineSmall)
        }
        Text(
            "100% offline bank/UPI alert parser & Confirm-to-Post recurring bills. Nothing enters your ledger until you approve.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = rawSms,
            onValueChange = { rawSms = it },
            label = { Text("Paste bank / UPI SMS alert to parse locally") },
            placeholder = { Text("Rs.485.00 debited from A/c XX4821 to Swiggy...") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2
        )
        Spacer(Modifier.height(6.dp))
        Button(
            onClick = {
                if (rawSms.isNotBlank()) {
                    onParseSms(rawSms)
                    rawSms = ""
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(AppIcons.Bolt, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Parse Locally & Queue")
        }

        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (items.isEmpty()) {
                item {
                    Text("Inbox is clear. Zero items awaiting review.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(items, key = { it.id }) { item ->
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(item.suggestedPayee.ifBlank { "Detected Alert" }, style = MaterialTheme.typography.titleMedium)
                            Text(MoneyMath.formatMinor(item.suggestedAmountMinor, currencyCode), style = MaterialTheme.typography.titleMedium.tnum())
                        }
                        Text(
                            "${item.source} · ${item.suggestedType} · ${item.detectedDateIso} · Cat: ${catMap[item.suggestedCategoryId]?.name ?: "Variable"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onApprove(item, defAcct, item.suggestedCategoryId) }) { Text("Approve") }
                            OutlinedButton(onClick = { onDismiss(item) }) { Text("Dismiss") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    prefs: AppPrefs,
    auditLogs: List<AuditLogEntity>,
    onSetCurrency: (String) -> Unit,
    onSetTheme: (String) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetBiometric: (Boolean) -> Unit,
    onSetPin: (String) -> Unit,
    onSetSmsParser: (Boolean) -> Unit,
    onSetAutoBackup: (Boolean) -> Unit,
    onExportJson: (Uri) -> Unit,
    onImportJson: (Uri) -> Unit,
    onExportCsv: (Uri) -> Unit,
    onLoadSample: () -> Unit,
    onClearAll: () -> Unit,
    onBack: () -> Unit
) {
    var showPinDialog by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showAudit by remember { mutableStateOf(false) }

    val jsonExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) onExportJson(uri)
    }
    val jsonImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportJson(uri)
    }
    val csvExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) onExportCsv(uri)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(AppIcons.ArrowBack, contentDescription = "Back") }
                Text("Settings & Privacy", style = MaterialTheme.typography.headlineSmall)
            }
        }

        // Offline Privacy Shield Card
        item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(AppIcons.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Offline-First Verified: INTERNET permission is completely omitted from AndroidManifest.xml.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        // Currency & Theme
        item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("DISPLAY & CURRENCY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("INR", "USD", "EUR", "GBP").forEach { code ->
                            FilterChip(selected = prefs.currencyCode == code, onClick = { onSetCurrency(code) }, label = { Text(code) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("DARK" to "Charcoal Dark", "LIGHT" to "Light", "SYSTEM" to "System").forEach { (m, l) ->
                            FilterChip(selected = prefs.themeMode == m, onClick = { onSetTheme(m) }, label = { Text(l) })
                        }
                    }
                    SettingToggleRow("Material You dynamic color (Android 12+)", prefs.dynamicColor, onSetDynamicColor)
                }
            }
        }

        // Security & Lock
        item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("SECURITY & APP LOCK", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SettingToggleRow("Biometric / Device Credential lock", prefs.biometricEnabled, onSetBiometric)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showPinDialog = true }) {
                            Text(if (prefs.pinHash.isNotEmpty()) "Change PIN" else "Set Fallback PIN")
                        }
                        if (prefs.pinHash.isNotEmpty()) {
                            TextButton(onClick = { onSetPin("") }) { Text("Remove PIN") }
                        }
                    }
                    SettingToggleRow("Opt-in local SMS/Alert parser", prefs.smsParserEnabled, onSetSmsParser)
                    SettingToggleRow("Daily local rotating JSON auto-backup", prefs.autoBackupEnabled, onSetAutoBackup)
                }
            }
        }

        // Backup & Export (SAF)
        item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("DATA PORTABILITY (SAF)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = { jsonExportLauncher.launch("pocketledger_backup_${DateUtil.todayIso()}.json") }, modifier = Modifier.fillMaxWidth()) {
                        Text("Export Full JSON Backup")
                    }
                    OutlinedButton(onClick = { jsonImportLauncher.launch(arrayOf("application/json", "*/*")) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Restore from JSON Backup")
                    }
                    OutlinedButton(onClick = { csvExportLauncher.launch("pocketledger_${DateUtil.currentMonthIso()}.csv") }, modifier = Modifier.fillMaxWidth()) {
                        Text("Export Current Month CSV")
                    }
                    if (prefs.lastBackupEpochMs > 0L) {
                        Text("Last backup: ${DateUtil.formatTimestamp(prefs.lastBackupEpochMs)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Utilities & Audit Trail
        item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("AUDIT & WORKSPACE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { showAudit = !showAudit }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (showAudit) "Hide Audit Trail" else "View Immutable Audit Trail (${auditLogs.size})")
                    }
                    OutlinedButton(onClick = onLoadSample, modifier = Modifier.fillMaxWidth()) {
                        Text("Load Sample Month Data")
                    }
                    TextButton(onClick = { showClearConfirm = true }) {
                        Text("Clear All Local Records", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        if (showAudit) {
            items(auditLogs.take(30), key = { it.id }) { log ->
                Text(
                    "${DateUtil.formatTimestamp(log.timestampEpochMs)} · [${log.action}] ${log.summary}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showPinDialog) {
        var pin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Set App Lock PIN") },
            text = {
                OutlinedTextField(
                    value = pin, onValueChange = { pin = it.filter(Char::isDigit).take(6) },
                    label = { Text("4–6 digit PIN") }, singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (pin.length >= 4) { onSetPin(pin); showPinDialog = false }
                }) { Text("Save PIN") }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text("Cancel") } }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear all local financial records?") },
            text = { Text("This deletes transactions, budgets, recurring rules, and goals from this device. Export a JSON backup first if you want to keep your history.") },
            confirmButton = {
                TextButton(onClick = { onClearAll(); showClearConfirm = false }) {
                    Text("Clear everything", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SettingToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
