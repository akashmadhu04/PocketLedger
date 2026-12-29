package com.pocketledger.app.data.backup

import android.content.Context
import com.pocketledger.app.core.MoneyMath
import com.pocketledger.app.data.local.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Full offline JSON snapshot backup/restore and UTF-8 BOM CSV exporter.
 * Works with Android Storage Access Framework (SAF) Uris or app-private auto-backups.
 */
object BackupManager {

    suspend fun buildJsonSnapshot(db: PocketLedgerDatabase): String {
        val root = JSONObject()
        root.put("schema", 1)
        root.put("app", "PocketLedger")
        root.put("exportedAtEpochMs", System.currentTimeMillis())

        val accounts = JSONArray()
        db.accountDao().getAll().forEach { a ->
            accounts.put(JSONObject().apply {
                put("id", a.id); put("name", a.name); put("type", a.type)
                put("openingBalanceMinor", a.openingBalanceMinor)
                put("creditLimitMinor", a.creditLimitMinor)
                put("billingCycleDay", a.billingCycleDay ?: JSONObject.NULL)
                put("colorHex", a.colorHex); put("isArchived", a.isArchived); put("sortOrder", a.sortOrder)
            })
        }
        root.put("accounts", accounts)

        val categories = JSONArray()
        db.categoryDao().getAll().forEach { c ->
            categories.put(JSONObject().apply {
                put("id", c.id); put("name", c.name); put("groupType", c.groupType)
                put("colorHex", c.colorHex); put("iconName", c.iconName); put("isCore", c.isCore); put("sortOrder", c.sortOrder)
            })
        }
        root.put("categories", categories)

        val txs = JSONArray()
        db.transactionDao().getAllRaw().forEach { t ->
            txs.put(JSONObject().apply {
                put("id", t.id); put("accountId", t.accountId)
                put("toAccountId", t.toAccountId ?: JSONObject.NULL)
                put("categoryId", t.categoryId ?: JSONObject.NULL)
                put("type", t.type); put("amountMinor", t.amountMinor)
                put("dateIso", t.dateIso); put("timestampEpochMs", t.timestampEpochMs)
                put("payee", t.payee); put("note", t.note); put("paymentMode", t.paymentMode)
                put("isReimbursable", t.isReimbursable); put("reimbursedAmountMinor", t.reimbursedAmountMinor)
                put("reimbursedFrom", t.reimbursedFrom); put("isSplit", t.isSplit)
                put("receiptPath", t.receiptPath ?: JSONObject.NULL)
                put("odometerKm", t.odometerKm ?: JSONObject.NULL)
                put("isDeleted", t.isDeleted)
            })
        }
        root.put("transactions", txs)

        val splits = JSONArray()
        db.transactionDao().getAllSplits().forEach { s ->
            splits.put(JSONObject().apply {
                put("id", s.id); put("transactionId", s.transactionId)
                put("categoryId", s.categoryId); put("amountMinor", s.amountMinor); put("note", s.note)
            })
        }
        root.put("splits", splits)

        val budgets = JSONArray()
        db.budgetDao().getAll().forEach { b ->
            budgets.put(JSONObject().apply {
                put("id", b.id); put("monthIso", b.monthIso); put("categoryId", b.categoryId)
                put("allocatedMinor", b.allocatedMinor); put("rolloverMinor", b.rolloverMinor); put("bucket", b.bucket)
            })
        }
        root.put("budgets", budgets)

        val recurring = JSONArray()
        db.recurringDao().getAll().forEach { r ->
            recurring.put(JSONObject().apply {
                put("id", r.id); put("title", r.title); put("type", r.type)
                put("accountId", r.accountId); put("categoryId", r.categoryId)
                put("amountMinor", r.amountMinor); put("frequency", r.frequency)
                put("dayOfMonth", r.dayOfMonth); put("nextDueDateIso", r.nextDueDateIso)
                put("autoPost", r.autoPost); put("remindDaysBefore", r.remindDaysBefore); put("isActive", r.isActive)
            })
        }
        root.put("recurring", recurring)

        val goals = JSONArray()
        db.goalDao().getAll().forEach { g ->
            goals.put(JSONObject().apply {
                put("id", g.id); put("name", g.name); put("type", g.type)
                put("targetMinor", g.targetMinor); put("currentMinor", g.currentMinor)
                put("monthlyTargetMinor", g.monthlyTargetMinor); put("targetDateIso", g.targetDateIso)
                put("colorHex", g.colorHex)
            })
        }
        root.put("goals", goals)

        val ious = JSONArray()
        db.iouDao().getAll().forEach { x ->
            ious.put(JSONObject().apply {
                put("id", x.id); put("personName", x.personName); put("direction", x.direction)
                put("kind", x.kind); put("amountMinor", x.amountMinor); put("settledMinor", x.settledMinor)
                put("dateIso", x.dateIso); put("dueDateIso", x.dueDateIso); put("note", x.note)
                put("isSettled", x.isSettled)
            })
        }
        root.put("ious", ious)

        val loans = JSONArray()
        db.loanDao().getAll().forEach { l ->
            loans.put(JSONObject().apply {
                put("id", l.id); put("name", l.name); put("lender", l.lender)
                put("principalMinor", l.principalMinor); put("remainingPrincipalMinor", l.remainingPrincipalMinor)
                put("annualRateBps", l.annualRateBps); put("tenureMonths", l.tenureMonths)
                put("paidMonths", l.paidMonths); put("dueDayOfMonth", l.dueDayOfMonth)
                put("startDateIso", l.startDateIso); put("isClosed", l.isClosed)
            })
        }
        root.put("loans", loans)

        val cards = JSONArray()
        db.creditCardDao().getAll().forEach { c ->
            cards.put(JSONObject().apply {
                put("id", c.id); put("name", c.name); put("issuer", c.issuer)
                put("creditLimitMinor", c.creditLimitMinor); put("balanceMinor", c.balanceMinor)
                put("aprBps", c.aprBps); put("minDuePct", c.minDuePct)
                put("billingCycleDay", c.billingCycleDay); put("dueDayOfMonth", c.dueDayOfMonth)
            })
        }
        root.put("creditCards", cards)

        return root.toString(2)
    }

    suspend fun restoreJsonSnapshot(db: PocketLedgerDatabase, rawJson: String): Int {
        val root = JSONObject(rawJson)
        val acctArr = root.optJSONArray("accounts") ?: JSONArray()
        if (acctArr.length() > 0) {
            val list = (0 until acctArr.length()).map { i ->
                val o = acctArr.getJSONObject(i)
                AccountEntity(
                    id = o.getLong("id"), name = o.getString("name"), type = o.getString("type"),
                    openingBalanceMinor = o.optLong("openingBalanceMinor", 0L),
                    creditLimitMinor = o.optLong("creditLimitMinor", 0L),
                    billingCycleDay = if (o.isNull("billingCycleDay")) null else o.optInt("billingCycleDay"),
                    colorHex = o.optString("colorHex", "#26A69A"),
                    isArchived = o.optBoolean("isArchived", false),
                    sortOrder = o.optInt("sortOrder", i)
                )
            }
            db.accountDao().insertAll(list)
        }

        val catArr = root.optJSONArray("categories") ?: JSONArray()
        if (catArr.length() > 0) {
            val list = (0 until catArr.length()).map { i ->
                val o = catArr.getJSONObject(i)
                CategoryEntity(
                    id = o.getLong("id"), name = o.getString("name"), groupType = o.getString("groupType"),
                    colorHex = o.optString("colorHex", "#26A69A"),
                    iconName = o.optString("iconName", "category"),
                    isCore = o.optBoolean("isCore", false), sortOrder = o.optInt("sortOrder", i)
                )
            }
            db.categoryDao().insertAll(list)
        }

        val txArr = root.optJSONArray("transactions") ?: JSONArray()
        var restoredCount = 0
        if (txArr.length() > 0) {
            db.transactionDao().clearAll()
            val list = (0 until txArr.length()).map { i ->
                val o = txArr.getJSONObject(i)
                TransactionEntity(
                    id = o.getLong("id"), accountId = o.getLong("accountId"),
                    toAccountId = if (o.isNull("toAccountId")) null else o.optLong("toAccountId"),
                    categoryId = if (o.isNull("categoryId")) null else o.optLong("categoryId"),
                    type = o.getString("type"), amountMinor = o.getLong("amountMinor"),
                    dateIso = o.getString("dateIso"), timestampEpochMs = o.optLong("timestampEpochMs", System.currentTimeMillis()),
                    payee = o.optString("payee", ""), note = o.optString("note", ""),
                    paymentMode = o.optString("paymentMode", "UPI"),
                    isReimbursable = o.optBoolean("isReimbursable", false),
                    reimbursedAmountMinor = o.optLong("reimbursedAmountMinor", 0L),
                    reimbursedFrom = o.optString("reimbursedFrom", ""),
                    isSplit = o.optBoolean("isSplit", false),
                    receiptPath = if (o.isNull("receiptPath")) null else o.optString("receiptPath"),
                    odometerKm = if (o.isNull("odometerKm")) null else o.optInt("odometerKm"),
                    isDeleted = o.optBoolean("isDeleted", false)
                )
            }
            db.transactionDao().insertAll(list)
            restoredCount = list.size
        }

        val spArr = root.optJSONArray("splits") ?: JSONArray()
        if (spArr.length() > 0) {
            db.transactionDao().insertSplits((0 until spArr.length()).map { i ->
                val o = spArr.getJSONObject(i)
                TransactionSplitEntity(
                    id = o.getLong("id"), transactionId = o.getLong("transactionId"),
                    categoryId = o.getLong("categoryId"), amountMinor = o.getLong("amountMinor"),
                    note = o.optString("note", "")
                )
            })
        }

        val bArr = root.optJSONArray("budgets") ?: JSONArray()
        if (bArr.length() > 0) {
            db.budgetDao().clearAll()
            db.budgetDao().insertAll((0 until bArr.length()).map { i ->
                val o = bArr.getJSONObject(i)
                BudgetEnvelopeEntity(
                    id = o.getLong("id"), monthIso = o.getString("monthIso"),
                    categoryId = o.getLong("categoryId"), allocatedMinor = o.optLong("allocatedMinor", 0L),
                    rolloverMinor = o.optLong("rolloverMinor", 0L), bucket = o.optString("bucket", "WANTS")
                )
            })
        }

        val rArr = root.optJSONArray("recurring") ?: JSONArray()
        if (rArr.length() > 0) {
            db.recurringDao().clearAll()
            db.recurringDao().insertAll((0 until rArr.length()).map { i ->
                val o = rArr.getJSONObject(i)
                RecurringRuleEntity(
                    id = o.getLong("id"), title = o.getString("title"), type = o.getString("type"),
                    accountId = o.getLong("accountId"), categoryId = o.getLong("categoryId"),
                    amountMinor = o.getLong("amountMinor"), frequency = o.getString("frequency"),
                    dayOfMonth = o.optInt("dayOfMonth", 1), nextDueDateIso = o.getString("nextDueDateIso"),
                    autoPost = o.optBoolean("autoPost", false), remindDaysBefore = o.optInt("remindDaysBefore", 3),
                    isActive = o.optBoolean("isActive", true)
                )
            })
        }

        val gArr = root.optJSONArray("goals") ?: JSONArray()
        if (gArr.length() > 0) {
            db.goalDao().clearAll()
            db.goalDao().insertAll((0 until gArr.length()).map { i ->
                val o = gArr.getJSONObject(i)
                GoalEntity(
                    id = o.getLong("id"), name = o.getString("name"), type = o.optString("type", "SAVINGS"),
                    targetMinor = o.getLong("targetMinor"), currentMinor = o.optLong("currentMinor", 0L),
                    monthlyTargetMinor = o.optLong("monthlyTargetMinor", 0L),
                    targetDateIso = o.optString("targetDateIso", ""), colorHex = o.optString("colorHex", "#26A69A")
                )
            })
        }

        root.optJSONArray("ious")?.let { arr ->
            if (arr.length() > 0) {
                db.iouDao().clearAll()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.iouDao().upsert(
                        IouRecordEntity(
                            id = o.getLong("id"), personName = o.getString("personName"),
                            direction = o.optString("direction", "RECEIVABLE"),
                            kind = o.optString("kind", "FRIEND"),
                            amountMinor = o.getLong("amountMinor"),
                            settledMinor = o.optLong("settledMinor", 0L),
                            dateIso = o.optString("dateIso", ""),
                            dueDateIso = o.optString("dueDateIso", ""),
                            note = o.optString("note", ""),
                            isSettled = o.optBoolean("isSettled", false)
                        )
                    )
                }
            }
        }

        root.optJSONArray("loans")?.let { arr ->
            if (arr.length() > 0) {
                db.loanDao().clearAll()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.loanDao().upsert(
                        LoanAccountEntity(
                            id = o.getLong("id"), name = o.getString("name"),
                            lender = o.optString("lender", ""),
                            principalMinor = o.getLong("principalMinor"),
                            remainingPrincipalMinor = o.getLong("remainingPrincipalMinor"),
                            annualRateBps = o.getInt("annualRateBps"),
                            tenureMonths = o.getInt("tenureMonths"),
                            paidMonths = o.optInt("paidMonths", 0),
                            dueDayOfMonth = o.optInt("dueDayOfMonth", 5),
                            startDateIso = o.optString("startDateIso", ""),
                            isClosed = o.optBoolean("isClosed", false)
                        )
                    )
                }
            }
        }

        root.optJSONArray("creditCards")?.let { arr ->
            if (arr.length() > 0) {
                db.creditCardDao().clearAll()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.creditCardDao().upsert(
                        CreditCardEntity(
                            id = o.getLong("id"), name = o.getString("name"),
                            issuer = o.optString("issuer", ""),
                            creditLimitMinor = o.getLong("creditLimitMinor"),
                            balanceMinor = o.optLong("balanceMinor", 0L),
                            aprBps = o.optInt("aprBps", 3600),
                            minDuePct = o.optInt("minDuePct", 5),
                            billingCycleDay = o.optInt("billingCycleDay", 15),
                            dueDayOfMonth = o.optInt("dueDayOfMonth", 5)
                        )
                    )
                }
            }
        }

        return restoredCount
    }

    suspend fun buildCsvExport(db: PocketLedgerDatabase, monthIso: String? = null, currencyCode: String = "INR"): String {
        val accts = db.accountDao().getAll().associateBy { it.id }
        val cats = db.categoryDao().getAll().associateBy { it.id }
        val txs = db.transactionDao().getAllRaw().filter { !it.isDeleted && (monthIso == null || it.dateIso.startsWith(monthIso)) }
        val sb = StringBuilder("\uFEFFDate,Type,Payee,Category,Account,Amount,Reimbursable,OdometerKm,Note\n")
        txs.forEach { t ->
            val fields = listOf(
                t.dateIso, t.type, t.payee,
                cats[t.categoryId]?.name ?: (if (t.isSplit) "Split" else if (t.type == TxTypes.TRANSFER) "Transfer" else ""),
                accts[t.accountId]?.name ?: "",
                MoneyMath.formatMinor(t.amountMinor, currencyCode).replace(",", ""),
                if (t.isReimbursable) "Yes" else "No",
                t.odometerKm?.toString() ?: "",
                t.note
            )
            sb.append(fields.joinToString(",") { "\"${it.replace("\"", "\"\"")}\"" }).append("\n")
        }
        return sb.toString()
    }

    /** Writes rotating auto-backup snapshot inside app-private filesDir/backups/. */
    suspend fun writeAutoBackup(context: Context, db: PocketLedgerDatabase): File {
        val dir = File(context.filesDir, "backups").apply { mkdirs() }
        val target = File(dir, "pocketledger_auto_${com.pocketledger.app.core.DateUtil.todayIso()}.json")
        target.writeText(buildJsonSnapshot(db), Charsets.UTF_8)
        dir.listFiles()?.sortedByDescending { it.name }?.drop(7)?.forEach { it.delete() }
        return target
    }
}
