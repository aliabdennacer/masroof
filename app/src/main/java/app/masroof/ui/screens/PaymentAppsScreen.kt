package app.masroof.ui.screens

import android.content.Intent
import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.NavController
import app.masroof.R
import app.masroof.sms.NotificationReader
import app.masroof.ui.CardBox
import app.masroof.ui.Pill
import app.masroof.ui.PrimaryButton
import app.masroof.ui.SecondaryButton
import app.masroof.ui.SectionLabel
import app.masroof.ui.TopBar
import app.masroof.ui.theme.C
import kotlinx.coroutines.launch

/** Which tap-to-pay apps Masroof can read, and what it saw from them recently. */
@Composable
fun PaymentAppsScreen(nav: NavController) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(NotificationReader.isEnabled(context)) }
    var seen by remember { mutableStateOf(NotificationReader.recent(context)) }
    val wallets = remember { NotificationReader.installedWallets(context) }
    var connected by remember { mutableStateOf(NotificationReader.connected) }
    var testState by remember { mutableStateOf(0) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        enabled = NotificationReader.isEnabled(context)
        connected = NotificationReader.connected
        seen = NotificationReader.recent(context)
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp)) {
        TopBar(stringResource(R.string.pay_title), onBack = { nav.popBackStack() })
        Text(stringResource(R.string.pay_body), fontSize = 14.sp, color = C.Muted, modifier = Modifier.padding(bottom = 12.dp))

        CardBox {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.pay_reader), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (enabled) Pill(stringResource(R.string.status_on), C.LimeSoft, C.LimeInk)
                else Pill(stringResource(R.string.status_off), C.WarnSoft, C.Warn)
            }
            if (enabled) {
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.pay_connected), fontSize = 14.sp, modifier = Modifier.weight(1f))
                    if (connected) Pill(stringResource(R.string.pay_yes), C.LimeSoft, C.LimeInk)
                    else Pill(stringResource(R.string.pay_no), C.WarnSoft, C.Warn)
                }
            }
            Spacer(Modifier.height(12.dp))
            if (!enabled) {
                PrimaryButton(stringResource(R.string.pay_turn_on), {
                    context.startActivity(Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }, Modifier.fillMaxWidth())
            } else {
                PrimaryButton(stringResource(R.string.pay_test), {
                    if (!androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                        testState = 3
                    } else {
                        testState = 1
                        val started = System.currentTimeMillis()
                        NotificationReader.sendTest(context)
                        scope.launch {
                            repeat(10) {
                                kotlinx.coroutines.delay(500)
                                seen = NotificationReader.recent(context)
                                if (seen.any { it.outcome == "test_ok" && it.time >= started - 1000 }) { testState = 2; return@launch }
                            }
                            testState = 4
                            connected = NotificationReader.connected
                        }
                    }
                }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                SecondaryButton(stringResource(R.string.pay_reconnect), { NotificationReader.rebind(context) }, Modifier.fillMaxWidth())
            }
            when (testState) {
                1 -> Text(stringResource(R.string.pay_test_wait), fontSize = 13.sp, color = C.Muted, modifier = Modifier.padding(top = 10.dp))
                2 -> Text(stringResource(R.string.pay_test_ok), fontSize = 13.sp, color = C.Good, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
                3 -> Text(stringResource(R.string.pay_test_no_post), fontSize = 13.sp, color = C.Warn, modifier = Modifier.padding(top = 10.dp))
                4 -> Text(stringResource(R.string.pay_test_fail), fontSize = 13.sp, color = C.Warn, modifier = Modifier.padding(top = 10.dp))
            }
        }

        if (enabled && (testState == 4 || !connected)) {
            SectionLabel(stringResource(R.string.pay_fix_title))
            CardBox {
                listOf(R.string.pay_fix_1, R.string.pay_fix_2, R.string.pay_fix_3, R.string.pay_fix_4).forEachIndexed { i, r ->
                    Row(Modifier.padding(top = if (i == 0) 0.dp else 10.dp)) {
                        Text("${i + 1}.", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(22.dp))
                        Text(stringResource(r), fontSize = 14.sp, color = C.Ink)
                    }
                }
                Spacer(Modifier.height(12.dp))
                SecondaryButton(stringResource(R.string.pay_open_app_info), {
                    context.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }, Modifier.fillMaxWidth())
            }
        }

        SectionLabel(stringResource(R.string.pay_supported))
        CardBox {
            listOf(
                Triple("Google Pay · Google Wallet", R.string.pay_google_tip, "com.google.android.apps.walletnfcrel"),
                Triple("Samsung Pay · Samsung Wallet", R.string.pay_samsung_tip, "com.samsung.android.spay"),
            ).forEachIndexed { i, (name, tip, pkg) ->
                val installed = if (i == 0) wallets.any { it.startsWith("Google") } else wallets.any { it.startsWith("Samsung") }
                Column(Modifier.padding(top = if (i == 0) 0.dp else 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        if (installed) Pill(stringResource(R.string.pay_installed), C.LimeSoft, C.LimeInk)
                        else Pill(stringResource(R.string.pay_not_installed), C.Track, C.Muted)
                    }
                    Text(stringResource(tip), fontSize = 13.sp, color = C.Muted, modifier = Modifier.padding(top = 4.dp))
                    if (installed) {
                        Text(
                            stringResource(R.string.pay_open_settings), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = C.Ink,
                            modifier = Modifier.padding(top = 6.dp).clickableNoRipple { openAppNotificationSettings(context, pkg) }
                        )
                    }
                }
            }
            Column(Modifier.padding(top = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Apple Pay", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Pill(stringResource(R.string.pay_iphone_only), C.Track, C.Muted)
                }
                Text(stringResource(R.string.pay_apple_tip), fontSize = 13.sp, color = C.Muted, modifier = Modifier.padding(top = 4.dp))
            }
        }

        SectionLabel(stringResource(R.string.pay_recent))
        CardBox {
            if (seen.isEmpty()) {
                Text(stringResource(R.string.pay_recent_empty), fontSize = 13.sp, color = C.Muted)
            } else {
                seen.forEachIndexed { i, s ->
                    Column(Modifier.padding(top = if (i == 0) 0.dp else 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(s.app, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text(DateUtils.getRelativeTimeSpanString(s.time).toString(), fontSize = 12.sp, color = C.Muted)
                        }
                        Text(listOf(s.title, s.text).filter { it.isNotBlank() }.joinToString(" — "), fontSize = 13.sp, color = C.Muted, maxLines = 3)
                        val (label, good) = when (s.outcome) {
                            "added" -> R.string.pay_o_added to true
                            "test_ok" -> R.string.pay_o_test to true
                            "not_money" -> R.string.pay_o_not_money to false
                            "no_template" -> R.string.pay_o_no_template to false
                            "promo" -> R.string.pay_o_promo to false
                            "error" -> R.string.pay_o_error to false
                            "no_amount" -> R.string.pay_o_no_amount to false
                            else -> R.string.pay_o_skipped to false
                        }
                        Row(Modifier.padding(top = 4.dp)) {
                            if (good) Pill(stringResource(label), C.LimeSoft, C.LimeInk) else Pill(stringResource(label), C.Track, C.Muted)
                        }
                    }
                }
                Text(
                    stringResource(R.string.pay_clear), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = C.Ink,
                    modifier = Modifier.padding(top = 14.dp).clickableNoRipple { NotificationReader.clearLog(context); seen = emptyList() }
                )
            }
        }
    }
}

private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)

private fun openAppNotificationSettings(context: android.content.Context, pkg: String) {
    val intent = Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, pkg)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }.onFailure {
        context.packageManager.getLaunchIntentForPackage(pkg)?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
