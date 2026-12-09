package app.masroof.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
import android.widget.RemoteViews
import app.masroof.MainActivity
import app.masroof.MasroofApp
import app.masroof.R
import app.masroof.ui.Money
import app.masroof.ui.screens.Tiles
import kotlinx.coroutines.launch

/** Home-screen widget: budget left or spent so far, plus a quick "+" to add cash. */
class MasroofWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        refresh(context)
    }

    companion object {
        fun refresh(context: Context) {
            val app = context.applicationContext as? MasroofApp ?: return
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, MasroofWidget::class.java))
            if (ids.isEmpty()) return
            app.appScope.launch {
                val repo = app.repo
                val prefs = repo.settings.prefs.value
                val cycle = repo.cycle()
                val spent = repo.spent(repo.dao.txnsBetweenNow(cycle.startMillis, cycle.endMillis))
                val budget = repo.effectiveBudget()
                // Same choice as the main Home widget: budget left (counting down) or spent so far (counting up).
                val mode = Tiles.parse(prefs.homeCards).firstOrNull { it.type == "balance" }?.param ?: "auto"
                val showLeft = budget > 0 && mode != "spent"
                val value = if (showLeft) maxOf(0L, budget - spent) else spent
                val views = RemoteViews(context.packageName, R.layout.widget_safe)
                views.setTextViewText(R.id.widget_label, context.getString(if (showLeft) R.string.bal_left else R.string.bal_spent))
                views.setTextViewText(R.id.widget_amount, if (prefs.hideAmounts) "• • •" else Money.plain(value, compact = true))
                views.setTextViewText(
                    R.id.widget_sub,
                    "${prefs.currency} · " + context.getString(R.string.days_left, cycle.daysLeft().toInt())
                )
                views.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(
                    context, 10, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                ))
                views.setOnClickPendingIntent(R.id.widget_add, PendingIntent.getActivity(
                    context, 11, Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN, "add")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                ))
                manager.updateAppWidget(ids, views)
            }
        }
    }
}

/** Quick Settings tile: one tap to add a cash expense. */
class QuickAddTile : TileService() {
    @Suppress("DEPRECATION")
    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN, "add")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 12, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        } else {
            startActivityAndCollapse(intent)
        }
    }
}
