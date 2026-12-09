package app.masroof.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import app.masroof.R
import app.masroof.data.Category
import app.masroof.data.Repository
import app.masroof.data.ReviewReason
import app.masroof.data.Txn
import app.masroof.data.TxnKind
import app.masroof.ui.CardBox
import app.masroof.ui.Money
import app.masroof.ui.Pill
import app.masroof.ui.PrimaryButton
import app.masroof.ui.SelectChip
import app.masroof.ui.TopBar
import app.masroof.ui.label
import app.masroof.ui.theme.C
import kotlinx.coroutines.launch

@Composable
fun ReviewScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val queue by remember { repo.dao.reviewQueue() }.collectAsState(initial = emptyList())
    val cats by remember { repo.dao.categories() }.collectAsState(initial = emptyList())

    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.review_title), onBack = { nav.popBackStack() })
        if (queue.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(stringResource(R.string.review_empty_title), fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.review_empty_body), color = C.Muted)
                Spacer(Modifier.height(20.dp))
                PrimaryButton(stringResource(R.string.back), onClick = { nav.popBackStack() })
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(queue, key = { it.id }) { t -> Column(Modifier.animateItem()) { ReviewCard(t, cats, repo) } }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewCard(t: Txn, cats: List<Category>, repo: Repository) {
    val scope = rememberCoroutineScope()
    val amount = Money.format(t.amountMinor, t.currency)
    CardBox {
        Pill(
            dayLabel(Repository.dayOf(t.time)) + " · " + timeText(t.time), C.LimeSoft, C.LimeInk
        )
        Spacer(Modifier.height(10.dp))
        val question = when (t.reviewReason) {
            ReviewReason.MAYBE_TRANSFER -> stringResource(R.string.q_transfer, amount, t.merchant)
            ReviewReason.MAYBE_DUPLICATE -> stringResource(R.string.q_duplicate, amount, t.merchant)
            ReviewReason.FOREIGN_CURRENCY -> stringResource(R.string.q_foreign, t.currency)
            else -> stringResource(R.string.q_unknown, t.merchant)
        }
        Text(question, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        t.rawText?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, fontSize = 12.sp, color = C.Muted, fontFamily = FontFamily.Monospace, maxLines = 3)
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (t.reviewReason) {
                ReviewReason.MAYBE_TRANSFER -> {
                    SelectChip(stringResource(R.string.ans_sent_home), false) { scope.launch { repo.setKind(t, TxnKind.SENT_HOME) } }
                    SelectChip(stringResource(R.string.ans_purchase), false) {
                        scope.launch {
                            val cat = repo.categoryFor(t.merchant)
                            repo.dao.updateTxn(
                                t.copy(kind = TxnKind.EXPENSE, categoryId = cat, needsReview = cat == null,
                                    reviewReason = if (cat == null) ReviewReason.UNKNOWN_CATEGORY else null)
                            )
                        }
                    }
                    SelectChip(stringResource(R.string.ans_own), false) { scope.launch { repo.setKind(t, TxnKind.TRANSFER) } }
                }
                ReviewReason.MAYBE_DUPLICATE -> {
                    SelectChip(stringResource(R.string.keep_both), false) { scope.launch { repo.resolve(t) } }
                    SelectChip(stringResource(R.string.count_once), false) { scope.launch { repo.setKind(t, TxnKind.IGNORED) } }
                }
                ReviewReason.FOREIGN_CURRENCY -> {
                    var qar by remember { mutableStateOf("") }
                    Column(Modifier.fillMaxWidth()) {
                        MoneyField(stringResource(R.string.qar_amount), qar) { qar = it }
                        Spacer(Modifier.height(8.dp))
                        PrimaryButton(stringResource(R.string.save), enabled = (Money.parse(qar) ?: 0) > 0, onClick = {
                            scope.launch { repo.convertToQar(t, Money.parse(qar) ?: 0) }
                        })
                    }
                }
                else -> cats.forEach { c ->
                    SelectChip(c.label(), false) { scope.launch { repo.setCategory(t, c.id, remember = true) } }
                }
            }
        }
    }
}
