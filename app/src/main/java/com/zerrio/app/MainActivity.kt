package com.zerrio.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zerrio.app.data.preferences.AppVisualStyle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.zerrio.app.data.preferences.AnimationPreset
import com.zerrio.app.data.preferences.AppSettings
import com.zerrio.app.data.preferences.NavTransitionStyle
import com.zerrio.app.ui.screens.BrowseScreen
import com.zerrio.app.ui.screens.CategoriesScreen
import com.zerrio.app.ui.screens.DownloadsScreen
import com.zerrio.app.ui.screens.GlobalSearchScreen
import com.zerrio.app.ui.screens.HistoryScreen
import com.zerrio.app.ui.screens.LibraryScreen
import com.zerrio.app.ui.screens.MoreScreen
import com.zerrio.app.ui.screens.NovelDetailScreen
import com.zerrio.app.ui.screens.ReaderScreen
import com.zerrio.app.ui.screens.SettingsScreen
import com.zerrio.app.ui.screens.SourceCatalogScreen
import com.zerrio.app.ui.screens.UpdatesScreen
import com.zerrio.app.ui.theme.CastleBattlementStrip
import com.zerrio.app.ui.theme.CastlePixelNavIcon
import com.zerrio.app.ui.theme.JasonNavIcon
import com.zerrio.app.ui.theme.ZerrioTheme

private sealed class BottomTab(val route: String, val label: String, val icon: ImageVector) {
    data object Library : BottomTab("library", "Library", Icons.Default.CollectionsBookmark)
    data object Updates : BottomTab("updates", "Updates", Icons.Default.NewReleases)
    data object History : BottomTab("history", "History", Icons.Default.History)
    data object Browse : BottomTab("browse", "Browse", Icons.Default.Explore)
    data object More : BottomTab("more", "More", Icons.Default.MoreHoriz)
}

private val bottomTabs = listOf(
    BottomTab.Library,
    BottomTab.Updates,
    BottomTab.History,
    BottomTab.Browse,
    BottomTab.More
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as ZerrioApp
        setContent {
            val loadedSettings by app.preferences.appSettings.collectAsState(initial = null)
            val appSettings = loadedSettings ?: return@setContent
            ZerrioTheme(
                themeMode = appSettings.themeMode,
                colorTheme = appSettings.colorTheme,
                pureBlackDarkMode = appSettings.pureBlackDarkMode,
                visualStyle = appSettings.visualStyle,
                pixelIntensity = appSettings.pixelIntensity,
                pixelBorderEnabled = appSettings.pixelBorderEnabled,
                ghibliWarmth = appSettings.ghibliWarmth,
                ghibliMotesEnabled = appSettings.ghibliMotesEnabled
            ) {
                ZerrioRoot(app = app, appSettings = appSettings)
            }
        }
    }
}

@Composable
private fun ZerrioRoot(app: ZerrioApp, appSettings: AppSettings) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = bottomTabs.any { it.route == currentRoute }

    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                val isCastle = appSettings.visualStyle == AppVisualStyle.PIXEL_ART
                val isJason = appSettings.visualStyle == AppVisualStyle.JASON
                Column {
                    if (isCastle) {
                        CastleBattlementStrip(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 2.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val pillShape = when {
                                isCastle -> RoundedCornerShape(0.dp)
                                isJason -> RoundedCornerShape(8.dp)
                                else -> RoundedCornerShape(14.dp)
                            }
                            bottomTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                val pillColor by animateColorAsState(
                                    targetValue = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                                    animationSpec = tween(durationMillis = if (appSettings.animationPreset == AnimationPreset.NONE) 0 else 150),
                                    label = "nav_pill"
                                )
                                val iconColor by animateColorAsState(
                                    targetValue = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    animationSpec = tween(durationMillis = if (appSettings.animationPreset == AnimationPreset.NONE) 0 else 150),
                                    label = "nav_icon"
                                )
                                val labelColor = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            navController.navigate(tab.route) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(48.dp)
                                            .height(28.dp)
                                            .clip(pillShape)
                                            .background(pillColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isCastle) {
                                            CastlePixelNavIcon(
                                                route = tab.route,
                                                tint = if (selected) MaterialTheme.colorScheme.secondary else iconColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        } else if (isJason) {
                                            JasonNavIcon(
                                                route = tab.route,
                                                tint = if (selected) MaterialTheme.colorScheme.primary else iconColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = tab.icon,
                                                contentDescription = tab.label,
                                                tint = iconColor,
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = labelColor,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        val m3Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
        val tabRoutes = setOf("library", "updates", "history", "browse", "more")
        val preset = appSettings.animationPreset
        val navStyle = appSettings.navTransitionStyle
        val tabDur = preset.tabDurationMs
        val navDur = preset.navDurationMs
        NavHost(
            navController = navController,
            startDestination = BottomTab.Library.route,
            modifier = Modifier.padding(innerPadding),
            enterTransition = {
                if (preset == AnimationPreset.NONE) {
                    EnterTransition.None
                } else {
                    val fromTab = initialState.destination.route in tabRoutes
                    val toTab = targetState.destination.route in tabRoutes
                    if (fromTab && toTab) {
                        fadeIn(animationSpec = tween(tabDur))
                    } else {
                        when (navStyle) {
                            NavTransitionStyle.SLIDE ->
                                fadeIn(animationSpec = tween(navDur, easing = m3Easing)) +
                                    slideInHorizontally(animationSpec = tween(navDur + 20, easing = m3Easing)) { it / 16 }
                            NavTransitionStyle.FADE ->
                                fadeIn(animationSpec = tween(navDur, easing = m3Easing))
                            NavTransitionStyle.SCALE ->
                                fadeIn(animationSpec = tween(navDur, easing = m3Easing)) +
                                    scaleIn(initialScale = 0.96f, animationSpec = tween(navDur, easing = m3Easing))
                        }
                    }
                }
            },
            exitTransition = {
                if (preset == AnimationPreset.NONE) {
                    ExitTransition.None
                } else {
                    val fromTab = initialState.destination.route in tabRoutes
                    val toTab = targetState.destination.route in tabRoutes
                    if (fromTab && toTab) {
                        fadeOut(animationSpec = tween((tabDur * 0.75f).toInt().coerceAtLeast(1)))
                    } else {
                        when (navStyle) {
                            NavTransitionStyle.SCALE ->
                                fadeOut(animationSpec = tween((navDur * 0.65f).toInt().coerceAtLeast(1))) +
                                    scaleOut(targetScale = 0.98f, animationSpec = tween(navDur, easing = m3Easing))
                            else ->
                                fadeOut(animationSpec = tween((navDur * 0.65f).toInt().coerceAtLeast(1)))
                        }
                    }
                }
            },
            popEnterTransition = {
                if (preset == AnimationPreset.NONE) {
                    EnterTransition.None
                } else {
                    when (navStyle) {
                        NavTransitionStyle.SCALE ->
                            fadeIn(animationSpec = tween(navDur, easing = m3Easing)) +
                                scaleIn(initialScale = 0.98f, animationSpec = tween(navDur, easing = m3Easing))
                        else -> fadeIn(animationSpec = tween(navDur, easing = m3Easing))
                    }
                }
            },
            popExitTransition = {
                if (preset == AnimationPreset.NONE) {
                    ExitTransition.None
                } else {
                    when (navStyle) {
                        NavTransitionStyle.SLIDE ->
                            fadeOut(animationSpec = tween((navDur * 0.75f).toInt().coerceAtLeast(1))) +
                                slideOutHorizontally(animationSpec = tween(navDur, easing = m3Easing)) { it / 16 }
                        NavTransitionStyle.FADE ->
                            fadeOut(animationSpec = tween(navDur, easing = m3Easing))
                        NavTransitionStyle.SCALE ->
                            fadeOut(animationSpec = tween(navDur, easing = m3Easing)) +
                                scaleOut(targetScale = 0.96f, animationSpec = tween(navDur, easing = m3Easing))
                    }
                }
            }
        ) {
            composable(BottomTab.Library.route) {
                LibraryScreen(
                    repository = app.repository,
                    preferences = app.preferences,
                    appSettings = appSettings,
                    onNovelClick = { novelId -> navController.navigate("novel/$novelId") },
                    onBrowseClick = {
                        navController.navigate(BottomTab.Browse.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
            composable(BottomTab.Updates.route) {
                UpdatesScreen(
                    repository = app.repository,
                    onOpenReader = { novelId, chapterId -> navController.navigate("reader/$novelId/$chapterId") },
                    onNovelClick = { novelId -> navController.navigate("novel/$novelId") }
                )
            }
            composable(BottomTab.History.route) {
                HistoryScreen(
                    repository = app.repository,
                    onOpenReader = { novelId, chapterId -> navController.navigate("reader/$novelId/$chapterId") },
                    onNovelClick = { novelId -> navController.navigate("novel/$novelId") }
                )
            }
            composable(BottomTab.Browse.route) {
                BrowseScreen(
                    repository = app.repository,
                    onOpenSource = { sourceId, latest ->
                        val encoded = java.net.URLEncoder.encode(sourceId, "UTF-8")
                        navController.navigate("source/$encoded?latest=$latest")
                    },
                    onGlobalSearch = { navController.navigate("global_search") }
                )
            }
            composable("global_search") {
                GlobalSearchScreen(
                    repository = app.repository,
                    onBack = { navController.popBackStack() },
                    onNovelClick = { novelId -> navController.navigate("novel/$novelId") }
                )
            }
            composable(
                route = "source/{sourceId}?latest={latest}",
                arguments = listOf(
                    navArgument("sourceId") { type = NavType.StringType },
                    navArgument("latest") { type = NavType.BoolType; defaultValue = false }
                )
            ) { entry ->
                val rawId = entry.arguments?.getString("sourceId") ?: return@composable
                val sourceId = java.net.URLDecoder.decode(rawId, "UTF-8")
                val latest = entry.arguments?.getBoolean("latest") ?: false
                SourceCatalogScreen(
                    sourceId = sourceId,
                    startWithLatest = latest,
                    repository = app.repository,
                    onBack = { navController.popBackStack() },
                    onNovelClick = { novelId -> navController.navigate("novel/$novelId") }
                )
            }
            composable(BottomTab.More.route) {
                MoreScreen(
                    repository = app.repository,
                    preferences = app.preferences,
                    appSettings = appSettings,
                    onOpenCategories = { navController.navigate("categories") },
                    onOpenDownloads = { navController.navigate("downloads") },
                    onOpenSettings = { navController.navigate("settings") }
                )
            }
            composable("categories") {
                CategoriesScreen(
                    repository = app.repository,
                    onBack = { navController.popBackStack() }
                )
            }
            composable("downloads") {
                DownloadsScreen(
                    repository = app.repository,
                    onBack = { navController.popBackStack() },
                    onOpenReader = { nId, cId -> navController.navigate("reader/$nId/$cId") }
                )
            }
            composable("settings") {
                SettingsScreen(
                    repository = app.repository,
                    preferences = app.preferences,
                    appSettings = appSettings,
                    onBack = { navController.popBackStack() },
                    onOpenCategories = { navController.navigate("categories") },
                    onOpenDownloads = { navController.navigate("downloads") }
                )
            }
            composable(
                route = "novel/{novelId}",
                arguments = listOf(navArgument("novelId") { type = NavType.LongType })
            ) { entry ->
                val novelId = entry.arguments?.getLong("novelId") ?: return@composable
                NovelDetailScreen(
                    novelId = novelId,
                    repository = app.repository,
                    appSettings = appSettings,
                    onBack = { navController.popBackStack() },
                    onOpenReader = { nId, cId -> navController.navigate("reader/$nId/$cId") },
                    onSwitchNovel = { newId -> navController.navigate("novel/$newId") }
                )
            }
            composable(
                route = "reader/{novelId}/{chapterId}",
                arguments = listOf(
                    navArgument("novelId") { type = NavType.LongType },
                    navArgument("chapterId") { type = NavType.LongType }
                )
            ) { entry ->
                val novelId = entry.arguments?.getLong("novelId") ?: return@composable
                val chapterId = entry.arguments?.getLong("chapterId") ?: return@composable
                ReaderScreen(
                    novelId = novelId,
                    initialChapterId = chapterId,
                    repository = app.repository,
                    preferences = app.preferences,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
