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
    @Query("SELECT * FROM templates WHERE sender = :sender")
    suspend fun templatesFor(sender: String): List<BankTemplate>

    @Insert
    suspend fun insertTemplate(t: BankTemplate): Long

    // Unreadable messages
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUnread(u: UnreadSms): Long

    @Query("SELECT * FROM unread_sms WHERE sender = :sender ORDER BY time DESC")
    suspend fun unreadFor(sender: String): List<UnreadSms>

    @Query("DELETE FROM unread_sms WHERE id = :id")
    suspend fun deleteUnread(id: Long)
}
