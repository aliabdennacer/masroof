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
 * Reads bank messages and payment notifications on the phone. First tries the user's saved
 * templates, then general rules that understand most bank messages worldwide: any ISO currency
 * code or common symbol, international number formats, and purchase wording in English, Arabic,
 * French, Spanish, Portuguese, German, Italian, Turkish, Indonesian, Dutch and Russian.
 */
object SmsParser {

    /** The user's main currency, used for "$", "kr", "¥" and other shared symbols. Set from settings. */
    @Volatile var homeCurrency: String = "USD"

    /** Every ISO 4217 code the phone knows. Matched in capitals only, so words like "all" or "top" don't count. */
    private val ISO_CODES: String = runCatching {
        java.util.Currency.getAvailableCurrencies().map { it.currencyCode }.filter { it.length == 3 }.sorted().joinToString("|")
    }.getOrDefault("USD|EUR|GBP")

    /** Symbols and local names, longest first so "US$" wins over "$". */
    private const val SYMBOLS =
        "US\\$|CA\\$|C\\$|A\\$|AU\\$|NZ\\$|HK\\$|S\\$|R\\$|MX\\$|\\$|€|£|¥|₹|₩|₺|₽|₱|₦|₪|₫|฿|₴|₸|₡|₲|₵|₭|৳|₨|zł|Kč|Ft|kr|TL|CHF|Rs\\.?|RM|Rp|KSh|lei|QR|QRS|DHS?|ر\\.ق|ر\\.س|د\\.إ|د\\.ك|د\\.ب|ر\\.ع|د\\.م|ج\\.م|ريال|درهم|دينار|جنيه"
    private val CURRENCIES = "(?-i:$ISO_CODES)|$SYMBOLS"
    private const val NUMBER = "[0-9]{1,3}(?:,[0-9]{3})+(?:\\.[0-9]{1,3})?|[0-9]+(?:\\.[0-9]{1,3})?"

    private val amountBefore = Regex("(?i)(?<![A-Za-z])($CURRENCIES)\\.?\\s?($NUMBER)")
    private val amountAfter = Regex("(?i)($NUMBER)\\s?($CURRENCIES)(?![A-Za-z])")
    private val balanceHint = Regex("(?i)(bal|balance|avl|available|limit|solde|saldo|kontostand|verfügbar|disponible|bakiye|остаток|رصيد|المتاح)[^0-9]{0,14}$")

    private val otp = Regex("(?i)\\b(otp|one[- ]time|verification code|passcode|code de vérification|código de verificación|código|bestätigungscode|codice|doğrulama kodu|kode verifikasi|код|رمز التحقق|كلمة المرور)\\b")
    private val refundWords = Regex("(?i)(refund|reversal|reversed|returned|cashback|remboursement|reembolso|devolución|estorno|rückerstattung|gutschrift einer|rimborso|iade|pengembalian|terugbetaling|возврат|استرداد|استرجاع|عكس)")
    private val incomeWords = Regex("(?i)(credited|received|deposit|salary|has been added|crédité|reçu|abonado|recibido|depósito|recebido|eingegangen|gutschrift|accredito|ricevuto|yatırıldı|maaş|diterima|ontvangen|зачислен|إيداع|راتب|تم إضافة)")
    private val transferWords = Regex("(?i)(transfer|transferred|remittance|sent to|virement|transferencia|transferência|überweisung|bonifico|havale|eft|transfer dana|overboeking|перевод|تحويل|حوالة)")
    private val spendWords = Regex(
        "(?i)(purchase|spent|debited|paid|payment|pos|used for|used at|withdraw|txn|transaction|charged|" +
            "achat|paiement|payé|débit|retrait|compra|pago|cargo|retiro|pagamento|débito|saque|kauf|zahlung|bezahlt|belastet|abbuchung|" +
            "acquisto|addebito|prelievo|harcama|alışveriş|ödeme|pembelian|pembayaran|transaksi|betaling|aankoop|köp|kjøp|køb|betalning|" +
            "zakup|płatność|platba|nákup|vásárlás|fizetés|thanh toán|покупка|оплата|списание|決済|支払|利用|消费|支付|결제|승인|भुगतान|" +
            "شراء|خصم|دفع|سحب|عملية)"
    )
    private val declinedWords = Regex("(?i)(declined|failed|rejected|insufficient|unsuccessful|refusé|refusée|rechazad|denegad|recusad|abgelehnt|rifiutat|reddedildi|ditolak|geweigerd|отклонен|مرفوض|رفض)")

    private val merchantRegex = Regex(
        "(?i)(?:\\bat\\b|@|\\bfrom merchant\\b|merchant:?|\\bchez\\b|\\bauprès de\\b|\\ben\\b|\\bbei\\b|\\bpresso\\b|\\bem\\b|\\bna\\b|\\bdi\\b|\\bbij\\b|لدى)\\s+([\\p{L}0-9&'.*/\\- ]{2,40}?)" +
            "(?=\\s+(?:on|dated|using|with|card|for|via|in|le|el|am|il|avec|con|com|mit|carte|tarjeta|cartão|karte|carta|kart|kartu|kaart)\\b|\\s+(?:بالبطاقة|بطاقة|بتاريخ|عبر|ب\\s)|[,;\\n]|\\.\\s|\\.$|$)"
    )
    private val toRegex = Regex(
        "(?i)(?:\\bto\\b|إلى)\\s+([A-Za-z\\u0600-\\u06FF .'\\-]{2,40}?)(?=\\s+(?:on|from|ref|via)\\b|[,;\\n]|\\.\\s|\\.$|$)"
    )
    private val cardRegex = Regex(
        "(?i)(?:ending(?: with| in)?|ends with|card(?: no\\.?| number| #)?|a/c|acct|account|terminant par|carte|terminada en|tarjeta|final|cartão|endet auf|karte|carta|kart|kartu|kaart|x{2,}|\\*{2,}|منتهية ب|رقم)\\s*:?\\s*[xX*]*(\\d{4})\\b"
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
        return sb.toString()
            .replace(dotThousandsCommaDecimal) { it.groupValues[1].replace(".", "") + "." + it.groupValues[2] }
            .replace(spaceThousands) { it.groupValues[1].replace(Regex("[ ']"), "") + it.groupValues[2].replace(',', '.') }
            .replace(commaDecimal, "$1.$2")
    }
    /** "1.234,56" (much of Europe and Latin America) */
    private val dotThousandsCommaDecimal = Regex("(?<![0-9.,])([0-9]{1,3}(?:\\.[0-9]{3})+),([0-9]{2})(?![0-9])")
    /** "1 234,56", "1 234.56", "1'234.50" (France, Russia, Switzerland) */
    private val spaceThousands = Regex("(?<![0-9])([0-9]{1,3}(?:[ '][0-9]{3})+)([.,][0-9]{2})(?![0-9])")
    private val commaDecimal = Regex("(?<![0-9,.])([0-9]{1,6}),([0-9]{2})(?![0-9])")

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
        val currency = (amountBefore.find(body)?.groupValues?.get(1) ?: amountAfter.find(body)?.groupValues?.get(2))
            ?.let(::normalizeCurrency) ?: homeCurrency
        val minor = toMinor(amountText, currency) ?: return null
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
            val code = normalizeCurrency(cur)
            val minor = toMinor(number, code) ?: continue
            if (minor <= 0) continue
            return minor to code
        }
        return null
    }

    /** Currencies written without decimals, where "150.000" means one hundred fifty thousand. */
    private val noDecimalCurrencies = setOf("IDR", "VND", "CLP", "COP", "PYG", "KRW", "JPY", "HUF", "ISK", "UGX", "IRR", "LAK", "MMK", "KHR", "TZS", "RWF", "XOF", "XAF", "GNF", "MGA")
    private val dotThousandsOnly = Regex("^[0-9]{1,3}(?:\\.[0-9]{3})+$")

    fun toMinor(text: String, currency: String): Long? {
        val t = text.trim()
        val digits = runCatching { java.util.Currency.getInstance(currency).defaultFractionDigits }.getOrDefault(2)
        return if ((currency in noDecimalCurrencies || digits == 0) && dotThousandsOnly.matches(t)) toMinor(t.replace(".", "")) else toMinor(t)
    }

    fun toMinor(text: String): Long? = runCatching {
        BigDecimal(text.replace(",", "").trim()).movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).toLong()
    }.getOrNull()

    /** Turns a symbol or local name into an ISO code. Shared symbols follow the user's main currency. */
    private fun normalizeCurrency(c: String): String {
        val raw = c.trim().trimEnd('.')
        fun home(vararg codes: String, fallback: String) = if (homeCurrency in codes) homeCurrency else fallback
        return when (raw.uppercase()) {
            "$" -> home("USD", "CAD", "AUD", "NZD", "HKD", "SGD", "MXN", "ARS", "CLP", "COP", "TWD", fallback = "USD")
            "US$" -> "USD"
            "CA$", "C$" -> "CAD"
            "A$", "AU$" -> "AUD"
            "NZ$" -> "NZD"
            "HK$" -> "HKD"
            "S$" -> "SGD"
            "R$" -> "BRL"
            "MX$" -> "MXN"
            "€" -> "EUR"
            "£" -> home("GBP", "EGP", fallback = "GBP")
            "¥" -> home("JPY", "CNY", fallback = "JPY")
            "₹" -> "INR"
            "₩" -> "KRW"
            "₺", "TL" -> "TRY"
            "₽" -> "RUB"
            "₱" -> "PHP"
            "₦" -> "NGN"
            "₪" -> "ILS"
            "₫" -> "VND"
            "฿" -> "THB"
            "₴" -> "UAH"
            "₸" -> "KZT"
            "₡" -> "CRC"
            "₲" -> "PYG"
            "₵" -> "GHS"
            "₭" -> "LAK"
            "৳" -> "BDT"
            "₨", "RS" -> home("INR", "PKR", "LKR", "NPR", "MUR", fallback = "INR")
            "ZŁ" -> "PLN"
            "KČ" -> "CZK"
            "FT" -> "HUF"
            "KR" -> home("SEK", "NOK", "DKK", "ISK", fallback = "SEK")
            "RM" -> "MYR"
            "RP" -> "IDR"
            "KSH" -> "KES"
            "LEI" -> "RON"
            "QR", "QRS", "ر.ق" -> "QAR"
            "ريال" -> home("QAR", "SAR", "OMR", "YER", "IRR", fallback = "SAR")
            "ر.س" -> "SAR"
            "د.إ" -> "AED"
            "درهم" -> home("AED", "MAD", fallback = "AED")
            "د.ك" -> "KWD"
            "دينار" -> home("KWD", "BHD", "JOD", "IQD", "LYD", "TND", "DZD", fallback = "KWD")
            "د.ب" -> "BHD"
            "ر.ع" -> "OMR"
            "د.م", "DH", "DHS" -> "MAD"
            "ج.م", "جنيه" -> "EGP"
            else -> raw.uppercase()
        }
    }

    fun cleanMerchant(raw: String): String =
        raw.trim().trimEnd('.', ',', '-', '*', ' ')
            .replace(Regex("\\s{2,}"), " ")
            .replace(Regex("^(SQ|SP|PAYPAL|POS)\\s?\\*\\s?", RegexOption.IGNORE_CASE), "")
            .take(40)
            .ifBlank { raw.trim() }
}
