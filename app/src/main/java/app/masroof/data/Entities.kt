package app.masroof.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** What a money movement means for the budget. */
enum class TxnKind { EXPENSE, REFUND, TRANSFER, INCOME, SENT_HOME, IGNORED }

/** Why the app wants the user to look at a transaction. */
enum class ReviewReason { UNKNOWN_CATEGORY, MAYBE_TRANSFER, MAYBE_DUPLICATE, FOREIGN_CURRENCY }

enum class RuleSource { BUILT_IN, USER, LEARNED }

/** Amounts are stored in minor units (fils, 1/100 of a riyal) to avoid rounding errors. */
@Entity(
    tableName = "transactions",
    indices = [Index(value = ["smsKey"], unique = true), Index(value = ["time"])]
)
data class Txn(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountMinor: Long,
    val currency: String = "QAR",
    val merchant: String,
    val categoryId: Long? = null,
    val kind: TxnKind = TxnKind.EXPENSE,
    val sender: String? = null,
    val card: String? = null,
    val time: Long,
    val rawText: String? = null,
    val smsKey: String? = null,
    val needsReview: Boolean = false,
    val reviewReason: ReviewReason? = null,
    val note: String? = null,
    /** When a purchase was split, only this share counts against the budget. */
    val myShareMinor: Long? = null,
) {
    val countedMinor: Long get() = myShareMinor ?: amountMinor
}

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val nameAr: String,
    val color: Long,
    /** Monthly limit in fils. 0 means no limit for this category. */
    val limitMinor: Long = 0,
    val sort: Int = 0,
    val key: String? = null,
)

/** "If the merchant contains [pattern], file it under [categoryId]." */
@Entity(tableName = "rules", indices = [Index(value = ["pattern"], unique = true)])
data class Rule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pattern: String,
    val categoryId: Long,
    val source: RuleSource = RuleSource.USER,
)

/** A bank (SMS sender) the app has seen messages from. */
@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey val sender: String,
    val displayName: String,
    val enabled: Boolean = true,
    val parsedCount: Int = 0,
    val unreadableCount: Int = 0,
    val lastSeen: Long = 0,
)

/**
 * A learned SMS format for one bank. [regex] has numbered groups; the *Group fields
 * say which group holds which value (0 = not captured).
 */
@Entity(tableName = "templates")
data class BankTemplate(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sender: String,
    val regex: String,
    val kind: TxnKind,
    val amountGroup: Int,
    val merchantGroup: Int,
    val cardGroup: Int,
    val sample: String,
)

/** A message that looked financial but could not be read; used to teach a template. */
@Entity(tableName = "unread_sms", indices = [Index(value = ["sender", "time"], unique = true)])
data class UnreadSms(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sender: String,
    val body: String,
    val time: Long,
)
