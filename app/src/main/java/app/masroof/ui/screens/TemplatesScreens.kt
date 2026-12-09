package app.masroof.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import app.masroof.R
import app.masroof.Routes
import app.masroof.data.BankTemplate
import app.masroof.data.Repository
import app.masroof.data.TxnKind
import app.masroof.data.UnreadSms
import app.masroof.sms.Field
import app.masroof.sms.NotificationReader
import app.masroof.sms.SmsParser
import app.masroof.sms.TemplateBuilder
import app.masroof.ui.CardBox
import app.masroof.ui.Money
import app.masroof.ui.Pill
import app.masroof.ui.PrimaryButton
import app.masroof.ui.SecondaryButton
import app.masroof.ui.SectionLabel
import app.masroof.ui.SelectChip
import app.masroof.ui.ToggleRow
import app.masroof.ui.TopBar
import app.masroof.ui.theme.C
import kotlinx.coroutines.launch

/** Templates that apply to every app use this sender. */
const val ANY_SENDER = "*"

/** Settings › Tracked messages: the user's saved message samples. */
@Composable
fun TemplatesScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val prefs by repo.settings.prefs.collectAsState()
    val templates by remember { repo.dao.templates() }.collectAsState(initial = emptyList())
    var deleting by remember { mutableStateOf<BankTemplate?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp)) {
        TopBar(stringResource(R.string.tpl_title), onBack = { nav.popBackStack() })
        Text(stringResource(R.string.tpl_body), fontSize = 14.sp, color = C.Muted, modifier = Modifier.padding(bottom = 14.dp))
        PrimaryButton(stringResource(R.string.tpl_add), { nav.navigate(Routes.TEMPLATE_ADD) }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(14.dp))
        CardBox {
            ToggleRow(
                stringResource(R.string.tpl_only), stringResource(R.string.tpl_only_sub), prefs.onlyTemplates
            ) { on -> repo.settings.update { it.copy(onlyTemplates = on) } }
        }
        if (prefs.onlyTemplates && templates.isEmpty()) {
            Text(stringResource(R.string.tpl_only_warn), fontSize = 13.sp, color = C.Warn, modifier = Modifier.padding(top = 8.dp, start = 4.dp))
        }

        SectionLabel(stringResource(R.string.tpl_saved, templates.size))
        if (templates.isEmpty()) {
            CardBox { Text(stringResource(R.string.tpl_empty), fontSize = 14.sp, color = C.Muted) }
        }
        templates.forEach { t ->
            CardBox(Modifier.padding(bottom = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Pill(tplKindLabel(t.kind), C.LimeSoft, C.LimeInk)
                        Pill(if (t.sender == ANY_SENDER) stringResource(R.string.tpl_any_app) else Repository.prettySender(t.sender), C.Ground, C.Muted)
                    }
                    IconButton(onClick = { deleting = t }) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.w_remove), tint = C.Muted)
                    }
                }
                Text(t.sample, fontSize = 13.sp, color = C.Ink, maxLines = 4, overflow = TextOverflow.Ellipsis)
                val reads = remember(t.id) { SmsParser.fromTemplate(SmsParser.normalize(t.sample), t) }
                if (reads != null) {
                    Text(
                        listOfNotNull(Money.format(reads.amountMinor), reads.merchant).joinToString(" · "),
                        fontSize = 12.sp, color = C.Muted, modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }
    }

    deleting?.let { t ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.tpl_delete_q)) },
            text = { Text(stringResource(R.string.tpl_delete_body)) },
            confirmButton = { TextButton(onClick = { scope.launch { repo.dao.deleteTemplate(t.id) }; deleting = null }) { Text(stringResource(R.string.w_remove)) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun tplKindLabel(k: TxnKind): String = stringResource(
    when (k) {
        TxnKind.INCOME -> R.string.type_income
        TxnKind.REFUND -> R.string.type_refund
        else -> R.string.type_purchase
    }
)

/** Paste or pick a message, tap its amount and shop, save. Works for any app. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TemplateAddScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val prefs by repo.settings.prefs.collectAsState()
    var text by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(Field.AMOUNT) }
    var kind by remember { mutableStateOf(TxnKind.EXPENSE) }
    val marks = remember { mutableStateMapOf<Int, Field>() }
    var error by remember { mutableStateOf<String?>(null) }
    var recent by remember { mutableStateOf<List<String>>(emptyList()) }
    var askStrict by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val fromUnread = repo.dao.recentUnread().map(UnreadSms::body)
        val fromLog = NotificationReader.recent(context).filter { it.text.isNotBlank() && it.outcome != "test_ok" }.map { it.text }
        recent = (fromUnread + fromLog).map { it.trim() }.filter { it.length > 12 }.distinct().take(12)
    }

    val sample = SmsParser.normalize(text.trim())
    val words = remember(sample) { TemplateBuilder.tokens(sample) }
    val preview = remember(sample, marks.toMap(), kind) {
        if (words.isEmpty()) null else TemplateBuilder.build(ANY_SENDER, sample, marks.toMap(), kind)
            ?.let { SmsParser.fromTemplate(sample, it) }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp)) {
        TopBar(stringResource(R.string.tpl_add), onBack = { nav.popBackStack() })

        Text(stringResource(R.string.tpl_step1), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it; marks.clear(); error = null },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            placeholder = { Text(stringResource(R.string.tpl_paste_hint)) },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = C.Ink, unfocusedBorderColor = C.Line, focusedContainerColor = C.Card, unfocusedContainerColor = C.Card),
        )
        if (text.isBlank() && recent.isNotEmpty()) {
            SectionLabel(stringResource(R.string.tpl_pick_recent))
            CardBox {
                recent.forEachIndexed { i, r ->
                    Text(
                        r, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { text = r; marks.clear() }
                            .padding(vertical = 10.dp, horizontal = 4.dp)
                    )
                    if (i < recent.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
                }
            }
        }

        if (words.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.tpl_step2), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectChip(stringResource(R.string.mark_amount), mode == Field.AMOUNT) { mode = Field.AMOUNT }
                SelectChip(stringResource(R.string.mark_merchant), mode == Field.MERCHANT) { mode = Field.MERCHANT }
                SelectChip(stringResource(R.string.mark_card), mode == Field.CARD) { mode = Field.CARD }
            }
            Spacer(Modifier.height(10.dp))
            CardBox {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    words.forEachIndexed { i, w ->
                        val f = marks[i]
                        val (bg, fg) = when (f) {
                            Field.AMOUNT -> C.LimeSoft to C.LimeInk
                            Field.MERCHANT -> Color(0xFFFFE9D6) to Color(0xFF7A2E06)
                            Field.CARD -> Color(0xFFE3E8F7) to Color(0xFF26357A)
                            null -> C.Ground to C.Ink
                        }
                        Box(
                            Modifier.clip(RoundedCornerShape(8.dp)).background(bg)
                                .border(1.dp, if (f != null) fg else C.Line, RoundedCornerShape(8.dp))
                                .clickable {
                                    if (marks[i] == mode) marks.remove(i) else {
                                        if (mode != Field.MERCHANT) marks.keys.filter { marks[it] == mode }.forEach { marks.remove(it) }
                                        marks[i] = mode
                                    }
                                    error = null
                                }
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                        ) { Text(w, color = fg, fontSize = 14.sp) }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.tpl_step3), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectChip(stringResource(R.string.type_purchase), kind == TxnKind.EXPENSE) { kind = TxnKind.EXPENSE }
                SelectChip(stringResource(R.string.type_refund), kind == TxnKind.REFUND) { kind = TxnKind.REFUND }
                SelectChip(stringResource(R.string.type_income), kind == TxnKind.INCOME) { kind = TxnKind.INCOME }
            }

            Spacer(Modifier.height(16.dp))
            CardBox {
                Text(stringResource(R.string.tpl_reads), fontSize = 12.sp, color = C.Muted)
                if (preview != null) {
                    Text(Money.format(preview.amountMinor), fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                    Text(preview.merchant ?: stringResource(R.string.tpl_no_shop), fontSize = 14.sp, color = C.Muted)
                } else {
                    Text(stringResource(R.string.tpl_tap_amount), fontSize = 14.sp, color = C.Muted)
                }
            }
            error?.let { Text(it, color = C.Warn, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }

            Spacer(Modifier.height(18.dp))
            val failed = stringResource(R.string.template_failed)
            PrimaryButton(stringResource(R.string.save_template), {
                val t = TemplateBuilder.build(ANY_SENDER, sample, marks.toMap(), kind)
                if (t == null) { error = failed; return@PrimaryButton }
                scope.launch {
                    val first = repo.dao.templatesNow().none { it.sender == ANY_SENDER }
                    repo.dao.insertTemplate(t)
                    // Messages that couldn't be read before may match now.
                    repo.dao.recentUnread().forEach { u ->
                        if (SmsParser.fromTemplate(SmsParser.normalize(u.body), t) != null) {
                            val r = repo.ingestSms(u.sender, u.body, u.time)
                            if (r.txn != null) repo.dao.deleteUnread(u.id)
                        }
                    }
                    if (first && !prefs.onlyTemplates) askStrict = true else nav.popBackStack()
                }
            }, Modifier.fillMaxWidth(), enabled = preview != null)
        }
    }

    if (askStrict) {
        AlertDialog(
            onDismissRequest = { askStrict = false; nav.popBackStack() },
            title = { Text(stringResource(R.string.tpl_strict_q)) },
            text = { Text(stringResource(R.string.tpl_strict_body)) },
            confirmButton = {
                TextButton(onClick = {
                    repo.settings.update { it.copy(onlyTemplates = true) }
                    askStrict = false; nav.popBackStack()
                }) { Text(stringResource(R.string.tpl_strict_yes)) }
            },
            dismissButton = { TextButton(onClick = { askStrict = false; nav.popBackStack() }) { Text(stringResource(R.string.tpl_strict_no)) } },
        )
    }
}
