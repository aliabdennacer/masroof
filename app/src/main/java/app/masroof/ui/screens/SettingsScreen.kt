package app.masroof.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import app.masroof.ui.SelectChip
import app.masroof.ui.pressable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.navigation.NavHostController
import app.masroof.R
import app.masroof.Routes
import app.masroof.sms.SmsImporter
import app.masroof.ui.CardBox
import app.masroof.ui.NavRow
import app.masroof.ui.SectionLabel
import app.masroof.ui.ToggleRow
import app.masroof.ui.TopBar
import app.masroof.ui.isArabic
import app.masroof.ui.theme.C
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(nav: NavHostController) {
    val context = LocalContext.current
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val prefs by repo.settings.prefs.collectAsState()
    val accounts by remember { repo.dao.accounts() }.collectAsState(initial = emptyList())
    val rules by remember { repo.dao.rules() }.collectAsState(initial = emptyList())
    val arabic = isArabic()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 96.dp)) {
        TopBar(stringResource(R.string.settings), onBack = null)

        var smsOn by remember { mutableStateOf(false) }
        var notifOn by remember { mutableStateOf(false) }
        androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
            smsOn = ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
            notifOn = app.masroof.sms.NotificationReader.isEnabled(context)
        }
        SectionLabel(stringResource(R.string.sec_sources))
        CardBox(padding = 14) {
            NavRow(stringResource(R.string.src_notifications), stringResource(if (notifOn) R.string.status_on else R.string.status_off), {
                context.startActivity(
                    android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }, showDivider = false)
        }

        SectionLabel(stringResource(R.string.sec_money))
        CardBox(padding = 14) {
            NavRow(stringResource(R.string.banks), "${accounts.size}", { nav.navigate(Routes.ACCOUNTS) })
            NavRow(
                stringResource(R.string.payday_budget),
                if (prefs.payday >= 29) stringResource(R.string.payday_value_last) else stringResource(R.string.payday_value, prefs.payday),
                { nav.navigate(Routes.SETUP) }
            )
            NavRow(stringResource(R.string.categories_rules), "${rules.size}", { nav.navigate(Routes.CATEGORIES) })
            NavRow(stringResource(R.string.review_title), null, { nav.navigate(Routes.REVIEW) }, showDivider = false)
        }

        SectionLabel(stringResource(R.string.sec_appearance))
        CardBox(padding = 14) {
            Text(stringResource(R.string.theme), fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
            androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to R.string.theme_system, 1 to R.string.theme_light, 2 to R.string.theme_dark).forEach { (mode, label) ->
                    SelectChip(stringResource(label), prefs.themeMode == mode) { repo.settings.update { it.copy(themeMode = mode) } }
                }
            }
            androidx.compose.foundation.layout.Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.accent), fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
            androidx.compose.foundation.layout.Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                app.masroof.ui.theme.Accents.forEach { a ->
                    val selected = prefs.accent == a.id
                    val ring by androidx.compose.animation.core.animateDpAsState(if (selected) 3.dp else 0.dp, label = "ring")
                    androidx.compose.foundation.layout.Box(
                        Modifier.size(40.dp).clip(CircleShape).background(a.color)
                            .border(ring, C.Ink, CircleShape)
                            .pressable { repo.settings.update { it.copy(accent = a.id) } }
                    )
                }
            }
        }

        SectionLabel(stringResource(R.string.sec_notifications))
        CardBox(padding = 14) {
            ToggleRow(stringResource(R.string.purchase_alerts), null, prefs.notifyPurchases) { v -> repo.settings.update { it.copy(notifyPurchases = v) } }
            ToggleRow(stringResource(R.string.budget_warnings), stringResource(R.string.budget_warnings_sub), prefs.budgetWarnings) { v ->
                repo.settings.update { it.copy(budgetWarnings = v) }
            }
            ToggleRow(stringResource(R.string.daily_summary), stringResource(R.string.daily_summary_sub), prefs.dailySummary) { v ->
                repo.settings.update { it.copy(dailySummary = v) }
                app.masroof.sms.Notifier.scheduleSummary(context, v, prefs.summaryHour)
            }
            androidx.compose.animation.AnimatedVisibility(prefs.dailySummary) {
                Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(19, 20, 21, 22).forEach { h ->
                        SelectChip("$h:00", prefs.summaryHour == h) {
                            repo.settings.update { it.copy(summaryHour = h) }
                            app.masroof.sms.Notifier.scheduleSummary(context, true, h)
                        }
                    }
                }
            }
            ToggleRow(stringResource(R.string.quiet_hours), stringResource(R.string.quiet_hours_sub), prefs.quietHours) { v ->
                repo.settings.update { it.copy(quietHours = v) }
            }
            ToggleRow(stringResource(R.string.hide_amounts), null, prefs.hideAmounts) { v -> repo.settings.update { it.copy(hideAmounts = v) } }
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
