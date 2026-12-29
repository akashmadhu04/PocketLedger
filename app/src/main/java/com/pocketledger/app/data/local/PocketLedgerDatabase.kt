package com.pocketledger.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        TransactionSplitEntity::class,
        RecurringRuleEntity::class,
        BudgetEnvelopeEntity::class,
        BudgetTransferEntity::class,
        GoalEntity::class,
        TagEntity::class,
        TransactionTagCrossRef::class,
        PendingInboxEntity::class,
        AuditLogEntity::class,
        IouRecordEntity::class,
        LoanAccountEntity::class,
        CreditCardEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class PocketLedgerDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun recurringDao(): RecurringDao
    abstract fun budgetDao(): BudgetDao
    abstract fun goalDao(): GoalDao
    abstract fun tagDao(): TagDao
    abstract fun pendingInboxDao(): PendingInboxDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun iouDao(): IouDao
    abstract fun loanDao(): LoanDao
    abstract fun creditCardDao(): CreditCardDao

    companion object {
        @Volatile private var INSTANCE: PocketLedgerDatabase? = null

        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `iou_records` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `personName` TEXT NOT NULL,
                        `direction` TEXT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `amountMinor` INTEGER NOT NULL,
                        `settledMinor` INTEGER NOT NULL,
                        `dateIso` TEXT NOT NULL,
                        `dueDateIso` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `isSettled` INTEGER NOT NULL,
                        `createdAtEpochMs` INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_iou_records_direction` ON `iou_records` (`direction`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_iou_records_isSettled` ON `iou_records` (`isSettled`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_iou_records_dueDateIso` ON `iou_records` (`dueDateIso`)")
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `loan_accounts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `lender` TEXT NOT NULL,
                        `principalMinor` INTEGER NOT NULL,
                        `remainingPrincipalMinor` INTEGER NOT NULL,
                        `annualRateBps` INTEGER NOT NULL,
                        `tenureMonths` INTEGER NOT NULL,
                        `paidMonths` INTEGER NOT NULL,
                        `dueDayOfMonth` INTEGER NOT NULL,
                        `startDateIso` TEXT NOT NULL,
                        `isClosed` INTEGER NOT NULL,
                        `createdAtEpochMs` INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `credit_cards` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `issuer` TEXT NOT NULL,
                        `creditLimitMinor` INTEGER NOT NULL,
                        `balanceMinor` INTEGER NOT NULL,
                        `aprBps` INTEGER NOT NULL,
                        `minDuePct` INTEGER NOT NULL,
                        `billingCycleDay` INTEGER NOT NULL,
                        `dueDayOfMonth` INTEGER NOT NULL,
                        `createdAtEpochMs` INTEGER NOT NULL
                    )
                """.trimIndent())
            }
        }

        fun getInstance(context: Context): PocketLedgerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: build(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun build(ctx: Context): PocketLedgerDatabase {
            return Room.databaseBuilder(ctx, PocketLedgerDatabase::class.java, "pocketledger.db")
                .addMigrations(MIGRATION_1_2)
                .fallbackToDestructiveMigration()
                .build()
        }

        /** Seeds 8 core Miller's Law categories + 4 starter accounts on first run. */
        suspend fun seedDefaults(db: PocketLedgerDatabase) {
            if (db.categoryDao().count() == 0) {
                db.categoryDao().insertAll(
                    listOf(
                        CategoryEntity(id = 1, name = "Salary & Income", groupType = CategoryGroups.INCOME, colorHex = "#26A69A", iconName = "income", isCore = true, sortOrder = 1),
                        CategoryEntity(id = 2, name = "Housing & Bills", groupType = CategoryGroups.FIXED_BILL, colorHex = "#5C6BC0", iconName = "home", isCore = true, sortOrder = 2),
                        CategoryEntity(id = 3, name = "Food & Dining", groupType = CategoryGroups.VARIABLE, colorHex = "#FF8A65", iconName = "food", isCore = true, sortOrder = 3),
                        CategoryEntity(id = 4, name = "Transport & Fuel", groupType = CategoryGroups.VARIABLE, colorHex = "#4FC3F7", iconName = "car", isCore = true, sortOrder = 4),
                        CategoryEntity(id = 5, name = "Shopping & Lifestyle", groupType = CategoryGroups.VARIABLE, colorHex = "#BA68C8", iconName = "bag", isCore = true, sortOrder = 5),
                        CategoryEntity(id = 6, name = "Health & Personal", groupType = CategoryGroups.VARIABLE, colorHex = "#81C784", iconName = "health", isCore = true, sortOrder = 6),
                        CategoryEntity(id = 7, name = "Subscriptions & Tech", groupType = CategoryGroups.FIXED_BILL, colorHex = "#FFB74D", iconName = "sub", isCore = true, sortOrder = 7),
                        CategoryEntity(id = 8, name = "Sinking Funds", groupType = CategoryGroups.SINKING_FUND, colorHex = "#90A4AE", iconName = "shield", isCore = true, sortOrder = 8)
                    )
                )
            }
            if (db.accountDao().count() == 0) {
                db.accountDao().insertAll(
                    listOf(
                        AccountEntity(id = 1, name = "Primary Bank", type = AccountTypes.BANK, colorHex = "#26A69A", sortOrder = 1),
                        AccountEntity(id = 2, name = "UPI Wallet", type = AccountTypes.UPI_WALLET, colorHex = "#66BB6A", sortOrder = 2),
                        AccountEntity(id = 3, name = "Cash", type = AccountTypes.CASH, colorHex = "#FFB74D", sortOrder = 3),
                        AccountEntity(id = 4, name = "Credit Card", type = AccountTypes.CREDIT_CARD, creditLimitMinor = 10_000_000L, billingCycleDay = 15, colorHex = "#7E57C2", sortOrder = 4)
                    )
                )
            }
        }
    }
}
