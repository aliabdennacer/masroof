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
    val currency: String = app.masroof.ui.Money.defaultCurrency,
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
    /** Comma-separated tags without '#', e.g. "trip-spain,work". */
    val tags: String = "",
    /** Household: who paid. null means me. */
    val paidBy: String? = null,
    /** Split: what others owe for this purchase, "Omar=7076;Yousef=7077" in fils. */
    val owed: String = "",
) {
    val owedMap: Map<String, Long>
        get() = owed.split(';').mapNotNull { p ->
            val i = p.indexOf('='); if (i <= 0) null else p.substring(0, i) to (p.substring(i + 1).toLongOrNull() ?: 0L)
        }.toMap()

    val tagList: List<String> get() = tags.split(',').map { it.trim() }.filter { it.isNotEmpty() }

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
    /** Icon name from [app.masroof.ui.CategoryIcons]. */
    val icon: String = "other",
    /** Set for sub-categories, e.g. Food › Delivery. */
    val parentId: Long? = null,
    /** Hidden categories still count in budgets but don't show in lists. */
    val hidden: Boolean = false,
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
    /** BANK (read from messages), CASH or WALLET (added by hand). */
    val kind: String = "BANK",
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

/**
 * A rule the user builds: "if the shop contains X / amount is between A and B /
 * it's on day D / it came from bank S, then set the category, kind or tag".
 */
@Entity(tableName = "smart_rules")
data class SmartRule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val merchantContains: String? = null,
    val minMinor: Long? = null,
    val maxMinor: Long? = null,
    /** 1 = Monday … 7 = Sunday. */
    val dayOfWeek: Int? = null,
    val sender: String? = null,
    val setCategoryId: Long? = null,
    val setKind: TxnKind? = null,
    val addTag: String? = null,
    val enabled: Boolean = true,
)

@Entity(tableName = "goals")
data class Goal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val icon: String = "plane",
    val targetMinor: Long,
    val savedMinor: Long = 0,
    /** Deadline as epoch day, or null for no date. */
    val deadlineDay: Long? = null,
    val sort: Int = 0,
)

/** A bill or subscription that repeats every month. */
@Entity(tableName = "bills")
data class Bill(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amountMinor: Long,
    val dayOfMonth: Int,
    val categoryId: Long? = null,
    val subscription: Boolean = false,
    /** Upper-case shop name used to recognise its payment. */
    val merchantKey: String? = null,
    /** Previous amount, to flag price rises. */
    val previousMinor: Long? = null,
    val dismissed: Boolean = false,
    /** false while it's only a suggestion ("New subscription spotted"). */
    val confirmed: Boolean = true,
)

/** A pot for a big season: Ramadan, Eid, summer travel, back to school, or custom. */
@Entity(tableName = "seasons")
data class SeasonPlan(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val key: String,
    val name: String,
    val nameAr: String,
    val totalMinor: Long,
    val savedMinor: Long = 0,
    /** "Iftar groceries=180000;Charity=100000" in fils. */
    val lines: String = "",
    /** Epoch day the season starts, or null if not set. */
    val startDay: Long? = null,
) {
    val lineList: List<Pair<String, Long>>
        get() = lines.split(';').mapNotNull { p ->
            val i = p.lastIndexOf('='); if (i <= 0) null else p.substring(0, i) to (p.substring(i + 1).toLongOrNull() ?: 0L)
        }
}
