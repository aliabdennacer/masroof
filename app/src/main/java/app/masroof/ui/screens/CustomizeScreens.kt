package app.masroof.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import app.masroof.R
import app.masroof.Routes
import app.masroof.data.Backup
import app.masroof.data.Category
import app.masroof.data.Repository
import app.masroof.data.SmartRule
import app.masroof.data.Txn
import app.masroof.data.TxnKind
import app.masroof.data.spentOf
import app.masroof.ui.CardBox
import app.masroof.ui.CategoryColors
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
import app.masroof.ui.label
import app.masroof.ui.pressable
import app.masroof.ui.theme.C
import app.masroof.ui.theme.Fonts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId

// ---------------- Category detail ----------------

@Composable
fun CategoryDetailScreen(nav: NavHostController, id: Long) {
    val repo = rememberRepo()
    val cat by remember(id) { repo.dao.categoryFlow(id) }.collectAsState(initial = null)
    val all by remember { repo.dao.allTxns() }.collectAsState(initial = emptyList())
    val cats by remember { repo.dao.categories() }.collectAsState(initial = emptyList())
    var editing by remember { mutableStateOf(false) }
    val c = cat ?: return
    val ids = setOf(c.id) + cats.filter { it.parentId == c.id }.map { it.id }
    val mine = all.filter { it.categoryId in ids }
    val cycle = repo.cycle()
    val current = mine.filter { it.time >= cycle.startMillis && it.time < cycle.endMillis }
    val spent = spentOf(current)
    // Last 6 cycles (approximated by months back from this cycle's start).
    val history = (5 downTo 0).map { back ->
        val start = cycle.start.minusMonths(back.toLong())
        val end = start.plusMonths(1)
        val z = ZoneId.systemDefault()
        val s = start.atStartOfDay(z).toInstant().toEpochMilli(); val e = end.atStartOfDay(z).toInstant().toEpochMilli()
        start.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault()) to spentOf(mine.filter { it.time in s until e })
    }
    val max = (history.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        TopBar(null, onBack = { nav.popBackStack() }) {
            Text(stringResource(R.string.edit_budget), fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(22.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(22.dp))
                    .pressable { editing = true }.padding(horizontal = 16.dp, vertical = 12.dp))
            Spacer(Modifier.width(8.dp))
            RoundButton(onClick = { nav.navigate(Routes.categoryEdit(c.id)) }) { Text("✎", fontSize = 16.sp) }
        }
        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTile(c.icon, Color(c.color), 44)
            Spacer(Modifier.width(12.dp))
            Text(c.label(), fontSize = 26.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display)
        }
        InkCard(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(Money.plain(spent, true), color = C.Lime, fontSize = 34.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display, modifier = Modifier.weight(1f))
                Text(if (c.limitMinor > 0) stringResource(R.string.of_limit, Money.format(c.limitMinor), cycle.daysLeft().toInt()) else stringResource(R.string.no_limit),
                    color = C.OnInkMuted, fontSize = 13.sp)
            }
            if (c.limitMinor > 0) {
                ProgressBar(spent.toFloat() / c.limitMinor, C.Lime, C.Track)
                Text(stringResource(R.string.per_day_left, Money.format(maxOf(0, c.limitMinor - spent) / cycle.daysLeft())), color = C.OnInkMuted, fontSize = 13.sp)
            }
        }
        CardBox(Modifier.padding(horizontal = 16.dp)) {
            Text(stringResource(R.string.last_6), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth().height(110.dp).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                history.forEachIndexed { i, (m, v) ->
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        Text(Money.plain(v, true), fontSize = 10.sp, color = C.Muted)
                        Box(Modifier.fillMaxWidth().fillMaxHeight((v.toFloat() / max * 0.7f).coerceAtLeast(0.04f)).clip(RoundedCornerShape(6.dp))
                            .background(if (i == history.size - 1) C.Lime else if (c.limitMinor in 1 until v) Color(0xFFC2560C) else C.Divider))
                        Text(m, fontSize = 11.sp, color = C.Muted)
                    }
                }
            }
        }
        Text(stringResource(R.string.where_it_went), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 8.dp))
        val shops = current.filter { it.kind == TxnKind.EXPENSE }.groupBy { it.merchant }.map { (m, l) -> Triple(m, l.size, l.sumOf { it.countedMinor }) }.sortedByDescending { it.third }
        if (shops.isEmpty()) Text(stringResource(R.string.no_purchases), color = C.Muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp))
        else CardBox(Modifier.padding(horizontal = 16.dp)) {
            shops.forEachIndexed { i, (m, n, v) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    Text(m, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.times, n), fontSize = 12.sp, color = C.Muted)
                    Text(Money.plain(v, true), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(80.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                }
                if (i < shops.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
            }
        }
    }
    if (editing) EditBudgetSheet(c, cats, current.groupBy { it.categoryId }.mapValues { spentOf(it.value) }, onDismiss = { editing = false })
}

// ---------------- Category editor ----------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryEditScreen(nav: NavHostController, id: Long) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val cats by remember { repo.dao.categories() }.collectAsState(initial = emptyList())
    var loaded by remember { mutableStateOf<Category?>(null) }
    var name by remember { mutableStateOf("") }
    var nameAr by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(CategoryColors.first()) }
    var icon by remember { mutableStateOf("other") }
    var parent by remember { mutableStateOf<Long?>(null) }
    var hidden by remember { mutableStateOf(false) }
    var merging by remember { mutableStateOf(false) }
    LaunchedEffect(id, cats) {
        if (loaded == null) cats.firstOrNull { it.id == id }?.let { c ->
            loaded = c; name = c.name; nameAr = c.nameAr; color = c.color; icon = c.icon; parent = c.parentId; hidden = c.hidden
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        TopBar(stringResource(if (id == 0L) R.string.new_category else R.string.edit_category), onBack = { nav.popBackStack() })
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconTile(icon, Color(color), 56)
                Spacer(Modifier.width(12.dp))
                Text(name.ifBlank { "…" }, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display)
            }
            OutlinedTextField(name, { name = it.take(24) }, label = { Text(stringResource(R.string.name_en)) }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(nameAr, { nameAr = it.take(24) }, label = { Text(stringResource(R.string.name_ar)) }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
            Text(stringResource(R.string.colour), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CategoryColors.forEach { col ->
                    Box(Modifier.size(36.dp).clip(CircleShape).background(Color(col)).border(if (col == color) 3.dp else 0.dp, C.Ink, CircleShape).pressable { color = col })
                }
            }
            Text(stringResource(R.string.icon), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CategoryIcons.all.forEach { (k, v) ->
                    val sel = k == icon
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(if (sel) C.Strong else C.Card)
                        .border(1.dp, if (sel) C.Strong else C.Line, RoundedCornerShape(14.dp)).pressable { icon = k }, contentAlignment = Alignment.Center) {
                        Icon(v, contentDescription = k, tint = if (sel) C.Lime else C.Ink, modifier = Modifier.size(20.dp))
                    }
                }
            }
            Text(stringResource(R.string.sub_category_of), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectChip(stringResource(R.string.none), parent == null) { parent = null }
                cats.filter { it.id != id && it.parentId == null }.forEach { p -> SelectChip(p.label(), parent == p.id) { parent = p.id } }
            }
            CardBox { ToggleRow(stringResource(R.string.hide_category), stringResource(R.string.hide_category_sub), hidden) { hidden = it } }
            PrimaryButton(stringResource(R.string.save), enabled = name.isNotBlank(), onClick = {
                scope.launch {
                    val base = loaded
                    if (base == null) repo.dao.insertCategory(Category(name = name.trim(), nameAr = nameAr.ifBlank { name }.trim(), color = color, icon = icon, parentId = parent, hidden = hidden, sort = cats.size))
                    else repo.dao.updateCategory(base.copy(name = name.trim(), nameAr = nameAr.ifBlank { name }.trim(), color = color, icon = icon, parentId = parent, hidden = hidden))
                    nav.popBackStack()
                }
            })
            loaded?.let { c ->
                SecondaryButton(stringResource(R.string.merge_into), onClick = { merging = !merging })
                if (merging) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    cats.filter { it.id != c.id }.forEach { target ->
                        SelectChip(target.label(), false) {
                            scope.launch {
                                repo.dao.moveTxns(c.id, target.id); repo.dao.moveRules(c.id, target.id); repo.dao.detachChildren(c.id)
                                repo.dao.updateCategory(target.copy(limitMinor = target.limitMinor + c.limitMinor))
                                repo.dao.deleteCategory(c)
                                nav.popBackStack()
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------- Customise Home ----------------

@Composable
fun HomeCardsScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val prefs by repo.settings.prefs.collectAsState()
    val known = listOf("safe", "accounts", "review", "today", "budgets", "goal", "recent")
    val items = remember {
        mutableStateListOf<Pair<String, Boolean>>().apply {
            val saved = prefs.homeCards.split(',').map { it.trim() }.filter { it.isNotEmpty() }.map { it.removePrefix("-") to !it.startsWith("-") }
            addAll(saved.filter { it.first in known })
            known.filter { k -> saved.none { it.first == k } }.forEach { add(it to false) }
        }
    }
    fun save() = repo.settings.update { p -> p.copy(homeCards = items.joinToString(",") { (k, on) -> if (on) k else "-$k" }) }
    val labels = mapOf(
        "safe" to R.string.card_safe, "accounts" to R.string.card_accounts, "review" to R.string.card_review, "today" to R.string.card_today,
        "budgets" to R.string.card_budgets, "goal" to R.string.card_goal, "recent" to R.string.card_recent,
    )
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        TopBar(stringResource(R.string.customise_home), onBack = { nav.popBackStack() })
        Text(stringResource(R.string.customise_home_body), color = C.Muted, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 20.dp))
        CardBox(Modifier.padding(16.dp)) {
            items.forEachIndexed { i, (k, on) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(labels[k] ?: R.string.card_safe), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    IconButton(onClick = { if (i > 0) { val x = items.removeAt(i); items.add(i - 1, x); save() } }, enabled = i > 0) {
                        Icon(Icons.Filled.KeyboardArrowUp, contentDescription = stringResource(R.string.move_up))
                    }
                    IconButton(onClick = { if (i < items.size - 1) { val x = items.removeAt(i); items.add(i + 1, x); save() } }, enabled = i < items.size - 1) {
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(R.string.move_down))
                    }
                    Switch(checked = on, onCheckedChange = { v -> items[i] = k to v; save() },
                        colors = SwitchDefaults.colors(checkedTrackColor = C.SwitchTrack, checkedThumbColor = C.SwitchThumb))
                }
                if (i < items.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
            }
        }
    }
}

// ---------------- Smart rules ----------------

@Composable
fun SmartRulesScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val rules by remember { repo.dao.smartRules() }.collectAsState(initial = emptyList())
    val cats by remember { repo.dao.categories() }.collectAsState(initial = emptyList())
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        TopBar(stringResource(R.string.smart_rules), onBack = { nav.popBackStack() }) {
            RoundButton(onClick = { nav.navigate(Routes.rule(0)) }) { Text("+", fontSize = 22.sp) }
        }
        Text(stringResource(R.string.smart_rules_body), color = C.Muted, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 20.dp))
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (rules.isEmpty()) Text(stringResource(R.string.no_rules), color = C.Muted, fontSize = 13.sp)
            rules.forEachIndexed { i, r ->
                CardBox(Modifier.appear(i).pressable { nav.navigate(Routes.rule(r.id)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text(describeRule(r, cats), fontSize = 12.sp, color = C.Muted)
                        }
                        Switch(checked = r.enabled, onCheckedChange = { v -> scope.launch { repo.dao.putSmartRule(r.copy(enabled = v)) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = C.SwitchTrack, checkedThumbColor = C.SwitchThumb))
                    }
                }
            }
        }
    }
}

@Composable
private fun describeRule(r: SmartRule, cats: List<Category>): String {
    val parts = buildList {
        r.merchantContains?.let { add(stringResource(R.string.rule_d_shop, it)) }
        r.minMinor?.let { add(stringResource(R.string.rule_d_over, Money.plain(it, true))) }
        r.maxMinor?.let { add(stringResource(R.string.rule_d_under, Money.plain(it, true))) }
        r.dayOfWeek?.let { add(java.time.DayOfWeek.of(it).getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())) }
        r.sender?.let { add(Repository.prettySender(it)) }
    }
    val then = buildList {
        r.setCategoryId?.let { id -> cats.firstOrNull { it.id == id }?.let { add(it.label()) } }
        r.setKind?.let { add(kindLabel(it)) }
        r.addTag?.let { add("#$it") }
    }
    return parts.joinToString(" · ") + "  →  " + then.joinToString(" · ")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RuleEditScreen(nav: NavHostController, id: Long) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val cats by remember { repo.dao.categories() }.collectAsState(initial = emptyList())
    val accounts by remember { repo.dao.accounts() }.collectAsState(initial = emptyList())
    var base by remember { mutableStateOf<SmartRule?>(null) }
    var name by remember { mutableStateOf("") }
    var shop by remember { mutableStateOf("") }
    var over by remember { mutableStateOf("") }
    var under by remember { mutableStateOf("") }
    var day by remember { mutableStateOf<Int?>(null) }
    var sender by remember { mutableStateOf<String?>(null) }
    var setCat by remember { mutableStateOf<Long?>(null) }
    var setKind by remember { mutableStateOf<TxnKind?>(null) }
    var tag by remember { mutableStateOf("") }
    LaunchedEffect(id) {
        repo.dao.allSmartRulesNow().firstOrNull { it.id == id }?.let { r ->
            base = r; name = r.name; shop = r.merchantContains.orEmpty(); over = r.minMinor?.let { Money.plain(it, true) }.orEmpty()
            under = r.maxMinor?.let { Money.plain(it, true) }.orEmpty(); day = r.dayOfWeek; sender = r.sender
            setCat = r.setCategoryId; setKind = r.setKind; tag = r.addTag.orEmpty()
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        TopBar(stringResource(R.string.smart_rule), onBack = { nav.popBackStack() })
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(name, { name = it.take(40) }, label = { Text(stringResource(R.string.rule_name)) }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
            Text(stringResource(R.string.rule_if), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(shop, { shop = it.take(30) }, label = { Text(stringResource(R.string.rule_shop)) }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { MoneyField(stringResource(R.string.rule_over), over) { over = it } }
                Box(Modifier.weight(1f)) { MoneyField(stringResource(R.string.rule_under), under) { under = it } }
            }
            Text(stringResource(R.string.rule_day), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SelectChip(stringResource(R.string.any), day == null) { day = null }
                (1..7).forEach { d -> SelectChip(java.time.DayOfWeek.of(d).getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault()), day == d) { day = d } }
            }
            if (accounts.isNotEmpty()) {
                Text(stringResource(R.string.rule_bank), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SelectChip(stringResource(R.string.any), sender == null) { sender = null }
                    accounts.forEach { a -> SelectChip(a.displayName, sender == a.sender) { sender = a.sender } }
                }
            }
            Text(stringResource(R.string.rule_then), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
            Text(stringResource(R.string.category), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SelectChip(stringResource(R.string.keep), setCat == null) { setCat = null }
                cats.forEach { c -> SelectChip(c.label(), setCat == c.id) { setCat = c.id } }
            }
            Text(stringResource(R.string.what_is_it), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SelectChip(stringResource(R.string.keep), setKind == null) { setKind = null }
                TxnKind.entries.forEach { k -> SelectChip(kindLabel(k), setKind == k) { setKind = k } }
            }
            OutlinedTextField(tag, { tag = it.take(24).replace(" ", "-").removePrefix("#") }, label = { Text(stringResource(R.string.rule_tag)) },
                singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
            PrimaryButton(stringResource(R.string.save), enabled = name.isNotBlank() && (setCat != null || setKind != null || tag.isNotBlank()), onClick = {
                scope.launch {
                    repo.dao.putSmartRule(
                        SmartRule(
                            id = base?.id ?: 0, name = name.trim(), merchantContains = shop.trim().ifBlank { null },
                            minMinor = Money.parse(over), maxMinor = Money.parse(under), dayOfWeek = day, sender = sender,
                            setCategoryId = setCat, setKind = setKind, addTag = tag.ifBlank { null }, enabled = base?.enabled ?: true,
                        )
                    )
                    nav.popBackStack()
                }
            })
            base?.let { r -> SecondaryButton(stringResource(R.string.delete), onClick = { scope.launch { repo.dao.deleteSmartRule(r); nav.popBackStack() } }) }
        }
    }
}

// ---------------- Split with people ----------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SplitScreen(nav: NavHostController, id: Long) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val prefs by repo.settings.prefs.collectAsState()
    val txn by remember(id) { repo.dao.txnFlow(id) }.collectAsState(initial = null)
    val chosen = remember { mutableStateListOf<String>() }
    var newPerson by remember { mutableStateOf("") }
    val people = remember { mutableStateListOf<String>() }
    LaunchedEffect(prefs.members, txn?.id) {
        people.clear(); people.addAll((prefs.members + (txn?.owedMap?.keys ?: emptySet())).distinct())
        if (chosen.isEmpty()) txn?.owedMap?.keys?.let { chosen.addAll(it) }
    }
    val t = txn ?: return
    val n = chosen.size + 1
    val base = t.amountMinor / n
    val rem = t.amountMinor - base * n
    val shares = (listOf(stringResource(R.string.me)) + chosen).mapIndexed { i, p -> p to base + if (i < rem) 1 else 0 }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        TopBar(stringResource(R.string.split_title), onBack = { nav.popBackStack() })
        InkCard(Modifier.padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(t.merchant, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(dayLabel(Repository.dayOf(t.time)), color = C.OnInkMuted, fontSize = 12.sp)
                }
                Text(Money.plain(t.amountMinor), color = C.Lime, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display)
            }
        }
        Text(stringResource(R.string.who_shared), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 8.dp))
        FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            people.forEach { p -> SelectChip(p, p in chosen) { if (p in chosen) chosen.remove(p) else chosen.add(p) } }
        }
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(newPerson, { newPerson = it.take(20).replace(",", "").replace(";", "").replace("=", "") },
                placeholder = { Text(stringResource(R.string.add_person)) }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            SelectChip(stringResource(R.string.add), false) { val p = newPerson.trim(); if (p.isNotEmpty() && p !in people) { people.add(p); chosen.add(p) }; newPerson = "" }
        }
        Text(stringResource(R.string.shares_equal), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 20.dp, bottom = 8.dp))
        CardBox(Modifier.padding(horizontal = 16.dp)) {
            shares.forEachIndexed { i, (p, v) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    Text(p, fontSize = 14.sp, fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.weight(1f))
                    Text(Money.plain(v), fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Text(stringResource(R.string.split_note, Money.format(shares.first().second)), fontSize = 13.sp, color = C.Muted, modifier = Modifier.padding(20.dp))
        Box(Modifier.padding(horizontal = 16.dp)) {
            PrimaryButton(stringResource(R.string.save_split), onClick = {
                scope.launch {
                    val owed = shares.drop(1).joinToString(";") { (p, v) -> "$p=$v" }
                    repo.dao.updateTxn(t.copy(myShareMinor = if (chosen.isEmpty()) null else shares.first().second, owed = owed))
                    if (chosen.any { it !in prefs.members }) repo.settings.update { it.copy(household = (it.members + chosen).distinct().joinToString(",")) }
                    nav.popBackStack()
                }
            })
        }
    }
}

// ---------------- Backup & export ----------------

@Composable
fun BackupScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by repo.settings.prefs.collectAsState()
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val done = stringResource(R.string.done)
    val wrong = stringResource(R.string.backup_failed)
    fun run(block: suspend () -> Unit) {
        busy = true
        scope.launch {
            val ok = runCatching { withContext(Dispatchers.IO) { block() } }.isSuccess
            busy = false
            Toast.makeText(context, if (ok) done else wrong, Toast.LENGTH_LONG).show()
        }
    }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) run { Backup.write(context, repo, uri, password) }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) run { Backup.restore(context, repo, uri, password) }
    }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) run { Backup.exportCsv(context, repo, uri) }
    }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) run { Backup.exportPdf(context, repo, uri) }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        TopBar(stringResource(R.string.backup_title), onBack = { nav.popBackStack() })
        Text(stringResource(R.string.backup_body), color = C.Muted, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 20.dp))
        InkCard(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.last_backup), color = C.OnInkMuted, fontSize = 13.sp)
            Text(
                if (prefs.lastBackup > 0) dayLabel(Repository.dayOf(prefs.lastBackup)) + " · " + timeText(prefs.lastBackup) else stringResource(R.string.never),
                color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold
            )
            Text(stringResource(R.string.encrypted_note), color = C.OnInkMuted, fontSize = 12.sp)
        }
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                password, { password = it }, label = { Text(stringResource(R.string.backup_password)) }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
            )
            Text(stringResource(R.string.backup_drive_tip), fontSize = 12.sp, color = C.Muted)
            PrimaryButton(stringResource(R.string.back_up_now), enabled = password.length >= 4 && !busy, onClick = {
                create.launch("Masroof-backup-${java.time.LocalDate.now()}.masroof")
            })
            SecondaryButton(stringResource(R.string.restore_backup), onClick = { if (password.length >= 4) open.launch(arrayOf("*/*")) })
            Text(stringResource(R.string.export), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { SelectChip(stringResource(R.string.csv_excel), false) { csv.launch("Masroof-${java.time.LocalDate.now()}.csv") } }
                Box(Modifier.weight(1f)) { SelectChip(stringResource(R.string.monthly_pdf), false) { pdf.launch("Masroof-${java.time.LocalDate.now()}.pdf") } }
            }
        }
    }
}

// ---------------- App lock ----------------

@Composable
fun LockScreen(onUnlock: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(C.Strong).padding(horizontal = 24.dp, vertical = 96.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(C.Lime), contentAlignment = Alignment.Center) {
            Text("م", color = C.OnAccent, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        }
        Text(stringResource(R.string.welcome_back), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display, modifier = Modifier.padding(top = 28.dp))
        Text(stringResource(R.string.lock_body), color = C.OnInkMuted, fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(96.dp).clip(CircleShape).border(2.dp, C.Lime, CircleShape).pressable(onClick = onUnlock), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Fingerprint, contentDescription = stringResource(R.string.lock_title), tint = C.Lime, modifier = Modifier.size(44.dp))
        }
        Text(stringResource(R.string.touch_to_unlock), color = C.OnInkMuted, fontSize = 14.sp, modifier = Modifier.padding(top = 14.dp))
    }
}
