package app.masroof.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import app.masroof.R
import app.masroof.data.TxnKind
import app.masroof.ui.CardBox
import app.masroof.ui.InitialTile
import app.masroof.ui.Money
import app.masroof.ui.PrimaryButton
import app.masroof.ui.SecondaryButton
import app.masroof.ui.SelectChip
import app.masroof.ui.ToggleRow
import app.masroof.ui.TopBar
import app.masroof.ui.label
import app.masroof.ui.theme.C
import kotlinx.coroutines.launch
import androidx.compose.material.icons.outlined.Edit

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionScreen(nav: NavHostController, id: Long) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val txn by remember(id) { repo.dao.txnFlow(id) }.collectAsState(initial = null)
    val cats by remember { repo.dao.categories() }.collectAsState(initial = emptyList())
    var rememberRule by remember { mutableStateOf(true) }
    var share by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    LaunchedEffect(txn?.myShareMinor) { txn?.myShareMinor?.let { share = Money.plain(it) } }

    val t = txn ?: return
    val cat = cats.firstOrNull { it.id == t.categoryId }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        TopBar(null, onBack = { nav.popBackStack() }) {
            androidx.compose.material3.IconButton(onClick = { editing = true }) {
                androidx.compose.material3.Icon(
                    androidx.compose.material.icons.Icons.Outlined.Edit,
                    contentDescription = stringResource(R.string.sw_edit), tint = C.Ink
                )
            }
        }
        if (editing) EditTxnSheet(t, cats) { editing = false }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            InitialTile(t.merchant, cat.colorOr(), size = 56)
            Spacer(Modifier.height(8.dp))
            Text(t.merchant, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(Money.format(t.amountMinor, t.currency), fontSize = 40.sp, fontWeight = FontWeight.SemiBold)
            Text(
                listOfNotNull(dayLabel(app.masroof.data.Repository.dayOf(t.time)), timeText(t.time), t.card?.let { "••$it" })
                    .joinToString(" · "),
                fontSize = 13.sp, color = C.Muted
            )
        }

        Column(Modifier.padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(16.dp))
            CardBox {
                Text(
                    stringResource(if (t.rawText != null) R.string.added_from_sms else R.string.added_by_hand),
                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = C.LimeInk
                )
                t.rawText?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, fontSize = 13.sp, color = C.Muted, fontFamily = FontFamily.Monospace)
                }
            }

            Text(stringResource(R.string.what_is_it), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TxnKind.entries.forEach { k ->
                    SelectChip(kindLabel(k), t.kind == k) { scope.launch { repo.setKind(t, k) } }
                }
            }

            if (t.kind == TxnKind.EXPENSE || t.kind == TxnKind.REFUND) {
                Text(stringResource(R.string.category), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    cats.forEach { c ->
                        SelectChip(c.label(), t.categoryId == c.id) { scope.launch { repo.setCategory(t, c.id, rememberRule) } }
                    }
                }
                Spacer(Modifier.height(10.dp))
                CardBox {
                    ToggleRow(stringResource(R.string.remember_for, t.merchant), stringResource(R.string.remember_sub), rememberRule) { rememberRule = it }
                }
                Spacer(Modifier.height(10.dp))
                MoneyField(stringResource(R.string.my_share), share) { share = it }
                Text(stringResource(R.string.my_share_hint), fontSize = 12.sp, color = C.Muted, modifier = Modifier.padding(top = 4.dp, start = 4.dp))
            }

            Text(stringResource(R.string.tags), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
            var newTag by remember { mutableStateOf("") }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                t.tagList.forEach { tg ->
                    SelectChip("#$tg  ✕", true) { scope.launch { repo.dao.updateTxn(t.copy(tags = (t.tagList - tg).joinToString(","))) } }
                }
            }
            androidx.compose.material3.OutlinedTextField(
                newTag, { newTag = it.take(24).replace(" ", "-").replace(",", "").removePrefix("#") },
                placeholder = { Text(stringResource(R.string.add_tag)) }, singleLine = true,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = {
                    if (newTag.isNotBlank()) scope.launch { repo.dao.updateTxn(t.copy(tags = (t.tagList + newTag).distinct().joinToString(","))) }
                    newTag = ""
                }),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
            if (t.kind == TxnKind.EXPENSE) {
                Spacer(Modifier.height(12.dp))
                SecondaryButton(
                    if (t.owed.isNotBlank()) stringResource(R.string.split_with, t.owedMap.keys.joinToString(", ")) else stringResource(R.string.split_someone),
                    onClick = { nav.navigate(app.masroof.Routes.split(t.id)) }
                )
                val members = repo.settings.prefs.value.members
                if (members.isNotEmpty()) {
                    Text(stringResource(R.string.who_paid), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectChip(stringResource(R.string.me), t.paidBy == null) { scope.launch { repo.dao.updateTxn(t.copy(paidBy = null)) } }
                        members.forEach { m -> SelectChip(m, t.paidBy == m) { scope.launch { repo.dao.updateTxn(t.copy(paidBy = m)) } } }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            PrimaryButton(stringResource(R.string.save), onClick = {
                scope.launch {
                    val s = Money.parse(share)?.takeIf { it in 1 until t.amountMinor }
                    if (s != t.myShareMinor) repo.setShare(t, s)
                    if (t.needsReview && t.reviewReason != app.masroof.data.ReviewReason.FOREIGN_CURRENCY) repo.resolve(t.copy(myShareMinor = s))
                    nav.popBackStack()
                }
            })
            if (t.rawText == null) {
                val snackbar = app.masroof.LocalSnackbar.current
                val ctx = androidx.compose.ui.platform.LocalContext.current
                SecondaryButton(stringResource(R.string.delete), onClick = {
                    val app = ctx.applicationContext as app.masroof.MasroofApp
                    nav.popBackStack()
                    app.appScope.launch(kotlinx.coroutines.Dispatchers.Main) {
                        repo.dao.deleteTxn(t)
                        val res = snackbar.showSnackbar(ctx.getString(R.string.deleted, t.merchant), ctx.getString(R.string.undo),
                            duration = androidx.compose.material3.SnackbarDuration.Short)
                        if (res == androidx.compose.material3.SnackbarResult.ActionPerformed) repo.dao.insertTxn(t)
                    }
                })
            }
        }
    }
}
