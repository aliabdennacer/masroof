package app.masroof.sms

import android.app.Notification
import android.content.Context
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import app.masroof.MasroofApp
import kotlinx.coroutines.launch

/**
 * Reads purchase notifications instead of (or as well as) SMS:
 * bank SMS shown by the Messages app, Google Wallet payments and bank apps.
 * Everything is read on the phone; nothing is stored except the purchase itself.
 */
class NotificationReader : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        val n = sbn.notification ?: return
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val extras = n.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString()?.trim().orEmpty()
        if (text.isEmpty()) return

        val pkg = sbn.packageName
        val isMessages = pkg in MESSAGING_APPS
        val isWallet = pkg in WALLET_APPS
        // Quick filter so we only look at money notifications.
        if (!SmsParser.isLikelyFinancial(text) && !SmsParser.isLikelyFinancial("$title $text")) return

        val sender = if (isMessages) title.ifBlank { appLabel(pkg) } else appLabel(pkg)
        val app = applicationContext as MasroofApp
        app.appScope.launch {
            val result = app.repo.ingestNotification(
                sender = sender,
                title = title,
                body = text,
                time = sbn.postTime,
                key = sbn.key,
                assumePurchase = isWallet,
            )
            result.txn?.let { Notifier.purchase(applicationContext, app.repo, it, result.categoryName) }
        }
    }

    private fun appLabel(pkg: String): String = runCatching {
        val pm = packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, PackageManager.GET_META_DATA)).toString()
    }.getOrDefault(pkg)

    companion object {
        val MESSAGING_APPS = setOf(
            "com.google.android.apps.messaging",
            "com.samsung.android.messaging",
            "com.android.mms",
            "com.android.messaging",
            "com.oneplus.mms",
            "com.miui.mms",
            "com.huawei.message",
            "com.coloros.mms",
        )
        val WALLET_APPS = setOf(
            "com.google.android.apps.walletnfcrel",
            "com.samsung.android.spay",
            "com.samsung.android.samsungpay.gear",
        )

        fun isEnabled(context: Context): Boolean =
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    }
}
