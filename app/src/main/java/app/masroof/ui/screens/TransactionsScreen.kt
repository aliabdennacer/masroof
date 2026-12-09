package app.masroof.ui.screens

import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import app.masroof.R
import app.masroof.Routes
import app.masroof.data.Repository
import app.masroof.ui.CardBox
import app.masroof.ui.SelectChip
import app.masroof.ui.TopBar
import app.masroof.ui.TxnRow
import app.masroof.ui.label
import app.masroof.ui.theme.C
import kotlinx.coroutines.launch

@Composable
fun TransactionsScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val snackbar = app.masroof.LocalSnackbar.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val all by remember { repo.dao.allTxns() }.collectAsState(initial = emptyList())
    val cats by remember { repo.dao.categories() }.collectAsState(initial = emptyList())
    val prefs by repo.settings.prefs.collectAsState()
    val openRow = remember { androidx.compose.runtime.mutableStateOf<Any?>(null) }
    var editing by remember { androidx.compose.runtime.mutableStateOf<app.masroof.data.Txn?>(null) }
    var query by remember { mutableStateOf("") }
    var catFilter by remember { mutableStateOf<Long?>(null) }
    var showHidden by remember { mutableStateOf(false) }
    val parsed = remember(query) { app.masroof.data.SearchQuery.parse(query) }
    val hiddenIds = cats.filter { it.hidden }.map { it.id }.toSet()
    val tags = all.flatMap { it.tagList }.distinct().take(8)

    val filtered = all.filter { t ->
        (showHidden || t.categoryId !in hiddenIds) &&
            (catFilter == null || t.categoryId == catFilter || cats.firstOrNull { it.id == t.categoryId }?.parentId == catFilter) &&
            (query.isBlank() || parsed.matches(t, cats) || app.masroof.ui.Money.plain(t.amountMinor).contains(query.trim()))
    }
    val total = repo.spent(filtered)
    val groups = filtered.groupBy { Repository.dayOf(it.time) }.toList()

    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.transactions), onBack = { nav.popBackStack() }) {
            if (hiddenIds.isNotEmpty()) RoundButton(onClick = { showHidden = !showHidden }) {
                androidx.compose.material3.Icon(
                    if (showHidden) androidx.compose.material.icons.Icons.Outlined.Visibility else androidx.compose.material.icons.Icons.Outlined.VisibilityOff,
                    contentDescription = stringResource(R.string.show_hidden)
                )
            }
        }
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.search_hint_smart)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true, shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SelectChip(stringResource(R.string.all_accounts), catFilter == null) { catFilter = null }
            tags.forEach { tg -> SelectChip("#$tg", query.trim() == "#$tg") { query = if (query.trim() == "#$tg") "" else "#$tg" } }
            cats.filter { it.parentId == null && (showHidden || !it.hidden) }.forEach { c -> SelectChip(c.label(), catFilter == c.id) { catFilter = c.id } }
        }
        if (!parsed.isEmpty && query.isNotBlank()) {
            Text(
                stringResource(R.string.search_total, filtered.size, app.masroof.ui.Money.format(total)),
                fontSize = 13.sp, color = C.Muted, modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp)) {
            items(groups, key = { it.first.toString() }) { (day, list) ->
                Column(Modifier.animateItem()) {
                Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 14.dp, bottom = 8.dp)) {
                    Text(dayLabel(day), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("−" + app.masroof.ui.Money.plain(repo.spent(list)), fontSize = 13.sp, color = C.Muted)
                }
                CardBox(padding = 14) {
                    list.forEachIndexed { i, t ->
                        val cat = cats.firstOrNull { it.id == t.categoryId }
                        val onIgnore: () -> Unit = {
                                val newKind = if (t.kind == app.masroof.data.TxnKind.IGNORED) app.masroof.data.TxnKind.EXPENSE else app.masroof.data.TxnKind.IGNORED
                                scope.launch {
                                    repo.setKind(t, newKind)
                                    val msg = ctx.getString(if (newKind == app.masroof.data.TxnKind.IGNORED) R.string.marked_ignored else R.string.marked_expense, t.merchant)
                                    val res = snackbar.showSnackbar(msg, ctx.getString(R.string.undo), duration = androidx.compose.material3.SnackbarDuration.Short)
                                    if (res == androidx.compose.material3.SnackbarResult.ActionPerformed) repo.dao.updateTxn(t)
                                }
                            }
                        val onDelete: () -> Unit = {
                                scope.launch {
                                    repo.dao.deleteTxn(t)
                                    app.masroof.widget.MasroofWidget.refresh(ctx)
                                    val res = snackbar.showSnackbar(ctx.getString(R.string.sw_deleted, t.merchant), ctx.getString(R.string.undo), duration = androidx.compose.material3.SnackbarDuration.Short)
                                    if (res == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                                        repo.dao.insertTxn(t)
                                        app.masroof.widget.MasroofWidget.refresh(ctx)
                                    }
                                }
                            }
                        val onEdit: () -> Unit = { editing = t }
                        val onDetails: () -> Unit = { nav.navigate(Routes.txn(t.id)) }
                        app.masroof.ui.SwipeRow(
                            rowKey = t.id, openKey = openRow,
                            left = swipeActionFor(prefs.swipeLeft, t, onDelete, onEdit, onDetails, onIgnore),
                            right = swipeActionFor(prefs.swipeRight, t, onDelete, onEdit, onDetails, onIgnore),
                            fullSwipe = prefs.swipeFull,
                        ) {
                            TxnRow(
                                cat.colorOr(), t.merchant, metaLine(t, cats), amountText(t), amountColor(t),
                                onClick = { nav.navigate(Routes.txn(t.id)) }, showDivider = i < list.size - 1
                            )
                        }
                    }
                }
                }
            }
        }
    }
    editing?.let { e -> EditTxnSheet(e, cats) { editing = null } }
}
