package app.masroof.data

import java.time.temporal.WeekFields
import java.util.Currency
import java.util.Locale

/** Sensible first-run defaults from the phone's language and region. Everything can be changed in Settings. */
object Region {
    private val locale: Locale get() = Locale.getDefault()

    /** The currency of the phone's region, or US dollars when the region has none. */
    val currency: String
        get() = runCatching { Currency.getInstance(locale)?.currencyCode }.getOrNull() ?: "USD"

    /** 1 = Monday … 7 = Sunday, as people in this region count weeks. */
    val weekStart: Int
        get() = runCatching { WeekFields.of(locale).firstDayOfWeek.value }.getOrDefault(1)

    /** Countries where most people mark Ramadan and Eid and may pay zakat. */
    private val muslimMajority = setOf(
        "AE", "AF", "AL", "AZ", "BD", "BF", "BH", "BN", "DJ", "DZ", "EG", "GM", "GN", "ID", "IQ", "IR", "JO", "KG", "KM", "KW",
        "KZ", "LB", "LY", "MA", "MR", "MV", "ML", "MY", "NE", "OM", "PK", "PS", "QA", "SA", "SD", "SL", "SN", "SO", "SY", "TD",
        "TJ", "TM", "TN", "TR", "UZ", "XK", "YE",
    )

    /** Show zakat and Ramadan / Eid budgets by default here. */
    val islamicTools: Boolean
        get() = locale.language == "ar" || locale.country.uppercase() in muslimMajority

    /** Decimal places people use for this currency (JPY 0, KWD 3, most 2). */
    fun fractionDigits(code: String): Int =
        runCatching { Currency.getInstance(code).defaultFractionDigits }.getOrDefault(2).let { if (it < 0) 2 else it }

    /** The currency's name in the phone's language, e.g. "Euro". */
    fun currencyName(code: String): String =
        runCatching { Currency.getInstance(code).getDisplayName(locale) }.getOrDefault(code)
}
