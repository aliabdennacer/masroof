package app.masroof

import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import app.masroof.ui.Motion
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.masroof.ui.screens.AccountsScreen
import app.masroof.ui.screens.AddExpenseScreen
import app.masroof.ui.screens.BudgetsScreen
import app.masroof.ui.screens.CategoriesScreen
import app.masroof.ui.screens.HomeScreen
import app.masroof.ui.screens.OnboardingScreen
import app.masroof.ui.screens.ReviewScreen
import app.masroof.ui.screens.SettingsScreen
import app.masroof.ui.screens.SetupBudgetScreen
import app.masroof.ui.screens.TeachScreen
import app.masroof.ui.screens.TransactionScreen
import app.masroof.ui.screens.TransactionsScreen
import app.masroof.ui.theme.C
import app.masroof.ui.theme.MasroofTheme

class MainActivity : AppCompatActivity() {
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        readTxnExtra(intent)
    }

    private fun readTxnExtra(intent: android.content.Intent?) {
        val id = intent?.getLongExtra(app.masroof.sms.Notifier.EXTRA_TXN, -1L) ?: -1L
        if (id > 0) PendingOpen.txn.value = id
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = (application as MasroofApp).repo
        readTxnExtra(intent)
        setContent {
            val prefs by repo.settings.prefs.collectAsState()
            val dark = when (prefs.themeMode) { 1 -> false; 2 -> true; else -> androidx.compose.foundation.isSystemInDarkTheme() }
            androidx.compose.runtime.DisposableEffect(dark) {
                val t = android.graphics.Color.TRANSPARENT
                val style = if (dark) androidx.activity.SystemBarStyle.dark(t) else androidx.activity.SystemBarStyle.light(t, t)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            MasroofTheme(themeMode = prefs.themeMode, accentId = prefs.accent) {
                val nav = rememberNavController()
                val start = remember { if (repo.settings.prefs.value.onboarded) Routes.HOME else Routes.ONBOARDING }
                Root(nav, start)
            }
        }
    }
}

/** A purchase to open, set when the user taps a notification. */
object PendingOpen {
    val txn = kotlinx.coroutines.flow.MutableStateFlow<Long?>(null)
}

/** Shared "Undo" bar for the whole app. */
val LocalSnackbar = androidx.compose.runtime.staticCompositionLocalOf { androidx.compose.material3.SnackbarHostState() }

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

    fun txn(id: Long) = "txn/$id"
    fun teach(sender: String) = "teach/${Uri.encode(sender)}"
}

private data class Tab(val route: String, val label: Int, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, R.string.tab_home, Icons.Outlined.Home),
    Tab(Routes.TRANSACTIONS, R.string.tab_transactions, Icons.Outlined.ReceiptLong),
    Tab(Routes.BUDGETS, R.string.tab_budgets, Icons.Outlined.PieChart),
    Tab(Routes.SETTINGS, R.string.tab_settings, Icons.Outlined.Settings),
)

@Composable
private fun Root(nav: NavHostController, start: String) {
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showBar = tabs.any { it.route == route }
    val snackbar = remember { androidx.compose.material3.SnackbarHostState() }
    val pending by PendingOpen.txn.collectAsState()
    androidx.compose.runtime.LaunchedEffect(pending, route) {
        val id = pending
        if (id != null && route != null && route != Routes.ONBOARDING) {
            PendingOpen.txn.value = null
            nav.navigate(Routes.txn(id))
        }
    }

    Scaffold(
        containerColor = C.Ground,
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbar) },
        bottomBar = {
            AnimatedVisibility(showBar, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                BottomBar(nav, route)
            }
        },
        floatingActionButton = {
            AnimatedVisibility(showBar, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                FloatingActionButton(
                    onClick = { nav.navigate(Routes.ADD) },
                    containerColor = C.Lime, contentColor = C.OnAccent, shape = RoundedCornerShape(20.dp)
                ) { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_expense), modifier = Modifier.size(26.dp)) }
            }
        },
    ) { inner ->
        androidx.compose.runtime.CompositionLocalProvider(LocalSnackbar provides snackbar) {
        Box(Modifier.padding(inner)) {
            NavHost(
                nav, startDestination = start,
                enterTransition = {
                    if (isTabSwitch(initialState.destination.route, targetState.destination.route)) fadeIn(tween(Motion.SHORT))
                    else slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(Motion.MEDIUM, easing = Motion.Ease)) +
                        fadeIn(tween(Motion.SHORT))
                },
                exitTransition = {
                    if (isTabSwitch(initialState.destination.route, targetState.destination.route)) fadeOut(tween(Motion.SHORT))
                    else slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(Motion.MEDIUM, easing = Motion.Ease)) { it / 4 } +
                        fadeOut(tween(Motion.SHORT))
                },
                popEnterTransition = {
                    if (isTabSwitch(initialState.destination.route, targetState.destination.route)) fadeIn(tween(Motion.SHORT))
                    else slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(Motion.MEDIUM, easing = Motion.Ease)) { it / 4 } +
                        fadeIn(tween(Motion.SHORT))
                },
                popExitTransition = {
                    if (isTabSwitch(initialState.destination.route, targetState.destination.route)) fadeOut(tween(Motion.SHORT))
                    else slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(Motion.MEDIUM, easing = Motion.Ease)) +
                        fadeOut(tween(Motion.SHORT))
                },
            ) {
                composable(Routes.ONBOARDING) {
                    OnboardingScreen(onDone = {
                        nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                    })
                }
                composable(Routes.HOME) { HomeScreen(nav) }
                composable(Routes.TRANSACTIONS) { TransactionsScreen(nav) }
                composable(Routes.TXN, arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                    TransactionScreen(nav, it.arguments?.getLong("id") ?: 0L)
                }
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
            }
        }
        }
    }
}

private fun isTabSwitch(from: String?, to: String?): Boolean =
    tabs.any { it.route == from } && tabs.any { it.route == to }

@Composable
private fun BottomBar(nav: NavHostController, route: String?) {
    NavigationBar(containerColor = C.Card) {
        tabs.forEach { tab ->
            NavigationBarItem(
                selected = route == tab.route,
                onClick = {
                    if (route != tab.route) nav.navigate(tab.route) {
                        popUpTo(Routes.HOME) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(tab.icon, contentDescription = null) },
                label = { Text(stringResource(tab.label)) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = C.Ink, selectedTextColor = C.Ink, indicatorColor = C.LimeSoft,
                    unselectedIconColor = C.Muted, unselectedTextColor = C.Muted
                )
            )
        }
    }
}
