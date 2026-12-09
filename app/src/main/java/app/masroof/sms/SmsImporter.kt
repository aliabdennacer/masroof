package app.masroof.sms

import android.content.Context
import android.net.Uri
import android.provider.Telephony
import app.masroof.data.Repository

data class ImportSummary(val checked: Int, val added: Int, val banks: Int)

/** Reads the last 90 days of the SMS inbox once, during setup. */
object SmsImporter {
    suspend fun importRecent(context: Context, repo: Repository, days: Int = 90): ImportSummary {
        val since = System.currentTimeMillis() - days * 24L * 3600 * 1000
        val uri: Uri = Telephony.Sms.Inbox.CONTENT_URI
        val projection = arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE)
        var checked = 0
        var added = 0
        val banks = mutableSetOf<String>()
        val rows = mutableListOf<Triple<String, String, Long>>()
        context.contentResolver.query(
            uri, projection, "${Telephony.Sms.DATE} > ?", arrayOf(since.toString()), "${Telephony.Sms.DATE} ASC"
        )?.use { c ->
            val a = c.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val b = c.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val d = c.getColumnIndexOrThrow(Telephony.Sms.DATE)
            while (c.moveToNext()) {
                val address = c.getString(a) ?: continue
                val body = c.getString(b) ?: continue
                rows += Triple(address, body, c.getLong(d))
            }
        }
        for ((address, body, date) in rows) {
            checked++
            // Personal chats come from phone numbers; banks use names like "QNB".
            if (address.count { it.isDigit() } >= 7 && !SmsParser.isLikelyFinancial(body)) continue
            val r = repo.ingestSms(address, body, date)
            if (r.txn != null) {
                added++
                banks += address.trim()
            }
        }
        return ImportSummary(checked, added, banks.size)
    }
}
