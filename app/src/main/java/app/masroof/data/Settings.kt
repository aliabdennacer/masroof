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
            .apply()
        _prefs.value = p
    }
}
