package app.masroof.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import app.masroof.R
import app.masroof.Routes
import app.masroof.data.Bill
import app.masroof.data.Category
import app.masroof.data.Cycle
import app.masroof.data.Goal
import app.masroof.data.Prefs
import app.masroof.data.Repository
import app.masroof.data.Txn
import app.masroof.data.TxnKind
import app.masroof.ui.AnimatedAmount
import app.masroof.ui.CardBox
import app.masroof.ui.IconTile
import app.masroof.ui.InkCard
import app.masroof.ui.Money
import app.masroof.ui.Pill
import app.masroof.ui.PrimaryButton
import app.masroof.ui.ProgressBar
import app.masroof.ui.SecondaryButton
import app.masroof.ui.SelectChip
import app.masroof.ui.TopBar
import app.masroof.ui.appear
import app.masroof.ui.label
import app.masroof.ui.pressable
import app.masroof.ui.theme.C
import app.masroof.ui.theme.Fonts
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

// ---------------------------------------------------------------------------------------------
// Home widgets: the user picks which ones show, their order, size and options.
// Saved in Prefs.homeCards as "type:size:param,type:size:param" (size h = half, f = full).
// ---------------------------------------------------------------------------------------------

data class Tile(val type: String, val half: Boolean = false, val param: String = "")

object Tiles {
    /** Types that can sit side by side, two to a row. */
    val CAN_BE_HALF = setOf("spent", "count", "daily", "category", "goal", "balance")
    val ALL = listOf("balance", "spent", "count", "daily", "category", "budgets", "goal", "bills", "chart", "merchants", "quick", "accounts", "review", "recent")

    fun parse(raw: String): List<Tile> {
        val parts = raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.none { ':' in it }) return migrate(parts)
        return parts.mapNotNull { p ->
            val bits = p.split(':')
            val type = bits[0]
            if (type !in ALL) null else Tile(type, bits.getOrNull(1) == "h" && type in CAN_BE_HALF, bits.getOrNull(2).orEmpty())
        }
    }

    fun write(tiles: List<Tile>): String = tiles.joinToString(",") { "${it.type}:${if (it.half) "h" else "f"}:${it.param}" }

    /** Old v0.4 card list ("safe,accounts,-review,…") → widgets. */
    private fun migrate(old: List<String>): List<Tile> {
        if (old.isEmpty()) return parse(Prefs.DEFAULT_HOME)
        return old.filter { !it.startsWith("-") }.flatMap { k ->
            when (k) {
                "safe" -> listOf(Tile("balance", false, "auto"))
                "today" -> listOf(Tile("spent", true, "today"), Tile("count", true, "today"))
                "recent" -> listOf(Tile("recent", false, "6"))
                in ALL -> listOf(Tile(k))
                else -> emptyList()
            }
        }
    }

    fun title(type: String): Int = when (type) {
        "balance" -> R.string.w_balance
        "spent" -> R.string.w_spent
        "count" -> R.string.w_count
        "daily" -> R.string.w_daily
        "category" -> R.string.w_category
        "budgets" -> R.string.w_budgets
        "goal" -> R.string.w_goal
        "bills" -> R.string.w_bills
        "chart" -> R.string.w_chart
        "merchants" -> R.string.w_merchants
        "quick" -> R.string.w_quick
        "accounts" -> R.string.w_accounts
        "review" -> R.string.w_review
        else -> R.string.w_recent
    }

    fun desc(type: String): Int = when (type) {
        "balance" -> R.string.wd_balance
        "spent" -> R.string.wd_spent
        "count" -> R.string.wd_count
        "daily" -> R.string.wd_daily
        "category" -> R.string.wd_category
        "budgets" -> R.string.wd_budgets
        "goal" -> R.string.wd_goal
        "bills" -> R.string.wd_bills
        "chart" -> R.string.wd_chart
        "merchants" -> R.string.wd_merchants
        "quick" -> R.string.wd_quick
        "accounts" -> R.string.wd_accounts
        "review" -> R.string.wd_review
        else -> R.string.wd_recent
    }

    fun default(type: String): Tile = when (type) {
        "balance" -> Tile("balance", false, "auto")
        "spent" -> Tile("spent", true, "today")
        "count" -> Tile("count", true, "today")
        "daily" -> Tile("daily", true)
        "category" -> Tile("category", true)
        "recent" -> Tile("recent", false, "6")
        else -> Tile(type)
    }
}

/** Period options for "spent" and "count". */
fun periodRange(period: String, cycle: Cycle, weekStart: Int, today: LocalDate = LocalDate.now()): Pair<Long, Long> {
    val zone = ZoneId.systemDefault()
    fun ms(d: LocalDate) = d.atStartOfDay(zone).toInstant().toEpochMilli()
    return when (period) {
        "today" -> ms(today) to ms(today.plusDays(1))
        "week" -> {
            val start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.of(weekStart.coerceIn(1, 7))))
            ms(start) to ms(start.plusDays(7))
        }
        "month" -> ms(today.withDayOfMonth(1)) to ms(today.withDayOfMonth(1).plusMonths(1))
        else -> cycle.startMillis to cycle.endMillis
    }
}

@Composable
fun periodLabel(period: String): String = stringResource(
    when (period) {
        "today" -> R.string.p_today
        "week" -> R.string.p_week
        "month" -> R.string.p_month
        else -> R.string.p_cycle
    }
)

/** Everything a widget may need, gathered once by HomeScreen. */
class HomeData(
    val repo: Repository,
    val prefs: Prefs,
    val cycle: Cycle,
    val cycleTxns: List<Txn>,
    val allTxns: List<Txn>,
    val cats: List<Category>,
    val goals: List<Goal>,
    val bills: List<Bill>,
    val budget: Long,
) {
    val spentCycle: Long = repo.spent(cycleTxns)
    val hidden: Set<Long> = cats.filter { it.hidden }.map { it.id }.toSet()
    fun txnsIn(period: String): List<Txn> {
        val (from, to) = periodRange(period, cycle, prefs.weekStart)
        return allTxns.filter { it.time in from until to }
    }
}

/** Lays widgets out: full ones get a row each, consecutive half ones pair up. */
@Composable
fun HomeTiles(tiles: List<Tile>, d: HomeData, nav: NavHostController, extra: @Composable (Tile, Int) -> Unit) {
    var i = 0
    while (i < tiles.size) {
        val t = tiles[i]
        val next = tiles.getOrNull(i + 1)
        if (t.half && next != null && next.half) {
            val idx = i
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 12.dp).height(androidx.compose.foundation.layout.IntrinsicSize.Min).appear(idx),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(Modifier.weight(1f).fillMaxHeight()) { SmallTile(t, d, nav) }
                Box(Modifier.weight(1f).fillMaxHeight()) { SmallTile(next, d, nav) }
            }
            i += 2
        } else {
            val idx = i
            if (t.half || t.type in setOf("spent", "count", "daily", "category")) {
                Box(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp).appear(idx)) { SmallTile(t, d, nav) }
            } else {
                extra(t, idx)
            }
            i += 1
        }
    }
}

/** Compact stat widgets (also used full-width). */
@Composable
private fun SmallTile(t: Tile, d: HomeData, nav: NavHostController) {
    when (t.type) {
        "spent" -> {
            val s = d.repo.spent(d.txnsIn(t.param.ifBlank { "today" }))
            StatBox(stringResource(R.string.spent_in, periodLabel(t.param.ifBlank { "today" })), Money.plain(s, true), null) { nav.navigate(Routes.TRANSACTIONS) }
        }
        "count" -> {
            val n = d.txnsIn(t.param.ifBlank { "today" }).count { it.kind == TxnKind.EXPENSE }
            StatBox(stringResource(R.string.purchases_in, periodLabel(t.param.ifBlank { "today" })), "$n", null) { nav.navigate(Routes.TRANSACTIONS) }
        }
        "daily" -> {
            val left = d.budget - d.spentCycle
            val per = if (d.budget > 0) maxOf(0L, left / d.cycle.daysLeft()) else null
            StatBox(
                stringResource(R.string.w_daily), per?.let { Money.plain(it, true) } ?: "—",
                if (per == null) stringResource(R.string.set_budget_short) else stringResource(R.string.days_left, d.cycle.daysLeft().toInt())
            ) { nav.navigate(if (d.budget > 0) Routes.BUDGETS else Routes.SETUP) }
        }
        "category" -> {
            val c = d.cats.firstOrNull { it.id.toString() == t.param } ?: d.cats.firstOrNull { it.limitMinor > 0 } ?: d.cats.firstOrNull()
            if (c == null) StatBox(stringResource(R.string.w_category), "—", null) {} else {
                val s = d.repo.spent(d.cycleTxns.filter { it.categoryId == c.id })
                CardBox(Modifier.fillMaxWidth().fillMaxHeight().pressable { nav.navigate(Routes.category(c.id)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(Color(c.color)))
                        Spacer(Modifier.width(6.dp))
                        Text(c.label(), fontSize = 12.sp, color = C.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (c.limitMinor > 0) {
                        val left = c.limitMinor - s
                        Text(Money.plain(maxOf(0L, left), true), fontSize = 24.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display, color = if (left < 0) C.Warn else C.Ink)
                        Text(if (left < 0) stringResource(R.string.over_by, Money.plain(-left, true)) else stringResource(R.string.left_short), fontSize = 11.sp, color = C.Muted)
                        Spacer(Modifier.height(6.dp))
                        ProgressBar(s.toFloat() / c.limitMinor, if (left < 0) C.Warn else Color(c.color), C.Divider, 5)
                    } else {
                        Text(Money.plain(s, true), fontSize = 24.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display)
                        Text(stringResource(R.string.spent_so_far_short), fontSize = 11.sp, color = C.Muted)
                    }
                }
            }
        }
        "goal" -> GoalTile(d.goals.firstOrNull { it.id.toString() == t.param } ?: d.goals.firstOrNull(), nav, compact = true)
        "balance" -> BalanceTile(t, d, nav, compact = true)
    }
}

@Composable
private fun StatBox(label: String, value: String, sub: String?, onClick: () -> Unit) {
    CardBox(Modifier.fillMaxWidth().fillMaxHeight().pressable(onClick = onClick)) {
        Text(label, fontSize = 12.sp, color = C.Muted, maxLines = 2)
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display)
        if (sub != null) Text(sub, fontSize = 11.sp, color = C.Muted)
    }
}

/**
 * The main money widget. With a budget it starts at the full budget and counts down as you spend;
 * without one (or if the user prefers) it starts at 0 and counts up.
 */
@Composable
fun BalanceTile(t: Tile, d: HomeData, nav: NavHostController, compact: Boolean = false, index: Int = 0) {
    val mode = when (t.param) {
        "left" -> if (d.budget > 0) "left" else "spent"
        "spent" -> "spent"
        else -> if (d.budget > 0) "left" else "spent"
    }
    val left = d.budget - d.spentCycle
    val over = d.budget > 0 && left < 0
    val since = d.cycle.start.format(java.time.format.DateTimeFormatter.ofPattern("d MMM"))
    if (compact) {
        CardBox(Modifier.fillMaxWidth().fillMaxHeight().pressable { nav.navigate(Routes.BUDGETS) }) {
            Text(stringResource(if (mode == "left") R.string.bal_left else R.string.bal_spent), fontSize = 12.sp, color = C.Muted)
            Text(
                Money.plain(if (mode == "left") maxOf(0L, left) else d.spentCycle, true),
                fontSize = 24.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display, color = if (over) C.Warn else C.Ink
            )
            if (d.budget > 0) {
                Spacer(Modifier.height(6.dp))
                ProgressBar(
                    if (mode == "left") left.toFloat() / d.budget else d.spentCycle.toFloat() / d.budget,
                    if (over) C.Warn else C.Ink, C.Divider, 5
                )
            }
        }
        return
    }
    InkCard(Modifier.padding(horizontal = 16.dp).padding(top = 14.dp).appear(index).pressable { nav.navigate(Routes.BUDGETS) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(if (mode == "left") R.string.bal_left else R.string.bal_spent),
                color = C.OnInkMuted, fontSize = 13.sp, modifier = Modifier.weight(1f)
            )
            if (d.budget > 0) {
                if (over) Pill(stringResource(R.string.over_budget), C.WarnBright, C.OnAccent)
                else Pill(stringResource(R.string.on_track), C.Lime, C.OnAccent)
            }
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(Money.defaultCurrency, color = C.OnInkMuted, fontSize = 18.sp, modifier = Modifier.padding(bottom = 10.dp))
            Spacer(Modifier.width(8.dp))
            AnimatedAmount(
                if (mode == "left") maxOf(0L, left) else d.spentCycle,
                color = if (over) C.WarnBright else C.Lime, fontSize = 56.sp
            )
        }
        if (d.budget > 0) {
            ProgressBar(
                if (mode == "left") left.toFloat() / d.budget else d.spentCycle.toFloat() / d.budget,
                if (over) C.WarnBright else C.Lime, C.Track
            )
            Row {
                Text(
                    when {
                        over -> stringResource(R.string.over_by, Money.format(-left))
                        mode == "left" -> stringResource(R.string.bal_of_spent, Money.plain(d.budget, true), Money.plain(d.spentCycle, true))
                        else -> stringResource(R.string.bal_of_left, Money.plain(d.budget, true), Money.plain(left, true))
                    },
                    color = C.OnInkMuted, fontSize = 13.sp, modifier = Modifier.weight(1f)
                )
                Text(stringResource(R.string.days_left, d.cycle.daysLeft().toInt()), color = C.OnInkMuted, fontSize = 13.sp)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.bal_since, since), color = C.OnInkMuted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text(
                    stringResource(R.string.set_budget_short), color = C.Lime, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).pressable { nav.navigate(Routes.SETUP) }.padding(4.dp)
                )
            }
        }
    }
}

@Composable
fun GoalTile(g: Goal?, nav: NavHostController, compact: Boolean, index: Int = 0) {
    if (g == null) {
        if (compact) StatBox(stringResource(R.string.w_goal), "—", stringResource(R.string.new_goal)) { nav.navigate(Routes.goal(0)) }
        return
    }
    val pct = if (g.targetMinor > 0) (g.savedMinor * 100 / g.targetMinor).toInt() else 0
    if (compact) {
        CardBox(Modifier.fillMaxWidth().fillMaxHeight().pressable { nav.navigate(Routes.GOALS) }) {
            Text(g.name, fontSize = 12.sp, color = C.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$pct%", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display)
            Text("${Money.plain(g.savedMinor, true)} / ${Money.plain(g.targetMinor, true)}", fontSize = 11.sp, color = C.Muted)
            Spacer(Modifier.height(6.dp))
            ProgressBar(pct / 100f, C.Ink, C.Divider, 5)
        }
        return
    }
    CardBox(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp).appear(index).pressable { nav.navigate(Routes.GOALS) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(g.icon, C.Ink, 36)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(g.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("${Money.plain(g.savedMinor, true)} / ${Money.plain(g.targetMinor, true)}", fontSize = 12.sp, color = C.Muted)
            }
            Text("$pct%", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        ProgressBar(pct / 100f, C.Ink, C.Divider, 6)
    }
}

@Composable
fun BillsTile(d: HomeData, nav: NavHostController, index: Int) {
    val today = LocalDate.now()
    fun nextDue(b: Bill): LocalDate {
        val thisMonth = today.withDayOfMonth(minOf(b.dayOfMonth, today.lengthOfMonth()))
        return if (!thisMonth.isBefore(today)) thisMonth
        else today.plusMonths(1).let { it.withDayOfMonth(minOf(b.dayOfMonth, it.lengthOfMonth())) }
    }
    val upcoming = d.bills.filter { it.confirmed && !it.dismissed }.map { it to nextDue(it) }.sortedBy { it.second }.take(3)
    CardBox(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp).appear(index).pressable { nav.navigate(Routes.BILLS) }) {
        Text(stringResource(R.string.w_bills), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        if (upcoming.isEmpty()) {
            Text(stringResource(R.string.no_bills), fontSize = 12.sp, color = C.Muted, modifier = Modifier.padding(top = 6.dp))
        }
        upcoming.forEach { (b, due) ->
            val days = java.time.temporal.ChronoUnit.DAYS.between(today, due).toInt()
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(b.name, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(if (days == 0) stringResource(R.string.due_today) else stringResource(R.string.due_in, days), fontSize = 12.sp, color = if (days <= 2) C.Warn else C.Muted)
                }
                Text(Money.plain(b.amountMinor, true), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun ChartTile(d: HomeData, nav: NavHostController, index: Int) {
    val today = LocalDate.now()
    val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val values = days.map { day -> d.repo.spent(d.allTxns.filter { Repository.dayOf(it.time) == day }) }
    val max = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    CardBox(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp).appear(index).pressable { nav.navigate(Routes.INSIGHTS) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.w_chart), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(Money.plain(values.sum(), true), fontSize = 13.sp, color = C.Muted)
        }
        Row(Modifier.fillMaxWidth().height(96.dp).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            values.forEachIndexed { n, v ->
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.fillMaxWidth().fillMaxHeight((v.toFloat() / max).coerceIn(0.04f, 1f) * 0.8f)
                            .clip(RoundedCornerShape(6.dp)).background(if (n == 6) C.Lime else C.Track)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(days[n].dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, java.util.Locale.getDefault()), fontSize = 11.sp, color = C.Muted)
                }
            }
        }
    }
}

@Composable
fun MerchantsTile(d: HomeData, nav: NavHostController, index: Int) {
    val top = d.cycleTxns.filter { it.kind == TxnKind.EXPENSE && it.categoryId !in d.hidden }
        .groupBy { it.merchant }.mapValues { e -> e.value.sumOf { it.countedMinor } to e.value.size }
        .entries.sortedByDescending { it.value.first }.take(3)
    CardBox(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp).appear(index).pressable { nav.navigate(Routes.INSIGHTS) }) {
        Text(stringResource(R.string.w_merchants), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        if (top.isEmpty()) Text(stringResource(R.string.no_purchases), fontSize = 12.sp, color = C.Muted, modifier = Modifier.padding(top = 6.dp))
        top.forEachIndexed { n, e ->
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${n + 1}", fontSize = 13.sp, color = C.Muted, modifier = Modifier.width(20.dp))
                Text(e.key, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.times, e.value.second), fontSize = 12.sp, color = C.Muted)
                Spacer(Modifier.width(10.dp))
                Text(Money.plain(e.value.first, true), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun QuickTile(nav: NavHostController, index: Int) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 12.dp).appear(index),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        listOf(
            R.string.q_add to Routes.ADD,
            R.string.q_search to Routes.TRANSACTIONS,
            R.string.q_insights to Routes.INSIGHTS,
            R.string.q_budgets to Routes.BUDGETS,
        ).forEach { (label, route) ->
            Box(
                Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(16.dp)).background(C.Card)
                    .border(1.dp, C.Line, RoundedCornerShape(16.dp)).pressable { nav.navigate(route) },
                contentAlignment = Alignment.Center
            ) { Text(stringResource(label), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Editor
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeCardsScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val prefs by repo.settings.prefs.collectAsState()
    val cats by remember { repo.dao.categories() }.collectAsState(initial = emptyList())
    val goals by remember { repo.dao.goals() }.collectAsState(initial = emptyList())
    val items = remember { mutableStateListOf<Tile>().apply { addAll(Tiles.parse(prefs.homeCards)) } }
    var editing by remember { mutableStateOf<Int?>(null) }
    var adding by remember { mutableStateOf(false) }
    fun save() = repo.settings.update { it.copy(homeCards = Tiles.write(items)) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        TopBar(stringResource(R.string.customise_home), onBack = { nav.popBackStack() })
        Text(stringResource(R.string.customise_home_body), color = C.Muted, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 20.dp))
        PrimaryButton(stringResource(R.string.w_add), { adding = true }, Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 14.dp))
        CardBox(Modifier.padding(16.dp)) {
            if (items.isEmpty()) Text(stringResource(R.string.w_empty), fontSize = 13.sp, color = C.Muted)
            items.forEachIndexed { i, t ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).pressable { editing = i }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).padding(start = 4.dp)) {
                        Text(stringResource(Tiles.title(t.type)), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(tileSummary(t, cats, goals), fontSize = 12.sp, color = C.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { val x = items.removeAt(i); items.add(i - 1, x); save() }, enabled = i > 0) {
                        Icon(Icons.Filled.KeyboardArrowUp, contentDescription = stringResource(R.string.move_up))
                    }
                    IconButton(onClick = { val x = items.removeAt(i); items.add(i + 1, x); save() }, enabled = i < items.size - 1) {
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(R.string.move_down))
                    }
                    IconButton(onClick = { items.removeAt(i); save() }) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.w_remove), tint = C.Muted)
                    }
                }
                if (i < items.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
            }
        }
        Text(
            stringResource(R.string.w_reset), fontSize = 13.sp, color = C.Muted, fontWeight = FontWeight.Medium,
            modifier = Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(12.dp))
                .pressable { items.clear(); items.addAll(Tiles.parse(Prefs.DEFAULT_HOME)); save() }.padding(12.dp)
        )
    }

    if (adding) {
        ModalBottomSheet(onDismissRequest = { adding = false }, containerColor = C.Ground) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding().padding(bottom = 16.dp)) {
                Text(stringResource(R.string.w_add), fontSize = 22.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display, modifier = Modifier.padding(start = 4.dp, bottom = 10.dp))
                Tiles.ALL.forEach { type ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp)).background(C.Card)
                            .border(1.dp, C.Line, RoundedCornerShape(16.dp))
                            .pressable { items.add(Tiles.default(type)); save(); adding = false; editing = items.size - 1 }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(Tiles.title(type)), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text(stringResource(Tiles.desc(type)), fontSize = 12.sp, color = C.Muted)
                        }
                        Text("+", fontSize = 22.sp, color = C.Muted)
                    }
                }
            }
        }
    }

    editing?.let { idx ->
        val t = items.getOrNull(idx)
        if (t == null) { editing = null; return@let }
        ModalBottomSheet(onDismissRequest = { editing = null }, containerColor = C.Ground) {
            Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp)) {
                Text(stringResource(Tiles.title(t.type)), fontSize = 22.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display)
                Text(stringResource(Tiles.desc(t.type)), fontSize = 13.sp, color = C.Muted, modifier = Modifier.padding(top = 4.dp))
                fun set(n: Tile) { items[idx] = n; save() }

                if (t.type in Tiles.CAN_BE_HALF) {
                    OptionLabel(stringResource(R.string.w_size))
                    ChipRow {
                        SelectChip(stringResource(R.string.w_half), t.half) { set(t.copy(half = true)) }
                        SelectChip(stringResource(R.string.w_full), !t.half) { set(t.copy(half = false)) }
                    }
                    if (t.half) Text(stringResource(R.string.w_half_hint), fontSize = 12.sp, color = C.Muted, modifier = Modifier.padding(top = 6.dp))
                }
                when (t.type) {
                    "balance" -> {
                        OptionLabel(stringResource(R.string.w_show))
                        ChipRow {
                            SelectChip(stringResource(R.string.bal_mode_auto), t.param == "auto" || t.param.isBlank()) { set(t.copy(param = "auto")) }
                            SelectChip(stringResource(R.string.bal_left), t.param == "left") { set(t.copy(param = "left")) }
                            SelectChip(stringResource(R.string.bal_spent), t.param == "spent") { set(t.copy(param = "spent")) }
                        }
                        Text(stringResource(R.string.bal_mode_hint), fontSize = 12.sp, color = C.Muted, modifier = Modifier.padding(top = 6.dp))
                    }
                    "spent", "count" -> {
                        OptionLabel(stringResource(R.string.w_period))
                        ChipRow {
                            listOf("today", "week", "month", "cycle").forEach { p ->
                                SelectChip(periodLabel(p), t.param.ifBlank { "today" } == p) { set(t.copy(param = p)) }
                            }
                        }
                    }
                    "category" -> {
                        OptionLabel(stringResource(R.string.w_which_category))
                        ChipRow { cats.filter { !it.hidden }.forEach { c -> SelectChip(c.label(), t.param == c.id.toString()) { set(t.copy(param = c.id.toString())) } } }
                    }
                    "goal" -> {
                        OptionLabel(stringResource(R.string.w_which_goal))
                        if (goals.isEmpty()) Text(stringResource(R.string.no_goals), fontSize = 13.sp, color = C.Muted)
                        ChipRow { goals.forEach { g -> SelectChip(g.name, t.param == g.id.toString()) { set(t.copy(param = g.id.toString())) } } }
                    }
                    "recent" -> {
                        OptionLabel(stringResource(R.string.w_how_many))
                        ChipRow { listOf("3", "6", "10").forEach { n -> SelectChip(n, t.param.ifBlank { "6" } == n) { set(t.copy(param = n)) } } }
                    }
                }
                Spacer(Modifier.height(18.dp))
                SecondaryButton(stringResource(R.string.w_remove), { items.removeAt(idx); save(); editing = null }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                PrimaryButton(stringResource(R.string.done), { editing = null }, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun OptionLabel(text: String) {
    Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { content() }
}

@Composable
private fun tileSummary(t: Tile, cats: List<Category>, goals: List<Goal>): String {
    val size = if (t.half) stringResource(R.string.w_half) else stringResource(R.string.w_full)
    val extra = when (t.type) {
        "balance" -> stringResource(
            when (t.param) { "left" -> R.string.bal_left; "spent" -> R.string.bal_spent; else -> R.string.bal_mode_auto }
        )
        "spent", "count" -> periodLabel(t.param.ifBlank { "today" })
        "category" -> cats.firstOrNull { it.id.toString() == t.param }?.label() ?: ""
        "goal" -> goals.firstOrNull { it.id.toString() == t.param }?.name ?: ""
        "recent" -> t.param.ifBlank { "6" }
        else -> ""
    }
    return listOf(if (t.type in Tiles.CAN_BE_HALF) size else "", extra).filter { it.isNotBlank() }.joinToString(" · ")
}
