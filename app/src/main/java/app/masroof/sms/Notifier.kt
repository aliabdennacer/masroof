package app.masroof.sms

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.masroof.MainActivity
import app.masroof.R
import app.masroof.data.Repository
import app.masroof.data.Txn
import app.masroof.data.TxnKind
import app.masroof.ui.Money

object Notifier {
    private const val CHANNEL = "purchases"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.channel_purchases), NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
    }

    suspend fun purchase(context: Context, repo: Repository, txn: Txn, categoryName: String?) {
        val prefs = repo.settings.prefs.value
        if (!prefs.notifyPurchases || !prefs.onboarded) return
        if (txn.kind != TxnKind.EXPENSE && txn.kind != TxnKind.REFUND) return
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        ensureChannel(context)

        val cycle = repo.cycle()
        val spent = repo.spent(repo.dao.txnsBetweenNow(cycle.startMillis, cycle.endMillis))
        val left = prefs.budgetMinor - spent
        val today = if (prefs.budgetMinor > 0) maxOf(0, left / cycle.daysLeft()) else null

        val title = if (prefs.hideAmounts) context.getString(R.string.notif_new_purchase)
        else context.getString(R.string.notif_title, Money.format(txn.amountMinor, txn.currency), txn.merchant)
        val body = buildList {
            add(categoryName ?: context.getString(R.string.needs_category))
            if (today != null && !prefs.hideAmounts) add(context.getString(R.string.notif_left_today, Money.format(today)))
        }.joinToString(" · ")

        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(txn.id.toInt(), n) }
    }
}
