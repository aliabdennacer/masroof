package app.masroof.sms

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Reads a receipt photo on the phone: the shop name and the total. */
object ReceiptScanner {
    data class Result(val totalMinor: Long?, val merchant: String?)

    private val amount = Regex("([0-9]{1,3}(?:,[0-9]{3})+(?:\\.[0-9]{2})|[0-9]+\\.[0-9]{2})")
    private val totalWords = Regex("(?i)(grand total|total due|amount due|net total|total|net amount|الإجمالي|المجموع|الاجمالي)")
    private val notTotal = Regex("(?i)(sub ?total|vat|tax|discount|change|cash|tendered|قبل)")

    suspend fun read(context: Context, uri: Uri): Result {
        val image = InputImage.fromFilePath(context, uri)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val text = suspendCancellableCoroutine { cont ->
            recognizer.process(image)
                .addOnSuccessListener { cont.resume(it) }
                .addOnFailureListener { cont.resumeWithException(it) }
        }
        recognizer.close()
        val lines = text.textBlocks.flatMap { b -> b.lines.map { it.text.trim() } }.filter { it.isNotEmpty() }
        return Result(findTotal(lines), findMerchant(lines))
    }

    fun findTotal(lines: List<String>): Long? {
        for ((i, line) in lines.withIndex()) {
            if (totalWords.containsMatchIn(line) && !notTotal.containsMatchIn(line)) {
                val here = amount.findAll(line).lastOrNull()?.value ?: lines.getOrNull(i + 1)?.let { amount.find(it)?.value }
                here?.let { return SmsParser.toMinor(it) }
            }
        }
        // Otherwise the largest amount on the receipt is usually the total.
        return lines.flatMap { l -> amount.findAll(l).map { it.value }.toList() }.mapNotNull { SmsParser.toMinor(it) }.maxOrNull()
    }

    fun findMerchant(lines: List<String>): String? =
        lines.take(5).firstOrNull { l -> l.count { it.isLetter() } >= 3 && l.count { it.isDigit() } <= 2 && !totalWords.containsMatchIn(l) }
            ?.let { SmsParser.cleanMerchant(it) }
}
