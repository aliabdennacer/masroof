package app.masroof.ui.screens

import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.navigation.NavHostController
import app.masroof.R
import app.masroof.ui.Money
import app.masroof.ui.PrimaryButton
import app.masroof.ui.SelectChip
import app.masroof.ui.TopBar
import app.masroof.ui.label
import app.masroof.ui.theme.C
import kotlinx.coroutines.launch

@Composable
fun AddExpenseScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val cats by remember { repo.dao.categories() }.collectAsState(initial = emptyList())
    var amount by remember { mutableStateOf("0") }
    var cat by remember { mutableStateOf<Long?>(null) }
    var where by remember { mutableStateOf("") }

    fun press(k: String) {
        amount = when (k) {
            "del" -> if (amount.length > 1) amount.dropLast(1) else "0"
            "." -> if (amount.contains('.')) amount else "$amount."
            else -> {
                val decimals = amount.substringAfter('.', "")
                if (amount.contains('.') && decimals.length >= 2) amount
                else if (amount == "0") k else if (amount.length < 8) amount + k else amount
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(bottom = 16.dp)) {
        TopBar(stringResource(R.string.new_expense), onBack = { nav.popBackStack() })
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.paid_cash), fontSize = 13.sp, color = C.Muted)
            Row(verticalAlignment = Alignment.Bottom) {
                Text("QAR", fontSize = 20.sp, color = C.Muted, modifier = Modifier.padding(bottom = 8.dp))
                Spacer(Modifier.width(8.dp))
                androidx.compose.animation.AnimatedContent(
                    targetState = amount,
                    transitionSpec = {
                        (androidx.compose.animation.slideInVertically { it / 3 } + androidx.compose.animation.fadeIn()) togetherWith
                            (androidx.compose.animation.slideOutVertically { -it / 3 } + androidx.compose.animation.fadeOut())
                    },
                    label = "amount",
                ) { value -> Text(value, fontSize = 52.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            cats.forEach { c -> SelectChip(c.label(), cat == c.id) { cat = c.id } }
        }
        OutlinedTextField(
            value = where, onValueChange = { where = it.take(40) },
            placeholder = { Text(stringResource(R.string.merchant_hint)) },
            singleLine = true, shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
        )
        // Keypad keeps the same order in Arabic, like a phone dialler.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf(".", "0", "del")).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { k ->
                            Box(
                                Modifier.weight(1f).height(54.dp).clip(RoundedCornerShape(16.dp)).background(C.Card).clickable { press(k) },
                                contentAlignment = Alignment.Center
                            ) { Text(if (k == "del") "⌫" else k, fontSize = 22.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        val minor = Money.parse(amount) ?: 0
        PrimaryButton(
            stringResource(R.string.save_expense), enabled = minor > 0,
            modifier = Modifier.padding(horizontal = 16.dp),
            onClick = {
                scope.launch {
                    val name = where.ifBlank { "" }
                    repo.addManual(minor, name, cat ?: repo.categoryFor(name))
                    nav.popBackStack()
                }
            }
        )
    }
}
