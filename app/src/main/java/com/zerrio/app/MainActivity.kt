package com.zerrio.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.zerrio.app.data.preferences.AppSettings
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
                pureBlackDarkMode = appSettings.pureBlackDarkMode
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
                NavigationBar {
                    bottomTabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        val m3Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
        val tabRoutes = setOf("library", "updates", "history", "browse", "more")
        NavHost(
            navController = navController,
            startDestination = BottomTab.Library.route,
            modifier = Modifier.padding(innerPadding),
            enterTransition = {
                val fromTab = initialState.destination.route in tabRoutes
                val toTab = targetState.destination.route in tabRoutes
                if (fromTab && toTab) {
                    fadeIn(animationSpec = tween(120))
                } else {
                    fadeIn(animationSpec = tween(180, easing = m3Easing)) +
                        slideInHorizontally(animationSpec = tween(200, easing = m3Easing)) { it / 16 }
                }
            },
            exitTransition = {
                val fromTab = initialState.destination.route in tabRoutes
                val toTab = targetState.destination.route in tabRoutes
                if (fromTab && toTab) {
                    fadeOut(animationSpec = tween(90))
                } else {
                    fadeOut(animationSpec = tween(120))
                }
            },
            popEnterTransition = {
                fadeIn(animationSpec = tween(160, easing = m3Easing))
            },
            popExitTransition = {
                fadeOut(animationSpec = tween(140)) +
                    slideOutHorizontally(animationSpec = tween(180, easing = m3Easing)) { it / 16 }
            }
        ) {
            composable(BottomTab.Library.route) {
                LibraryScreen(
                    repository = app.repository,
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
                    onBack = { navController.popBackStack() },
                    onOpenReader = { nId, cId -> navController.navigate("reader/$nId/$cId") }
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
