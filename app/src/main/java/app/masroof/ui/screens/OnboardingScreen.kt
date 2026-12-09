package app.masroof.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import app.masroof.R
import app.masroof.sms.ImportSummary
import app.masroof.sms.SmsImporter
import app.masroof.ui.CardBox
import app.masroof.ui.InkCard
import app.masroof.ui.PrimaryButton
import app.masroof.ui.SecondaryButton
import app.masroof.ui.isArabic
import app.masroof.ui.theme.C
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Step { WELCOME, SMS, DENIED, NOTIF, SCANNING, FOUND, BUDGET }

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(Step.WELCOME) }
    var summary by remember { mutableStateOf<ImportSummary?>(null) }

    fun hasSms() = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED

    fun startImport() {
        step = Step.SCANNING
        scope.launch {
            repo.seedIfEmpty()
            summary = withContext(Dispatchers.IO) { runCatching { SmsImporter.importRecent(context, repo) }.getOrNull() }
            step = Step.FOUND
        }
    }

    val smsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (hasSms()) startImport() else step = Step.DENIED
    }

    val bg by androidx.compose.animation.animateColorAsState(if (step == Step.WELCOME) C.Strong else C.Ground, label = "bg")
    Box(Modifier.fillMaxSize().background(bg)) {
        androidx.compose.animation.AnimatedContent(
            targetState = step,
            transitionSpec = {
                (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(app.masroof.ui.Motion.MEDIUM)) +
                    androidx.compose.animation.slideInHorizontally { it / 6 }) togetherWith
                    androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(app.masroof.ui.Motion.SHORT))
            },
            label = "step",
        ) { current ->
        when (current) {
            Step.WELCOME -> Welcome(onNext = { step = Step.NOTIF })
            Step.SMS -> SmsStep(
                onAllow = {
                    if (hasSms()) startImport()
                    else smsLauncher.launch(arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS))
                },
                onSkip = { step = Step.BUDGET },
                onNotifications = { step = Step.NOTIF }
            )
            Step.NOTIF -> NotificationStep(onDone = { step = Step.BUDGET }, onSkip = { step = Step.BUDGET })
            Step.DENIED -> DeniedStep(
                onOpenSettings = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                },
                onRetry = { if (hasSms()) startImport() else smsLauncher.launch(arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS)) },
                onSkip = { step = Step.BUDGET },
                onNotifications = { step = Step.NOTIF }
            )
            Step.SCANNING -> Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(color = C.Ink)
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.scanning), color = C.Muted)
            }
            Step.FOUND -> FoundStep(summary, onNext = { step = Step.BUDGET })
            Step.BUDGET -> SetupBudgetScreen(onDone = onDone, showBack = false, onBack = {})
        }
        }
    }
}

@Composable
private fun Welcome(onNext: () -> Unit) {
    val arabic = isArabic()
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 40.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(C.Lime), contentAlignment = Alignment.Center) {
                Text("م", color = C.OnAccent, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.app_name), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(48.dp))
        Text(stringResource(R.string.welcome_title), color = Color.White, fontSize = 40.sp, lineHeight = 44.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.welcome_body), color = C.OnInkMuted, fontSize = 16.sp, lineHeight = 24.sp)
        Spacer(Modifier.weight(1f))
        Text(stringResource(R.string.choose_language), color = C.OnInkMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LangCard(stringResource(R.string.lang_ar), selected = arabic, modifier = Modifier.weight(1f)) {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ar"))
            }
            LangCard(stringResource(R.string.lang_en), selected = !arabic, modifier = Modifier.weight(1f)) {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en"))
            }
        }
        Spacer(Modifier.height(16.dp))
        Box(
            Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(18.dp)).background(C.Lime).clickable(onClick = onNext),
            contentAlignment = Alignment.Center
        ) { Text(stringResource(R.string.get_started), color = C.OnAccent, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
    }
}

@Composable
private fun LangCard(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier.height(80.dp).clip(shape).background(if (selected) Color(0xFF1E2420) else Color(0xFF161A18))
            .border(2.dp, if (selected) C.Lime else Color(0xFF2A2F2C), shape).clickable(onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(Modifier.size(18.dp).clip(CircleShape).border(2.dp, if (selected) C.Lime else C.Muted, CircleShape), contentAlignment = Alignment.Center) {
            if (selected) Box(Modifier.size(9.dp).clip(CircleShape).background(C.Lime))
        }
        Text(text, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SmsStep(onAllow: () -> Unit, onSkip: () -> Unit, onNotifications: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        InkCard {
            Text(stringResource(R.string.onb_sample, app.masroof.ui.Money.defaultCurrency), color = Color(0xFFD6DAD5), fontSize = 13.sp)
            Text("↓", color = C.Lime, fontWeight = FontWeight.Bold)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.Card).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Starbucks", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("−48.50", fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.sms_title), style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.sms_body), color = C.Muted)
        Spacer(Modifier.height(16.dp))
        listOf(R.string.sms_point1, R.string.sms_point2, R.string.sms_point3).forEach {
            Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(C.LimeSoft), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = C.LimeInk, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(stringResource(it), fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.height(28.dp))
        PrimaryButton(stringResource(R.string.allow_sms), onAllow)
        Spacer(Modifier.height(8.dp))
        SecondaryButton(stringResource(R.string.use_notifications), onNotifications)
        SecondaryButton(stringResource(R.string.manual_instead), onSkip)
    }
}

@Composable
private fun DeniedStep(onOpenSettings: () -> Unit, onRetry: () -> Unit, onSkip: () -> Unit, onNotifications: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text(stringResource(R.string.sms_denied_title), style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.sms_denied_body), color = C.Muted)
        Spacer(Modifier.height(16.dp))
        listOf(R.string.sms_denied_step1, R.string.sms_denied_step2, R.string.sms_denied_step3).forEachIndexed { i, res ->
            CardBox(Modifier.padding(vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(30.dp).clip(CircleShape).background(C.Strong), contentAlignment = Alignment.Center) {
                        Text("${i + 1}", color = C.Lime, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(res), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        PrimaryButton(stringResource(R.string.open_settings), onOpenSettings)
        Spacer(Modifier.height(8.dp))
        SecondaryButton(stringResource(R.string.try_again), onRetry)
        SecondaryButton(stringResource(R.string.use_notifications), onNotifications)
        SecondaryButton(stringResource(R.string.continue_without_sms), onSkip)
    }
}

/** Notification access: works even when SMS access is blocked. */
@Composable
fun NotificationStep(onDone: () -> Unit, onSkip: () -> Unit) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(app.masroof.sms.NotificationReader.isEnabled(context)) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        enabled = app.masroof.sms.NotificationReader.isEnabled(context)
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text(stringResource(R.string.notif_access_title), style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.notif_access_body), color = C.Muted)
        Spacer(Modifier.height(16.dp))
        CardBox {
            Text(stringResource(R.string.notif_access_steps), fontSize = 14.sp, lineHeight = 20.sp)
        }
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.notif_only_new), fontSize = 13.sp, color = C.Muted)
        Spacer(Modifier.height(24.dp))
        if (enabled) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.LimeSoft).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = C.LimeInk)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.notif_access_on), color = C.LimeInk, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(12.dp))
            PrimaryButton(stringResource(R.string.continue_), onDone)
        } else {
            PrimaryButton(stringResource(R.string.open_notif_settings), onClick = {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            })
            Spacer(Modifier.height(8.dp))
            SecondaryButton(stringResource(R.string.open_settings), onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            })
            SecondaryButton(stringResource(R.string.manual_instead), onSkip)
        }
    }
}

@Composable
private fun FoundStep(summary: ImportSummary?, onNext: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        InkCard {
            Text("${summary?.checked ?: 0}", color = C.Lime, fontSize = 48.sp, fontWeight = FontWeight.SemiBold)
            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(C.Lime))
        }
        Spacer(Modifier.height(24.dp))
        val banks = summary?.banks ?: 0
        if (banks > 0) {
            Text(stringResource(R.string.found_title, banks), style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.found_body, summary?.added ?: 0), color = C.Muted)
        } else {
            Text(stringResource(R.string.found_none), color = C.Muted)
        }
        Spacer(Modifier.weight(1f))
        PrimaryButton(stringResource(R.string.continue_), onNext)
    }
}

/** Payday and budget; used at the end of onboarding and from Settings. */
@Composable
fun SetupBudgetScreen(onDone: () -> Unit, showBack: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val prefs = repo.settings.prefs.value
    var payday by remember { mutableIntStateOf(if (prefs.onboarded) prefs.payday else 1) }
    var salary by remember { mutableStateOf(if (prefs.salaryMinor > 0) app.masroof.ui.Money.plain(prefs.salaryMinor, true) else "") }
    var budget by remember { mutableStateOf(if (prefs.budgetMinor > 0) app.masroof.ui.Money.plain(prefs.budgetMinor, true) else "") }
    var average by remember { mutableStateOf(0L) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        average = withContext(Dispatchers.IO) { repo.averageMonthlySpend() }
        if (budget.isBlank() && average > 0) budget = app.masroof.ui.Money.plain((average / 10000) * 10000 + 10000, true)
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onDone() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        if (showBack) app.masroof.ui.TopBar(null, onBack)
        Text(stringResource(R.string.payday_title), style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.payday_body), color = C.Muted)
        Spacer(Modifier.height(16.dp))
        val days = listOf(1, 20, 25, 26, 27, 28, 31)
        days.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { d ->
                    val sel = payday == d
                    Box(
                        Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(14.dp)).background(if (sel) C.Strong else C.Card)
                            .border(1.dp, if (sel) C.Strong else C.Line, RoundedCornerShape(14.dp)).clickable { payday = d },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (d == 31) stringResource(R.string.payday_last) else "$d", color = if (sel) C.Lime else C.Ink, fontWeight = FontWeight.SemiBold)
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Spacer(Modifier.height(18.dp))
        MoneyField(stringResource(R.string.salary), salary) { salary = it }
        Spacer(Modifier.height(12.dp))
        MoneyField(stringResource(R.string.monthly_budget), budget) { budget = it }
        if (average > 0) {
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.budget_hint, app.masroof.ui.Money.format(average)), fontSize = 13.sp, color = C.Muted)
        }
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.spending_style), fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        var style by remember { mutableIntStateOf(prefs.style) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0 to R.string.style_strict, 1 to R.string.style_balanced, 2 to R.string.style_track).forEach { (v, l) ->
                app.masroof.ui.SelectChip(stringResource(l), style == v) { style = v }
            }
        }
        Text(
            stringResource(listOf(R.string.style_strict_sub, R.string.style_balanced_sub, R.string.style_track_sub)[style]),
            fontSize = 12.sp, color = C.Muted, modifier = Modifier.padding(top = 6.dp)
        )
        Spacer(Modifier.height(28.dp))
        PrimaryButton(stringResource(R.string.start_tracking), onClick = {
            repo.settings.update { it.copy(style = style, budgetWarnings = style != 2, dailySummary = if (style == 0) true else it.dailySummary) }
            val wasOnboarded = repo.settings.prefs.value.onboarded
            repo.settings.update {
                it.copy(
                    onboarded = true, payday = payday,
                    salaryMinor = app.masroof.ui.Money.parse(salary) ?: 0,
                    budgetMinor = app.masroof.ui.Money.parse(budget) ?: 0,
                )
            }
            scope.launch {
                if (!wasOnboarded && Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else onDone()
            }
        })
    }
}

@Composable
fun MoneyField(label: String, value: String, onChange: (String) -> Unit) {
    androidx.compose.material3.OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() || it == '.' || it == ',' }) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    )
}
