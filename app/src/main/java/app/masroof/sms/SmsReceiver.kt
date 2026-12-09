package app.masroof.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import app.masroof.MasroofApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Runs whenever an SMS arrives; reads it on the phone and adds the purchase. */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (messages.isEmpty()) return
        // Long messages arrive in parts; join them per sender.
        val bySender = messages.groupBy { it.originatingAddress ?: "" }
        val app = context.applicationContext as MasroofApp
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                for ((sender, parts) in bySender) {
                    if (sender.isBlank()) continue
                    val body = parts.joinToString("") { it.messageBody ?: "" }
                    val time = parts.first().timestampMillis
                    val result = app.repo.ingestSms(sender, body, time)
                    result.txn?.let { Notifier.purchase(context, app.repo, it, result.categoryName) }
                }
            } finally {
                pending.finish()
            }
        }
    }
}
