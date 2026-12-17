package com.springrain.wintergreen.presentation.navigation

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import com.springrain.wintergreen.presentation.components.duoPress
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
        Tab("create", "建立", Icons.Filled.Add, Icons.Filled.Add),
        Tab(Routes.REELS, "Reels", Icons.Outlined.Movie, Icons.Filled.Movie),
        Tab("me", "個人", Icons.Outlined.Person, Icons.Filled.Person)
    )
    val showBottom = route in ROOT_TABS

    Scaffold(
        containerColor = Palette.Cream,
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            AnimatedVisibility(showBottom, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                DuoDock(
                    tabs = tabs, route = route, accent = colors.primary,
                    onSelect = { t ->
                        when (t.route) {
                            "create" -> nav.create()
                            Routes.EXPLORE -> navController.navigate("explore?q=") { popUpTo(Routes.HOME); launchSingleTop = true }
                            else -> navController.navigate(t.route) { popUpTo(Routes.HOME); launchSingleTop = true }
                        }
                    }
                )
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

/** 浮動底座導覽：墨藍膠囊底座，選中項目浮起成角色色圓鍵，中間的「建立」是突出的大圓鍵。 */
@Composable
private fun DuoDock(tabs: List<Tab>, route: String?, accent: Color, onSelect: (Tab) -> Unit) {
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 10.dp), contentAlignment = Alignment.BottomCenter) {
        Row(
            Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(32.dp)).background(Palette.Ink).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { t ->
                if (t.route == "create") {
                    Spacer(Modifier.width(64.dp))
                } else {
                    val selected = route == t.route
                    val bg by animateColorAsState(if (selected) accent else Color.Transparent, label = "dock")
                    val lift by animateDpAsState(if (selected) (-4).dp else 0.dp, spring(dampingRatio = 0.45f), label = "lift")
                    Column(Modifier.width(56.dp).offset(y = lift).duoPress(role = Role.Tab) { onSelect(t) }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(bg).then(if (selected) Modifier.border(2.dp, Color.White, CircleShape) else Modifier),
                            contentAlignment = Alignment.Center) {
                            Icon(if (selected) t.selectedIcon else t.icon, t.label, tint = if (selected) Color.White else Color.White.copy(alpha = 0.6f), modifier = Modifier.size(22.dp))
                        }
                        if (selected) Text(t.label, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1)
                    }
                }
            }
        }
        // 中央「建立」大圓鍵
        val create = tabs.first { it.route == "create" }
        Box(
            Modifier.offset(y = (-14).dp).size(66.dp).duoPress(pressedScale = 0.9f) { onSelect(create) }
                .clip(CircleShape).background(accent).border(4.dp, Palette.Ink, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.size(56.dp).clip(CircleShape).border(2.dp, Color.White.copy(alpha = 0.6f), CircleShape))
            Icon(Icons.Filled.Add, create.label, tint = Color.White, modifier = Modifier.size(32.dp))
        }
    }
}
