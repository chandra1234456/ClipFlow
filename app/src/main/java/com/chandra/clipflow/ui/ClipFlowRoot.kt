package com.chandra.clipflow.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.chandra.clipflow.R
import com.chandra.clipflow.ui.howto.HowToScreen
import com.chandra.clipflow.ui.trim.EditScreen
import com.chandra.clipflow.ui.trim.TrimScreen
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.chandra.clipflow.ui.legal.LegalDoc
import com.chandra.clipflow.ui.legal.LegalScreen
import com.chandra.clipflow.ui.library.LibraryScreen
import com.chandra.clipflow.ui.onboarding.OnboardingScreen
import com.chandra.clipflow.ui.paywall.PaywallScreen
import com.chandra.clipflow.ui.player.PlayerScreen
import com.chandra.clipflow.ui.record.RecordScreen
import com.chandra.clipflow.ui.settings.SettingsScreen
import com.chandra.clipflow.ui.theme.appBackgroundBrush

private enum class Tab(val route: String, val label: Int, val icon: ImageVector) {
    Record("record", R.string.nav_record, Icons.Rounded.FiberManualRecord),
    Library("library", R.string.nav_library, Icons.Rounded.VideoLibrary),
    Edit("edit", R.string.nav_edit, Icons.Rounded.ContentCut),
    Settings("settings", R.string.nav_settings, Icons.Rounded.Tune),
}

private const val PAYWALL = "paywall"

/**
 * App root: onboarding gate, then the scaffold.
 * Adaptive: phones (< 600dp wide) get a bottom bar; tablets and landscape get a side rail and the content is
 * capped to a readable width and centred.
 */
@Composable
fun ClipFlowRoot(factory: VmFactory, vm: AppViewModel) {
    val onboarded by vm.onboarded.collectAsStateWithLifecycle()
    // Screens sit on a transparent gradient, so the default content color (black) must be set explicitly,
    // otherwise titles are invisible in dark mode.
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Box(Modifier.fillMaxSize().background(appBackgroundBrush())) {
            when (onboarded) {
                null -> {}
                false -> OnboardingScreen(onDone = vm::finishOnboarding)
                true -> AppScaffold(factory, vm)
            }
        }
    }
}

private const val WIDE_DP = 600
private val MAX_CONTENT_WIDTH = 720.dp

@Composable
private fun AppScaffold(factory: VmFactory, vm: AppViewModel) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val dest = backStack?.destination
    val showBar = Tab.entries.any { t -> dest?.hierarchy?.any { it.route == t.route } == true }
    val wide = LocalConfiguration.current.screenWidthDp >= WIDE_DP
    val upgrade = { nav.navigate(PAYWALL) { launchSingleTop = true } }

    fun go(t: Tab) = nav.navigate(t.route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true; restoreState = true
    }
    fun selected(t: Tab) = dest?.hierarchy?.any { it.route == t.route } == true

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        bottomBar = {
            if (showBar && !wide) NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = selected(t), onClick = { go(t) },
                        icon = { Icon(t.icon, null) }, label = { Text(stringResource(t.label), maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                        ),
                    )
                }
            }
        },
    ) { pad ->
        Row(Modifier.padding(pad).fillMaxSize()) {
            if (showBar && wide) NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Spacer(Modifier.weight(1f))
                Tab.entries.forEach { t ->
                    NavigationRailItem(
                        selected = selected(t), onClick = { go(t) },
                        icon = { Icon(t.icon, null) }, label = { Text(stringResource(t.label), maxLines = 1) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                        ),
                    )
                }
                Spacer(Modifier.weight(1f))
            }
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                NavHost(nav, startDestination = Tab.Record.route, modifier = Modifier.widthIn(max = MAX_CONTENT_WIDTH).fillMaxHeight()) {
                    composable(Tab.Record.route) { RecordScreen(vm, onOpenLibrary = { go(Tab.Library) }, onUpgrade = { upgrade() }) }
                    composable(Tab.Library.route) {
                        LibraryScreen(
                            androidx.lifecycle.viewmodel.compose.viewModel(factory = factory),
                            onOpen = { nav.navigate("player/${it.id}") }, onTrim = { nav.navigate("trim/${it.id}") },
                        )
                    }
                    composable(Tab.Edit.route) {
                        EditScreen(androidx.lifecycle.viewmodel.compose.viewModel(factory = factory)) { nav.navigate("trim/${it.id}") }
                    }
                    composable("trim/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
                        TrimScreen(it.arguments!!.getLong("id"), androidx.lifecycle.viewmodel.compose.viewModel(factory = factory), onBack = { nav.popBackStack() })
                    }
                    composable("howto") { HowToScreen(onBack = { nav.popBackStack() }) }
                    composable(Tab.Settings.route) { SettingsScreen(vm, onUpgrade = { upgrade() }, onOpenLegal = { nav.navigate("legal/${it.route}") }, onHowTo = { nav.navigate("howto") }) }
                    composable("legal/{doc}") { LegalScreen(LegalDoc.fromRoute(it.arguments?.getString("doc")), onBack = { nav.popBackStack() }) }
                    composable(PAYWALL) { PaywallScreen(vm, onBack = { nav.popBackStack() }, onOpenLegal = { nav.navigate("legal/${it.route}") }) }
                    composable("player/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
                        PlayerScreen(it.arguments!!.getLong("id"), onBack = { nav.popBackStack() })
                    }
                }
            }
        }
    }
}
