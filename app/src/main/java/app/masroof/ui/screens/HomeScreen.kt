package app.masroof.ui.screens

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import androidx.navigation.NavHostController
import app.masroof.R
import app.masroof.Routes
import app.masroof.ui.CardBox
import app.masroof.ui.InkCard
import app.masroof.ui.AnimatedAmount
import app.masroof.ui.appear
import app.masroof.ui.Money
import app.masroof.ui.Pill
import app.masroof.ui.ProgressBar
import app.masroof.ui.SelectChip
import app.masroof.ui.TxnRow
import app.masroof.ui.isArabic
import app.masroof.ui.theme.C
import java.time.LocalDate

@Composable
fun HomeScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val prefs by repo.settings.prefs.collectAsState()
    val cycle = remember(prefs.payday) { repo.cycle() }
    val txns by remember(cycle) { repo.txnsInCycle(cycle) }.collectAsState(initial = emptyList())
    val recentAll by remember { repo.dao.allTxns() }.collectAsState(initial = emptyList())
    val cats by remember { repo.dao.categories() }.collectAsState(initial = emptyList())
    val accounts by remember { repo.dao.accounts() }.collectAsState(initial = emptyList())
    val review by remember { repo.dao.reviewQueue() }.collectAsState(initial = emptyList())
    var bank by remember { mutableStateOf<String?>(null) }
    val arabic = isArabic()

    val spent = repo.spent(txns)
    val left = prefs.budgetMinor - spent
    val daysLeft = cycle.daysLeft()
    val safe = if (prefs.budgetMinor > 0) maxOf(0L, left / daysLeft) else null
    val over = prefs.budgetMinor > 0 && left < 0

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 96.dp)) {
        // Header
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(dayLabel(LocalDate.now()), fontSize = 13.sp, color = C.Muted)
                Text(stringResource(R.string.greeting), fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
            }
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(C.Card).border(1.dp, C.Line, CircleShape)
                    .clickable {
                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(if (arabic) "en" else "ar"))
                    },
                contentAlignment = Alignment.Center
            ) { Text(if (arabic) "EN" else "ع", fontWeight = FontWeight.SemiBold) }
        }

        // Account filter
        if (accounts.size > 1) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SelectChip(stringResource(R.string.all_accounts), bank == null) { bank = null }
                accounts.filter { it.enabled && it.parsedCount > 0 }.forEach { a ->
                    SelectChip(a.displayName, bank == a.sender) { bank = a.sender }
                }
            }
        }

        // Safe to spend
        InkCard(Modifier.padding(horizontal = 16.dp).padding(top = 14.dp).appear(0)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.safe_today), color = C.OnInkMuted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                if (prefs.budgetMinor > 0) {
                    if (over) Pill(stringResource(R.string.over_budget), C.WarnBright, C.OnAccent)
                    else Pill(stringResource(R.string.on_track), C.Lime, C.OnAccent)
                }
            }
            if (safe != null) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("QAR", color = C.OnInkMuted, fontSize = 18.sp, modifier = Modifier.padding(bottom = 8.dp))
                    Spacer(Modifier.width(8.dp))
                    AnimatedAmount(safe, color = if (over) C.WarnBright else C.Lime, fontSize = 56.sp)
                }
                ProgressBar(
                    fraction = if (prefs.budgetMinor > 0) (left.toFloat() / prefs.budgetMinor) else 0f,
                    color = if (over) C.WarnBright else C.Lime, track = C.Track
                )
                Row {
                    Text(
                        if (over) stringResource(R.string.over_by, Money.format(-left))
                        else stringResource(R.string.left_of, Money.format(left), Money.plain(prefs.budgetMinor, true)),
                        color = C.OnInkMuted, fontSize = 13.sp, modifier = Modifier.weight(1f)
                    )
                    Text(stringResource(R.string.days_to_payday, daysLeft.toInt()), color = C.OnInkMuted, fontSize = 13.sp)
                }
            } else {
                Text("— —", color = Color(0xFF3A403C), fontSize = 56.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.set_budget_prompt), color = Color(0xFFD6DAD5), fontSize = 14.sp,
                    modifier = Modifier.clickable { nav.navigate(Routes.SETUP) }
                )
            }
        }

        // Review queue
        androidx.compose.animation.AnimatedVisibility(
            visible = review.isNotEmpty(),
            enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut(),
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp).padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(C.Card).border(1.dp, C.Line, RoundedCornerShape(18.dp)).clickable { nav.navigate(Routes.REVIEW) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(C.LimeSoft), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = C.LimeInk, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.review_banner, review.size), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.review_banner_sub), fontSize = 12.sp, color = C.Muted)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = C.Muted)
            }
        }

        // Recent
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.recent), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.see_all), fontSize = 14.sp, color = C.Muted, modifier = Modifier.clickable { nav.navigate(Routes.TRANSACTIONS) }.padding(8.dp))
        }
        val recent = recentAll.filter { bank == null || it.sender == bank }.take(6)
        if (recent.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.no_purchases), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.no_purchases_body), color = C.Muted, fontSize = 13.sp)
            }
        } else {
            CardBox(Modifier.padding(horizontal = 16.dp).appear(1), padding = 14) {
                recent.forEachIndexed { i, t ->
                    val cat = cats.firstOrNull { it.id == t.categoryId }
                    androidx.compose.runtime.key(t.id) { Box(Modifier.appear(i + 2)) { TxnRow(
                        cat.colorOr(), t.merchant, metaLine(t, cats), amountText(t), amountColor(t),
                        onClick = { nav.navigate(Routes.txn(t.id)) }, showDivider = i < recent.size - 1
                    ) } }
                }
            }
        }
    }
}
