package app.masroof.sms

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.masroof.MainActivity
import app.masroof.MasroofApp
import app.masroof.R
import app.masroof.data.Repository
import app.masroof.data.Txn
import app.masroof.data.TxnKind
import app.masroof.ui.Money
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

object Notifier {
    private const val CH_PURCHASES = "purchases"
    private const val CH_WARNINGS = "warnings"
    private const val CH_SUMMARY = "summary"
    const val EXTRA_TXN = "txnId"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CH_PURCHASES, context.getString(R.string.channel_purchases), NotificationManager.IMPORTANCE_DEFAULT))
            nm.createNotificationChannel(NotificationChannel(CH_WARNINGS, context.getString(R.string.channel_warnings), NotificationManager.IMPORTANCE_HIGH))
            nm.createNotificationChannel(NotificationChannel(CH_SUMMARY, context.getString(R.string.channel_summary), NotificationManager.IMPORTANCE_LOW))
        }
    }

    private fun allowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun openTxn(context: Context, id: Long): PendingIntent = PendingIntent.getActivity(
        context, id.toInt(),
        Intent(context, MainActivity::class.java).putExtra(EXTRA_TXN, id)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun inQuietHours(): Boolean {
        val h = LocalTime.now().hour
        return h >= 22 || h < 7
    }

    /** Called after every new purchase: the purchase alert, then any budget warning it causes. */
    suspend fun purchase(context: Context, repo: Repository, txn: Txn, categoryName: String?) {
        app.masroof.widget.MasroofWidget.refresh(context)
        val prefs = repo.settings.prefs.value
        if (!prefs.onboarded || !allowed(context)) return
        if (txn.kind != TxnKind.EXPENSE && txn.kind != TxnKind.REFUND) return
        ensureChannel(context)

        val cycle = repo.cycle()
        val txns = repo.dao.txnsBetweenNow(cycle.startMillis, cycle.endMillis)
        val spent = repo.spent(txns)
        val left = repo.effectiveBudget() - spent
        val today = if (repo.effectiveBudget() > 0) maxOf(0, left / cycle.daysLeft()) else null

        if (prefs.notifyPurchases && !(prefs.quietHours && inQuietHours())) {
            val title = if (prefs.hideAmounts) context.getString(R.string.notif_new_purchase)
            else context.getString(R.string.notif_title, Money.format(txn.amountMinor, txn.currency), txn.merchant)
            val body = buildList {
                add(categoryName ?: context.getString(R.string.needs_category))
                if (today != null && !prefs.hideAmounts) add(context.getString(R.string.notif_left_today, Money.format(today)))
            }.joinToString(" · ")
            val n = NotificationCompat.Builder(context, CH_PURCHASES)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText(body)
                .setContentIntent(openTxn(context, txn.id))
                .addAction(0, context.getString(R.string.change_category), openTxn(context, txn.id))
                .setAutoCancel(true)
                .build()
            runCatching { NotificationManagerCompat.from(context).notify(txn.id.toInt(), n) }
        }

        if (prefs.budgetWarnings && prefs.warnAt > 0 && txn.kind == TxnKind.EXPENSE) {
            warnIfCrossed(context, repo, txn, txns, spent, repo.effectiveBudget())
        }
    }

    private suspend fun warnIfCrossed(context: Context, repo: Repository, txn: Txn, txns: List<Txn>, spent: Long, budget: Long) {
        val before = spent - txn.countedMinor
        var message: String? = null
        if (budget > 0 && before < budget && spent >= budget) {
            message = context.getString(R.string.warn_total_over, Money.format(spent - budget))
        } else {
            val cat = repo.dao.categoriesNow().firstOrNull { it.id == txn.categoryId }
            if (cat != null && cat.limitMinor > 0) {
                val catSpent = repo.spent(txns.filter { it.categoryId == cat.id })
                val catBefore = catSpent - txn.countedMinor
                val name = if (context.resources.configuration.locales[0].language == "ar") cat.nameAr else cat.name
                message = when {
                    catBefore < cat.limitMinor && catSpent >= cat.limitMinor -> context.getString(R.string.warn_cat_over, name)
                    cat.id in repo.settings.prefs.value.pausedIds -> context.getString(R.string.warn_paused, name)
                    catBefore < cat.limitMinor * repo.settings.prefs.value.warnAt / 100 && catSpent >= cat.limitMinor * repo.settings.prefs.value.warnAt / 100 ->
                        context.getString(R.string.warn_cat_80, name, Money.format(cat.limitMinor - catSpent))
                    else -> null
                }
            }
        }
        message ?: return
        val n = NotificationCompat.Builder(context, CH_WARNINGS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(context.getString(R.string.warn_title))
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(openApp(context))
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(100_000 + (txn.categoryId ?: 0).toInt(), n) }
    }

    suspend fun dailySummary(context: Context, repo: Repository) {
        val prefs = repo.settings.prefs.value
        if (!prefs.onboarded || !prefs.dailySummary || !allowed(context)) return
        ensureChannel(context)
        val zone = ZoneId.systemDefault()
        val startToday = LocalDate.now().atStartOfDay(zone).toInstant().toEpochMilli()
        val spentToday = repo.spent(repo.dao.txnsBetweenNow(startToday, startToday + 24L * 3600 * 1000))
        val cycle = repo.cycle()
        val spent = repo.spent(repo.dao.txnsBetweenNow(cycle.startMillis, cycle.endMillis))
        val left = prefs.budgetMinor - spent
        val tomorrow = if (prefs.budgetMinor > 0) maxOf(0, left / maxOf(1, cycle.daysLeft() - 1)) else null
        val text = buildList {
            add(context.getString(R.string.summary_spent, Money.format(spentToday)))
            if (tomorrow != null) add(context.getString(R.string.summary_left, Money.format(maxOf(0L, left))))
        }.joinToString(" · ")
        val n = NotificationCompat.Builder(context, CH_SUMMARY)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(context.getString(R.string.summary_title))
            .setContentText(if (prefs.hideAmounts) context.getString(R.string.summary_hidden) else text)
            .setContentIntent(openApp(context))
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(200_000, n) }
    }

    /** Sets (or clears) the once-a-day summary alarm at the chosen hour. */
    fun scheduleSummary(context: Context, enabled: Boolean, hour: Int) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            context, 1, Intent(context, SummaryReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        am.cancel(pi)
        if (!enabled) return
        val zone = ZoneId.systemDefault()
        var next = LocalDate.now().atTime(hour, 0).atZone(zone)
        if (!next.toInstant().isAfter(java.time.Instant.now())) next = next.plusDays(1)
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), AlarmManager.INTERVAL_DAY, pi)
    }
}

/** Fires once a day for the summary, and after a restart to set the alarm again. */
class SummaryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as MasroofApp
        val prefs = app.repo.settings.prefs.value
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Notifier.scheduleSummary(context, prefs.dailySummary, prefs.summaryHour)
            return
        }
        val pending = goAsync()
        app.appScope.launch {
            try { Notifier.dailySummary(context, app.repo) } finally { pending.finish() }
        }
    }
}
