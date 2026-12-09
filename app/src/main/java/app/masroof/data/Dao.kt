package app.masroof.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MasroofDao {
    // Transactions
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTxn(txn: Txn): Long

    @Update
    suspend fun updateTxn(txn: Txn)

    @Delete
    suspend fun deleteTxn(txn: Txn)

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun txn(id: Long): Txn?

    @Query("SELECT * FROM transactions WHERE id = :id")
    fun txnFlow(id: Long): Flow<Txn?>

    @Query("SELECT * FROM transactions ORDER BY time DESC")
    fun allTxns(): Flow<List<Txn>>

    @Query("SELECT * FROM transactions WHERE time >= :from AND time < :to ORDER BY time DESC")
    fun txnsBetween(from: Long, to: Long): Flow<List<Txn>>

    @Query("SELECT * FROM transactions WHERE time >= :from AND time < :to")
    suspend fun txnsBetweenNow(from: Long, to: Long): List<Txn>

    @Query("SELECT * FROM transactions WHERE needsReview = 1 ORDER BY time DESC")
    fun reviewQueue(): Flow<List<Txn>>

    @Query(
        "SELECT * FROM transactions WHERE amountMinor = :amount AND merchant = :merchant " +
            "AND time BETWEEN :from AND :to LIMIT 1"
    )
    suspend fun findSimilar(amount: Long, merchant: String, from: Long, to: Long): Txn?

    @Query("SELECT * FROM transactions WHERE amountMinor = :amount AND time BETWEEN :from AND :to LIMIT 1")
    suspend fun findSameAmount(amount: Long, from: Long, to: Long): Txn?

    @Query("UPDATE transactions SET categoryId = :categoryId WHERE merchant = :merchant AND categoryId IS NULL")
    suspend fun fillCategoryForMerchant(merchant: String, categoryId: Long)

    @Query("SELECT * FROM transactions WHERE time >= :from AND kind = 'EXPENSE'")
    suspend fun expensesSince(from: Long): List<Txn>

    // Categories
    @Query("SELECT * FROM categories ORDER BY sort, id")
    fun categories(): Flow<List<Category>>

    @Query("SELECT * FROM categories ORDER BY sort, id")
    suspend fun categoriesNow(): List<Category>

    @Query("SELECT * FROM categories WHERE id = :id")
    fun categoryFlow(id: Long): Flow<Category?>

    @Insert
    suspend fun insertCategory(c: Category): Long

    @Update
    suspend fun updateCategory(c: Category)

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun categoryCount(): Int

    // Rules
    @Query("SELECT * FROM rules ORDER BY source, pattern")
    fun rules(): Flow<List<Rule>>

    @Query("SELECT * FROM rules")
    suspend fun rulesNow(): List<Rule>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putRule(rule: Rule)

    @Delete
    suspend fun deleteRule(rule: Rule)

    // Accounts
    @Query("SELECT * FROM accounts ORDER BY parsedCount DESC")
    fun accounts(): Flow<List<Account>>

    @Query("SELECT * FROM accounts WHERE sender = :sender")
    suspend fun account(sender: String): Account?

    @Upsert
    suspend fun upsertAccount(a: Account)

    // Templates
    /** Templates for this sender plus the ones that apply to any app (sender "*"). */
    @Query("SELECT * FROM templates WHERE sender = :sender OR sender = '*' ORDER BY sender = '*'")
    suspend fun templatesFor(sender: String): List<BankTemplate>

    @Query("SELECT * FROM templates ORDER BY id DESC")
    fun templates(): Flow<List<BankTemplate>>

    @Query("DELETE FROM templates WHERE id = :id")
    suspend fun deleteTemplate(id: Long)

    // Deleting an account
    @Query("DELETE FROM accounts WHERE sender = :sender")
    suspend fun deleteAccount(sender: String)

    @Query("DELETE FROM templates WHERE sender = :sender")
    suspend fun deleteTemplatesFor(sender: String)

    @Query("DELETE FROM unread_sms WHERE sender = :sender")
    suspend fun deleteUnreadFor(sender: String)

    @Query("DELETE FROM transactions WHERE sender = :sender")
    suspend fun deleteTxnsFor(sender: String)

    @Query("SELECT COUNT(*) FROM transactions WHERE sender = :sender")
    suspend fun countTxnsFor(sender: String): Int

    @Query("SELECT * FROM unread_sms ORDER BY time DESC LIMIT 30")
    suspend fun recentUnread(): List<UnreadSms>

    @Insert
    suspend fun insertTemplate(t: BankTemplate): Long

    // Unreadable messages
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUnread(u: UnreadSms): Long

    @Query("SELECT * FROM unread_sms WHERE sender = :sender ORDER BY time DESC")
    suspend fun unreadFor(sender: String): List<UnreadSms>

    @Query("DELETE FROM unread_sms WHERE id = :id")
    suspend fun deleteUnread(id: Long)

    // Smart rules
    @Query("SELECT * FROM smart_rules ORDER BY id")
    fun smartRules(): Flow<List<SmartRule>>

    @Query("SELECT * FROM smart_rules WHERE enabled = 1")
    suspend fun smartRulesNow(): List<SmartRule>

    @Upsert
    suspend fun putSmartRule(r: SmartRule)

    @Delete
    suspend fun deleteSmartRule(r: SmartRule)

    // Category editing
    @Delete
    suspend fun deleteCategory(c: Category)

    @Query("UPDATE transactions SET categoryId = :to WHERE categoryId = :from")
    suspend fun moveTxns(from: Long, to: Long)

    @Query("UPDATE rules SET categoryId = :to WHERE categoryId = :from")
    suspend fun moveRules(from: Long, to: Long)

    @Query("UPDATE categories SET parentId = NULL WHERE parentId = :id")
    suspend fun detachChildren(id: Long)

    // Goals
    @Query("SELECT * FROM goals ORDER BY sort, id")
    fun goals(): Flow<List<Goal>>

    @Query("SELECT * FROM goals ORDER BY sort, id")
    suspend fun goalsNow(): List<Goal>

    @Upsert
    suspend fun putGoal(g: Goal)

    @Delete
    suspend fun deleteGoal(g: Goal)

    // Bills
    @Query("SELECT * FROM bills WHERE dismissed = 0 ORDER BY confirmed, dayOfMonth")
    fun bills(): Flow<List<Bill>>

    @Query("SELECT * FROM bills")
    suspend fun billsNow(): List<Bill>

    @Upsert
    suspend fun putBill(b: Bill)

    @Delete
    suspend fun deleteBill(b: Bill)

    // Seasons
    @Query("SELECT * FROM seasons ORDER BY id")
    fun seasons(): Flow<List<SeasonPlan>>

    @Query("SELECT COUNT(*) FROM seasons")
    suspend fun seasonCount(): Int

    @Upsert
    suspend fun putSeason(s: SeasonPlan)

    // Backup
    @Query("SELECT * FROM transactions")
    suspend fun allTxnsNow(): List<Txn>

    @Query("SELECT * FROM accounts")
    suspend fun accountsNow(): List<Account>

    @Query("SELECT * FROM templates")
    suspend fun templatesNow(): List<BankTemplate>

    @Query("SELECT * FROM seasons")
    suspend fun seasonsNow(): List<SeasonPlan>

    @Query("SELECT * FROM smart_rules")
    suspend fun allSmartRulesNow(): List<SmartRule>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun restoreTxns(list: List<Txn>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun restoreCategories(list: List<Category>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun restoreRules(list: List<Rule>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun restoreAccounts(list: List<Account>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun restoreTemplates(list: List<BankTemplate>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun restoreGoals(list: List<Goal>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun restoreBills(list: List<Bill>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun restoreSeasons(list: List<SeasonPlan>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun restoreSmartRules(list: List<SmartRule>)

    @Query("SELECT * FROM transactions WHERE kind = 'SENT_HOME' ORDER BY time DESC")
    fun sentHome(): Flow<List<Txn>>

    @Query("SELECT * FROM transactions WHERE time >= :from ORDER BY time DESC")
    fun txnsSince(from: Long): Flow<List<Txn>>
}
