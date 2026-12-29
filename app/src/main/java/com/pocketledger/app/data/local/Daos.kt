package com.pocketledger.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts WHERE isArchived = 0 ORDER BY sortOrder, id")
    fun observeActive(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY sortOrder, id")
    suspend fun getAll(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(account: AccountEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(accounts: List<AccountEntity>)

    @Query("SELECT COUNT(*) FROM accounts")
    suspend fun count(): Int
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder, name")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder, name")
    suspend fun getAll(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE isDeleted = 0 ORDER BY dateIso DESC, timestampEpochMs DESC")
    fun observeAllActive(): Flow<List<TransactionEntity>>

    @Transaction
    @Query("SELECT * FROM transactions WHERE isDeleted = 0 AND dateIso LIKE :monthPrefix ORDER BY dateIso DESC, timestampEpochMs DESC")
    fun observeMonthWithSplits(monthPrefix: String): Flow<List<TransactionWithDetails>>

    @Query("SELECT * FROM transactions ORDER BY dateIso DESC, timestampEpochMs DESC")
    suspend fun getAllRaw(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE isDeleted = 0 AND dateIso LIKE :monthPrefix")
    suspend fun getMonthActive(monthPrefix: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tx: TransactionEntity): Long

    @Update
    suspend fun update(tx: TransactionEntity)

    @Query("UPDATE transactions SET isDeleted = 1, deletedAtEpochMs = :ts, updatedAtEpochMs = :ts WHERE id = :id")
    suspend fun softDelete(id: Long, ts: Long = System.currentTimeMillis())

    @Query("UPDATE transactions SET isDeleted = 0, deletedAtEpochMs = NULL, updatedAtEpochMs = :ts WHERE id = :id")
    suspend fun restore(id: Long, ts: Long = System.currentTimeMillis())

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun hardDelete(id: Long)

    @Query("SELECT * FROM transaction_splits WHERE transactionId = :txId")
    suspend fun getSplits(txId: Long): List<TransactionSplitEntity>

    @Query("SELECT * FROM transaction_splits")
    suspend fun getAllSplits(): List<TransactionSplitEntity>

    @Query("DELETE FROM transaction_splits WHERE transactionId = :txId")
    suspend fun deleteSplitsFor(txId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSplits(splits: List<TransactionSplitEntity>)

    @Query("DELETE FROM transactions")
    suspend fun clearAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<TransactionEntity>)
}

@Dao
interface RecurringDao {
    @Query("SELECT * FROM recurring_rules ORDER BY isActive DESC, nextDueDateIso ASC")
    fun observeAll(): Flow<List<RecurringRuleEntity>>

    @Query("SELECT * FROM recurring_rules WHERE isActive = 1")
    suspend fun getActive(): List<RecurringRuleEntity>

    @Query("SELECT * FROM recurring_rules")
    suspend fun getAll(): List<RecurringRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: RecurringRuleEntity): Long

    @Delete
    suspend fun delete(rule: RecurringRuleEntity)

    @Query("DELETE FROM recurring_rules")
    suspend fun clearAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<RecurringRuleEntity>)
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budget_envelopes WHERE monthIso = :monthIso")
    fun observeForMonth(monthIso: String): Flow<List<BudgetEnvelopeEntity>>

    @Query("SELECT * FROM budget_envelopes")
    suspend fun getAll(): List<BudgetEnvelopeEntity>

    @Query("SELECT * FROM budget_envelopes WHERE monthIso = :monthIso AND categoryId = :categoryId LIMIT 1")
    suspend fun getEnvelope(monthIso: String, categoryId: Long): BudgetEnvelopeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(env: BudgetEnvelopeEntity): Long

    @Query("SELECT * FROM budget_transfers WHERE monthIso = :monthIso ORDER BY timestampEpochMs DESC")
    fun observeTransfersForMonth(monthIso: String): Flow<List<BudgetTransferEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransfer(transfer: BudgetTransferEntity): Long

    @Query("DELETE FROM budget_envelopes")
    suspend fun clearAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<BudgetEnvelopeEntity>)
}

@Dao
interface GoalDao {
    @Query("SELECT * FROM goals ORDER BY id ASC")
    fun observeAll(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals")
    suspend fun getAll(): List<GoalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(goal: GoalEntity): Long

    @Delete
    suspend fun delete(goal: GoalEntity)

    @Query("DELETE FROM goals")
    suspend fun clearAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<GoalEntity>)
}

@Dao
interface TagDao {
    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun observeAll(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags")
    suspend fun getAll(): List<TagEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(tag: TagEntity): Long

    @Query("SELECT * FROM tags WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findByName(name: String): TagEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun linkTag(ref: TransactionTagCrossRef)

    @Query("DELETE FROM transaction_tags WHERE transactionId = :txId")
    suspend fun unlinkAll(txId: Long)

    @Query("SELECT * FROM transaction_tags")
    fun observeAllLinks(): Flow<List<TransactionTagCrossRef>>

    @Query("SELECT * FROM transaction_tags")
    suspend fun getAllLinks(): List<TransactionTagCrossRef>
}

@Dao
interface PendingInboxDao {
    @Query("SELECT * FROM pending_inbox WHERE status = 'PENDING' ORDER BY createdAtEpochMs DESC")
    fun observePending(): Flow<List<PendingInboxEntity>>

    @Query("SELECT COUNT(*) FROM pending_inbox WHERE status = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: PendingInboxEntity): Long

    @Query("UPDATE pending_inbox SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String)

    @Query("SELECT * FROM pending_inbox WHERE recurringRuleId = :ruleId AND detectedDateIso = :dateIso LIMIT 1")
    suspend fun findRecurringPending(ruleId: Long, dateIso: String): PendingInboxEntity?
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_log ORDER BY timestampEpochMs DESC LIMIT 200")
    fun observeRecent(): Flow<List<AuditLogEntity>>

    @Insert
    suspend fun insert(entry: AuditLogEntity): Long
}

@Dao
interface IouDao {
    @Query("SELECT * FROM iou_records ORDER BY isSettled ASC, CASE WHEN dueDateIso = '' THEN 1 ELSE 0 END, dueDateIso ASC, id DESC")
    fun observeAll(): Flow<List<IouRecordEntity>>

    @Query("SELECT * FROM iou_records")
    suspend fun getAll(): List<IouRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: IouRecordEntity): Long

    @Delete
    suspend fun delete(item: IouRecordEntity)

    @Query("DELETE FROM iou_records")
    suspend fun clearAll()
}

@Dao
interface LoanDao {
    @Query("SELECT * FROM loan_accounts ORDER BY isClosed ASC, id ASC")
    fun observeAll(): Flow<List<LoanAccountEntity>>

    @Query("SELECT * FROM loan_accounts")
    suspend fun getAll(): List<LoanAccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(loan: LoanAccountEntity): Long

    @Delete
    suspend fun delete(loan: LoanAccountEntity)

    @Query("DELETE FROM loan_accounts")
    suspend fun clearAll()
}

@Dao
interface CreditCardDao {
    @Query("SELECT * FROM credit_cards ORDER BY id ASC")
    fun observeAll(): Flow<List<CreditCardEntity>>

    @Query("SELECT * FROM credit_cards")
    suspend fun getAll(): List<CreditCardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(card: CreditCardEntity): Long

    @Delete
    suspend fun delete(card: CreditCardEntity)

    @Query("DELETE FROM credit_cards")
    suspend fun clearAll()
}
