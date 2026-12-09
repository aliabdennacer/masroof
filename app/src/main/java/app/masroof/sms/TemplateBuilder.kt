package app.masroof.sms

import app.masroof.data.BankTemplate
import app.masroof.data.TxnKind

enum class Field { AMOUNT, MERCHANT, CARD }

/**
 * Turns one example message plus the words the user tapped into a reusable pattern.
 * Unmarked words stay as literal text (words with digits become wildcards, since dates
 * and balances change), marked words become capture groups.
 */
object TemplateBuilder {

    fun tokens(body: String): List<String> = body.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }

    fun build(sender: String, body: String, marks: Map<Int, Field>, kind: TxnKind): BankTemplate? {
        val words = tokens(body)
        if (marks.values.none { it == Field.AMOUNT }) return null
        val lastMarked = marks.keys.maxOrNull() ?: return null

        val parts = mutableListOf<String>()
        var group = 0
        var amountGroup = 0
        var merchantGroup = 0
        var cardGroup = 0
        var i = 0
        // Keep one literal word after the last mark so a merchant name knows where to stop.
        val end = minOf(words.size - 1, lastMarked + 1)
        while (i <= end) {
            val field = marks[i]
            when (field) {
                Field.AMOUNT -> {
                    val w = words[i]
                    val num = Regex("[0-9][0-9,]*(?:\\.[0-9]+)?").find(w)
                    group++; amountGroup = group
                    parts += if (num == null) "([0-9][0-9,]*(?:\\.[0-9]+)?)" else
                        Regex.escape(w.substring(0, num.range.first)).ifQuoteEmpty() +
                            "([0-9][0-9,]*(?:\\.[0-9]+)?)" +
                            Regex.escape(w.substring(num.range.last + 1)).ifQuoteEmpty()
                    i++
                }
                Field.CARD -> {
                    val w = words[i]
                    val num = Regex("\\d{2,6}").find(w)
                    group++; cardGroup = group
                    parts += if (num == null) "(\\d{2,6})" else
                        "[^\\s]*?(\\d{2,6})" + Regex.escape(w.substring(num.range.last + 1)).ifQuoteEmpty()
                    i++
                }
                Field.MERCHANT -> {
                    var j = i
                    while (j + 1 < words.size && marks[j + 1] == Field.MERCHANT) j++
                    val lastWord = words[j]
                    val trailing = Regex("[.,;:]+$").find(lastWord)?.value ?: ""
                    group++; merchantGroup = group
                    val isLastThing = j >= words.size - 1
                    parts += (if (isLastThing) "(.+)" else "(.+?)") + Regex.escape(trailing).ifQuoteEmpty()
                    i = j + 1
                }
                null -> {
                    val w = words[i]
                    parts += if (w.any { it.isDigit() }) "\\S+" else Regex.escape(w)
                    i++
                }
            }
        }
        val regex = parts.joinToString("\\s+")
        val t = BankTemplate(
            sender = sender, regex = regex, kind = kind,
            amountGroup = amountGroup, merchantGroup = merchantGroup, cardGroup = cardGroup, sample = body,
        )
        // Only keep it if it reads its own example back.
        return if (SmsParser.fromTemplate(body, t) != null) t else null
    }

    /** Regex.escape("") returns "\Q\E"; drop it to keep patterns readable. */
    private fun String.ifQuoteEmpty(): String = if (this == "\\Q\\E") "" else this
}
