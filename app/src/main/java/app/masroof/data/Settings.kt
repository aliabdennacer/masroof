package app.masroof.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Prefs(
    val onboarded: Boolean = false,
    /** Day of the month the salary arrives, 1..28, or 31 for "last day". */
    val payday: Int = 1,
    val salaryMinor: Long = 0,
    /** Budget for one cycle (a month, a week or two weeks), in fils. */
    val budgetMinor: Long = 0,
    val notifyPurchases: Boolean = true,
    val hideAmounts: Boolean = false,
    val ignoreOwnTransfers: Boolean = true,
    /** When on, only messages matching a saved template count. */
    val onlyTemplates: Boolean = false,
    /** Transaction swipe actions: delete, edit, details, ignore or none. */
    val swipeLeft: String = "delete",
    val swipeRight: String = "edit",
    val swipeFull: Boolean = false,
    /** 0 = follow the phone, 1 = light, 2 = dark. */
    val themeMode: Int = 0,
    val accent: String = "lime",
    val budgetWarnings: Boolean = true,
    val dailySummary: Boolean = false,
    val summaryHour: Int = 21,
    /** No purchase alerts between 22:00 and 07:00. */
    val quietHours: Boolean = true,
    /** 0 = monthly from payday, 1 = weekly, 2 = every two weeks. */
    val cycleType: Int = 0,
    /** First day of a weekly cycle, 1 = Monday … 7 = Sunday. */
    val weekStart: Int = Region.weekStart,
    /** Epoch day of any payday, for two-week cycles. */
    val biweeklyAnchor: Long = 0,
    val currency: String = Region.currency,
    /** Zakat calculator and Ramadan / Eid budgets. On by default in Muslim-majority regions. */
    val islamicTools: Boolean = Region.islamicTools,
    /** 0 = strict saver, 1 = balanced, 2 = just track. */
    val style: Int = 1,
    /** Home cards in order; a leading '-' hides a card. */
    val homeCards: String = DEFAULT_HOME,
    val appLock: Boolean = false,
    /** One-off budget change for a single cycle: positive lowers it, negative raises it. */
    val carryOverMinor: Long = 0,
    /** Epoch day of the cycle start that [carryOverMinor] applies to. */
    val carryCycleDay: Long = 0,
    /** Category ids paused until payday, comma-separated. */
    val pausedCategories: String = "",
    /** Goal that receives round-ups, 0 for none. */
    val roundUpGoal: Long = 0,
    val sentHomeAmountMinor: Long = 0,
    val sentHomeDay: Int = 0,
    /** Household members besides me, comma-separated. */
    val household: String = "",
    /** Categories shared with the household, comma-separated ids. */
    val sharedCategories: String = "",
    /** Zakat inputs that the app can't read from messages. */
    val zakatGoldMinor: Long = 0,
    val zakatOwedToMeMinor: Long = 0,
    val zakatDebtsMinor: Long = 0,
    val zakatCashMinor: Long = 0,
    val goldPricePerGramMinor: Long = 0,
    val lastBackup: Long = 0,
) {
    val pausedIds: Set<Long> get() = pausedCategories.split(',').mapNotNull { it.trim().toLongOrNull() }.toSet()
    val sharedIds: Set<Long> get() = sharedCategories.split(',').mapNotNull { it.trim().toLongOrNull() }.toSet()
    val members: List<String> get() = household.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    /** Warning threshold in percent; 0 means no warnings. */
    val warnAt: Int get() = when (style) { 0 -> 70; 1 -> 80; else -> 0 }

    companion object {
        const val DEFAULT_HOME = "balance:f:auto,accounts:f:,review:f:,spent:h:today,count:h:today,budgets:f:,goal:f:,recent:f:6"
    }
}

class Settings(context: Context) {
    private val sp = context.getSharedPreferences("masroof", Context.MODE_PRIVATE)
    private val _prefs = MutableStateFlow(read().also {
        app.masroof.ui.Money.defaultCurrency = it.currency
        app.masroof.sms.SmsParser.homeCurrency = it.currency
    })
    val prefs: StateFlow<Prefs> = _prefs.asStateFlow()

    private fun read() = Prefs(
        onboarded = sp.getBoolean("onboarded", false),
        payday = sp.getInt("payday", 1),
        salaryMinor = sp.getLong("salary", 0),
        budgetMinor = sp.getLong("budget", 0),
        notifyPurchases = sp.getBoolean("notify", true),
        hideAmounts = sp.getBoolean("hide", false),
        ignoreOwnTransfers = sp.getBoolean("ignoreTransfers", true),
        onlyTemplates = sp.getBoolean("onlyTemplates", false),
        swipeLeft = sp.getString("swipeLeft", "delete") ?: "delete",
        swipeRight = sp.getString("swipeRight", "edit") ?: "edit",
        swipeFull = sp.getBoolean("swipeFull", false),
        themeMode = sp.getInt("theme", 0),
        accent = sp.getString("accent", "lime") ?: "lime",
        budgetWarnings = sp.getBoolean("warnings", true),
        dailySummary = sp.getBoolean("summary", false),
        summaryHour = sp.getInt("summaryHour", 21),
        quietHours = sp.getBoolean("quiet", true),
        cycleType = sp.getInt("cycleType", 0),
        weekStart = sp.getInt("weekStart", Region.weekStart),
        biweeklyAnchor = sp.getLong("biweeklyAnchor", 0),
        currency = sp.getString("currency", null) ?: Region.currency,
        islamicTools = sp.getBoolean("islamicTools", Region.islamicTools),
        style = sp.getInt("style", 1),
        homeCards = sp.getString("homeCards", Prefs.DEFAULT_HOME) ?: Prefs.DEFAULT_HOME,
        appLock = sp.getBoolean("appLock", false),
        carryOverMinor = sp.getLong("carryOver", 0),
        carryCycleDay = sp.getLong("carryDay", 0),
        pausedCategories = sp.getString("paused", "") ?: "",
        roundUpGoal = sp.getLong("roundUpGoal", 0),
        sentHomeAmountMinor = sp.getLong("sentHomeAmount", 0),
        sentHomeDay = sp.getInt("sentHomeDay", 0),
        household = sp.getString("household", "") ?: "",
        sharedCategories = sp.getString("shared", "") ?: "",
        zakatGoldMinor = sp.getLong("zGold", 0),
        zakatOwedToMeMinor = sp.getLong("zOwed", 0),
        zakatDebtsMinor = sp.getLong("zDebts", 0),
        zakatCashMinor = sp.getLong("zCash", 0),
        goldPricePerGramMinor = sp.getLong("goldPrice", 0),
        lastBackup = sp.getLong("lastBackup", 0),
    )

    fun update(change: (Prefs) -> Prefs) {
        val p = change(_prefs.value)
        sp.edit()
            .putBoolean("onboarded", p.onboarded)
            .putInt("payday", p.payday)
            .putLong("salary", p.salaryMinor)
            .putLong("budget", p.budgetMinor)
            .putBoolean("notify", p.notifyPurchases)
            .putBoolean("hide", p.hideAmounts)
            .putBoolean("ignoreTransfers", p.ignoreOwnTransfers)
            .putBoolean("onlyTemplates", p.onlyTemplates)
            .putString("swipeLeft", p.swipeLeft)
            .putString("swipeRight", p.swipeRight)
            .putBoolean("swipeFull", p.swipeFull)
            .putInt("theme", p.themeMode)
            .putString("accent", p.accent)
            .putBoolean("warnings", p.budgetWarnings)
            .putBoolean("summary", p.dailySummary)
            .putInt("summaryHour", p.summaryHour)
            .putBoolean("quiet", p.quietHours)
            .putInt("cycleType", p.cycleType)
            .putInt("weekStart", p.weekStart)
            .putLong("biweeklyAnchor", p.biweeklyAnchor)
            .putString("currency", p.currency)
            .putBoolean("islamicTools", p.islamicTools)
            .putInt("style", p.style)
            .putString("homeCards", p.homeCards)
            .putBoolean("appLock", p.appLock)
            .putLong("carryOver", p.carryOverMinor)
            .putLong("carryDay", p.carryCycleDay)
            .putString("paused", p.pausedCategories)
            .putLong("roundUpGoal", p.roundUpGoal)
            .putLong("sentHomeAmount", p.sentHomeAmountMinor)
            .putInt("sentHomeDay", p.sentHomeDay)
            .putString("household", p.household)
            .putString("shared", p.sharedCategories)
            .putLong("zGold", p.zakatGoldMinor)
            .putLong("zOwed", p.zakatOwedToMeMinor)
            .putLong("zDebts", p.zakatDebtsMinor)
            .putLong("zCash", p.zakatCashMinor)
            .putLong("goldPrice", p.goldPricePerGramMinor)
            .putLong("lastBackup", p.lastBackup)
            .apply()
        app.masroof.ui.Money.defaultCurrency = p.currency
        app.masroof.sms.SmsParser.homeCurrency = p.currency
        _prefs.value = p
    }
}
