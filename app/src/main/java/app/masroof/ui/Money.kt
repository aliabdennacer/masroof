package app.masroof.ui

import java.text.NumberFormat
import java.util.Locale

object Money {
    /** The user's main currency; set from settings. */
    @Volatile var defaultCurrency: String = "QAR"

    /** 4850 -> "48.50"; whole riyals drop the decimals when [compact]. */
    fun plain(minor: Long, compact: Boolean = false): String {
        val nf = NumberFormat.getNumberInstance(Locale.US)
        val whole = minor % 100 == 0L
        nf.minimumFractionDigits = if (compact && whole) 0 else 2
        nf.maximumFractionDigits = if (compact && whole) 0 else 2
        return nf.format(minor / 100.0)
    }

    fun format(minor: Long, currency: String = defaultCurrency): String = "$currency ${plain(minor)}"

    /** Parses what the user typed ("48.5", "1,200") into fils. */
    fun parse(text: String): Long? = runCatching {
        java.math.BigDecimal(text.replace(",", "").trim()).movePointRight(2)
            .setScale(0, java.math.RoundingMode.HALF_UP).toLong()
    }.getOrNull()
}
