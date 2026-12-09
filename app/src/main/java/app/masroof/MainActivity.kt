package app.masroof

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.masroof.ui.Motion
import app.masroof.ui.pressable
import app.masroof.ui.screens.*
import app.masroof.ui.theme.C
import app.masroof.ui.theme.MasroofTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : AppCompatActivity() {
    private var stoppedAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = (application as MasroofApp).repo
        readExtras(intent)
        if (repo.settings.prefs.value.appLock) AppLock.locked.value = true
        setContent {
            val prefs by repo.settings.prefs.collectAsState()
            val dark = when (prefs.themeMode) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
            DisposableEffect(dark) {
                val t = android.graphics.Color.TRANSPARENT
                val style = if (dark) SystemBarStyle.dark(t) else SystemBarStyle.light(t, t)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            MasroofTheme(themeMode = prefs.themeMode, accentId = prefs.accent) {
                val locked by AppLock.locked.collectAsState()
                if (locked && prefs.appLock) {
                    LockScreen(onUnlock = { promptUnlock() })
                    LaunchedEffect(Unit) { promptUnlock() }
                } else {
                    val nav = rememberNavController()
                    val start = remember { if (repo.settings.prefs.value.onboarded) Routes.HOME else Routes.ONBOARDING }
                    Root(nav, start)
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        stoppedAt = SystemClock.elapsedRealtime()
    }

    override fun onStart() {
        // Android sometimes stops the notification reader after an app update; nudge it back.
        if (app.masroof.sms.NotificationReader.isEnabled(this) && !app.masroof.sms.NotificationReader.connected) {
            app.masroof.sms.NotificationReader.rebind(this)
        }
        super.onStart()
        val repo = (application as MasroofApp).repo
        // Lock again after 30 seconds away.
        if (repo.settings.prefs.value.appLock && stoppedAt > 0 && SystemClock.elapsedRealtime() - stoppedAt > 30_000) {
            AppLock.locked.value = true
        }
        app.masroof.widget.MasroofWidget.refresh(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readExtras(intent)
    }

    private fun readExtras(intent: Intent?) {
        val id = intent?.getLongExtra(app.masroof.sms.Notifier.EXTRA_TXN, -1L) ?: -1L
        if (id > 0) PendingOpen.route.value = Routes.txn(id)
        if (intent?.getStringExtra(EXTRA_OPEN) == "add") PendingOpen.route.value = Routes.ADD
    }

    fun promptUnlock() {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (BiometricManager.from(this).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            AppLock.locked.value = false
            return
        }
        val prompt = BiometricPrompt(this, androidx.core.content.ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                AppLock.locked.value = false
            }
        })
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(getString(R.string.lock_title))
                .setAllowedAuthenticators(authenticators)
                .build()
        )
    }

    companion object {
        const val EXTRA_OPEN = "open"
    }
}

object AppLock {
    val locked = MutableStateFlow(false)
}

/** A screen to open, set when the user taps a notification, the widget or the quick tile. */
object PendingOpen {
    val route = MutableStateFlow<String?>(null)
}

/** Shared "Undo" bar for the whole app. */
val LocalSnackbar = staticCompositionLocalOf { SnackbarHostState() }

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val TRANSACTIONS = "transactions"
    const val TXN = "txn/{id}"
    const val ADD = "add"
    const val BUDGETS = "budgets"
    const val REVIEW = "review"
    const val ACCOUNTS = "accounts"
    const val TEACH = "teach/{sender}"
    const val CATEGORIES = "categories"
    const val SETTINGS = "settings"
    const val SETUP = "setup"
    const val INSIGHTS = "insights"
    const val BILLS = "bills"
    const val RECAP = "recap"
    const val CATEGORY = "category/{id}"
    const val CATEGORY_EDIT = "categoryEdit/{id}"
    const val GOALS = "goals"
    const val GOAL_EDIT = "goal/{id}"
    const val SEASONAL = "seasonal"
    const val SENT_HOME = "sentHome"
    const val ZAKAT = "zakat"
    const val HOUSEHOLD = "household"
    const val BACKUP = "backup"
    const val PAYMENT_APPS = "paymentApps"
    const val TEMPLATES = "templates"
    const val TEMPLATE_ADD = "templateAdd"
    const val SWIPE = "swipeSettings"
    const val HOME_CARDS = "homeCards"
    const val SMART_RULES = "smartRules"
    const val RULE_EDIT = "rule/{id}"
    const val SPLIT = "split/{id}"

    fun txn(id: Long) = "txn/$id"
    fun teach(sender: String) = "teach/${Uri.encode(sender)}"
    fun category(id: Long) = "category/$id"
    fun categoryEdit(id: Long) = "categoryEdit/$id"
    fun goal(id: Long) = "goal/$id"
    fun rule(id: Long) = "rule/$id"
    fun split(id: Long) = "split/$id"
}

private data class Tab(val route: String, val label: Int, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, R.string.tab_home, Icons.Outlined.Home),
    Tab(Routes.BUDGETS, R.string.tab_budgets, Icons.Outlined.PieChart),
    Tab(Routes.INSIGHTS, R.string.tab_insights, Icons.Outlined.BarChart),
    Tab(Routes.BILLS, R.string.tab_bills, Icons.Outlined.CalendarMonth),
)

private fun isTabSwitch(from: String?, to: String?) = tabs.any { it.route == from } && tabs.any { it.route == to }

@Composable
private fun Root(nav: NavHostController, start: String) {
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showBar = tabs.any { it.route == route }
    val snackbar = remember { SnackbarHostState() }
    val pending by PendingOpen.route.collectAsState()
    LaunchedEffect(pending, route) {
        val target = pending
        if (target != null && route != null && route != Routes.ONBOARDING) {
            PendingOpen.route.value = null
            nav.navigate(target)
        }
    }

    Scaffold(
        containerColor = C.Ground,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            AnimatedVisibility(showBar, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                BottomBar(nav, route)
            }
        },
    ) { inner ->
        CompositionLocalProvider(LocalSnackbar provides snackbar) {
            Box(Modifier.padding(inner)) {
                NavHost(
                    nav, startDestination = start,
                    enterTransition = {
                        if (isTabSwitch(initialState.destination.route, targetState.destination.route)) fadeIn(tween(Motion.SHORT))
                        else slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(Motion.MEDIUM, easing = Motion.Ease)) + fadeIn(tween(Motion.SHORT))
                    },
                    exitTransition = {
                        if (isTabSwitch(initialState.destination.route, targetState.destination.route)) fadeOut(tween(Motion.SHORT))
                        else slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(Motion.MEDIUM, easing = Motion.Ease)) { it / 4 } + fadeOut(tween(Motion.SHORT))
                    },
                    popEnterTransition = {
                        if (isTabSwitch(initialState.destination.route, targetState.destination.route)) fadeIn(tween(Motion.SHORT))
                        else slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(Motion.MEDIUM, easing = Motion.Ease)) { it / 4 } + fadeIn(tween(Motion.SHORT))
                    },
                    popExitTransition = {
                        if (isTabSwitch(initialState.destination.route, targetState.destination.route)) fadeOut(tween(Motion.SHORT))
                        else slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(Motion.MEDIUM, easing = Motion.Ease)) + fadeOut(tween(Motion.SHORT))
                    },
                ) {
                    val id = listOf(navArgument("id") { type = NavType.LongType })
                    composable(Routes.ONBOARDING) {
                        OnboardingScreen(onDone = { nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } } })
                    }
                    composable(Routes.HOME) { HomeScreen(nav) }
                    composable(Routes.TRANSACTIONS) { TransactionsScreen(nav) }
                    composable(Routes.TXN, arguments = id) { TransactionScreen(nav, it.arguments?.getLong("id") ?: 0L) }
                    composable(Routes.ADD) { AddExpenseScreen(nav) }
                    composable(Routes.BUDGETS) { BudgetsScreen(nav) }
                    composable(Routes.REVIEW) { ReviewScreen(nav) }
                    composable(Routes.ACCOUNTS) { AccountsScreen(nav) }
                    composable(Routes.TEACH, arguments = listOf(navArgument("sender") { type = NavType.StringType })) {
                        TeachScreen(nav, Uri.decode(it.arguments?.getString("sender") ?: ""))
                    }
                    composable(Routes.CATEGORIES) { CategoriesScreen(nav) }
                    composable(Routes.SETTINGS) { SettingsScreen(nav) }
                    composable(Routes.SETUP) { SetupBudgetScreen(onDone = { nav.popBackStack() }, showBack = true, onBack = { nav.popBackStack() }) }
                    composable(Routes.INSIGHTS) { InsightsScreen(nav) }
                    composable(Routes.BILLS) { BillsScreen(nav) }
                    composable(Routes.RECAP) { RecapScreen(nav) }
                    composable(Routes.CATEGORY, arguments = id) { CategoryDetailScreen(nav, it.arguments?.getLong("id") ?: 0L) }
                    composable(Routes.CATEGORY_EDIT, arguments = id) { CategoryEditScreen(nav, it.arguments?.getLong("id") ?: 0L) }
                    composable(Routes.GOALS) { GoalsScreen(nav) }
                    composable(Routes.GOAL_EDIT, arguments = id) { GoalEditScreen(nav, it.arguments?.getLong("id") ?: 0L) }
                    composable(Routes.SEASONAL) { SeasonalScreen(nav) }
                    composable(Routes.SENT_HOME) { SentHomeScreen(nav) }
                    composable(Routes.ZAKAT) { ZakatScreen(nav) }
                    composable(Routes.HOUSEHOLD) { HouseholdScreen(nav) }
                    composable(Routes.BACKUP) { BackupScreen(nav) }
                    composable(Routes.PAYMENT_APPS) { app.masroof.ui.screens.PaymentAppsScreen(nav) }
                    composable(Routes.TEMPLATES) { app.masroof.ui.screens.TemplatesScreen(nav) }
                    composable(Routes.TEMPLATE_ADD) { app.masroof.ui.screens.TemplateAddScreen(nav) }
                    composable(Routes.SWIPE) { app.masroof.ui.screens.SwipeSettingsScreen(nav) }
                    composable(Routes.HOME_CARDS) { HomeCardsScreen(nav) }
                    composable(Routes.SMART_RULES) { SmartRulesScreen(nav) }
                    composable(Routes.RULE_EDIT, arguments = id) { RuleEditScreen(nav, it.arguments?.getLong("id") ?: 0L) }
                    composable(Routes.SPLIT, arguments = id) { SplitScreen(nav, it.arguments?.getLong("id") ?: 0L) }
                }
            }
        }
    }
}

/** Bottom bar from the design: two tabs, the lime add button in the middle, two tabs. */
@Composable
private fun BottomBar(nav: NavHostController, route: String?) {
    fun go(target: String) {
        if (route != target) nav.navigate(target) {
            popUpTo(Routes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    Box(Modifier.fillMaxWidth().background(C.Card).navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
        Row(
            Modifier.fillMaxWidth().height(68.dp).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.take(2).forEach { TabItem(it, route == it.route) { go(it.route) } }
            Box(
                Modifier.offset(y = (-14).dp).size(58.dp).clip(RoundedCornerShape(20.dp)).background(C.Lime)
                    .border(4.dp, C.Ground, RoundedCornerShape(20.dp)).pressable { nav.navigate(Routes.ADD) },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_expense), tint = C.OnAccent, modifier = Modifier.size(26.dp)) }
            tabs.drop(2).forEach { TabItem(it, route == it.route) { go(it.route) } }
        }
    }
}

@Composable
private fun TabItem(tab: Tab, selected: Boolean, onClick: () -> Unit) {
    val color = if (selected) C.Ink else C.Muted
    Column(
        Modifier.size(width = 68.dp, height = 52.dp).clip(RoundedCornerShape(14.dp)).pressable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Icon(tab.icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        Text(stringResource(tab.label), color = color, fontSize = 11.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
    }
}
