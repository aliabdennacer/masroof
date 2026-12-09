package app.masroof.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import app.masroof.R
import app.masroof.Routes
import app.masroof.data.Category
import app.masroof.ui.CardBox
import app.masroof.ui.Money
import app.masroof.ui.PrimaryButton
import app.masroof.ui.ProgressBar
import app.masroof.ui.SelectChip
import app.masroof.ui.ToggleRow
import app.masroof.ui.TopBar
import app.masroof.ui.appear
import app.masroof.ui.label
import app.masroof.ui.pressable
import app.masroof.ui.theme.C
import app.masroof.ui.theme.Fonts
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun BudgetsScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val prefs by repo.settings.prefs.collectAsState()
    val cycle = remember(prefs.payday, prefs.cycleType, prefs.weekStart) { repo.cycle() }
    val txns by remember(cycle) { repo.txnsInCycle(cycle) }.collectAsState(initial = emptyList())
    val cats by remember { repo.dao.categories() }.collectAsState(initial = emptyList())
    var editing by remember { mutableStateOf<Category?>(null) }
    var editingTotal by remember { mutableStateOf(false) }

    val byCat = repo.spentByCategory(txns)
    val spent = repo.spent(txns)
    val budget = repo.effectiveBudget()

    // Forecast: which category will run out before payday at today's pace.
    val today = LocalDate.now()
    val elapsed = maxOf(1, ChronoUnit.DAYS.between(cycle.start, today) + 1)
    val total = ChronoUnit.DAYS.between(cycle.start, cycle.end)
    val atRisk = cats.filter { it.limitMinor > 0 }.mapNotNull { c ->
        val s = byCat[c.id] ?: 0L
        if (s >= c.limitMinor || s == 0L) return@mapNotNull null
        val perDay = s.toDouble() / elapsed
        val daysToLimit = ((c.limitMinor - s) / perDay).toLong()
        val date = today.plusDays(daysToLimit)
        if (date.isBefore(cycle.end)) Triple(c, date, c.limitMinor - s) else null
    }.minByOrNull { it.second }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        TopBar(stringResource(R.string.budgets), onBack = null)
        Text(
            stringResource(R.string.cycle_label, shortDate(cycle.start), shortDate(cycle.end.minusDays(1))),
            fontSize = 13.sp, color = C.Muted, modifier = Modifier.padding(horizontal = 20.dp)
        )

        atRisk?.let { (c, date, leftInCat) ->
            val donor = cats.filter { it.limitMinor > 0 && it.id != c.id }.maxByOrNull { it.limitMinor - (byCat[it.id] ?: 0L) }
            Row(
                Modifier.padding(horizontal = 16.dp).padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .background(C.WarnSoft).padding(14.dp).appear(0),
                verticalAlignment = Alignment.Top
            ) {
                Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(C.Card), contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Outlined.TrendingUp, contentDescription = null, tint = C.Warn, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.forecast_title, c.label(), shortDate(date)), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = C.Warn)
                    Text(
                        if (donor != null) stringResource(R.string.forecast_body, Money.format(leftInCat), donor.label())
                        else stringResource(R.string.forecast_body_short, Money.format(leftInCat)),
                        fontSize = 13.sp, color = C.Warn
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.move_money), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFF7A2E06)).pressable { editing = c }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }
        }

        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(C.Strong).padding(14.dp)) {
                Text(stringResource(R.string.spent), fontSize = 12.sp, color = C.OnInkMuted)
                Text(Money.plain(spent, true), fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = C.Lime, fontFamily = Fonts.Display)
            }
            Column(Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(C.Card).pressable { editingTotal = true }.padding(14.dp)) {
                Text(stringResource(R.string.left) + " · " + prefs.currency, fontSize = 12.sp, color = C.Muted)
                Text(
                    if (budget > 0) Money.plain(budget - spent, true) else "—",
                    fontSize = 24.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display,
                    color = if (budget - spent < 0 && budget > 0) C.Warn else C.Ink
                )
            }
        }
        CardBox(Modifier.padding(horizontal = 16.dp)) {
            val visible = cats.filter { !it.hidden && it.parentId == null }
            visible.forEachIndexed { i, c ->
                val children = cats.filter { it.parentId == c.id }
                val s = (byCat[c.id] ?: 0L) + children.sumOf { byCat[it.id] ?: 0L }
                val hot = c.limitMinor > 0 && s >= c.limitMinor * 95 / 100
                Column(Modifier.fillMaxWidth().appear(i).pressable { nav.navigate(Routes.category(c.id)) }.padding(vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(Color(c.color)))
                        Spacer(Modifier.width(10.dp))
                        Text(c.label(), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        if (c.id in prefs.pausedIds) Text(stringResource(R.string.paused) + "  ", fontSize = 12.sp, color = C.Warn)
                        Text(
                            Money.plain(s, true) + " / " + (if (c.limitMinor > 0) Money.plain(c.limitMinor, true) else stringResource(R.string.no_limit)),
                            fontSize = 13.sp, color = if (hot) C.Warn else C.Muted
                        )
                    }
                    if (c.limitMinor > 0) {
                        Spacer(Modifier.height(8.dp))
                        ProgressBar(s.toFloat() / c.limitMinor, if (hot) Color(0xFFC2410C) else C.Ink, C.Divider, height = 6)
                    }
                }
                if (i < visible.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
            }
            val unsorted = byCat[null] ?: 0L
            if (unsorted > 0) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
                Row(Modifier.fillMaxWidth().pressable { nav.navigate(Routes.REVIEW) }.padding(vertical = 12.dp)) {
                    Text(stringResource(R.string.uncategorised), fontSize = 14.sp, color = C.Warn, modifier = Modifier.weight(1f))
                    Text(Money.plain(unsorted, true), fontSize = 13.sp, color = C.Warn)
                }
            }
        }
        Text(
            stringResource(R.string.planning_tools), fontSize = 13.sp, color = C.Muted, fontWeight = FontWeight.Medium,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 14.dp).clip(RoundedCornerShape(12.dp))
                .pressable { nav.navigate(Routes.GOALS) }.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }

    editing?.let { c -> EditBudgetSheet(c, cats, byCat, onDismiss = { editing = null }) }
    if (editingTotal) {
        AmountDialog(
            title = stringResource(R.string.edit_budget), label = stringResource(R.string.total_budget),
            initial = if (prefs.budgetMinor > 0) Money.plain(prefs.budgetMinor, true) else "",
            onDismiss = { editingTotal = false },
            onSave = { v -> repo.settings.update { it.copy(budgetMinor = v) }; editingTotal = false }
        )
    }
}

/** Bottom sheet from the design: change the limit with − / +, or move money in from another category. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditBudgetSheet(c: Category, cats: List<Category>, byCat: Map<Long?, Long>, onDismiss: () -> Unit) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val prefs by repo.settings.prefs.collectAsState()
    var limit by remember { mutableLongStateOf(if (c.limitMinor > 0) c.limitMinor else 50000) }
    val donors = cats.filter { it.id != c.id && it.limitMinor > 0 }
    var donor by remember { mutableStateOf(donors.maxByOrNull { it.limitMinor - (byCat[it.id] ?: 0L) }) }
    var move by remember { mutableLongStateOf(0) }
    var paused by remember { mutableStateOf(c.id in prefs.pausedIds) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = C.Ground) {
        Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(Color(c.color)))
                Spacer(Modifier.width(12.dp))
                Text(c.label(), fontSize = 24.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display, modifier = Modifier.weight(1f))
                Text(stringResource(R.string.spent_amount, Money.plain(byCat[c.id] ?: 0L, true)), fontSize = 13.sp, color = C.Muted)
            }
            Text(stringResource(R.string.monthly_limit), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
            Row(
                Modifier.fillMaxWidth().height(72.dp).clip(RoundedCornerShape(20.dp)).background(C.Card).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(C.Divider).pressable { limit = maxOf(0, limit - 5000) },
                    contentAlignment = Alignment.Center) { Text("−", fontSize = 24.sp) }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(prefs.currency, fontSize = 15.sp, color = C.Muted, modifier = Modifier.padding(bottom = 6.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(Money.plain(limit, true), fontSize = 34.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display)
                }
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(C.Strong).pressable { limit += 5000 },
                    contentAlignment = Alignment.Center) { Text("+", fontSize = 24.sp, color = C.Lime) }
            }
            if (donors.isNotEmpty()) {
                Text(stringResource(R.string.move_from), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    donors.forEach { d -> SelectChip(d.label(), donor?.id == d.id) { donor = d } }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0L, 5000L, 10000L, 15000L).forEach { v ->
                        SelectChip(if (v == 0L) stringResource(R.string.none) else Money.plain(v, true), move == v) { move = v }
                    }
                }
                donor?.let { d ->
                    Text(stringResource(R.string.left_after, d.label(), Money.format(d.limitMinor - (byCat[d.id] ?: 0L) - move)),
                        fontSize = 12.sp, color = C.Muted, modifier = Modifier.padding(top = 6.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            CardBox { ToggleRow(stringResource(R.string.pause_until_payday), stringResource(R.string.pause_sub), paused) { paused = it } }
            Spacer(Modifier.height(16.dp))
            PrimaryButton(stringResource(R.string.save_gets, Money.format(limit + move)), onClick = {
                scope.launch {
                    repo.dao.updateCategory(c.copy(limitMinor = limit + move))
                    val d = donor
                    if (move > 0 && d != null) repo.dao.updateCategory(d.copy(limitMinor = maxOf(0, d.limitMinor - move)))
                    repo.settings.update {
                        val ids = it.pausedIds.toMutableSet().apply { if (paused) add(c.id) else remove(c.id) }
                        it.copy(pausedCategories = ids.joinToString(","))
                    }
                    onDismiss()
                }
            })
        }
    }
}

@Composable
fun AmountDialog(title: String, label: String, initial: String, onDismiss: () -> Unit, onSave: (Long) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { MoneyField(label, text) { text = it } },
        confirmButton = { TextButton(onClick = { onSave(Money.parse(text) ?: 0L) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
