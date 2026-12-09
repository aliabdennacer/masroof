package app.masroof.sms

import android.app.Notification
import android.content.Context
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import app.masroof.MasroofApp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * Reads purchase notifications: bank SMS shown by the Messages app,
 * Google Wallet / Google Pay, Samsung Wallet and bank apps.
 * Everything is read on the phone; nothing is stored except the purchase itself
 * (and a short on-device log of payment-app notifications, so the user can check what was seen).
 */
class NotificationReader : NotificationListenerService() {

    override fun onListenerConnected() {
        connected = true
    }

    override fun onListenerDisconnected() {
        connected = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        runCatching { handle(sbn) }.onFailure { e ->
            log(applicationContext, appLabel(sbn.packageName), "", e.javaClass.simpleName + ": " + (e.message ?: ""), sbn.postTime, "error")
        }
    }

    private fun handle(sbn: StatusBarNotification) {
        val n = sbn.notification ?: return
        val extras = n.extras ?: return
        // Masroof's own test notification: proves the reader is receiving, nothing is added.
        if (sbn.packageName == packageName) {
            if (extras.getBoolean(EXTRA_TEST)) {
                log(applicationContext, "Masroof", "", "", sbn.postTime, "test_ok")
                runCatching { cancelNotification(sbn.key) }
            }
            return
        }
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (n.flags and Notification.FLAG_ONGOING_EVENT != 0) return

        fun cs(key: String) = extras.getCharSequence(key)?.toString()?.trim().orEmpty()
        val title = SmsParser.normalize(cs(Notification.EXTRA_TITLE_BIG).ifBlank { cs(Notification.EXTRA_TITLE) })
        val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.joinToString("\n") { it.toString() }.orEmpty()
        // Chat-style notifications (Google Messages, Samsung Messages) keep the latest message here.
        val lastMessage = runCatching {
            @Suppress("DEPRECATION")
            val arr = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            (arr?.lastOrNull() as? android.os.Bundle)?.getCharSequence("text")?.toString()
        }.getOrNull().orEmpty()
        val mainText = cs(Notification.EXTRA_BIG_TEXT).ifBlank { cs(Notification.EXTRA_TEXT) }.ifBlank { lastMessage }.ifBlank { lines }
        val sub = cs(Notification.EXTRA_SUB_TEXT)
        val text = SmsParser.normalize(listOf(mainText, sub).filter { it.isNotBlank() }.distinct().joinToString(" · "))
        if (text.isEmpty() && title.isEmpty()) return

        val pkg = sbn.packageName
        val isMessages = pkg in MESSAGING_APPS
        val all = "$title $text"
        val hasAmount = SmsParser.firstAmount(all) != null
        // Play services posts lots of things; only its notifications with an amount count as Wallet taps.
        val isWallet = pkg in WALLET_APPS && (pkg != "com.google.android.gms" || hasAmount)
        val financial = SmsParser.isLikelyFinancial(text) || SmsParser.isLikelyFinancial(all)
        if (!isWallet && !financial) {
            // Note that a message arrived, without keeping its words: it may be personal.
            if (isMessages) log(applicationContext, appLabel(pkg), title, "", sbn.postTime, "not_money")
            return
        }

        val sender = when {
            isMessages -> title.ifBlank { appLabel(pkg) }
            isWallet -> walletName(pkg)
            else -> appLabel(pkg)
        }
        val app = applicationContext as MasroofApp
        app.appScope.launch {
            val result = runCatching {
                app.repo.ingestNotification(
                    sender = sender,
                    title = title,
                    body = text.ifBlank { title },
                    time = sbn.postTime,
                    key = sbn.key,
                    assumePurchase = isWallet,
                    templatesOnly = pkg in TEMPLATE_ONLY_APPS,
                )
            }.getOrElse { e ->
                log(applicationContext, sender, title, e.javaClass.simpleName + ": " + (e.message ?: ""), sbn.postTime, "error")
                return@launch
            }
            log(applicationContext, if (isMessages) "$sender · ${appLabel(pkg)}" else sender, title, text, sbn.postTime,
                when {
                    result.txn != null -> "added"
                    pkg in TEMPLATE_ONLY_APPS || app.repo.settings.prefs.value.onlyTemplates -> "no_template"
                    !hasAmount -> "no_amount"
                    SmsParser.looksPromotional(all) -> "promo"
                    else -> "skipped"
                })
            result.txn?.let { runCatching { Notifier.purchase(applicationContext, app.repo, it, result.categoryName) } }
        }
    }

    private fun appLabel(pkg: String): String = runCatching {
        val pm = packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, PackageManager.GET_META_DATA)).toString()
    }.getOrDefault(pkg)

    private fun walletName(pkg: String): String = when {
        pkg.startsWith("com.samsung") -> "Samsung Wallet"
        pkg.startsWith("com.huawei") -> "Huawei Wallet"
        pkg == "com.google.android.apps.nbu.paisa.user" -> "Google Pay"
        else -> "Google Wallet"
    }

    data class Seen(val app: String, val title: String, val text: String, val time: Long, val outcome: String)

    companion object {
        @Volatile var connected = false
        const val EXTRA_TEST = "masroof_test"
        private const val TEST_CHANNEL = "test"

        /** Posts a harmless notification that the reader should see within a second. */
        fun sendTest(context: Context) {
            val nm = context.getSystemService(android.app.NotificationManager::class.java) ?: return
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(android.app.NotificationChannel(TEST_CHANNEL, "Test", android.app.NotificationManager.IMPORTANCE_LOW))
            }
            val n = androidx.core.app.NotificationCompat.Builder(context, TEST_CHANNEL)
                .setSmallIcon(app.masroof.R.drawable.ic_launcher_foreground)
                .setContentTitle("Masroof test")
                .setContentText("${app.masroof.ui.Money.defaultCurrency} 1.00 test purchase")
                .setTimeoutAfter(10_000)
                .setExtras(android.os.Bundle().apply { putBoolean(EXTRA_TEST, true) })
                .build()
            runCatching { nm.notify(9911, n) }
        }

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

        /** Email and shopping apps send marketing with prices in it: they count only when a saved template matches. */
        val TEMPLATE_ONLY_APPS = setOf(
            "com.google.android.gm", "com.microsoft.office.outlook", "com.yahoo.mobile.client.android.mail",
            "com.samsung.android.email.provider", "ch.protonmail.android", "com.readdle.spark", "me.bluemail.mail",
            "com.alibaba.aliexpresshd", "com.amazon.mShop.android.shopping", "com.noon.buyerapp", "com.zzkko",
            "com.einnovation.temu", "com.alibaba.intl.android.apps.poseidon",
        )

        /** Tap-to-pay apps. Their notifications are treated as purchases. */
        val WALLET_APPS = setOf(
            "com.google.android.apps.walletnfcrel",   // Google Wallet (Google Pay in Qatar and most countries)
            "com.google.android.gms",                 // Google Play services posts Wallet tap notifications on some phones
            "com.google.android.apps.nbu.paisa.user", // Google Pay app (India, Singapore)
            "com.samsung.android.spay",               // Samsung Wallet / Samsung Pay
            "com.samsung.android.spaylite",           // Samsung Pay Mini
            "com.samsung.android.samsungpay.gear",    // Samsung Pay on Galaxy Watch
            "com.huawei.wallet",                      // Huawei Wallet / Huawei Pay
        )

        fun isEnabled(context: Context): Boolean =
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

        fun installedWallets(context: Context): List<String> {
            val pm = context.packageManager
            return listOf(
                "com.google.android.apps.walletnfcrel" to "Google Wallet",
                "com.google.android.apps.nbu.paisa.user" to "Google Pay",
                "com.samsung.android.spay" to "Samsung Wallet",
                "com.samsung.android.spaylite" to "Samsung Pay Mini",
            ).filter { (p, _) -> runCatching { pm.getPackageInfo(p, 0) }.isSuccess }.map { it.second }
        }

        /** Asks Android to reconnect the reader if it was stopped (happens after some updates). */
        fun rebind(context: Context) {
            runCatching {
                NotificationListenerService.requestRebind(android.content.ComponentName(context, NotificationReader::class.java))
            }
        }

        private const val PREFS = "notif_log"
        private const val MAX = 25

        @Synchronized
        fun log(context: Context, app: String, title: String, text: String, time: Long, outcome: String) {
            val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val arr = runCatching { JSONArray(sp.getString("log", "[]")) }.getOrDefault(JSONArray())
            val out = JSONArray()
            out.put(JSONObject().put("a", app).put("t", title.take(80)).put("x", text.take(200)).put("w", time).put("o", outcome))
            for (i in 0 until minOf(arr.length(), MAX - 1)) out.put(arr.get(i))
            sp.edit().putString("log", out.toString()).apply()
        }

        fun recent(context: Context): List<Seen> {
            val arr = runCatching {
                JSONArray(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("log", "[]"))
            }.getOrDefault(JSONArray())
            return (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Seen(o.optString("a"), o.optString("t"), o.optString("x"), o.optLong("w"), o.optString("o"))
            }
        }

        fun clearLog(context: Context) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        }
    }
}
