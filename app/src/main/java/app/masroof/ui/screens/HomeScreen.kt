package app.masroof.ui.screens

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.core.os.LocaleListCompat
import androidx.navigation.NavHostController
import app.masroof.R
import app.masroof.Routes
import app.masroof.data.Category
import app.masroof.data.Repository
import app.masroof.data.Txn
import app.masroof.ui.AnimatedAmount
import app.masroof.ui.CardBox
import app.masroof.ui.IconTile
import app.masroof.ui.InkCard
import app.masroof.ui.Money
import app.masroof.ui.Pill
import app.masroof.ui.PrimaryButton
import app.masroof.ui.ProgressBar
import app.masroof.ui.SelectChip
import app.masroof.ui.TxnRow
import app.masroof.ui.appear
import app.masroof.ui.isArabic
import app.masroof.ui.label
import app.masroof.ui.pressable
import app.masroof.ui.theme.C
import app.masroof.ui.theme.Fonts
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun HomeScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val prefs by repo.settings.prefs.collectAsState()
    val cycle = remember(prefs.payday, prefs.cycleType, prefs.weekStart) { repo.cycle() }
    val txns by remember(cycle) { repo.txnsInCycle(cycle) }.collectAsState(initial = emptyList())
    val recentAll by remember { repo.dao.allTxns() }.collectAsState(initial = emptyList())
    val cats by remember { repo.dao.categories() }.collectAsState(initial = emptyList())
    val accounts by remember { repo.dao.accounts() }.collectAsState(initial = emptyList())
    val review by remember { repo.dao.reviewQueue() }.collectAsState(initial = emptyList())
    val goals by remember { repo.dao.goals() }.collectAsState(initial = emptyList())
    var bank by remember { mutableStateOf<String?>(null) }
    val arabic = isArabic()
    val hidden = cats.filter { it.hidden }.map { it.id }.toSet()

    val budget = repo.effectiveBudget()
    val spent = repo.spent(txns)
    val left = budget - spent
    val daysLeft = cycle.daysLeft()
    val safe = if (budget > 0) maxOf(0L, left / daysLeft) else null
    val over = budget > 0 && left < 0

    val cards = prefs.homeCards.split(',').map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("-") }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Header(nav, arabic, review.size)
        var index = 0
        cards.forEach { card ->
            val i = index++
            when (card) {
                "accounts" -> if (accounts.count { it.enabled && it.parsedCount > 0 } > 1) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 14.dp).appear(i),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SelectChip(stringResource(R.string.all_accounts), bank == null) { bank = null }
                        accounts.filter { it.enabled && it.parsedCount > 0 }.forEach { a ->
                            SelectChip(a.displayName, bank == a.sender) { bank = a.sender }
                        }
                    }
                }
                "safe" -> SafeCard(nav, i, budget, safe, left, over, daysLeft.toInt())
                "review" -> AnimatedVisibility(
                    visible = review.isNotEmpty(),
                    enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut(),
                ) { ReviewBanner(review.size) { nav.navigate(Routes.REVIEW) } }
                "today" -> TodayCard(i, txns)
                "budgets" -> BudgetsCard(nav, i, cats, txns)
                "goal" -> goals.firstOrNull()?.let { g ->
                    CardBox(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp).appear(i).pressable { nav.navigate(Routes.GOALS) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconTile(g.icon, C.Ink, 36)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(g.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text("${Money.plain(g.savedMinor, true)} / ${Money.plain(g.targetMinor, true)}", fontSize = 12.sp, color = C.Muted)
                            }
                            Text("${if (g.targetMinor > 0) g.savedMinor * 100 / g.targetMinor else 0}%", fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(10.dp))
                        ProgressBar(if (g.targetMinor > 0) g.savedMinor.toFloat() / g.targetMinor else 0f, C.Ink, C.Divider, 6)
                    }
                }
                "recent" -> RecentList(nav, i, recentAll.filter { (bank == null || it.sender == bank) && it.categoryId !in hidden }.take(6), cats)
            }
        }
        if (over) OverBudgetPlan(-left)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.customise_home), fontSize = 13.sp, color = C.Muted, fontWeight = FontWeight.Medium,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp).clip(RoundedCornerShape(12.dp))
                .pressable { nav.navigate(Routes.HOME_CARDS) }.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun Header(nav: NavHostController, arabic: Boolean, reviewCount: Int) {
    val hour = LocalTime.now().hour
    val greeting = stringResource(if (hour < 12) R.string.good_morning else if (hour < 17) R.string.good_afternoon else R.string.good_evening)
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(dayLabel(LocalDate.now()), fontSize = 13.sp, color = C.Muted)
            Text(greeting, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display)
        }
        RoundButton(onClick = {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(if (arabic) "en" else "ar"))
        }) { Text(if (arabic) "EN" else "ع", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
        Spacer(Modifier.width(8.dp))
        RoundButton(onClick = { nav.navigate(Routes.REVIEW) }) {
            Box {
                Icon(Icons.Outlined.NotificationsNone, contentDescription = stringResource(R.string.review_title), modifier = Modifier.size(20.dp))
                if (reviewCount > 0) Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFE8590C)).align(Alignment.TopEnd))
            }
        }
        Spacer(Modifier.width(8.dp))
        RoundButton(onClick = { nav.navigate(Routes.SETTINGS) }) {
            Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.settings), modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun RoundButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(C.Card).border(1.dp, C.Line, CircleShape).pressable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun SafeCard(nav: NavHostController, i: Int, budget: Long, safe: Long?, left: Long, over: Boolean, daysLeft: Int) {
    InkCard(Modifier.padding(horizontal = 16.dp).padding(top = 14.dp).appear(i)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.safe_today), color = C.OnInkMuted, fontSize = 13.sp, modifier = Modifier.weight(1f))
            if (budget > 0) {
                if (over) Pill(stringResource(R.string.over_budget), C.WarnBright, C.OnAccent)
                else Pill(stringResource(R.string.on_track), C.Lime, C.OnAccent)
            }
        }
        if (safe != null) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(Money.defaultCurrency, color = C.OnInkMuted, fontSize = 18.sp, modifier = Modifier.padding(bottom = 10.dp))
                Spacer(Modifier.width(8.dp))
                AnimatedAmount(safe, color = if (over) C.WarnBright else C.Lime, fontSize = 56.sp)
            }
            ProgressBar(if (budget > 0) left.toFloat() / budget else 0f, if (over) C.WarnBright else C.Lime, C.Track)
            Row {
                Text(
                    if (over) stringResource(R.string.over_by, Money.format(-left))
                    else stringResource(R.string.left_of, Money.format(left), Money.plain(budget, true)),
                    color = C.OnInkMuted, fontSize = 13.sp, modifier = Modifier.weight(1f)
                )
                Text(stringResource(R.string.days_to_payday, daysLeft), color = C.OnInkMuted, fontSize = 13.sp)
            }
        } else {
            Text("— —", color = Color(0xFF3A403C), fontSize = 56.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display)
            Text(
                stringResource(R.string.set_budget_prompt), color = Color(0xFFD6DAD5), fontSize = 14.sp,
                modifier = Modifier.pressable { nav.navigate(Routes.SETUP) }
            )
        }
    }
}

@Composable
private fun ReviewBanner(count: Int, onClick: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 16.dp).padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(C.Card).border(1.dp, C.Line, RoundedCornerShape(18.dp)).pressable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(C.LimeSoft), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = C.LimeInk, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.review_banner, count), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.review_banner_sub), fontSize = 12.sp, color = C.Muted)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = C.Muted)
    }
}

@Composable
private fun TodayCard(i: Int, txns: List<Txn>) {
    val today = LocalDate.now()
    val spentToday = app.masroof.data.spentOf(txns.filter { Repository.dayOf(it.time) == today })
    val count = txns.count { Repository.dayOf(it.time) == today && it.kind == app.masroof.data.TxnKind.EXPENSE }
    Row(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp).appear(i), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CardBox(Modifier.weight(1f)) {
            Text(stringResource(R.string.spent_today), fontSize = 12.sp, color = C.Muted)
            Text(Money.plain(spentToday, true), fontSize = 24.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display)
        }
        CardBox(Modifier.weight(1f)) {
            Text(stringResource(R.string.purchases_today), fontSize = 12.sp, color = C.Muted)
            Text("$count", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display)
        }
    }
}

@Composable
private fun BudgetsCard(nav: NavHostController, i: Int, cats: List<Category>, txns: List<Txn>) {
    val byCat = txns.groupBy { it.categoryId }.mapValues { app.masroof.data.spentOf(it.value) }
    val withLimits = cats.filter { it.limitMinor > 0 && !it.hidden }.sortedByDescending { (byCat[it.id] ?: 0L).toFloat() / it.limitMinor }.take(3)
    if (withLimits.isEmpty()) return
    CardBox(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp).appear(i)) {
        withLimits.forEachIndexed { n, c ->
            val s = byCat[c.id] ?: 0L
            val hot = s >= c.limitMinor * 95 / 100
            Column(Modifier.fillMaxWidth().pressable { nav.navigate(Routes.category(c.id)) }.padding(vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(Color(c.color)))
                    Spacer(Modifier.width(10.dp))
                    Text(c.label(), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("${Money.plain(s, true)} / ${Money.plain(c.limitMinor, true)}", fontSize = 13.sp, color = if (hot) C.Warn else C.Muted)
                }
                Spacer(Modifier.height(6.dp))
                ProgressBar(s.toFloat() / c.limitMinor, if (hot) C.Warn else C.Ink, C.Divider, 6)
            }
        }
    }
}

@Composable
private fun RecentList(nav: NavHostController, i: Int, recent: List<Txn>, cats: List<Category>) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 22.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.recent), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(stringResource(R.string.see_all), fontSize = 14.sp, color = C.Muted,
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).pressable { nav.navigate(Routes.TRANSACTIONS) }.padding(8.dp))
    }
    if (recent.isEmpty()) {
        Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.no_purchases), fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.no_purchases_body), color = C.Muted, fontSize = 13.sp)
        }
    } else {
        CardBox(Modifier.padding(horizontal = 16.dp).appear(i), padding = 14) {
            recent.forEachIndexed { n, t ->
                val cat = cats.firstOrNull { it.id == t.categoryId }
                key(t.id) {
                    Box(Modifier.appear(n + 1)) {
                        TxnRow(cat.colorOr(), t.merchant, metaLine(t, cats), amountText(t), amountColor(t),
                            onClick = { nav.navigate(Routes.txn(t.id)) }, showDivider = n < recent.size - 1)
                    }
                }
            }
        }
    }
}

/** When over budget: three calm ways back, as in the design. */
@Composable
private fun OverBudgetPlan(overBy: Long) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val goals by remember { repo.dao.goals() }.collectAsState(initial = emptyList())
    var pick by remember { mutableStateOf(0) }
    var done by remember { mutableStateOf(false) }
    val options = listOf(
        stringResource(R.string.fix_carry) to stringResource(R.string.fix_carry_sub, Money.format(overBy)),
        stringResource(R.string.fix_goal) to (goals.firstOrNull()?.let { stringResource(R.string.fix_goal_sub, it.name) } ?: stringResource(R.string.fix_goal_none)),
        stringResource(R.string.fix_pause) to stringResource(R.string.fix_pause_sub),
    )
    Text(stringResource(R.string.fix_title), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 8.dp))
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { n, (title, sub) ->
            val sel = pick == n
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.Card)
                    .border(if (sel) 2.dp else 1.dp, if (sel) C.Ink else C.Line, RoundedCornerShape(18.dp))
                    .pressable { pick = n; done = false }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(20.dp).clip(CircleShape).border(2.dp, if (sel) C.Ink else C.Muted, CircleShape), contentAlignment = Alignment.Center) {
                    if (sel) Box(Modifier.size(10.dp).clip(CircleShape).background(C.Ink))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(sub, fontSize = 12.sp, color = C.Muted)
                }
            }
        }
        PrimaryButton(stringResource(if (done) R.string.fix_done else R.string.fix_apply), onClick = {
            scope.launch {
                when (pick) {
                    0 -> {
                        val next = repo.cycle().end.toEpochDay()
                        repo.settings.update { it.copy(carryOverMinor = overBy, carryCycleDay = next) }
                    }
                    1 -> goals.firstOrNull()?.let { g ->
                        repo.dao.putGoal(g.copy(savedMinor = maxOf(0, g.savedMinor - overBy)))
                        val now = repo.cycle().start.toEpochDay()
                        repo.settings.update { it.copy(carryOverMinor = -overBy, carryCycleDay = now) }
                    }
                    2 -> {
                        val ids = repo.dao.categoriesNow().filter { it.key == "shopping" || it.key == "food" }.map { it.id }
                        repo.settings.update { it.copy(pausedCategories = ids.joinToString(",")) }
                    }
                }
                done = true
            }
        })
    }
}
