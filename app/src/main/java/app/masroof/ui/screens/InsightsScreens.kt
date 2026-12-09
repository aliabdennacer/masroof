package app.masroof.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import app.masroof.R
import app.masroof.Routes
import app.masroof.data.Bill
import app.masroof.data.Repository
import app.masroof.data.TxnKind
import app.masroof.data.answer
import app.masroof.data.detectSubscriptions
import app.masroof.data.spentOf
import app.masroof.ui.CardBox
import app.masroof.ui.InkCard
import app.masroof.ui.Money
import app.masroof.ui.Pill
import app.masroof.ui.PrimaryButton
import app.masroof.ui.SelectChip
import app.masroof.ui.TopBar
import app.masroof.ui.appear
import app.masroof.ui.label
import app.masroof.ui.pressable
import app.masroof.ui.theme.C
import app.masroof.ui.theme.Fonts
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

private fun startOf(d: LocalDate) = d.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

// ---------------- Insights ----------------

@Composable
fun InsightsScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val today = LocalDate.now()
    val weekStart = today.minusDays(6)
    val all by remember { repo.dao.txnsSince(startOf(today.minusDays(400))) }.collectAsState(initial = emptyList())
    val cats by remember { repo.dao.categories() }.collectAsState(initial = emptyList())
    val days = (0..6).map { weekStart.plusDays(it.toLong()) }
    val perDay = days.map { d -> spentOf(all.filter { Repository.dayOf(it.time) == d }) }
    val week = perDay.sum()
    val lastWeek = spentOf(all.filter { val d = Repository.dayOf(it.time); !d.isBefore(weekStart.minusDays(7)) && d.isBefore(weekStart) })
    val change = if (lastWeek > 0) ((week - lastWeek) * 100 / lastWeek).toInt() else null
    val max = (perDay.maxOrNull() ?: 0L).coerceAtLeast(1)

    data class Msg(val mine: Boolean, val text: String, val bars: List<Pair<String, Long>> = emptyList())
    val chat = remember { mutableStateListOf<Msg>() }
    var question by remember { mutableStateOf("") }
    val ctx = LocalContext.current
    fun ask(q: String) {
        if (q.isBlank()) return
        val a = answer(q, all, cats)
        chat += Msg(true, q)
        chat += if (a.count == 0 && a.totalMinor == 0L) Msg(false, ctx.getString(R.string.ask_nothing))
        else Msg(false, ctx.getString(R.string.ask_answer, Money.format(a.totalMinor), a.count), a.top)
        question = ""
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.week_of, shortDate(weekStart), shortDate(today)), fontSize = 13.sp, color = C.Muted)
                Text(stringResource(R.string.tab_insights), fontSize = 28.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display)
            }
            Text(
                stringResource(R.string.play_recap), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = C.OnAccent,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(C.Lime).pressable { nav.navigate(Routes.RECAP) }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
        InkCard(Modifier.padding(horizontal = 16.dp).padding(top = 14.dp).appear(0)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.spent_this_week), fontSize = 12.sp, color = C.OnInkMuted)
                    Text(Money.format(week), fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = Color.White, fontFamily = Fonts.Display)
                }
                if (change != null) Pill(
                    if (change <= 0) stringResource(R.string.less_than_last, -change) else stringResource(R.string.more_than_last, change),
                    if (change <= 0) C.Lime else C.WarnBright, C.OnAccent
                )
            }
            Row(Modifier.fillMaxWidth().height(96.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                days.forEachIndexed { i, d ->
                    val v = perDay[i]
                    val anim = remember { Animatable(0f) }
                    LaunchedEffect(v) { anim.animateTo(v.toFloat() / max, tween(700, delayMillis = i * 60)) }
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        Box(
                            Modifier.fillMaxWidth().height((70 * anim.value).dp.coerceAtLeast(4.dp)).clip(RoundedCornerShape(6.dp))
                                .background(if (v == perDay.max() && v > 0) C.Lime else Color(0xFF3A403C))
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), fontSize = 11.sp, color = C.OnInkMuted)
                    }
                }
            }
        }

        Text(stringResource(R.string.ask_title), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 10.dp))
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            chat.forEach { m ->
                if (m.mine) {
                    Text(
                        m.text, color = C.OnStrong, fontSize = 14.sp,
                        modifier = Modifier.align(Alignment.End).widthIn(max = 280.dp)
                            .clip(RoundedCornerShape(18.dp, 18.dp, 6.dp, 18.dp)).background(C.Strong).padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                } else {
                    Column(
                        Modifier.widthIn(max = 310.dp).clip(RoundedCornerShape(18.dp, 18.dp, 18.dp, 6.dp)).background(C.Card)
                            .border(1.dp, C.Line, RoundedCornerShape(18.dp, 18.dp, 18.dp, 6.dp)).padding(14.dp)
                    ) {
                        Text(m.text, fontSize = 14.sp)
                        val totalBars = m.bars.sumOf { it.second }.coerceAtLeast(1)
                        if (m.bars.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Row(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                val colors = listOf(Color(0xFFC2560C), Color(0xFF1D5FBF), Color(0xFF9AA29C))
                                m.bars.forEachIndexed { i, (_, v) ->
                                    Box(Modifier.weight(maxOf(0.01f, v.toFloat() / totalBars)).fillMaxHeight().background(colors[i % 3]))
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(m.bars.joinToString("   ") { "${it.first} ${it.second * 100 / totalBars}%" }, fontSize = 12.sp, color = C.Muted)
                        }
                    }
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(R.string.ask_s1, R.string.ask_s2, R.string.ask_s3, R.string.ask_s4).forEach { res ->
                    val q = stringResource(res)
                    SelectChip(q, false) { ask(q) }
                }
            }
            OutlinedTextField(
                value = question, onValueChange = { question = it },
                placeholder = { Text(stringResource(R.string.ask_hint)) },
                singleLine = true, shape = RoundedCornerShape(18.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { ask(question) }),
                trailingIcon = {
                    Box(Modifier.padding(end = 6.dp).size(40.dp).clip(RoundedCornerShape(14.dp)).background(C.Lime).pressable { ask(question) },
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.send), tint = C.OnAccent, modifier = Modifier.size(18.dp))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

// ---------------- Weekly recap ----------------

@Composable
fun RecapScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val today = LocalDate.now()
    val weekStart = today.minusDays(6)
    val all by remember { repo.dao.txnsSince(startOf(weekStart.minusDays(7))) }.collectAsState(initial = emptyList())
    val cats by remember { repo.dao.categories() }.collectAsState(initial = emptyList())
    val goals by remember { repo.dao.goals() }.collectAsState(initial = emptyList())
    val thisWeek = all.filter { !Repository.dayOf(it.time).isBefore(weekStart) }
    val lastWeek = all.filter { Repository.dayOf(it.time).isBefore(weekStart) }
    val spent = spentOf(thisWeek)
    val before = spentOf(lastWeek)
    val topCat = thisWeek.filter { it.kind == TxnKind.EXPENSE }.groupBy { it.categoryId }.mapValues { spentOf(it.value) }.maxByOrNull { it.value }
    val biggest = thisWeek.filter { it.kind == TxnKind.EXPENSE }.maxByOrNull { it.countedMinor }
    val goal = goals.firstOrNull()

    data class Slide(val kicker: String, val big: String, val line: String, val dark: Boolean)
    val catName = cats.firstOrNull { it.id == topCat?.key }?.label() ?: stringResource(R.string.uncategorised)
    val slides = buildList {
        add(Slide(stringResource(R.string.recap_k1), Money.format(spent),
            if (before > 0) {
                val pct = ((before - spent) * 100 / before).toInt()
                if (pct >= 0) stringResource(R.string.less_than_last, pct) else stringResource(R.string.more_than_last, -pct)
            } else stringResource(R.string.recap_l1_first), true))
        if (topCat != null) add(Slide(stringResource(R.string.recap_k2), catName, stringResource(R.string.recap_l2, Money.format(topCat.value)), false))
        if (biggest != null) add(Slide(stringResource(R.string.recap_k3), Money.plain(biggest.countedMinor), stringResource(R.string.recap_l3, biggest.merchant), true))
        if (goal != null) add(Slide(stringResource(R.string.recap_k4), goal.name,
            stringResource(R.string.recap_l4, Money.format(goal.savedMinor), Money.format(goal.targetMinor)), false))
    }
    var i by remember { mutableIntStateOf(0) }
    val s = slides.getOrNull(i) ?: return
    val bg = if (s.dark) C.Strong else C.Lime
    val fg = if (s.dark) Color.White else C.OnAccent

    Column(Modifier.fillMaxSize().background(bg).padding(horizontal = 20.dp, vertical = 16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            slides.indices.forEach { j -> Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(if (j <= i) fg else fg.copy(alpha = 0.25f))) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.recap_header, shortDate(weekStart), shortDate(today)), color = fg.copy(alpha = 0.8f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text("✕", color = fg, fontSize = 20.sp, modifier = Modifier.clip(RoundedCornerShape(22.dp)).pressable { nav.popBackStack() }.padding(12.dp))
        }
        Spacer(Modifier.weight(1f))
        AnimatedContent(targetState = i, transitionSpec = { (fadeIn() + slideInHorizontally { it / 5 }) togetherWith fadeOut() }, label = "slide") { idx ->
            val sl = slides[idx]
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(sl.kicker, color = fg.copy(alpha = 0.8f), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(sl.big, color = fg, fontSize = 52.sp, lineHeight = 56.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display)
                Text(sl.line, color = fg, fontSize = 20.sp, lineHeight = 27.sp, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(18.dp)).border(1.dp, fg.copy(alpha = 0.3f), RoundedCornerShape(18.dp))
                .pressable { i = maxOf(0, i - 1) }, contentAlignment = Alignment.Center) { Text(stringResource(R.string.back), color = fg, fontWeight = FontWeight.SemiBold) }
            Box(Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(18.dp)).background(fg)
                .pressable { i = (i + 1) % slides.size }, contentAlignment = Alignment.Center) {
                Text(stringResource(if (i == slides.size - 1) R.string.start_over else R.string.next), color = bg, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ---------------- Bills & subscriptions ----------------

@Composable
fun BillsScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val bills by remember { repo.dao.bills() }.collectAsState(initial = emptyList())
    val cycle = remember { repo.cycle() }
    var adding by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { repo.detectSubscriptions() }
    val today = LocalDate.now()
    val confirmed = bills.filter { it.confirmed }
    val suggestion = bills.firstOrNull { !it.confirmed }
    fun nextDate(b: Bill): LocalDate {
        val thisMonth = today.withDayOfMonth(minOf(b.dayOfMonth, today.lengthOfMonth()))
        return if (thisMonth.isBefore(today)) today.plusMonths(1).let { it.withDayOfMonth(minOf(b.dayOfMonth, it.lengthOfMonth())) } else thisMonth
    }
    val dueBeforePayday = confirmed.filter { nextDate(it).isBefore(cycle.end) }.sumOf { it.amountMinor }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.due_before_payday, Money.format(dueBeforePayday)), fontSize = 13.sp, color = C.Muted)
                Text(stringResource(R.string.tab_bills), fontSize = 28.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display)
            }
            RoundButton(onClick = { adding = true }) { Text("+", fontSize = 22.sp) }
        }
        Row(Modifier.padding(horizontal = 16.dp).padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (0..6).forEach { n ->
                val d = today.plusDays(n.toLong())
                val due = confirmed.any { nextDate(it) == d }
                val isToday = n == 0
                Column(
                    Modifier.weight(1f).height(66.dp).clip(RoundedCornerShape(16.dp)).background(if (isToday) C.Strong else C.Card)
                        .border(1.dp, if (isToday) C.Strong else C.Line, RoundedCornerShape(16.dp)),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                ) {
                    Text(d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()), fontSize = 11.sp, color = if (isToday) C.OnInkMuted else C.Muted)
                    Text("${d.dayOfMonth}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = if (isToday) Color.White else C.Ink)
                    Box(Modifier.size(6.dp).clip(RoundedCornerShape(3.dp)).background(if (due) (if (isToday) C.Lime else Color(0xFFC2560C)) else Color.Transparent))
                }
            }
        }
        suggestion?.let { b ->
            Column(Modifier.padding(horizontal = 16.dp).padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.LimeSoft).padding(14.dp).appear(0)) {
                Text(stringResource(R.string.new_sub_title), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = C.LimeInk)
                Text(stringResource(R.string.new_sub_body, b.name, Money.format(b.amountMinor)), fontSize = 13.sp, color = C.LimeInk)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.track_it), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(C.Strong).pressable { scope.launch { repo.dao.putBill(b.copy(confirmed = true)) } }
                            .padding(horizontal = 16.dp, vertical = 11.dp))
                    Text(stringResource(R.string.not_sub), color = C.LimeInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.06f))
                            .pressable { scope.launch { repo.dao.putBill(b.copy(dismissed = true)) } }.padding(horizontal = 16.dp, vertical = 11.dp))
                }
            }
        }
        Text(stringResource(R.string.coming_up), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 8.dp))
        if (confirmed.isEmpty()) {
            Text(stringResource(R.string.no_bills), color = C.Muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp))
        } else CardBox(Modifier.padding(horizontal = 16.dp)) {
            confirmed.sortedBy { nextDate(it) }.forEachIndexed { i, b ->
                val d = nextDate(b)
                Row(Modifier.fillMaxWidth().appear(i).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(C.Ground),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text(d.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase(), fontSize = 9.sp, color = C.Muted, fontWeight = FontWeight.SemiBold)
                        Text("${d.dayOfMonth}", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(b.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        val rose = b.previousMinor != null && b.previousMinor < b.amountMinor
                        Text(
                            if (rose) stringResource(R.string.price_up, Money.plain(b.previousMinor ?: 0)) else stringResource(if (b.subscription) R.string.subscription else R.string.monthly_bill),
                            fontSize = 12.sp, color = if (rose) C.Warn else C.Muted
                        )
                    }
                    Text(Money.plain(b.amountMinor), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("  ✕", color = C.Muted, modifier = Modifier.clip(RoundedCornerShape(10.dp)).pressable { scope.launch { repo.dao.deleteBill(b) } }.padding(6.dp))
                }
                if (i < confirmed.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
            }
        }
    }

    if (adding) {
        var name by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var day by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text(stringResource(R.string.add_bill)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it.take(30) }, label = { Text(stringResource(R.string.category_name)) }, singleLine = true)
                    MoneyField(stringResource(R.string.qar_amount), amount) { amount = it }
                    OutlinedTextField(day, { v -> day = v.filter { it.isDigit() }.take(2) }, label = { Text(stringResource(R.string.day_of_month)) },
                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val a = Money.parse(amount) ?: 0
                    val d = day.toIntOrNull()?.coerceIn(1, 31) ?: 1
                    if (name.isNotBlank() && a > 0) scope.launch {
                        repo.dao.putBill(Bill(name = name.trim(), amountMinor = a, dayOfMonth = d, merchantKey = name.trim().uppercase()))
                    }
                    adding = false
                }) { Text(stringResource(R.string.add)) }
            },
            dismissButton = { TextButton(onClick = { adding = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
