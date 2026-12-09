package app.masroof.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import app.masroof.data.Goal
import app.masroof.data.Repository
import app.masroof.data.SeasonPlan
import app.masroof.data.TxnKind
import app.masroof.data.ZakatResult
import app.masroof.data.seedSeasons
import app.masroof.data.spentOf
import app.masroof.data.zakat
import app.masroof.ui.CardBox
import app.masroof.ui.CategoryIcons
import app.masroof.ui.IconTile
import app.masroof.ui.InkCard
import app.masroof.ui.Money
import app.masroof.ui.PrimaryButton
import app.masroof.ui.ProgressBar
import app.masroof.ui.SecondaryButton
import app.masroof.ui.SelectChip
import app.masroof.ui.ToggleRow
import app.masroof.ui.TopBar
import app.masroof.ui.appear
import app.masroof.ui.isArabic
import app.masroof.ui.label
import app.masroof.ui.pressable
import app.masroof.ui.theme.C
import app.masroof.ui.theme.Fonts
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

// ---------------- Savings goals ----------------

@Composable
fun GoalsScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val prefs by repo.settings.prefs.collectAsState()
    val goals by remember { repo.dao.goals() }.collectAsState(initial = emptyList())
    val saved = goals.sumOf { it.savedMinor }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        TopBar(stringResource(R.string.goals_title), onBack = { nav.popBackStack() }) {
            RoundButton(onClick = { nav.navigate(Routes.goal(0)) }) { Text("+", fontSize = 22.sp) }
        }
        InkCard(Modifier.padding(horizontal = 16.dp)) {
            Text(stringResource(R.string.saved_so_far), color = C.OnInkMuted, fontSize = 13.sp)
            Text(Money.format(saved), color = C.Lime, fontSize = 34.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display)
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (goals.isEmpty()) Text(stringResource(R.string.no_goals), color = C.Muted)
            goals.forEachIndexed { i, g ->
                val pct = if (g.targetMinor > 0) (g.savedMinor * 100 / g.targetMinor).toInt() else 0
                val months = g.deadlineDay?.let { ChronoUnit.MONTHS.between(LocalDate.now(), LocalDate.ofEpochDay(it)).coerceAtLeast(1) }
                CardBox(Modifier.appear(i).pressable { nav.navigate(Routes.goal(g.id)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(g.icon, Color(0xFF1D5FBF))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(g.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text(g.deadlineDay?.let { shortDate(LocalDate.ofEpochDay(it)) } ?: stringResource(R.string.no_date), fontSize = 12.sp, color = C.Muted)
                        }
                        Text("$pct%", fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(10.dp))
                    ProgressBar(pct / 100f, C.Ink, C.Divider)
                    Spacer(Modifier.height(6.dp))
                    Row {
                        Text("${Money.plain(g.savedMinor, true)} / ${Money.plain(g.targetMinor, true)}", fontSize = 12.sp, color = C.Muted, modifier = Modifier.weight(1f))
                        Text(
                            if (months != null) stringResource(R.string.per_month, Money.plain(maxOf(0, g.targetMinor - g.savedMinor) / months, true))
                            else stringResource(R.string.add_date_to_plan),
                            fontSize = 12.sp, color = C.Muted
                        )
                    }
                }
            }
            CardBox {
                ToggleRow(stringResource(R.string.round_up), stringResource(R.string.round_up_sub), prefs.roundUpGoal != 0L) { on ->
                    repo.settings.update { it.copy(roundUpGoal = if (on) goals.firstOrNull()?.id ?: 0L else 0L) }
                }
            }
            Text(stringResource(R.string.more_tools), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp, start = 4.dp))
            PlanningGrid(nav)
        }
    }
}

/** The planning tools as tiles, used on Goals and in Settings. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanningGrid(nav: NavHostController, islamicTools: Boolean = true) {
    val items = listOfNotNull(
        Triple(R.string.goals_title, "savings", Routes.GOALS),
        Triple(R.string.seasonal_title, "gift", Routes.SEASONAL),
        Triple(R.string.sent_home_title, "home", Routes.SENT_HOME),
        if (islamicTools) Triple(R.string.zakat_title, "shield", Routes.ZAKAT) else null,
        Triple(R.string.household_title, "family", Routes.HOUSEHOLD),
        Triple(R.string.weekly_recap, "sport", Routes.RECAP),
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 2) {
        items.forEach { (label, icon, route) ->
            Row(
                Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(16.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(16.dp))
                    .pressable { nav.navigate(route) }.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconTile(icon, C.LimeInk, 32)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(label), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun GoalEditScreen(nav: NavHostController, id: Long) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    var goal by remember { mutableStateOf<Goal?>(null) }
    var name by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf("plane") }
    var target by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf("") }
    var months by remember { mutableIntStateOf(6) }
    LaunchedEffect(id) {
        repo.dao.goalsNow().firstOrNull { it.id == id }?.let { g ->
            goal = g; name = g.name; icon = g.icon; target = Money.plain(g.targetMinor, true); saved = Money.plain(g.savedMinor, true)
            months = g.deadlineDay?.let { ChronoUnit.MONTHS.between(LocalDate.now(), LocalDate.ofEpochDay(it)).toInt().coerceAtLeast(1) } ?: 0
        }
    }
    val t = Money.parse(target) ?: 0
    val s = Money.parse(saved) ?: 0
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        TopBar(stringResource(if (id == 0L) R.string.new_goal else R.string.edit_goal), onBack = { nav.popBackStack() })
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("plane", "shield", "car", "home", "gift", "school").forEach { k ->
                    val sel = icon == k
                    Box(
                        Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(16.dp)).background(if (sel) C.Strong else C.Card)
                            .border(1.dp, if (sel) C.Strong else C.Line, RoundedCornerShape(16.dp)).pressable { icon = k },
                        contentAlignment = Alignment.Center
                    ) { androidx.compose.material3.Icon(CategoryIcons.of(k), contentDescription = k, tint = if (sel) C.Lime else C.Ink) }
                }
            }
            OutlinedTextField(name, { name = it.take(30) }, label = { Text(stringResource(R.string.category_name)) }, singleLine = true,
                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
            MoneyField(stringResource(R.string.goal_target), target) { target = it }
            MoneyField(stringResource(R.string.goal_saved), saved) { saved = it }
            Text(stringResource(R.string.by_when), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(3 to R.string.m3, 6 to R.string.m6, 12 to R.string.y1, 0 to R.string.no_date).forEach { (m, l) ->
                    SelectChip(stringResource(l), months == m) { months = m }
                }
            }
            InkCard {
                Text(stringResource(if (months > 0) R.string.put_aside else R.string.no_deadline), color = C.OnInkMuted, fontSize = 13.sp)
                Text(
                    if (months > 0) Money.format((maxOf(0, t - s) + months - 1) / months) else stringResource(R.string.save_what_you_can),
                    color = C.Lime, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display
                )
            }
            PrimaryButton(stringResource(R.string.save), enabled = name.isNotBlank() && t > 0, onClick = {
                scope.launch {
                    val deadline = if (months > 0) LocalDate.now().plusMonths(months.toLong()).toEpochDay() else null
                    repo.dao.putGoal((goal ?: Goal(name = name, targetMinor = t)).copy(name = name.trim(), icon = icon, targetMinor = t, savedMinor = s, deadlineDay = deadline))
                    nav.popBackStack()
                }
            })
            goal?.let { g -> SecondaryButton(stringResource(R.string.delete), onClick = { scope.launch { repo.dao.deleteGoal(g); nav.popBackStack() } }) }
        }
    }
}

// ---------------- Seasonal budgets ----------------

@Composable
fun SeasonalScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val seasons by remember { repo.dao.seasons() }.collectAsState(initial = emptyList())
    LaunchedEffect(Unit) { repo.seedSeasons() }
    var pick by remember { mutableLongStateOf(0L) }
    val current = seasons.firstOrNull { it.id == pick } ?: seasons.firstOrNull()
    val arabic = isArabic()
    var editingSaved by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        TopBar(stringResource(R.string.seasonal_title), onBack = { nav.popBackStack() })
        Text(stringResource(R.string.seasonal_body), color = C.Muted, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 20.dp))
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            seasons.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { s ->
                        Box(Modifier.weight(1f)) { SelectChip(if (arabic) s.nameAr else s.name, current?.id == s.id) { pick = s.id } }
                    }
                }
            }
        }
        current?.let { s ->
            val remaining = maxOf(0, s.totalMinor - s.savedMinor)
            InkCard(Modifier.padding(horizontal = 16.dp).appear(0)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(Money.plain(s.totalMinor, true), color = C.Lime, fontSize = 40.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.planned, Money.defaultCurrency), color = C.OnInkMuted, fontSize = 14.sp, modifier = Modifier.padding(bottom = 8.dp))
                }
                ProgressBar(if (s.totalMinor > 0) s.savedMinor.toFloat() / s.totalMinor else 0f, C.Lime, C.Track)
                Text(stringResource(R.string.set_aside, Money.format(s.savedMinor), Money.format(remaining)), color = C.OnInkMuted, fontSize = 13.sp)
            }
            CardBox(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp)) {
                s.lineList.forEachIndexed { i, (name, v) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                        Text(name, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        Text(Money.plain(v, true), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (i < s.lineList.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
                }
            }
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { PrimaryButton(stringResource(R.string.add_savings), onClick = { editingSaved = true }) }
            }
            if (editingSaved) AmountDialog(
                title = if (arabic) s.nameAr else s.name, label = stringResource(R.string.add_savings),
                initial = "", onDismiss = { editingSaved = false },
                onSave = { v -> scope.launch { repo.dao.putSeason(s.copy(savedMinor = s.savedMinor + v)) }; editingSaved = false }
            )
        }
    }
}

// ---------------- Money sent home ----------------

@Composable
fun SentHomeScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val prefs by repo.settings.prefs.collectAsState()
    val sent by remember { repo.dao.sentHome() }.collectAsState(initial = emptyList())
    val year = LocalDate.now().year
    val thisYear = sent.filter { Repository.dayOf(it.time).year == year }
    val perMonth = (1..12).map { m -> thisYear.filter { Repository.dayOf(it.time).monthValue == m }.sumOf { it.amountMinor } }
    val max = (perMonth.maxOrNull() ?: 0L).coerceAtLeast(1)
    var editing by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        TopBar(stringResource(R.string.sent_home_title), onBack = { nav.popBackStack() })
        Text(stringResource(R.string.sent_home_body), color = C.Muted, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 20.dp))
        InkCard(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.sent_in, year), color = C.OnInkMuted, fontSize = 13.sp)
                    Text(Money.plain(thisYear.sumOf { it.amountMinor }, true), color = C.Lime, fontSize = 36.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display)
                }
                Text(stringResource(R.string.transfers_count, Money.defaultCurrency, thisYear.size), color = C.OnInkMuted, fontSize = 13.sp)
            }
            Row(Modifier.fillMaxWidth().height(70.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Bottom) {
                perMonth.forEach { v ->
                    Box(Modifier.weight(1f).fillMaxHeight((v.toFloat() / max).coerceAtLeast(0.06f)).clip(RoundedCornerShape(4.dp))
                        .background(if (v == max && v > 0) C.Lime else Color(0xFF3A403C)))
                }
            }
        }
        Text(stringResource(R.string.who_you_send), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 20.dp, bottom = 8.dp))
        val people = thisYear.groupBy { it.merchant }.mapValues { (_, l) -> l.sumOf { it.amountMinor } }.toList().sortedByDescending { it.second }
        if (people.isEmpty()) Text(stringResource(R.string.no_sent_home), color = C.Muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp))
        else CardBox(Modifier.padding(horizontal = 16.dp)) {
            people.forEachIndexed { i, (name, total) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(C.LimeSoft), contentAlignment = Alignment.Center) {
                        Text(name.take(1).uppercase(), color = C.LimeInk, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text(Money.plain(total, true), fontWeight = FontWeight.SemiBold)
                }
                if (i < people.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
            }
        }
        Row(
            Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.LimeSoft).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (prefs.sentHomeAmountMinor > 0) stringResource(R.string.sent_reminder, Money.format(prefs.sentHomeAmountMinor))
                else stringResource(R.string.sent_reminder_none),
                fontSize = 13.sp, color = C.LimeInk, modifier = Modifier.weight(1f)
            )
            Text(stringResource(R.string.edit), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(C.Strong).pressable { editing = true }.padding(horizontal = 14.dp, vertical = 10.dp))
        }
        Text(stringResource(R.string.sent_home_how), fontSize = 12.sp, color = C.Muted, modifier = Modifier.padding(horizontal = 20.dp))
    }
    if (editing) AmountDialog(stringResource(R.string.sent_home_title), stringResource(R.string.usual_amount),
        if (prefs.sentHomeAmountMinor > 0) Money.plain(prefs.sentHomeAmountMinor, true) else "",
        onDismiss = { editing = false }, onSave = { v -> repo.settings.update { it.copy(sentHomeAmountMinor = v) }; editing = false })
}

// ---------------- Zakat ----------------

@Composable
fun ZakatScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val prefs by repo.settings.prefs.collectAsState()
    val goals by remember { repo.dao.goals() }.collectAsState(initial = emptyList())
    var result by remember { mutableStateOf<ZakatResult?>(null) }
    LaunchedEffect(prefs, goals) { result = repo.zakat() }
    var editing by remember { mutableStateOf<String?>(null) }
    val r = result

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        TopBar(stringResource(R.string.zakat_title), onBack = { nav.popBackStack() })
        Text(stringResource(R.string.zakat_body), color = C.Muted, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 20.dp))
        InkCard(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.zakat_due), color = C.OnInkMuted, fontSize = 13.sp)
            Text(Money.format(r?.dueMinor ?: 0), color = C.Lime, fontSize = 38.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display)
            Text(
                when (r?.aboveNisab) {
                    true -> stringResource(R.string.above_nisab, Money.format(r?.nisabMinor ?: 0))
                    false -> stringResource(R.string.below_nisab, Money.format(r?.nisabMinor ?: 0))
                    null -> stringResource(R.string.enter_gold_price)
                }, color = C.OnInkMuted, fontSize = 13.sp
            )
        }
        CardBox(Modifier.padding(horizontal = 16.dp)) {
            val rows = listOf(
                Triple("cash", R.string.z_cash, prefs.zakatCashMinor),
                Triple("goals", R.string.z_goals, goals.sumOf { it.savedMinor }),
                Triple("gold", R.string.z_gold, prefs.zakatGoldMinor),
                Triple("owed", R.string.z_owed, prefs.zakatOwedToMeMinor),
                Triple("debts", R.string.z_debts, -prefs.zakatDebtsMinor),
            )
            rows.forEachIndexed { i, (key, label, v) ->
                Row(Modifier.fillMaxWidth().pressable { if (key != "goals") editing = key }.padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(label), fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    Text((if (v < 0) "−" else "") + Money.plain(kotlin.math.abs(v), true), fontWeight = FontWeight.SemiBold, color = if (v < 0) C.Warn else C.Ink)
                    if (key != "goals") Text("  ›", color = C.Muted)
                }
                if (i < rows.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(C.Ink))
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Text(stringResource(R.string.zakatable_total), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(Money.plain(r?.totalMinor ?: 0, true), fontWeight = FontWeight.Bold)
            }
        }
        Row(Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(16.dp))
            .pressable { editing = "gold_price" }.padding(14.dp)) {
            Text(stringResource(R.string.gold_price), fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text(if (prefs.goldPricePerGramMinor > 0) Money.format(prefs.goldPricePerGramMinor) else "—", fontWeight = FontWeight.SemiBold)
        }
        Text(stringResource(R.string.zakat_note), fontSize = 12.sp, color = C.Muted, modifier = Modifier.padding(horizontal = 20.dp))
    }
    editing?.let { key ->
        val (label, current) = when (key) {
            "cash" -> R.string.z_cash to prefs.zakatCashMinor
            "gold" -> R.string.z_gold to prefs.zakatGoldMinor
            "owed" -> R.string.z_owed to prefs.zakatOwedToMeMinor
            "debts" -> R.string.z_debts to prefs.zakatDebtsMinor
            else -> R.string.gold_price to prefs.goldPricePerGramMinor
        }
        AmountDialog(stringResource(R.string.zakat_title), stringResource(label), if (current > 0) Money.plain(current, true) else "",
            onDismiss = { editing = null }, onSave = { v ->
                repo.settings.update {
                    when (key) {
                        "cash" -> it.copy(zakatCashMinor = v)
                        "gold" -> it.copy(zakatGoldMinor = v)
                        "owed" -> it.copy(zakatOwedToMeMinor = v)
                        "debts" -> it.copy(zakatDebtsMinor = v)
                        else -> it.copy(goldPricePerGramMinor = v)
                    }
                }
                editing = null
            })
    }
}

// ---------------- Shared household ----------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HouseholdScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val prefs by repo.settings.prefs.collectAsState()
    val cats by remember { repo.dao.categories() }.collectAsState(initial = emptyList())
    val cycle = remember { repo.cycle() }
    val txns by remember(cycle) { repo.txnsInCycle(cycle) }.collectAsState(initial = emptyList())
    var newMember by remember { mutableStateOf("") }

    val shared = txns.filter { it.kind == TxnKind.EXPENSE && it.categoryId in prefs.sharedIds }
    val people = listOf(stringResource(R.string.me)) + prefs.members
    val paid = people.associateWith { p -> shared.filter { (it.paidBy ?: "") == (if (p == people[0]) "" else p) }.sumOf { it.amountMinor } }
    val total = shared.sumOf { it.amountMinor }
    val fair = if (people.isNotEmpty()) total / people.size else 0
    val owedFromSplits = txns.flatMap { it.owedMap.entries }.groupBy({ it.key }, { it.value }).mapValues { it.value.sum() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        TopBar(stringResource(R.string.household_title), onBack = { nav.popBackStack() })
        Text(stringResource(R.string.household_body), color = C.Muted, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 20.dp))
        InkCard(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.shared_spending), color = C.OnInkMuted, fontSize = 13.sp)
            Text(Money.format(total), color = C.Lime, fontSize = 34.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display)
            paid.forEach { (p, v) ->
                Row { Text(p, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f)); Text(Money.plain(v, true), color = C.OnInkMuted, fontSize = 13.sp) }
            }
        }
        if (prefs.members.isNotEmpty() && total > 0) {
            CardBox(Modifier.padding(horizontal = 16.dp)) {
                Text(stringResource(R.string.to_split_evenly), fontSize = 12.sp, color = C.Muted)
                paid.forEach { (p, v) ->
                    val diff = v - fair
                    if (p != people[0] && diff != 0L) Text(
                        if (diff < 0) stringResource(R.string.owes_you, p, Money.format(-diff)) else stringResource(R.string.you_owe, p, Money.format(diff)),
                        fontSize = 15.sp, fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        if (owedFromSplits.isNotEmpty()) {
            Text(stringResource(R.string.from_splits), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 8.dp))
            CardBox(Modifier.padding(horizontal = 16.dp)) {
                owedFromSplits.forEach { (p, v) -> Text(stringResource(R.string.owes_you, p, Money.format(v)), fontSize = 14.sp, modifier = Modifier.padding(vertical = 6.dp)) }
            }
        }
        Text(stringResource(R.string.members), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 8.dp))
        FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            prefs.members.forEach { m ->
                SelectChip("$m  ✕", true) { repo.settings.update { it.copy(household = it.members.filter { x -> x != m }.joinToString(",")) } }
            }
        }
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(newMember, { newMember = it.take(20).replace(",", "") }, placeholder = { Text(stringResource(R.string.add_member)) },
                singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            SelectChip(stringResource(R.string.add), false) {
                if (newMember.isNotBlank()) { repo.settings.update { it.copy(household = (it.members + newMember.trim()).joinToString(",")) }; newMember = "" }
            }
        }
        Text(stringResource(R.string.what_we_share), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 20.dp, bottom = 8.dp))
        FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            cats.forEach { c ->
                val on = c.id in prefs.sharedIds
                SelectChip((if (on) "✓ " else "") + c.label(), on) {
                    repo.settings.update { p ->
                        val ids = p.sharedIds.toMutableSet().apply { if (on) remove(c.id) else add(c.id) }
                        p.copy(sharedCategories = ids.joinToString(","))
                    }
                }
            }
        }
        Text(stringResource(R.string.household_how), fontSize = 12.sp, color = C.Muted, modifier = Modifier.padding(20.dp))
    }
}
