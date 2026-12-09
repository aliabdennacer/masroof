package app.masroof.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.masroof.MasroofApp
import app.masroof.R
import app.masroof.data.Category
import app.masroof.data.Repository
import app.masroof.data.Txn
import app.masroof.data.TxnKind
import app.masroof.ui.Money
import app.masroof.ui.label
import app.masroof.ui.theme.C
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
fun rememberRepo(): Repository = (LocalContext.current.applicationContext as MasroofApp).repo

@Composable
fun Category?.colorOr(): Color = this?.let { Color(it.color) } ?: C.Muted

fun amountText(t: Txn): String {
    val v = Money.plain(t.countedMinor)
    val prefix = when (t.kind) {
        TxnKind.EXPENSE, TxnKind.SENT_HOME -> "−"
        TxnKind.REFUND, TxnKind.INCOME -> "+"
        else -> ""
    }
    val cur = if (t.currency != app.masroof.ui.Money.defaultCurrency) " ${t.currency}" else ""
    return prefix + v + cur
}

@Composable
fun amountColor(t: Txn): Color = when (t.kind) {
    TxnKind.REFUND, TxnKind.INCOME -> C.Good
    TxnKind.TRANSFER, TxnKind.IGNORED -> C.Muted
    else -> C.Ink
}

@Composable
fun kindLabel(k: TxnKind): String = stringResource(
    when (k) {
        TxnKind.EXPENSE -> R.string.kind_expense
        TxnKind.REFUND -> R.string.kind_refund
        TxnKind.TRANSFER -> R.string.kind_transfer
        TxnKind.INCOME -> R.string.kind_income
        TxnKind.SENT_HOME -> R.string.kind_sent_home
        TxnKind.IGNORED -> R.string.kind_ignored
    }
)

/** "Food · QNB ••4417" style line under a merchant name. */
@Composable
fun metaLine(t: Txn, cats: List<Category>): String {
    val cat = cats.firstOrNull { it.id == t.categoryId }
    val first = when (t.kind) {
        TxnKind.EXPENSE, TxnKind.REFUND -> cat?.label() ?: stringResource(R.string.uncategorised)
        TxnKind.TRANSFER, TxnKind.IGNORED -> kindLabel(t.kind) + " · " + stringResource(R.string.not_counted)
        else -> kindLabel(t.kind)
    }
    val source = listOfNotNull(t.sender?.let { Repository.prettySender(it) }, t.card?.let { "••$it" }).joinToString(" ")
    return listOf(first, source.ifBlank { stringResource(R.string.cash) }).joinToString(" · ")
}

@Composable
fun dayLabel(day: LocalDate): String {
    val today = LocalDate.now()
    return when (day) {
        today -> stringResource(R.string.today)
        today.minusDays(1) -> stringResource(R.string.yesterday)
        else -> day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault()))
    }
}

fun shortDate(day: LocalDate): String =
    day.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))

fun timeText(millis: Long): String =
    java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).toLocalTime()
        .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Locale.getDefault()))
