package app.masroof.ui

import java.text.NumberFormat
import java.util.Locale

/**
 * Amounts are stored as hundredths ("minor units") of the transaction's currency.
 * Display follows the currency: no decimals for yen or won, two for most others.
 */
object Money {
    /** The user's main currency; set from settings. */
    @Volatile var defaultCurrency: String = "USD"

    /** 4850 -> "48.50"; whole amounts drop the decimals when [compact]. */
    fun plain(minor: Long, compact: Boolean = false, currency: String = defaultCurrency): String {
        val nf = NumberFormat.getNumberInstance(Locale.US)
        val digits = minOf(2, app.masroof.data.Region.fractionDigits(currency))
        val whole = minor % 100 == 0L
        val d = if (digits == 0 || (compact && whole)) 0 else digits
        nf.minimumFractionDigits = d
        nf.maximumFractionDigits = d
        return nf.format(minor / 100.0)
    }

    fun format(minor: Long, currency: String = defaultCurrency): String = "$currency ${plain(minor, currency = currency)}"

    /** Parses what the user typed ("48.5", "1,200", "48,50") into minor units. */
    fun parse(text: String): Long? = runCatching {
        val t = text.trim().replace(" ", "").let { s ->
            // A single comma followed by 1–2 digits is a decimal comma.
            if (Regex("^[0-9]+,[0-9]{1,2}$").matches(s)) s.replace(',', '.') else s.replace(",", "")
        }
        java.math.BigDecimal(t).movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).toLong()
    }.getOrNull()
}
