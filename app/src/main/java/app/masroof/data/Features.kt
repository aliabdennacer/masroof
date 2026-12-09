package app.masroof.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * Search that understands everyday words, in English and Arabic:
 * "coffee last week", "over 200", "talabat this month", "#trip", "أكثر من 100 أمس".
 */
data class SearchQuery(
    val words: List<String>,
    val from: Long? = null,
    val to: Long? = null,
    val minMinor: Long? = null,
    val maxMinor: Long? = null,
    val tags: List<String> = emptyList(),
) {
    fun matches(t: Txn, cats: List<Category>): Boolean {
        if (from != null && t.time < from) return false
        if (to != null && t.time >= to) return false
        if (minMinor != null && t.amountMinor < minMinor) return false
        if (maxMinor != null && t.amountMinor > maxMinor) return false
        if (tags.isNotEmpty() && tags.none { tag -> t.tagList.any { it.equals(tag, ignoreCase = true) } }) return false
        if (words.isEmpty()) return true
        val cat = cats.firstOrNull { it.id == t.categoryId }
        val hay = listOfNotNull(t.merchant, cat?.name, cat?.nameAr, t.note, t.sender, t.tags).joinToString(" ").lowercase()
        return words.all { w -> hay.contains(w) || synonyms[w]?.any { hay.contains(it) } == true }
    }

    val isEmpty: Boolean get() = words.isEmpty() && from == null && to == null && minMinor == null && maxMinor == null && tags.isEmpty()

    companion object {
        private val synonyms = mapOf(
            "coffee" to listOf("starbucks", "costa", "cafe", "karak", "tim hortons", "قهوة"),
            "قهوة" to listOf("starbucks", "costa", "cafe", "karak", "coffee"),
            "food" to listOf("talabat", "snoonu", "restaurant", "مطاعم", "food & dining"),
            "fuel" to listOf("woqod", "petrol", "وقود"),
            "groceries" to listOf("carrefour", "lulu", "monoprix", "بقالة"),
        )

        fun parse(input: String, today: LocalDate = LocalDate.now()): SearchQuery {
            val zone = ZoneId.systemDefault()
            fun ms(d: LocalDate) = d.atStartOfDay(zone).toInstant().toEpochMilli()
            var text = " " + input.lowercase().trim() + " "
            var from: Long? = null
            var to: Long? = null
            var min: Long? = null
            var max: Long? = null

            fun range(phrases: List<String>, start: LocalDate, end: LocalDate) {
                for (ph in phrases) if (text.contains(" $ph ")) {
                    from = ms(start); to = ms(end); text = text.replace(" $ph ", " ")
                }
            }
            val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SATURDAY))
            range(listOf("today", "اليوم"), today, today.plusDays(1))
            range(listOf("yesterday", "أمس", "امس"), today.minusDays(1), today)
            range(listOf("this week", "هذا الأسبوع", "هذا الاسبوع"), weekStart, today.plusDays(1))
            range(listOf("last week", "الأسبوع الماضي", "الاسبوع الماضي"), weekStart.minusDays(7), weekStart)
            range(listOf("this month", "هذا الشهر"), today.withDayOfMonth(1), today.plusDays(1))
            range(listOf("last month", "الشهر الماضي"), today.minusMonths(1).withDayOfMonth(1), today.withDayOfMonth(1))
            range(listOf("this year", "هذه السنة", "هذا العام"), today.withDayOfYear(1), today.plusDays(1))
            // Month names: "november", "نوفمبر".
            val months = listOf(
                "january" to "يناير", "february" to "فبراير", "march" to "مارس", "april" to "أبريل", "may" to "مايو", "june" to "يونيو",
                "july" to "يوليو", "august" to "أغسطس", "september" to "سبتمبر", "october" to "أكتوبر", "november" to "نوفمبر", "december" to "ديسمبر",
            )
            months.forEachIndexed { i, (en, ar) ->
                var year = today.year
                if (i + 1 > today.monthValue) year -= 1
                val start = LocalDate.of(year, i + 1, 1)
                range(listOf("in $en", en, "في $ar", ar), start, start.plusMonths(1))
            }

            val num = "([0-9][0-9,]*(?:\\.[0-9]+)?)"
            fun take(regex: String): Long? {
                val m = Regex(regex).find(text) ?: return null
                text = text.replace(m.value, " ")
                return m.groupValues[1].replace(",", "").toBigDecimalOrNull()?.movePointRight(2)?.toLong()
            }
            min = take("(?:over|more than|above|>|أكثر من|فوق)\\s*$num")
            max = take("(?:under|less than|below|<|أقل من|تحت)\\s*$num")

            val tagHits = Regex("#([\\p{L}0-9_-]+)").findAll(text).map { it.groupValues[1] }.toList()
            tagHits.forEach { text = text.replace("#$it", " ") }

            val stop = setOf("how", "much", "did", "i", "spend", "spent", "on", "at", "in", "the", "my", "for", "كم", "صرفت", "على", "في", "من")
            val words = text.split(Regex("[\\s?.,!؟]+")).map { it.trim() }.filter { it.length > 1 && it !in stop }
            return SearchQuery(words, from, to, min, max, tagHits)
        }
    }
}

/** Spending that counts: expenses minus refunds (my share when split). */
fun spentOf(list: List<Txn>): Long = list.sumOf {
    when (it.kind) {
        TxnKind.EXPENSE -> it.countedMinor
        TxnKind.REFUND -> -it.countedMinor
        else -> 0L
    }
}

data class Answer(val totalMinor: Long, val count: Int, val top: List<Pair<String, Long>>)

/** "Ask your money": a plain answer worked out on the phone. */
fun answer(question: String, all: List<Txn>, cats: List<Category>): Answer {
    val q = SearchQuery.parse(question)
    val hits = all.filter { (it.kind == TxnKind.EXPENSE || it.kind == TxnKind.REFUND) && q.matches(it, cats) }
    val total = spentOf(hits)
    val top = hits.groupBy { it.merchant }.mapValues { (_, l) -> spentOf(l) }.toList().sortedByDescending { it.second }.take(3)
    return Answer(total, hits.count { it.kind == TxnKind.EXPENSE }, top)
}

/** Finds shops charged a similar amount about a month apart: likely subscriptions. */
suspend fun Repository.detectSubscriptions() {
    val since = System.currentTimeMillis() - 100L * 24 * 3600 * 1000
    val existing = dao.billsNow().mapNotNull { it.merchantKey }.toSet()
    dao.expensesSince(since).groupBy { it.merchant.uppercase().trim() }.forEach { (key, list) ->
        if (key in existing || list.size < 2) return@forEach
        val sorted = list.sortedBy { it.time }
        val pairs = sorted.zipWithNext()
        val monthly = pairs.any { (a, b) ->
            val days = (b.time - a.time) / (24L * 3600 * 1000)
            val close = kotlin.math.abs(a.amountMinor - b.amountMinor) <= maxOf(a.amountMinor, b.amountMinor) / 10
            days in 25..35 && close
        }
        if (monthly) {
            val last = sorted.last()
            dao.putBill(
                Bill(
                    name = last.merchant, amountMinor = last.amountMinor, dayOfMonth = Repository.dayOf(last.time).dayOfMonth,
                    categoryId = last.categoryId, subscription = true, merchantKey = key, confirmed = false,
                )
            )
        }
    }
}

/** Default seasonal pots, created once. */
suspend fun Repository.seedSeasons() {
    if (dao.seasonCount() > 0) return
    listOf(
        SeasonPlan(key = "ramadan", name = "Ramadan", nameAr = "رمضان", totalMinor = 450000,
            lines = "Iftar groceries=180000;Charity & sadaqah=100000;Family gatherings=90000;Suhoor & delivery=80000"),
        SeasonPlan(key = "eid", name = "Eid", nameAr = "العيد", totalMinor = 300000,
            lines = "Eidiya for kids=100000;Clothes=120000;Gifts=50000;Outings=30000"),
        SeasonPlan(key = "summer", name = "Summer travel", nameAr = "سفر الصيف", totalMinor = 900000,
            lines = "Flights=450000;Stay=250000;Spending abroad=150000;Gifts to bring back=50000"),
        SeasonPlan(key = "school", name = "Back to school", nameAr = "العودة للمدارس", totalMinor = 250000,
            lines = "Fees instalment=150000;Uniforms=40000;Books & bags=40000;Transport=20000"),
    ).forEach { dao.putSeason(it) }
}

data class ZakatResult(val totalMinor: Long, val dueMinor: Long, val nisabMinor: Long?, val aboveNisab: Boolean?)

/** 2.5% of zakatable wealth; nisab is 85 g of gold at the price the user enters. */
suspend fun Repository.zakat(): ZakatResult {
    val p = settings.prefs.value
    val goals = dao.goalsNow().sumOf { it.savedMinor }
    val total = p.zakatCashMinor + goals + p.zakatGoldMinor + p.zakatOwedToMeMinor - p.zakatDebtsMinor
    val nisab = if (p.goldPricePerGramMinor > 0) p.goldPricePerGramMinor * 85 else null
    val above = nisab?.let { total >= it }
    val due = if (above == false) 0 else maxOf(0, total) * 25 / 1000
    return ZakatResult(total, due, nisab, above)
}
