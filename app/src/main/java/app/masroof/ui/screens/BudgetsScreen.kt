package app.masroof.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import app.masroof.data.Category
import app.masroof.ui.CardBox
import app.masroof.ui.appear
import app.masroof.ui.Money
import app.masroof.ui.ProgressBar
import app.masroof.ui.TopBar
import app.masroof.ui.label
import app.masroof.ui.theme.C
import kotlinx.coroutines.launch

@Composable
fun BudgetsScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val prefs by repo.settings.prefs.collectAsState()
    val cycle = remember(prefs.payday) { repo.cycle() }
    val txns by remember(cycle) { repo.txnsInCycle(cycle) }.collectAsState(initial = emptyList())
    val cats by remember { repo.dao.categories() }.collectAsState(initial = emptyList())
    var editing by remember { mutableStateOf<Category?>(null) }
    var editingTotal by remember { mutableStateOf(false) }

    val byCat = repo.spentByCategory(txns)
    val spent = repo.spent(txns)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 96.dp)) {
        TopBar(stringResource(R.string.budgets), onBack = null)
        Text(
            stringResource(R.string.cycle_label, shortDate(cycle.start), shortDate(cycle.end.minusDays(1))),
            fontSize = 13.sp, color = C.Muted, modifier = Modifier.padding(horizontal = 20.dp)
        )
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(C.Strong).padding(14.dp)) {
                Text(stringResource(R.string.spent), fontSize = 12.sp, color = C.OnInkMuted)
                Text(Money.plain(spent, true), fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = C.Lime)
            }
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(C.Card).clickable { editingTotal = true }.padding(14.dp)
            ) {
                Text(stringResource(R.string.left) + " · QAR", fontSize = 12.sp, color = C.Muted)
                Text(
                    if (prefs.budgetMinor > 0) Money.plain(prefs.budgetMinor - spent, true) else "—",
                    fontSize = 24.sp, fontWeight = FontWeight.SemiBold,
                    color = if (prefs.budgetMinor - spent < 0 && prefs.budgetMinor > 0) C.Warn else C.Ink
                )
            }
        }
        CardBox(Modifier.padding(horizontal = 16.dp)) {
            cats.forEachIndexed { i, c ->
                val s = byCat[c.id] ?: 0L
                val hot = c.limitMinor > 0 && s >= c.limitMinor * 95 / 100
                Column(Modifier.fillMaxWidth().appear(i).clickable { editing = c }.padding(vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(Color(c.color)))
                        Spacer(Modifier.width(10.dp))
                        Text(c.label(), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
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
                if (i < cats.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
            }
            val unsorted = byCat[null] ?: 0L
            if (unsorted > 0) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
                Row(Modifier.fillMaxWidth().clickable { nav.navigate(app.masroof.Routes.REVIEW) }.padding(vertical = 12.dp)) {
                    Text(stringResource(R.string.uncategorised), fontSize = 14.sp, color = C.Warn, modifier = Modifier.weight(1f))
                    Text(Money.plain(unsorted, true), fontSize = 13.sp, color = C.Warn)
                }
            }
        }
    }

    editing?.let { c ->
        AmountDialog(
            title = c.label(), label = stringResource(R.string.monthly_limit),
            initial = if (c.limitMinor > 0) Money.plain(c.limitMinor, true) else "",
            onDismiss = { editing = null },
            onSave = { v -> scope.launch { repo.dao.updateCategory(c.copy(limitMinor = v)) }; editing = null }
        )
    }
    if (editingTotal) {
        AmountDialog(
            title = stringResource(R.string.edit_budget), label = stringResource(R.string.total_budget),
            initial = if (prefs.budgetMinor > 0) Money.plain(prefs.budgetMinor, true) else "",
            onDismiss = { editingTotal = false },
            onSave = { v -> repo.settings.update { it.copy(budgetMinor = v) }; editingTotal = false }
        )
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
