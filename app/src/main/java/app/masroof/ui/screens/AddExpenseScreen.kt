package app.masroof.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.navigation.NavHostController
import app.masroof.R
import app.masroof.data.Account
import app.masroof.sms.ReceiptScanner
import app.masroof.ui.CardBox
import app.masroof.ui.Money
import app.masroof.ui.PrimaryButton
import app.masroof.ui.SelectChip
import app.masroof.ui.TopBar
import app.masroof.ui.label
import app.masroof.ui.pressable
import app.masroof.ui.theme.C
import app.masroof.ui.theme.Fonts
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun AddExpenseScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cats by remember { repo.dao.categories() }.collectAsState(initial = emptyList())
    val accounts by remember { repo.dao.accounts() }.collectAsState(initial = emptyList())
    val prefs by repo.settings.prefs.collectAsState()
    var scanMode by remember { mutableStateOf(false) }
    var amount by remember { mutableStateOf("0") }
    var cat by remember { mutableStateOf<Long?>(null) }
    var where by remember { mutableStateOf("") }
    var account by remember { mutableStateOf<String?>("CASH") }
    var tag by remember { mutableStateOf("") }
    var scanning by remember { mutableStateOf(false) }
    var scanNote by remember { mutableStateOf<String?>(null) }
    var photo by remember { mutableStateOf<Uri?>(null) }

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

    val failText = stringResource(R.string.scan_failed)
    val readText = stringResource(R.string.scan_read)
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = photo
        if (ok && uri != null) {
            scanning = true
            scope.launch {
                val r = runCatching { ReceiptScanner.read(context, uri) }.getOrNull()
                scanning = false
                if (r?.totalMinor != null) {
                    amount = Money.plain(r.totalMinor)
                    r.merchant?.let { where = it }
                    if (cat == null && r.merchant != null) cat = repo.categoryFor(r.merchant)
                    scanNote = readText
                    scanMode = false
                } else scanNote = failText
            }
        }
    }
    fun startCamera() {
        val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val file = File(dir, "receipt.jpg")
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        photo = uri
        takePicture.launch(uri)
    }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) startCamera() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        TopBar(stringResource(R.string.new_expense), onBack = { nav.popBackStack() })
        Row(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(44.dp).clip(RoundedCornerShape(16.dp)).background(C.Divider).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(false to R.string.type_it, true to R.string.scan_receipt).forEach { (mode, label) ->
                Box(
                    Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(12.dp)).background(if (scanMode == mode) C.Card else androidx.compose.ui.graphics.Color.Transparent)
                        .pressable { scanMode = mode }, contentAlignment = Alignment.Center
                ) { Text(stringResource(label), fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
            }
        }

        if (scanMode) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(24.dp)).background(C.Strong),
                    contentAlignment = Alignment.Center
                ) {
                    if (scanning) CircularProgressIndicator(color = C.Lime)
                    else Text(stringResource(R.string.scan_hint), color = C.OnInkMuted, fontSize = 14.sp)
                }
                CardBox { Text(stringResource(R.string.scan_privacy), fontSize = 13.sp, color = C.Muted) }
                scanNote?.let { Text(it, color = C.Warn, fontSize = 13.sp) }
                PrimaryButton(stringResource(R.string.take_photo), enabled = !scanning, onClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) startCamera()
                    else cameraPermission.launch(Manifest.permission.CAMERA)
                })
            }
        } else {
            Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(scanNote ?: stringResource(R.string.paid_cash), fontSize = 13.sp, color = C.Muted)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(prefs.currency, fontSize = 20.sp, color = C.Muted, modifier = Modifier.padding(bottom = 10.dp))
                    Spacer(Modifier.width(8.dp))
                    AnimatedContent(
                        targetState = amount,
                        transitionSpec = { (slideInVertically { it / 3 } + fadeIn()) togetherWith (slideOutVertically { -it / 3 } + fadeOut()) },
                        label = "amount",
                    ) { value -> Text(value, fontSize = 52.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display) }
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                cats.filter { !it.hidden || it.id == cat }.forEach { c -> SelectChip(c.label(), cat == c.id) { cat = c.id } }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectChip(stringResource(R.string.cash), account == "CASH") { account = "CASH" }
                accounts.filter { it.sender != "CASH" }.forEach { a: Account -> SelectChip(a.displayName, account == a.sender) { account = a.sender } }
            }
            Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(where, { where = it.take(40) }, placeholder = { Text(stringResource(R.string.merchant_hint)) },
                    singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1.4f))
                OutlinedTextField(tag, { tag = it.take(24).replace(" ", "-").replace(",", "").removePrefix("#") }, placeholder = { Text("#" + stringResource(R.string.tag)) },
                    singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1f))
            }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf(".", "0", "del")).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { k ->
                                Box(
                                    Modifier.weight(1f).height(54.dp).clip(RoundedCornerShape(16.dp)).background(C.Card).pressable { press(k) },
                                    contentAlignment = Alignment.Center
                                ) { Text(if (k == "del") "⌫" else k, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display) }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            val minor = Money.parse(amount) ?: 0
            PrimaryButton(
                stringResource(R.string.save_expense), enabled = minor > 0,
                modifier = Modifier.padding(horizontal = 16.dp),
                onClick = {
                    scope.launch {
                        if (account == "CASH" && repo.dao.account("CASH") == null) {
                            repo.dao.upsertAccount(Account(sender = "CASH", displayName = context.getString(R.string.cash), kind = "CASH"))
                        }
                        repo.addManual(minor, where, cat ?: repo.categoryFor(where), account = account, tags = tag)
                        nav.popBackStack()
                    }
                }
            )
        }
    }
}
