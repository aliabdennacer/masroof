package app.masroof.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment
import android.content.Intent
import androidx.appcompat.app.AppCompatDelegate
import androidx.biometric.BiometricManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.NavHostController
import app.masroof.R
import app.masroof.Routes
import app.masroof.sms.NotificationReader
import app.masroof.sms.Notifier
import app.masroof.ui.CardBox
import app.masroof.ui.NavRow
import app.masroof.ui.SectionLabel
import app.masroof.ui.SelectChip
import app.masroof.ui.ToggleRow
import app.masroof.ui.TopBar
import app.masroof.ui.isArabic
import app.masroof.ui.pressable
import app.masroof.ui.theme.Accents
import app.masroof.ui.theme.C

@Composable
fun SettingsScreen(nav: NavHostController) {
    val context = LocalContext.current
    val repo = rememberRepo()
    val prefs by repo.settings.prefs.collectAsState()
    val accounts by remember { repo.dao.accounts() }.collectAsState(initial = emptyList())
    val rules by remember { repo.dao.rules() }.collectAsState(initial = emptyList())
    val smart by remember { repo.dao.smartRules() }.collectAsState(initial = emptyList())
    val arabic = isArabic()
    var notifOn by remember { mutableStateOf(NotificationReader.isEnabled(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { notifOn = NotificationReader.isEnabled(context) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp)) {
        TopBar(stringResource(R.string.settings), onBack = { nav.popBackStack() })

        SectionLabel(stringResource(R.string.sec_sources))
        CardBox(padding = 14) {
            NavRow(stringResource(R.string.src_notifications), stringResource(if (notifOn) R.string.status_on else R.string.status_off), {
                context.startActivity(Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            })
            NavRow(stringResource(R.string.pay_title), null, { nav.navigate(Routes.PAYMENT_APPS) })
            NavRow(stringResource(R.string.tpl_title), null, { nav.navigate(Routes.TEMPLATES) })
            NavRow(stringResource(R.string.banks), "${accounts.size}", { nav.navigate(Routes.ACCOUNTS) }, showDivider = false)
        }

        SectionLabel(stringResource(R.string.sec_money))
        CardBox(padding = 14) {
            NavRow(
                stringResource(R.string.payday_budget),
                if (prefs.cycleType != 0) null else if (prefs.payday >= 29) stringResource(R.string.payday_value_last) else stringResource(R.string.payday_value, prefs.payday),
                { nav.navigate(Routes.SETUP) }
            )
            Text(stringResource(R.string.cycle), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to R.string.cycle_month, 1 to R.string.cycle_week, 2 to R.string.cycle_2weeks).forEach { (v, l) ->
                    SelectChip(stringResource(l), prefs.cycleType == v) {
                        repo.settings.update { it.copy(cycleType = v, biweeklyAnchor = if (v == 2 && it.biweeklyAnchor == 0L) java.time.LocalDate.now().toEpochDay() else it.biweeklyAnchor) }
                    }
                }
            }
            AnimatedVisibility(prefs.cycleType == 1) {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..7).forEach { d ->
                        SelectChip(java.time.DayOfWeek.of(d).getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault()), prefs.weekStart == d) {
                            repo.settings.update { it.copy(weekStart = d) }
                        }
                    }
                }
            }
            Text(stringResource(R.string.currency), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))
            var pickingCurrency by remember { androidx.compose.runtime.mutableStateOf(false) }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.Ground)
                    .clickable { pickingCurrency = true }.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(prefs.currency, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(10.dp))
                Text(app.masroof.data.Region.currencyName(prefs.currency), fontSize = 14.sp, color = C.Muted, modifier = Modifier.weight(1f))
                Text(stringResource(R.string.change), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            if (pickingCurrency) CurrencyPicker(prefs.currency, { pickingCurrency = false }) { c ->
                repo.settings.update { it.copy(currency = c) }
                pickingCurrency = false
            }
            Text(stringResource(R.string.spending_style), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0 to R.string.style_strict, 1 to R.string.style_balanced, 2 to R.string.style_track).forEach { (v, l) ->
                    SelectChip(stringResource(l), prefs.style == v) { repo.settings.update { it.copy(style = v, budgetWarnings = v != 2) } }
                }
            }
            Text(
                stringResource(listOf(R.string.style_strict_sub, R.string.style_balanced_sub, R.string.style_track_sub)[prefs.style.coerceIn(0, 2)]),
                fontSize = 12.sp, color = C.Muted, modifier = Modifier.padding(top = 6.dp, bottom = 6.dp)
            )
            NavRow(stringResource(R.string.categories_rules), "${rules.size}", { nav.navigate(Routes.CATEGORIES) })
            NavRow(stringResource(R.string.smart_rules), "${smart.size}", { nav.navigate(Routes.SMART_RULES) })
            NavRow(stringResource(R.string.review_title), null, { nav.navigate(Routes.REVIEW) }, showDivider = false)
        }

        SectionLabel(stringResource(R.string.planning))
        PlanningGrid(nav, prefs.islamicTools)
        CardBox(Modifier.padding(top = 10.dp)) {
            ToggleRow(stringResource(R.string.islamic_tools), stringResource(R.string.islamic_tools_sub), prefs.islamicTools) { on ->
                repo.settings.update { it.copy(islamicTools = on) }
            }
        }

        SectionLabel(stringResource(R.string.sec_appearance))
        CardBox(padding = 14) {
            Text(stringResource(R.string.theme), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to R.string.theme_system, 1 to R.string.theme_light, 2 to R.string.theme_dark).forEach { (mode, label) ->
                    SelectChip(stringResource(label), prefs.themeMode == mode) { repo.settings.update { it.copy(themeMode = mode) } }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.accent), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Accents.forEach { a ->
                    val selected = prefs.accent == a.id
                    val ring by animateDpAsState(if (selected) 3.dp else 0.dp, label = "ring")
                    Box(Modifier.size(40.dp).clip(CircleShape).background(a.color).border(ring, C.Ink, CircleShape)
                        .pressable { repo.settings.update { it.copy(accent = a.id) } })
                }
            }
            Spacer(Modifier.height(8.dp))
            NavRow(stringResource(R.string.customise_home), null, { nav.navigate(Routes.HOME_CARDS) })
            NavRow(stringResource(R.string.sw_title), null, { nav.navigate(Routes.SWIPE) }, showDivider = false)
        }

        SectionLabel(stringResource(R.string.sec_notifications))
        CardBox(padding = 14) {
            ToggleRow(stringResource(R.string.purchase_alerts), null, prefs.notifyPurchases) { v -> repo.settings.update { it.copy(notifyPurchases = v) } }
            ToggleRow(stringResource(R.string.budget_warnings), stringResource(R.string.budget_warnings_sub), prefs.budgetWarnings) { v -> repo.settings.update { it.copy(budgetWarnings = v) } }
            ToggleRow(stringResource(R.string.daily_summary), stringResource(R.string.daily_summary_sub), prefs.dailySummary) { v ->
                repo.settings.update { it.copy(dailySummary = v) }
                Notifier.scheduleSummary(context, v, prefs.summaryHour)
            }
            AnimatedVisibility(prefs.dailySummary) {
                Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(19, 20, 21, 22).forEach { h ->
                        SelectChip("$h:00", prefs.summaryHour == h) {
                            repo.settings.update { it.copy(summaryHour = h) }
                            Notifier.scheduleSummary(context, true, h)
                        }
                    }
                }
            }
            ToggleRow(stringResource(R.string.quiet_hours), stringResource(R.string.quiet_hours_sub), prefs.quietHours) { v -> repo.settings.update { it.copy(quietHours = v) } }
        }

        SectionLabel(stringResource(R.string.sec_privacy))
        CardBox(padding = 14) {
            val canLock = BiometricManager.from(context).canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
            ) == BiometricManager.BIOMETRIC_SUCCESS
            ToggleRow(stringResource(R.string.app_lock), stringResource(if (canLock) R.string.app_lock_sub else R.string.app_lock_unavailable), prefs.appLock && canLock) { v ->
                if (canLock) repo.settings.update { it.copy(appLock = v) }
            }
            ToggleRow(stringResource(R.string.hide_amounts), null, prefs.hideAmounts) { v -> repo.settings.update { it.copy(hideAmounts = v) } }
            NavRow(stringResource(R.string.backup_title), null, { nav.navigate(Routes.BACKUP) }, showDivider = false)
        }

        SectionLabel(stringResource(R.string.sec_app))
        CardBox(padding = 14) {
            NavRow(stringResource(R.string.language), if (arabic) stringResource(R.string.lang_ar) else stringResource(R.string.lang_en), {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(if (arabic) "en" else "ar"))
            }, showDivider = false)
        }
        Text(stringResource(R.string.about), fontSize = 12.sp, color = C.Muted, modifier = Modifier.padding(top = 16.dp, start = 4.dp))
    }
}

/** Every currency the phone knows, searchable by code or name. */
@Composable
fun CurrencyPicker(current: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var query by remember { androidx.compose.runtime.mutableStateOf("") }
    val all = remember {
        val common = listOf(app.masroof.data.Region.currency, "USD", "EUR", "GBP", "INR", "JPY", "CNY", "SAR", "AED", "QAR")
        val rest = runCatching { java.util.Currency.getAvailableCurrencies().map { it.currencyCode } }.getOrDefault(emptyList())
            .filter { it.length == 3 && !it.startsWith("X") }.sorted()
        (common + rest).distinct().map { it to app.masroof.data.Region.currencyName(it) }
    }
    val shown = all.filter { (c, n) -> query.isBlank() || c.contains(query.trim(), true) || n.contains(query.trim(), true) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.currency)) },
        text = {
            Column {
                androidx.compose.material3.OutlinedTextField(
                    query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { Text(stringResource(R.string.currency_search)) },
                )
                Spacer(Modifier.height(8.dp))
                androidx.compose.foundation.lazy.LazyColumn(Modifier.height(360.dp)) {
                    items(shown.size) { i ->
                        val (c, n) = shown[i]
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onPick(c) }
                                .padding(horizontal = 6.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(c, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.width(52.dp))
                            Text(n, fontSize = 14.sp, color = if (c == current) C.Ink else C.Muted, modifier = Modifier.weight(1f))
                            if (c == current) Text("✓", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
