package com.springrain.wintergreen.presentation.navigation

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.springrain.wintergreen.domain.model.AppSettings
import com.springrain.wintergreen.presentation.activity.ActivityScreen
import com.springrain.wintergreen.presentation.call.CallPhase
import com.springrain.wintergreen.presentation.call.CallScreen
import com.springrain.wintergreen.presentation.components.ModeControlBar
import com.springrain.wintergreen.presentation.components.VeilSignalBanner
import com.springrain.wintergreen.presentation.create.CreateScreen
import com.springrain.wintergreen.presentation.create.DraftsArchiveScreen
import com.springrain.wintergreen.presentation.explore.ExploreScreen
import com.springrain.wintergreen.presentation.home.HomeScreen
import com.springrain.wintergreen.presentation.home.PostDetailScreen
import com.springrain.wintergreen.presentation.memory.MemoryScreen
import com.springrain.wintergreen.presentation.messages.ChatScreen
import com.springrain.wintergreen.presentation.messages.InboxScreen
import com.springrain.wintergreen.presentation.profile.CollectionDetailScreen
import com.springrain.wintergreen.presentation.profile.CollectionsScreen
import com.springrain.wintergreen.presentation.profile.EditProfileScreen
import com.springrain.wintergreen.presentation.profile.ProfileScreen
import com.springrain.wintergreen.presentation.reels.ReelsScreen
import com.springrain.wintergreen.presentation.settings.AiModeSettingsScreen
import com.springrain.wintergreen.presentation.settings.SettingsScreen
import com.springrain.wintergreen.presentation.story.StoryViewerScreen
import com.springrain.wintergreen.presentation.theme.Palette
import com.springrain.wintergreen.presentation.theme.characterColors

private data class Tab(val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

private val ROOT_TABS = setOf(Routes.HOME, Routes.EXPLORE, Routes.REELS, "me")

@Composable
fun AppNavGraph(main: MainViewModel, settings: AppSettings, pendingRoute: String?, onRouteConsumed: () -> Unit) {
    val navController = rememberNavController()
    val nav = remember(navController) { AppNavigator(navController) }
    val unreadMessages by main.unreadMessages.collectAsStateWithLifecycle()
    val unreadActivity by main.unreadActivity.collectAsStateWithLifecycle()
    val signal by main.signal.collectAsStateWithLifecycle()
    val call by main.callState.collectAsStateWithLifecycle()
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val me = settings.identity.userId
    val colors = characterColors(me)

    LaunchedEffect(pendingRoute) { pendingRoute?.let { nav.deepLink(it); onRouteConsumed() } }
    // 來電：任何畫面都會被帶到通話畫面
    LaunchedEffect(call.phase) {
        if (call.phase == CallPhase.RINGING && route?.startsWith("call") != true) nav.call("in")
    }

    val tabs = listOf(
        Tab(Routes.HOME, "首頁", Icons.Outlined.Home, Icons.Filled.Home),
        Tab(Routes.EXPLORE, "探索", Icons.Outlined.Search, Icons.Filled.Search),
        Tab("create", "建立", Icons.Outlined.AddBox, Icons.Filled.AddBox),
        Tab(Routes.REELS, "Reels", Icons.Outlined.Movie, Icons.Filled.Movie),
        Tab("me", "個人", Icons.Outlined.Person, Icons.Filled.Person)
    )
    val showBottom = route in ROOT_TABS

    Scaffold(
        containerColor = Palette.Cream,
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            AnimatedVisibility(showBottom, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
                NavigationBar(containerColor = Palette.Parchment) {
                    tabs.forEach { t ->
                        val selected = route == t.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                when (t.route) {
                                    "create" -> nav.create()
                                    Routes.EXPLORE -> navController.navigate("explore?q=") { popUpTo(Routes.HOME); launchSingleTop = true }
                                    else -> navController.navigate(t.route) { popUpTo(Routes.HOME); launchSingleTop = true }
                                }
                            },
                            icon = { Icon(if (selected) t.selectedIcon else t.icon, t.label) },
                            label = { Text(t.label) },
                            colors = NavigationBarItemDefaults.colors(selectedIconColor = colors.primary, selectedTextColor = colors.primary, indicatorColor = colors.soft)
                        )
                    }
                }
            }
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (route?.startsWith("chat") != true && route?.startsWith("call") != true)
                VeilSignalBanner(signal, onSwitchLocal = { main.setMode(com.springrain.wintergreen.domain.model.AppMode.LOCAL) }, onDismiss = main::dismissSignal,
                    modifier = Modifier.statusBarsPadding())
            NavHost(
                navController, startDestination = Routes.HOME, modifier = Modifier.weight(1f),
                enterTransition = { fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 8 } },
                exitTransition = { fadeOut(tween(180)) },
                popEnterTransition = { fadeIn(tween(220)) },
                popExitTransition = { fadeOut(tween(180)) + slideOutHorizontally(tween(260)) { it / 8 } }
            ) {
                val modeBar: @Composable () -> Unit = {
                    ModeControlBar(settings.identity, settings.mode, onIdentity = { main.setIdentity(it) }, onMode = { main.setMode(it) },
                        modifier = Modifier.statusBarsPadding())
                }
                composable(Routes.HOME) { HomeScreen(nav, settings, unreadMessages, unreadActivity, topBar = modeBar) }
                composable(Routes.EXPLORE, arguments = listOf(navArgument("q") { type = NavType.StringType; defaultValue = "" })) {
                    ExploreScreen(nav, it.arguments?.getString("q").orEmpty())
                }
                composable(Routes.CREATE, arguments = listOf(
                    navArgument("kind") { type = NavType.StringType; defaultValue = "post" },
                    navArgument("editId") { type = NavType.LongType; defaultValue = -1L }
                )) { CreateScreen(nav, it.arguments?.getString("kind") ?: "post", it.arguments?.getLong("editId") ?: -1L) }
                composable(Routes.REELS) { ReelsScreen(nav) }
                composable("me") { ProfileScreen(nav, me, showBack = false, topBar = modeBar) }
                composable(Routes.PROFILE, arguments = listOf(navArgument("userId") { type = NavType.StringType })) {
                    val id = it.arguments?.getString("userId") ?: me
                    ProfileScreen(nav, id, showBack = true)
                }
                composable(Routes.POST, arguments = listOf(navArgument("postId") { type = NavType.LongType })) {
                    PostDetailScreen(nav, it.arguments?.getLong("postId") ?: -1L)
                }
                composable(Routes.STORY, arguments = listOf(
                    navArgument("authorId") { type = NavType.StringType },
                    navArgument("highlight") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("archive") { type = NavType.BoolType; defaultValue = false }
                ), enterTransition = { fadeIn(tween(160)) + scaleIn(initialScale = 0.92f) }, popExitTransition = { fadeOut() + scaleOut(targetScale = 0.92f) }) {
                    StoryViewerScreen(nav, it.arguments?.getString("authorId") ?: me, it.arguments?.getLong("highlight") ?: -1L, it.arguments?.getBoolean("archive") ?: false)
                }
                composable(Routes.INBOX) { InboxScreen(nav) }
                composable(Routes.CHAT, arguments = listOf(navArgument("focus") { type = NavType.LongType; defaultValue = -1L })) {
                    ChatScreen(nav, it.arguments?.getLong("focus") ?: -1L)
                }
                composable(Routes.CALL, arguments = listOf(navArgument("mode") { type = NavType.StringType; defaultValue = "out" }),
                    enterTransition = { slideInVertically { it } }, popExitTransition = { slideOutVertically { it } }) {
                    CallScreen(nav, it.arguments?.getString("mode") ?: "out")
                }
                composable(Routes.ACTIVITY) { ActivityScreen(nav) }
                composable(Routes.SETTINGS) { SettingsScreen(nav) }
                composable(Routes.AI_SETTINGS) { AiModeSettingsScreen(nav) }
                composable(Routes.MEMORY) { MemoryScreen(nav) }
                composable(Routes.EDIT_PROFILE) { EditProfileScreen(nav, me) }
                composable(Routes.COLLECTIONS) { CollectionsScreen(nav) }
                composable(Routes.COLLECTION, arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                    CollectionDetailScreen(nav, it.arguments?.getLong("id") ?: -1L)
                }
                composable(Routes.DRAFTS) { DraftsArchiveScreen(nav) }
                composable(Routes.STORY_ARCHIVE) { DraftsArchiveScreen(nav, initialTab = 2) }
            }
        }
    }
}
