package com.pocketledger.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

object AccountTypes {
    const val CASH = "CASH"
    const val BANK = "BANK"
    const val CREDIT_CARD = "CREDIT_CARD"
    const val UPI_WALLET = "UPI_WALLET"
    const val SAVINGS_FD = "SAVINGS_FD"
    val ALL = listOf(CASH, BANK, CREDIT_CARD, UPI_WALLET, SAVINGS_FD)
}

object CategoryGroups {
    const val INCOME = "INCOME"
    const val FIXED_BILL = "FIXED_BILL"
    const val VARIABLE = "VARIABLE"
    const val SINKING_FUND = "SINKING_FUND"
    const val SAVINGS = "SAVINGS"
}

object TxTypes {
    const val EXPENSE = "EXPENSE"
    const val INCOME = "INCOME"
    const val TRANSFER = "TRANSFER"
}

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String, // CASH, BANK, CREDIT_CARD, UPI_WALLET, SAVINGS_FD
    val openingBalanceMinor: Long = 0L,
    val creditLimitMinor: Long = 0L,
    val billingCycleDay: Int? = null,
    val colorHex: String = "#26A69A",
    val iconName: String = "wallet",
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val groupType: String, // INCOME, FIXED_BILL, VARIABLE, SINKING_FUND, SAVINGS
    val parentId: Long? = null,
    val colorHex: String = "#26A69A",
    val iconName: String = "category",
    val isCore: Boolean = false,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(entity = AccountEntity::class, parentColumns = ["id"], childColumns = ["accountId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = CategoryEntity::class, parentColumns = ["id"], childColumns = ["categoryId"], onDelete = ForeignKey.SET_NULL)
    ],
    indices = [
        Index("accountId"),
        Index("categoryId"),
        Index("dateIso"),
        Index("isDeleted"),
        Index("recurringRuleId")
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val toAccountId: Long? = null,      // Non-null only for internal TRANSFER
    val categoryId: Long? = null,       // Null for TRANSFER or split parents
    val type: String,                   // EXPENSE, INCOME, TRANSFER
    val amountMinor: Long,              // Strictly positive paise/cents
    val dateIso: String,                // Local YYYY-MM-DD (no UTC shift)
    val timestampEpochMs: Long = System.currentTimeMillis(),
    val payee: String = "",
    val note: String = "",
    val paymentMode: String = "UPI",
    val isReimbursable: Boolean = false,
    val reimbursedAmountMinor: Long = 0L,
    val reimbursedFrom: String = "",
    val isSplit: Boolean = false,
    val receiptPath: String? = null,    // App-private filesDir/receipts/...
    val recurringRuleId: Long? = null,
    val odometerKm: Int? = null,        // Optional vehicle fuel/service note
    val isDeleted: Boolean = false,
    val deletedAtEpochMs: Long? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "transaction_splits",
    foreignKeys = [
        ForeignKey(entity = TransactionEntity::class, parentColumns = ["id"], childColumns = ["transactionId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = CategoryEntity::class, parentColumns = ["id"], childColumns = ["categoryId"], onDelete = ForeignKey.RESTRICT)
    ],
    indices = [Index("transactionId"), Index("categoryId")]
)
data class TransactionSplitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transactionId: Long,
    val categoryId: Long,
    val amountMinor: Long,
    val note: String = ""
)

@Entity(
    tableName = "recurring_rules",
    indices = [Index("nextDueDateIso"), Index("isActive")]
)
data class RecurringRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: String = TxTypes.EXPENSE,
    val accountId: Long,
    val categoryId: Long,
    val amountMinor: Long,
    val frequency: String = "MONTHLY",  // DAILY, WEEKLY, MONTHLY, YEARLY
    val dayOfMonth: Int = 1,            // 1..31 (clamped to month end)
    val nextDueDateIso: String,
    val autoPost: Boolean = false,      // false = Confirm-to-Post in Inbox
    val remindDaysBefore: Int = 3,
    val isActive: Boolean = true,
    val lastPostedDateIso: String? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "budget_envelopes",
    indices = [Index(value = ["monthIso", "categoryId"], unique = true)]
)
data class BudgetEnvelopeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val monthIso: String,               // YYYY-MM
    val categoryId: Long,
    val allocatedMinor: Long = 0L,
    val rolloverMinor: Long = 0L,
    val bucket: String = "WANTS"        // NEEDS, WANTS, GOALS, SINKING
)

@Entity(
    tableName = "budget_transfers",
    indices = [Index("monthIso")]
)
data class BudgetTransferEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val monthIso: String,
    val fromCategoryId: Long,
    val toCategoryId: Long,
    val amountMinor: Long,
    val reason: String = "Cover overspending",
    val timestampEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String = "SAVINGS",       // SAVINGS or DEBT_EMI
    val targetMinor: Long,
    val currentMinor: Long = 0L,
    val monthlyTargetMinor: Long = 0L,
    val targetDateIso: String = "",
    val linkedAccountId: Long? = null,
    val colorHex: String = "#26A69A",
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "tags", indices = [Index(value = ["name"], unique = true)])
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: String = "#78909C",
    val kind: String = "GENERAL"        // TRIP, VEHICLE, PROJECT, GENERAL
)

@Entity(
    tableName = "transaction_tags",
    primaryKeys = ["transactionId", "tagId"],
    foreignKeys = [
        ForeignKey(entity = TransactionEntity::class, parentColumns = ["id"], childColumns = ["transactionId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = TagEntity::class, parentColumns = ["id"], childColumns = ["tagId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("tagId")]
)
data class TransactionTagCrossRef(
    val transactionId: Long,
    val tagId: Long
)

@Entity(tableName = "pending_inbox", indices = [Index("status")])
data class PendingInboxEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val source: String,                 // SMS, NOTIFICATION, RECURRING
    val rawText: String,
    val suggestedAmountMinor: Long,
    val suggestedType: String = TxTypes.EXPENSE,
    val suggestedPayee: String = "",
    val suggestedAccountHint: String = "",
    val suggestedCategoryId: Long? = null,
    val recurringRuleId: Long? = null,
    val detectedDateIso: String,
    val status: String = "PENDING",     // PENDING, APPROVED, DISMISSED
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "audit_log", indices = [Index("timestampEpochMs")])
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entityType: String,
    val entityId: Long,
    val action: String,                 // CREATE, UPDATE, DELETE, RESTORE, COVER_BUDGET
    val summary: String,
    @ColumnInfo(defaultValue = "0") val timestampEpochMs: Long = System.currentTimeMillis()
)

data class TransactionWithDetails(
    @Embedded val transaction: TransactionEntity,
    @Relation(parentColumn = "id", entityColumn = "transactionId")
    val splits: List<TransactionSplitEntity> = emptyList()
)

@Entity(tableName = "iou_records", indices = [Index("direction"), Index("isSettled"), Index("dueDateIso")])
data class IouRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personName: String,
    val direction: String = "RECEIVABLE",   // RECEIVABLE ("Will return to me") or PAYABLE ("I need to return")
    val kind: String = "FRIEND",            // FRIEND, OFFICE, LENT, BORROWED, SPLIT
    val amountMinor: Long,
    val settledMinor: Long = 0L,            // Supports partial repayments cleanly!
    val dateIso: String,
    val dueDateIso: String = "",
    val note: String = "",
    val isSettled: Boolean = false,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "loan_accounts")
data class LoanAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val lender: String = "",
    val principalMinor: Long,
    val remainingPrincipalMinor: Long,
    val annualRateBps: Int,                 // e.g. 1050 = 10.50% p.a. (no Float/Double!)
    val tenureMonths: Int,
    val paidMonths: Int = 0,
    val dueDayOfMonth: Int = 5,
    val startDateIso: String,
    val isClosed: Boolean = false,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "credit_cards")
data class CreditCardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val issuer: String = "",
    val creditLimitMinor: Long,
    val balanceMinor: Long = 0L,
    val aprBps: Int = 3600,                 // 36.00% p.a. default Indian card APR
    val minDuePct: Int = 5,                 // 5% minimum due default
    val billingCycleDay: Int = 15,
    val dueDayOfMonth: Int = 5,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)
