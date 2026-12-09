package app.masroof.sms

import app.masroof.data.BankTemplate
import app.masroof.data.TxnKind
import java.math.BigDecimal

data class Parsed(
    val kind: TxnKind,
    val amountMinor: Long,
    val currency: String,
    val merchant: String?,
    val card: String?,
    /** true when a learned bank template matched, or every field was found. */
    val confident: Boolean,
)

/**
 * Reads bank SMS on the phone. First tries the templates learned for that sender,
 * then falls back to general rules that work for most Gulf bank messages
 * (English and Arabic).
 */
object SmsParser {

    private const val CURRENCIES =
        "QAR|QR|QRS|USD|EUR|GBP|AED|SAR|KWD|BHD|OMR|MAD|EGP|INR|TRY|JOD|DH|DHS|US\\$|\\$|€|£|₹|ر\\.ق|ر\\.س|د\\.إ|د\\.ك|د\\.ب|ر\\.ع|د\\.م|ريال|درهم|دينار"
    private const val NUMBER = "[0-9]{1,3}(?:,[0-9]{3})+(?:\\.[0-9]{1,3})?|[0-9]+(?:\\.[0-9]{1,3})?"

    private val amountBefore = Regex("(?i)(?<![A-Z])($CURRENCIES)\\.?\\s?($NUMBER)")
    private val amountAfter = Regex("(?i)($NUMBER)\\s?($CURRENCIES)(?![A-Z])")
    private val balanceHint = Regex("(?i)(bal|balance|avl|available|limit|رصيد|المتاح)[^0-9]{0,14}$")

    private val otp = Regex("(?i)\\b(otp|one[- ]time|verification code|passcode|رمز التحقق|كلمة المرور)\\b")
    private val refundWords = Regex("(?i)(refund|reversal|reversed|returned|cashback|استرداد|استرجاع|عكس)")
    private val incomeWords = Regex("(?i)(credited|received|deposit|salary|has been added|إيداع|راتب|تم إضافة)")
    private val transferWords = Regex("(?i)(transfer|transferred|remittance|sent to|تحويل|حوالة)")
    private val spendWords = Regex(
        "(?i)(purchase|spent|debited|paid|payment|pos|used for|used at|withdraw|txn|transaction|charged|شراء|خصم|دفع|سحب|عملية)"
    )
    private val declinedWords = Regex("(?i)(declined|failed|rejected|insufficient|unsuccessful|مرفوض|رفض)")

    private val merchantRegex = Regex(
        "(?i)(?:\\bat\\b|@|\\bfrom merchant\\b|merchant:?|لدى)\\s+([A-Za-z0-9\\u0600-\\u06FF&'.*/\\- ]{2,40}?)" +
            "(?=\\s+(?:on|dated|using|with|card|for|via|in)\\b|\\s+(?:بالبطاقة|بطاقة|بتاريخ|عبر|ب\\s)|[,;\\n]|\\.\\s|\\.$|$)"
    )
    private val toRegex = Regex(
        "(?i)(?:\\bto\\b|إلى)\\s+([A-Za-z\\u0600-\\u06FF .'\\-]{2,40}?)(?=\\s+(?:on|from|ref|via)\\b|[,;\\n]|\\.\\s|\\.$|$)"
    )
    private val cardRegex = Regex(
        "(?i)(?:ending(?: with| in)?|ends with|card(?: no\\.?| number| #)?|a/c|acct|account|x{2,}|\\*{2,}|منتهية ب|رقم)\\s*:?\\s*[xX*]*(\\d{4})\\b"
    )

    /**
     * Makes payment-app text readable: Arabic digits, the Arabic decimal mark,
     * no-break spaces (Google Wallet uses them between currency and amount),
     * invisible direction marks and comma decimals like "25,00 €".
     */
    fun normalize(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                in '\u0660'..'\u0669' -> sb.append('0' + (ch - '\u0660'))
                in '\u06F0'..'\u06F9' -> sb.append('0' + (ch - '\u06F0'))
                '\u066B' -> sb.append('.')
                '\u066C' -> sb.append(',')
                '\u00A0', '\u202F', '\u2007', '\u2009' -> sb.append(' ')
                '\u200E', '\u200F', '\u061C', '\u2066', '\u2067', '\u2068', '\u2069', '\u202A', '\u202B', '\u202C' -> {}
                else -> sb.append(ch)
            }
        }
        return sb.toString().replace(commaDecimal, "$1.$2")
    }
    private val commaDecimal = Regex("(?<![0-9,])([0-9]{1,6}),([0-9]{2})(?![0-9])")

    fun isLikelyFinancial(raw: String): Boolean = normalize(raw).let { body ->
        !otp.containsMatchIn(body) && (amountBefore.containsMatchIn(body) || amountAfter.containsMatchIn(body))
    }

    fun parse(raw: String, templates: List<BankTemplate>): Parsed? {
        val body = normalize(raw)
        if (otp.containsMatchIn(body)) return null
        for (t in templates) fromTemplate(body, t)?.let { return it }
        if (looksPromotional(body)) return null
        return heuristic(body)
    }

    /** Marketing and shop messages: never counted unless a saved template matches. */
    private val promoWords = Regex(
        "(?i)\\b(sale|deals?|coupons?|promo(code)?|discount|offers?|flash|shop now|free shipping|unsubscribe|newsletter|limited time|order now|buy now|save up to|vouchers?)\\b|\\d+\\s?% ?off|تخفيض|تخفيضات|كوبون|عرض|عروض|تسوق الآن"
    )
    fun looksPromotional(raw: String): Boolean = promoWords.containsMatchIn(normalize(raw))

    /** Template match only, no guessing. */
    fun parseTemplates(raw: String, templates: List<BankTemplate>): Parsed? {
        val body = normalize(raw)
        if (otp.containsMatchIn(body)) return null
        for (t in templates) fromTemplate(body, t)?.let { return it }
        return null
    }

    fun fromTemplate(body: String, t: BankTemplate): Parsed? {
        val m = runCatching { Regex(t.regex, setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(body) }
            .getOrNull() ?: return null
        fun g(i: Int) = if (i > 0) m.groupValues.getOrNull(i)?.trim()?.takeIf { it.isNotEmpty() } else null
        val amountText = g(t.amountGroup) ?: return null
        val minor = toMinor(amountText) ?: return null
        val currency = (amountBefore.find(body)?.groupValues?.get(1) ?: amountAfter.find(body)?.groupValues?.get(2))
            ?.let(::normalizeCurrency) ?: "QAR"
        return Parsed(t.kind, minor, currency, g(t.merchantGroup)?.let(::cleanMerchant), g(t.cardGroup), confident = true)
    }

    private fun heuristic(body: String): Parsed? {
        if (declinedWords.containsMatchIn(body)) return null
        val (minor, currency) = firstAmount(body) ?: return null

        val kind = when {
            refundWords.containsMatchIn(body) -> TxnKind.REFUND
            transferWords.containsMatchIn(body) && !Regex("(?i)purchase|شراء").containsMatchIn(body) -> TxnKind.TRANSFER
            spendWords.containsMatchIn(body) -> TxnKind.EXPENSE
            incomeWords.containsMatchIn(body) -> TxnKind.INCOME
            else -> return null
        }
        val merchant = when (kind) {
            TxnKind.TRANSFER -> toRegex.find(body)?.groupValues?.get(1)
            else -> merchantRegex.find(body)?.groupValues?.get(1)
        }?.let(::cleanMerchant)?.takeIf { it.length >= 2 }
        val card = cardRegex.find(body)?.groupValues?.get(1)
        val confident = kind != TxnKind.EXPENSE || merchant != null
        return Parsed(kind, minor, currency, merchant, card, confident)
    }

    /** The first amount that is not a balance or limit. */
    fun firstAmount(raw: String): Pair<Long, String>? {
        val body = normalize(raw)
        val hits = buildList {
            amountBefore.findAll(body).forEach { add(Triple(it.range.first, it.groupValues[2], it.groupValues[1])) }
            amountAfter.findAll(body).forEach { add(Triple(it.range.first, it.groupValues[1], it.groupValues[2])) }
        }.sortedBy { it.first }
        for ((start, number, cur) in hits) {
            val before = body.substring(maxOf(0, start - 24), start)
            if (balanceHint.containsMatchIn(before)) continue
            val minor = toMinor(number) ?: continue
            if (minor <= 0) continue
            return minor to normalizeCurrency(cur)
        }
        return null
    }

    fun toMinor(text: String): Long? = runCatching {
        BigDecimal(text.replace(",", "").trim()).movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).toLong()
    }.getOrNull()

    private fun normalizeCurrency(c: String): String = when (c.uppercase().trimEnd('.')) {
        "QR", "QRS", "ر.ق", "ريال" -> "QAR"
        "$", "US$" -> "USD"
        "€" -> "EUR"
        "£" -> "GBP"
        "₹" -> "INR"
        "ر.س" -> "SAR"
        "د.إ", "درهم" -> "AED"
        "د.ك", "دينار" -> "KWD"
        "د.ب" -> "BHD"
        "ر.ع" -> "OMR"
        "د.م", "DH", "DHS" -> "MAD"
        else -> c.uppercase()
    }

    fun cleanMerchant(raw: String): String =
        raw.trim().trimEnd('.', ',', '-', '*', ' ')
            .replace(Regex("\\s{2,}"), " ")
            .replace(Regex("^(SQ|SP|PAYPAL|POS)\\s?\\*\\s?", RegexOption.IGNORE_CASE), "")
            .take(40)
            .ifBlank { raw.trim() }
}
