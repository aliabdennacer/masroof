package app.masroof.ui.screens

import androidx.compose.material.icons.outlined.Delete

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import app.masroof.ui.CardBox
import app.masroof.ui.ToggleRow
import app.masroof.ui.TopBar
import app.masroof.ui.theme.C
import kotlinx.coroutines.launch

@Composable
fun AccountsScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val accounts by remember { repo.dao.accounts() }.collectAsState(initial = emptyList())
    val prefs by repo.settings.prefs.collectAsState()
    val openRow = remember { androidx.compose.runtime.mutableStateOf<Any?>(null) }
    var deleting by remember { androidx.compose.runtime.mutableStateOf<app.masroof.data.Account?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        TopBar(stringResource(R.string.accounts_title), onBack = { nav.popBackStack() })
        Text(stringResource(R.string.accounts_body), color = C.Muted, modifier = Modifier.padding(horizontal = 20.dp))
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (accounts.isEmpty()) Text(stringResource(R.string.no_accounts), color = C.Muted)
            accounts.forEach { a ->
                app.masroof.ui.SwipeRow(
                    rowKey = a.sender, openKey = openRow,
                    left = app.masroof.ui.SwipeAction(
                        stringResource(R.string.sw_delete), androidx.compose.material.icons.Icons.Outlined.Delete, C.Warn, C.OnPrimary
                    ) { deleting = a },
                    right = null,
                    corner = 20.dp,
                    contentBackground = C.Card,
                ) {
                CardBox {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFFE3E8F7)),
                            contentAlignment = Alignment.Center
                        ) { Text(a.displayName.take(3).uppercase(), color = Color(0xFF26357A), fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(a.displayName, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text(stringResource(R.string.purchases_count, a.parsedCount), fontSize = 12.sp, color = C.Muted)
                        }
                        Switch(
                            checked = a.enabled,
                            onCheckedChange = { on -> scope.launch { repo.dao.upsertAccount(a.copy(enabled = on)) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = C.SwitchTrack, checkedThumbColor = C.SwitchThumb)
                        )
                    }
                    if (a.unreadableCount > 0) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.WarnSoft).padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.unreadable, a.unreadableCount), fontSize = 12.sp, color = Color(0xFF7A2E06), modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.teach_it), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFF7A2E06))
                                    .clickable { nav.navigate(Routes.teach(a.sender)) }.padding(horizontal = 14.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
                }
            }
            if (accounts.isNotEmpty()) Text(stringResource(R.string.acc_swipe_hint), fontSize = 12.sp, color = C.Muted, modifier = Modifier.padding(start = 4.dp))
            var adding by remember { androidx.compose.runtime.mutableStateOf(false) }
            app.masroof.ui.SecondaryButton("+ " + stringResource(R.string.add_cash_account), onClick = { adding = true })
            if (adding) {
                var name by remember { androidx.compose.runtime.mutableStateOf("") }
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { adding = false },
                    title = { Text(stringResource(R.string.add_cash_account)) },
                    text = { androidx.compose.material3.OutlinedTextField(name, { name = it.take(24) }, label = { Text(stringResource(R.string.category_name)) }, singleLine = true) },
                    confirmButton = {
                        androidx.compose.material3.TextButton(onClick = {
                            val n = name.trim()
                            if (n.isNotEmpty()) scope.launch { repo.dao.upsertAccount(app.masroof.data.Account(sender = "WALLET:" + n.uppercase(), displayName = n, kind = "WALLET")) }
                            adding = false
                        }) { Text(stringResource(R.string.add)) }
                    },
                    dismissButton = { androidx.compose.material3.TextButton(onClick = { adding = false }) { Text(stringResource(R.string.cancel)) } },
                )
            }
            CardBox {
                ToggleRow(stringResource(R.string.ignore_transfers), stringResource(R.string.ignore_transfers_sub), prefs.ignoreOwnTransfers) { v ->
                    repo.settings.update { it.copy(ignoreOwnTransfers = v) }
                }
            }
        }
    }
    deleting?.let { a ->
        var withPurchases by remember(a.sender) { androidx.compose.runtime.mutableStateOf(false) }
        var count by remember(a.sender) { androidx.compose.runtime.mutableIntStateOf(0) }
        androidx.compose.runtime.LaunchedEffect(a.sender) { count = repo.dao.countTxnsFor(a.sender) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.acc_delete_q, a.displayName)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(if (a.kind == "BANK") R.string.acc_delete_body_bank else R.string.acc_delete_body))
                    if (count > 0) Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { withPurchases = !withPurchases },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        androidx.compose.material3.Checkbox(withPurchases, { withPurchases = it })
                        Text(stringResource(R.string.acc_delete_purchases, count))
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    val w = withPurchases
                    scope.launch {
                        repo.deleteAccount(a.sender, w)
                        app.masroof.widget.MasroofWidget.refresh(ctx)
                    }
                    openRow.value = null
                    deleting = null
                }) { Text(stringResource(R.string.sw_delete), color = C.Warn) }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
