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
    /** Total monthly budget in fils. */
    val budgetMinor: Long = 0,
    val notifyPurchases: Boolean = true,
    val hideAmounts: Boolean = false,
    val ignoreOwnTransfers: Boolean = true,
    /** 0 = follow the phone, 1 = light, 2 = dark. */
    val themeMode: Int = 0,
    val accent: String = "lime",
    val budgetWarnings: Boolean = true,
    val dailySummary: Boolean = false,
    val summaryHour: Int = 21,
    /** No purchase alerts between 22:00 and 07:00. */
    val quietHours: Boolean = true,
)

class Settings(context: Context) {
    private val sp = context.getSharedPreferences("masroof", Context.MODE_PRIVATE)
    private val _prefs = MutableStateFlow(read())
    val prefs: StateFlow<Prefs> = _prefs.asStateFlow()

    private fun read() = Prefs(
        onboarded = sp.getBoolean("onboarded", false),
        payday = sp.getInt("payday", 1),
        salaryMinor = sp.getLong("salary", 0),
        budgetMinor = sp.getLong("budget", 0),
        notifyPurchases = sp.getBoolean("notify", true),
        hideAmounts = sp.getBoolean("hide", false),
        ignoreOwnTransfers = sp.getBoolean("ignoreTransfers", true),
        themeMode = sp.getInt("theme", 0),
        accent = sp.getString("accent", "lime") ?: "lime",
        budgetWarnings = sp.getBoolean("warnings", true),
        dailySummary = sp.getBoolean("summary", false),
        summaryHour = sp.getInt("summaryHour", 21),
        quietHours = sp.getBoolean("quiet", true),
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
            .putInt("theme", p.themeMode)
            .putString("accent", p.accent)
            .putBoolean("warnings", p.budgetWarnings)
            .putBoolean("summary", p.dailySummary)
            .putInt("summaryHour", p.summaryHour)
            .putBoolean("quiet", p.quietHours)
            .apply()
        _prefs.value = p
    }
}
