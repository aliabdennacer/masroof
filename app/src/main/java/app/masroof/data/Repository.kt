package app.masroof.data

import app.masroof.sms.Parsed
import app.masroof.sms.SmsParser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** The current budget cycle, from one payday to the next. */
data class Cycle(val start: LocalDate, val end: LocalDate) {
    val startMillis: Long get() = start.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val endMillis: Long get() = end.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    fun daysLeft(today: LocalDate = LocalDate.now()): Long = maxOf(1, ChronoUnit.DAYS.between(today, end))
}

data class IngestResult(val txn: Txn?, val categoryName: String?)

class Repository(val dao: MasroofDao, val settings: Settings) {
    private val ingestLock = Mutex()

    // ---------- Setup ----------

    suspend fun seedIfEmpty() {
        if (dao.categoryCount() > 0) return
        DefaultData.categories.forEachIndexed { index, seed ->
            val id = dao.insertCategory(
                Category(name = seed.name, nameAr = seed.nameAr, color = seed.color, sort = index, key = seed.key, icon = seed.icon)
            )
            seed.keywords.forEach { dao.putRule(Rule(pattern = it, categoryId = id, source = RuleSource.BUILT_IN)) }
        }
    }

    // ---------- Cycle maths ----------

    fun cycle(today: LocalDate = LocalDate.now(), payday: Int = settings.prefs.value.payday): Cycle {
        val p = settings.prefs.value
        if (p.cycleType == 1) {
            // Weekly: starts on the chosen weekday.
            val back = ((today.dayOfWeek.value - p.weekStart) % 7 + 7) % 7
            val start = today.minusDays(back.toLong())
            return Cycle(start, start.plusDays(7))
        }
        if (p.cycleType == 2) {
            // Every two weeks from a known payday.
            val anchor = LocalDate.ofEpochDay(if (p.biweeklyAnchor > 0) p.biweeklyAnchor else today.toEpochDay())
            val diff = Math.floorMod(today.toEpochDay() - anchor.toEpochDay(), 14L)
            val start = today.minusDays(diff)
            return Cycle(start, start.plusDays(14))
        }
        fun paydayIn(month: LocalDate): LocalDate {
            val len = month.lengthOfMonth()
            val day = if (payday >= 29) len else minOf(payday, len)
            return month.withDayOfMonth(day)
        }
        val thisMonth = paydayIn(today.withDayOfMonth(1))
        val start = if (!today.isBefore(thisMonth)) thisMonth else paydayIn(today.minusMonths(1).withDayOfMonth(1))
        val end = paydayIn(start.plusMonths(1).withDayOfMonth(1))
        return Cycle(start, end)
    }

    // ---------- Reading ----------

    fun txnsInCycle(c: Cycle): Flow<List<Txn>> = dao.txnsBetween(c.startMillis, c.endMillis)

    /** Spending that counts against the budget: expenses minus refunds. */
    fun spent(txns: List<Txn>): Long = txns.sumOf {
        when (it.kind) {
            TxnKind.EXPENSE -> it.countedMinor
            TxnKind.REFUND -> -it.countedMinor
            else -> 0L
        }
    }

    fun spentByCategory(txns: List<Txn>): Map<Long?, Long> =
        txns.groupBy { it.categoryId }.mapValues { (_, list) -> spent(list) }

    /** Average monthly spending over the last 90 days, used to suggest a budget. */
    suspend fun averageMonthlySpend(): Long {
        val from = System.currentTimeMillis() - 90L * 24 * 3600 * 1000
        val list = dao.expensesSince(from)
        return if (list.isEmpty()) 0 else list.sumOf { it.countedMinor } / 3
    }

    // ---------- Writing ----------

    /** Turns an incoming SMS into a transaction (or remembers it as unreadable). */
    suspend fun ingestSms(sender: String, body: String, time: Long): IngestResult = ingestLock.withLock {
        val key = sender.trim()
        val account = dao.account(key)
        val templates = dao.templatesFor(key)
        val parsed = if (settings.prefs.value.onlyTemplates) SmsParser.parseTemplates(body, templates) else SmsParser.parse(body, templates)

        if (parsed == null) {
            if (SmsParser.isLikelyFinancial(body)) {
                val inserted = dao.insertUnread(UnreadSms(sender = key, body = body, time = time))
                if (inserted > 0) {
                    val a = account ?: Account(sender = key, displayName = prettySender(key))
                    dao.upsertAccount(a.copy(unreadableCount = a.unreadableCount + 1, lastSeen = maxOf(a.lastSeen, time)))
                }
            }
            return IngestResult(null, null)
        }

        val a = account ?: Account(sender = key, displayName = prettySender(key))
        if (!a.enabled) return IngestResult(null, null)

        // The same purchase may already have come in through its notification.
        dao.findSameAmount(parsed.amountMinor, time - 180_000, time + 180_000)
            ?.takeIf { it.smsKey?.startsWith("n|") == true }?.let { return IngestResult(null, null) }
        val txn = buildTxn(key, body, time, parsed)
        val id = dao.insertTxn(txn)
        if (id <= 0) return IngestResult(null, null) // already imported
        dao.upsertAccount(a.copy(parsedCount = a.parsedCount + 1, lastSeen = maxOf(a.lastSeen, time)))
        val saved = txn.copy(id = id)
        afterNewTxn(saved)
        val catName = saved.categoryId?.let { cid -> dao.categoriesNow().firstOrNull { it.id == cid }?.name }
        IngestResult(saved, catName)
    }

    /**
     * Same as [ingestSms] but for a notification (Messages app, Google Wallet, bank apps).
     * Skips it when the same purchase was already added from the SMS itself.
     */
    suspend fun ingestNotification(
        sender: String, title: String, body: String, time: Long, key: String, assumePurchase: Boolean,
        templatesOnly: Boolean = false,
    ): IngestResult = ingestLock.withLock {
        val acc = sender.trim()
        val account = dao.account(acc)
        val templates = dao.templatesFor(acc)
        // Strict mode, or a source like email and shopping apps: only saved templates count.
        val strict = templatesOnly || settings.prefs.value.onlyTemplates
        var parsed = SmsParser.parseTemplates(body, templates) ?: SmsParser.parseTemplates("$title. $body", templates)
        if (parsed == null && !strict) {
            parsed = SmsParser.parse(body, emptyList()) ?: SmsParser.parse("$title. $body", emptyList())
        }
        if (parsed == null && assumePurchase && !strict && !SmsParser.looksPromotional("$title $body")) {
            val amount = SmsParser.firstAmount("$title $body")
            if (amount != null) {
                val merchant = title.takeIf { t -> t.isNotBlank() && SmsParser.firstAmount(t) == null }
                parsed = Parsed(TxnKind.EXPENSE, amount.first, amount.second, merchant?.let(SmsParser::cleanMerchant), null, confident = merchant != null)
            }
        }
        if (parsed == null) {
            if (!templatesOnly && SmsParser.isLikelyFinancial(body) && !SmsParser.looksPromotional("$title $body")) {
                val inserted = dao.insertUnread(UnreadSms(sender = acc, body = body, time = time))
                if (inserted > 0) {
                    val a = account ?: Account(sender = acc, displayName = prettySender(acc))
                    dao.upsertAccount(a.copy(unreadableCount = a.unreadableCount + 1, lastSeen = maxOf(a.lastSeen, time)))
                }
            }
            return IngestResult(null, null)
        }
        val a = account ?: Account(sender = acc, displayName = prettySender(acc))
        if (!a.enabled) return IngestResult(null, null)

        val p = parsed
        val merchant = p.merchant ?: prettySender(acc)
        // Already added from the SMS, or the notification was just updated.
        if (dao.findSameAmount(p.amountMinor, time - 180_000, time + 180_000) != null) return IngestResult(null, null)

        val txn = buildTxn(acc, body, time, p).copy(merchant = merchant, smsKey = "n|$key|${p.amountMinor}")
        val id = dao.insertTxn(txn)
        if (id <= 0) return IngestResult(null, null)
        dao.upsertAccount(a.copy(parsedCount = a.parsedCount + 1, lastSeen = maxOf(a.lastSeen, time)))
        val saved = txn.copy(id = id)
        afterNewTxn(saved)
        val catName = saved.categoryId?.let { cid -> dao.categoriesNow().firstOrNull { it.id == cid }?.name }
        IngestResult(saved, catName)
    }

    private suspend fun buildTxn(sender: String, body: String, time: Long, p: Parsed): Txn {
        val merchant = p.merchant ?: prettySender(sender)
        val categoryId = if (p.kind == TxnKind.EXPENSE || p.kind == TxnKind.REFUND) categoryFor(merchant) else null
        val duplicate = p.kind == TxnKind.EXPENSE &&
            dao.findSimilar(p.amountMinor, merchant, time - 120_000, time + 120_000) != null
        val reason = when {
            p.currency != settings.prefs.value.currency -> ReviewReason.FOREIGN_CURRENCY
            duplicate -> ReviewReason.MAYBE_DUPLICATE
            p.kind == TxnKind.TRANSFER && !settings.prefs.value.ignoreOwnTransfers -> ReviewReason.MAYBE_TRANSFER
            p.kind == TxnKind.TRANSFER && p.merchant != null -> ReviewReason.MAYBE_TRANSFER
            (p.kind == TxnKind.EXPENSE || p.kind == TxnKind.REFUND) && categoryId == null -> ReviewReason.UNKNOWN_CATEGORY
            else -> null
        }
        return applySmartRules(
            Txn(
                amountMinor = p.amountMinor,
                currency = p.currency,
                merchant = merchant,
                categoryId = categoryId,
                kind = p.kind,
                sender = sender,
                card = p.card,
                time = time,
                rawText = body,
                smsKey = "$sender|${time / 1000}|${p.amountMinor}",
                needsReview = reason != null,
                reviewReason = reason,
            )
        )
    }

    /** Runs the user's own if/then rules over a new purchase. */
    suspend fun applySmartRules(t: Txn): Txn {
        var out = t
        val day = dayOf(t.time).dayOfWeek.value
        for (r in dao.smartRulesNow()) {
            if (r.merchantContains != null && !t.merchant.contains(r.merchantContains, ignoreCase = true)) continue
            if (r.minMinor != null && t.amountMinor < r.minMinor) continue
            if (r.maxMinor != null && t.amountMinor > r.maxMinor) continue
            if (r.dayOfWeek != null && r.dayOfWeek != day) continue
            if (r.sender != null && !r.sender.equals(t.sender, ignoreCase = true)) continue
            if (r.setCategoryId != null) {
                out = out.copy(categoryId = r.setCategoryId)
                if (out.reviewReason == ReviewReason.UNKNOWN_CATEGORY) out = out.copy(needsReview = false, reviewReason = null)
            }
            if (r.setKind != null) {
                out = out.copy(kind = r.setKind)
                if (out.reviewReason == ReviewReason.MAYBE_TRANSFER || out.reviewReason == ReviewReason.UNKNOWN_CATEGORY)
                    out = out.copy(needsReview = false, reviewReason = null)
            }
            if (!r.addTag.isNullOrBlank()) {
                val tags = (out.tagList + r.addTag.trim().removePrefix("#")).distinct()
                out = out.copy(tags = tags.joinToString(","))
            }
        }
        return out
    }

    /** Things that happen after any new purchase: round-ups and bill matching. */
    suspend fun afterNewTxn(t: Txn) {
        if (t.kind != TxnKind.EXPENSE) return
        val prefs = settings.prefs.value
        if (prefs.roundUpGoal > 0) {
            val step = 500L
            val extra = (step - t.amountMinor % step) % step
            if (extra > 0) dao.goalsNow().firstOrNull { it.id == prefs.roundUpGoal }?.let {
                dao.putGoal(it.copy(savedMinor = it.savedMinor + extra))
            }
        }
        val key = t.merchant.uppercase()
        dao.billsNow().firstOrNull { it.confirmed && it.merchantKey != null && key.contains(it.merchantKey) }?.let { b ->
            if (t.amountMinor > b.amountMinor) dao.putBill(b.copy(previousMinor = b.amountMinor, amountMinor = t.amountMinor))
        }
    }

    /** Rules set by the user win over learned ones, which win over built-in keywords. */
    suspend fun categoryFor(merchant: String): Long? {
        val m = merchant.uppercase()
        return dao.rulesNow()
            .filter { m.contains(it.pattern.uppercase()) }
            .sortedWith(compareBy<Rule> { it.source != RuleSource.USER }.thenBy { it.source != RuleSource.LEARNED }
                .thenByDescending { it.pattern.length })
            .firstOrNull()?.categoryId
    }

    suspend fun addManual(
        amountMinor: Long, merchant: String, categoryId: Long?, time: Long = System.currentTimeMillis(),
        account: String? = null, tags: String = "", note: String? = null,
    ): Long {
        val t = applySmartRules(
            Txn(amountMinor = amountMinor, currency = settings.prefs.value.currency, merchant = merchant.ifBlank { "Cash" },
                categoryId = categoryId, kind = TxnKind.EXPENSE, time = time, sender = account, tags = tags, note = note)
        )
        val id = dao.insertTxn(t)
        afterNewTxn(t.copy(id = id))
        return id
    }

    /** The budget for this cycle after any overspending carried over. */
    fun effectiveBudget(): Long = settings.prefs.value.let {
        val adjust = if (it.carryCycleDay == cycle().start.toEpochDay()) it.carryOverMinor else 0L
        maxOf(0, it.budgetMinor - adjust)
    }

    /** Sets the category; with [remember] every future purchase at this shop goes there too. */
    suspend fun setCategory(txn: Txn, categoryId: Long, remember: Boolean) {
        dao.updateTxn(txn.copy(categoryId = categoryId, needsReview = false, reviewReason = null))
        if (remember) {
            val pattern = txn.merchant.uppercase().trim()
            if (pattern.length >= 2) {
                dao.putRule(Rule(pattern = pattern, categoryId = categoryId, source = RuleSource.LEARNED))
                dao.fillCategoryForMerchant(txn.merchant, categoryId)
            }
        }
    }

    /** Removes an account, its learned formats and unread messages; purchases only if asked. */
    suspend fun deleteAccount(sender: String, withPurchases: Boolean) {
        if (withPurchases) dao.deleteTxnsFor(sender)
        dao.deleteTemplatesFor(sender)
        dao.deleteUnreadFor(sender)
        dao.deleteAccount(sender)
    }

    suspend fun setKind(txn: Txn, kind: TxnKind) =
        dao.updateTxn(txn.copy(kind = kind, needsReview = false, reviewReason = null))

    suspend fun resolve(txn: Txn) = dao.updateTxn(txn.copy(needsReview = false, reviewReason = null))

    suspend fun convertToQar(txn: Txn, qarMinor: Long) =
        dao.updateTxn(txn.copy(amountMinor = qarMinor, currency = settings.prefs.value.currency, needsReview = false, reviewReason = null,
            note = listOfNotNull(txn.note, "Converted from ${txn.currency}").joinToString(" · ")))

    suspend fun setShare(txn: Txn, shareMinor: Long?) = dao.updateTxn(txn.copy(myShareMinor = shareMinor))

    companion object {
        fun prettySender(sender: String): String {
            val s = sender.trim()
            return if (s.length <= 4) s.uppercase()
            else s.replace(Regex("([a-z])([A-Z])"), "$1 $2").replace('-', ' ').replace('_', ' ')
        }

        fun dayOf(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    }
}
