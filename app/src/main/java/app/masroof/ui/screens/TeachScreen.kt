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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import app.masroof.R
import app.masroof.data.Repository
import app.masroof.data.TxnKind
import app.masroof.data.UnreadSms
import app.masroof.sms.Field
import app.masroof.sms.TemplateBuilder
import app.masroof.ui.CardBox
import app.masroof.ui.PrimaryButton
import app.masroof.ui.SecondaryButton
import app.masroof.ui.SelectChip
import app.masroof.ui.TopBar
import app.masroof.ui.theme.C
import kotlinx.coroutines.launch

/**
 * Lets the user teach the app a new bank format by tapping words in one real message:
 * which word is the amount, which words are the shop, which is the card.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeachScreen(nav: NavHostController, sender: String) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    var samples by remember { mutableStateOf<List<UnreadSms>>(emptyList()) }
    var index by remember { mutableIntStateOf(0) }
    var mode by remember { mutableStateOf(Field.AMOUNT) }
    var kind by remember { mutableStateOf(TxnKind.EXPENSE) }
    val marks = remember { mutableStateMapOf<Int, Field>() }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(sender) { samples = repo.dao.unreadFor(sender) }
    val sample = samples.getOrNull(index)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        TopBar(null, onBack = { nav.popBackStack() })
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text(stringResource(R.string.teach_title, Repository.prettySender(sender)), fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.teach_body), color = C.Muted)
            Spacer(Modifier.height(16.dp))

            if (sample == null) {
                Text(stringResource(R.string.no_unread), color = C.Muted)
                return@Column
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectChip(stringResource(R.string.mark_amount), mode == Field.AMOUNT) { mode = Field.AMOUNT }
                SelectChip(stringResource(R.string.mark_merchant), mode == Field.MERCHANT) { mode = Field.MERCHANT }
                SelectChip(stringResource(R.string.mark_card), mode == Field.CARD) { mode = Field.CARD }
            }
            Spacer(Modifier.height(12.dp))
            CardBox {
                val words = remember(sample.id) { TemplateBuilder.tokens(sample.body) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    words.forEachIndexed { i, w ->
                        val f = marks[i]
                        val (bg, fg) = when (f) {
                            Field.AMOUNT -> C.LimeSoft to C.LimeInk
                            Field.MERCHANT -> Color(0xFFFFE9D6) to Color(0xFF7A2E06)
                            Field.CARD -> Color(0xFFE3E8F7) to Color(0xFF26357A)
                            null -> C.Ground to C.Ink
                        }
                        val abg by androidx.compose.animation.animateColorAsState(bg, label = "word")
                        Box(
                            Modifier.clip(RoundedCornerShape(8.dp)).background(abg)
                                .border(1.dp, if (f != null) fg else C.Line, RoundedCornerShape(8.dp))
                                .clickable {
                                    if (marks[i] == mode) marks.remove(i)
                                    else {
                                        if (mode != Field.MERCHANT) marks.keys.filter { marks[it] == mode }.forEach { marks.remove(it) }
                                        marks[i] = mode
                                    }
                                    message = null
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) { Text(w, color = fg, fontSize = 14.sp) }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.message_type), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectChip(stringResource(R.string.type_purchase), kind == TxnKind.EXPENSE) { kind = TxnKind.EXPENSE }
                SelectChip(stringResource(R.string.type_refund), kind == TxnKind.REFUND) { kind = TxnKind.REFUND }
                SelectChip(stringResource(R.string.type_income), kind == TxnKind.INCOME) { kind = TxnKind.INCOME }
            }
            message?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = C.Ink, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(20.dp))
            val failedText = stringResource(R.string.template_failed)
            val ctx = androidx.compose.ui.platform.LocalContext.current
            PrimaryButton(stringResource(R.string.save_template), onClick = {
                val t = TemplateBuilder.build(sender, sample.body, marks.toMap(), kind)
                if (t == null) {
                    message = failedText
                } else {
                    scope.launch {
                        repo.dao.insertTemplate(t)
                        // Re-read every message we couldn't read before.
                        var added = 0
                        repo.dao.unreadFor(sender).forEach { u ->
                            val r = repo.ingestSms(u.sender, u.body, u.time)
                            if (r.txn != null) {
                                added++
                                repo.dao.deleteUnread(u.id)
                            }
                        }
                        val a = repo.dao.account(sender)
                        if (a != null) repo.dao.upsertAccount(a.copy(unreadableCount = repo.dao.unreadFor(sender).size))
                        message = ctx.getString(R.string.template_saved, added)
                        samples = repo.dao.unreadFor(sender)
                        index = 0
                        marks.clear()
                    }
                }
            })
            if (samples.size > 1) {
                SecondaryButton(stringResource(R.string.other_message), onClick = {
                    index = (index + 1) % samples.size
                    marks.clear()
                    message = null
                })
            }
        }
    }
}
