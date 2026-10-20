package com.devminton.club

import android.os.Bundle
import android.content.pm.ActivityInfo
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devminton.club.data.ClubData
import com.devminton.club.ui.components.TABLET_MIN_SW_DP
import com.devminton.club.ui.components.isTablet
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.SportsTennis
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.devminton.club.data.MatchMode
import com.devminton.club.data.dayKey
import com.devminton.club.ui.home.HomeScreen
import com.devminton.club.ui.leaderboard.LeaderboardScreen
import com.devminton.club.ui.live.LiveMatchScreen
import com.devminton.club.ui.members.MembersScreen
import com.devminton.club.ui.members.backupActions
import com.devminton.club.ui.profile.ProfileScreen
import com.devminton.club.ui.setup.MatchSetupScreen
import com.devminton.club.ui.shuttles.ShuttleScreen
import com.devminton.club.ui.theme.Canvas
import com.devminton.club.ui.theme.DevmintonTheme
import com.devminton.club.ui.theme.DmType
import com.devminton.club.ui.theme.OnVolt
import com.devminton.club.ui.theme.Stroke
import com.devminton.club.ui.theme.SurfaceLowest
import com.devminton.club.ui.theme.TextMuted
import com.devminton.club.ui.theme.Volt

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Phones stay portrait; tablets may rotate and get the landscape layouts.
        if (resources.configuration.smallestScreenWidthDp < TABLET_MIN_SW_DP) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Canvas.toArgb(), Canvas.toArgb()),
            navigationBarStyle = SystemBarStyle.light(SurfaceLowest.toArgb(), SurfaceLowest.toArgb()),
        )
        setContent {
            val accent by vm.accent.collectAsStateWithLifecycle()
            DevmintonTheme(accent) { App(vm) }
        }
    }
}

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Trang chủ", Icons.Outlined.Home),
    MATCH("match", "Trận đấu", Icons.Outlined.SportsTennis),
    RANKING("ranking", "Xếp hạng", Icons.Outlined.BarChart),
    MEMBERS("members", "Thành viên", Icons.Outlined.Groups),
}

@Composable
private fun App(vm: MainViewModel) {
    val nav = rememberNavController()
    val data by vm.data.collectAsStateWithLifecycle()
    val live by vm.live.collectAsStateWithLifecycle()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showBar = route != "live"

    fun openProfile(id: String) = nav.navigate("profile/$id")

    val tablet = isTablet()

    Scaffold(
        containerColor = Canvas,
        bottomBar = { if (showBar && !tablet) BottomBar(nav, route) },
    ) { padding ->
        Row(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
            if (showBar && tablet) SideRail(nav, route)
            NavHost(
                nav, startDestination = Tab.HOME.route,
                modifier = Modifier.weight(1f).fillMaxHeight()
                    .then(if (showBar) Modifier.statusBarsPadding() else Modifier),
            ) {
                composable(Tab.HOME.route) {
                    HomeScreen(
                        data, live,
                        onNewMatch = { mode -> nav.navigate(if (mode == null) Tab.MATCH.route else Tab.MATCH.route + "?m=${mode.name}") },
                        onResume = { nav.navigate("live") },
                        onPlayer = ::openProfile,
                        onShuttles = { vm.addShuttles(dayKey(), it) },
                        onShuttleHistory = { nav.navigate("shuttles") },
                    )
                }
                composable(
                    Tab.MATCH.route + "?p={p}&m={m}",
                    arguments = listOf(
                        navArgument("p") { type = NavType.StringType; nullable = true },
                        navArgument("m") { type = NavType.StringType; nullable = true },
                    ),
                ) { e ->
                    MatchSetupScreen(
                        data, live, preselect = e.arguments?.getString("p"),
                        initialMode = e.arguments?.getString("m")?.let { m -> MatchMode.entries.firstOrNull { it.name == m } },
                        onResume = { nav.navigate("live") },
                        onStart = { vm.startMatch(it); nav.navigate("live") },
                    )
                }
                composable("live") {
                    val current = live
                    if (current == null) {
                        // No match in progress (e.g. restored after process death): leave, but only if
                        // this screen is still on top, otherwise we'd pop the destination we just moved to.
                        LaunchedEffect(Unit) { if (nav.currentDestination?.route == "live") nav.popBackStack() }
                    } else {
                        Column(Modifier.statusBarsPadding()) {
                            LiveMatchScreen(
                                data, current,
                                onPoint = vm::point, onUndo = vm::undo,
                                onToggleServe = vm::toggleServe, onSwapSides = vm::swapSides,
                                onSwapPartners = vm::swapPartners,
                                onCancel = { nav.popBackStack(); vm.cancelMatch() },
                                onFinish = {
                                    nav.navigate(Tab.HOME.route) { popUpTo(nav.graph.findStartDestination().id) { inclusive = true } }
                                    vm.finishMatch()
                                },
                                onBack = { nav.popBackStack() },
                            )
                        }
                    }
                }
                composable("shuttles") {
                    ShuttleScreen(data, onBack = { nav.popBackStack() }, onShuttles = vm::addShuttles)
                }
                composable(Tab.RANKING.route) { LeaderboardScreen(data, ::openProfile) }
                composable(Tab.MEMBERS.route) {
                    val accent by vm.accent.collectAsStateWithLifecycle()
                    val backup = backupActions(vm, data, live)
                    MembersScreen(
                        data, ::openProfile, vm::addPlayer, if (BuildConfig.DEBUG) vm::resetSample else null, vm::clearAll, backup.export, backup.import, accent, vm::setAccent,
                        detail = { id, select -> ProfilePane(vm, nav, data, live, id, onBack = null, onPlayer = select, onDeleted = {}) },
                    )
                }
                composable("profile/{id}") { e ->
                    val id = e.arguments?.getString("id").orEmpty()
                    ProfilePane(
                        vm, nav, data, live, id,
                        onBack = { nav.popBackStack() },
                        onPlayer = { if (it != id) openProfile(it) },
                        onDeleted = { nav.popBackStack() },
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfilePane(
    vm: MainViewModel, nav: NavHostController, data: ClubData, live: LiveUi?, id: String,
    onBack: (() -> Unit)?, onPlayer: (String) -> Unit, onDeleted: () -> Unit,
) {
    ProfileScreen(
        data, id,
        onBack = onBack,
        onPlayer = onPlayer,
        onChallenge = { nav.navigate(Tab.MATCH.route + "?p=$it") },
        onEdit = { name, nick, style, racket -> vm.updatePlayer(id, name, nick, style, racket) },
        onDelete = if (live?.state?.config?.involves(id) == true) null else ({ onDeleted(); vm.deletePlayer(id) }),
    )
}

private fun NavHostController.openTab(tab: Tab) = navigate(tab.route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

private fun Tab.isSelected(route: String?) =
    route?.substringBefore('?') == this.route || (this == Tab.MEMBERS && route?.startsWith("profile") == true) ||
        (this == Tab.HOME && route == "shuttles")

@Composable
private fun SideRail(nav: NavHostController, route: String?) {
    Row {
        NavigationRail(
            containerColor = SurfaceLowest,
            modifier = Modifier.statusBarsPadding(),
            header = {
                Image(painterResource(R.drawable.logo), "Devminton", Modifier.padding(vertical = 12.dp).size(48.dp))
            },
        ) {
            Spacer(Modifier.weight(1f))
            Tab.entries.forEach { tab ->
                NavigationRailItem(
                    selected = tab.isSelected(route),
                    onClick = { nav.openTab(tab) },
                    icon = { Icon(tab.icon, tab.label) },
                    label = { Text(tab.label, style = DmType.bodySm, maxLines = 1) },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = OnVolt, indicatorColor = Volt,
                        selectedTextColor = Volt, unselectedIconColor = TextMuted, unselectedTextColor = TextMuted,
                    ),
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }
            Spacer(Modifier.weight(1f))
        }
        VerticalDivider(color = Stroke)
    }
}

@Composable
private fun BottomBar(nav: NavHostController, route: String?) {
    val fontScale = LocalDensity.current.fontScale
    Column {
        HorizontalDivider(color = Stroke)
        NavigationBar(containerColor = SurfaceLowest) {
            Tab.entries.forEach { tab ->
                NavigationBarItem(
                    selected = tab.isSelected(route),
                    onClick = { nav.openTab(tab) },
                    icon = { Icon(tab.icon, tab.label) },
                    // Single line: four labels share a phone's width, so their growth is capped at 115% font scale.
                    label = { Text(tab.label, style = DmType.bodySm.copy(fontSize = 12.sp * (minOf(fontScale, 1.15f) / fontScale)), maxLines = 1, softWrap = false) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = OnVolt, indicatorColor = Volt,
                        selectedTextColor = Volt, unselectedIconColor = TextMuted, unselectedTextColor = TextMuted,
                    ),
                )
            }
        }
    }
}
