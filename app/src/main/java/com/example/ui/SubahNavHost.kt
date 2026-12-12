package com.example.ui

import android.app.Application
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.model.SupportedApp
import com.example.ui.components.ExportBottomSheet
import com.example.ui.screens.AllLogsScreen
import com.example.ui.screens.AppLogsScreen
import com.example.ui.screens.ApplicationsScreen
import com.example.ui.screens.ConversationDetailScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LiveCaptureScreen
import com.example.ui.screens.ManageSendersScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.viewmodel.ConversationDetailViewModel
import com.example.ui.viewmodel.DashboardViewModel
import com.example.ui.viewmodel.ExportScope
import com.example.ui.viewmodel.ExportViewModel
import com.example.ui.viewmodel.LiveCaptureViewModel
import com.example.ui.viewmodel.LogsViewModel
import com.example.ui.viewmodel.ManageSendersViewModel
import com.example.ui.viewmodel.SettingsViewModel
import com.example.ui.viewmodel.SubahViewModelFactory
import kotlinx.coroutines.launch

object SubahRoutes {
    const val DASHBOARD = "dashboard"
    const val APPLICATIONS = "applications"
    const val ALL_LOGS = "all_logs"
    const val MANAGE_SENDERS = "manage_senders"
    const val SETTINGS = "settings"
    const val APP_LOGS = "app_logs/{packageName}"
    const val CONVERSATION_DETAIL = "conversation_detail/{conversationId}"
    const val LIVE_CAPTURE = "live_capture"

    fun appLogsRoute(app: SupportedApp) = "app_logs/${app.packageName}"
    fun conversationDetailRoute(conversationId: Long) = "conversation_detail/$conversationId"
}

private data class BottomNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val bottomNavItems = listOf(
    BottomNavItem(
        route = SubahRoutes.DASHBOARD,
        label = "Dashboard",
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_dashboard"
    ),
    BottomNavItem(
        route = SubahRoutes.APPLICATIONS,
        label = "Apps",
        selectedIcon = Icons.Filled.AccountTree,
        unselectedIcon = Icons.Outlined.AccountTree,
        testTag = "nav_applications"
    ),
    BottomNavItem(
        route = SubahRoutes.ALL_LOGS,
        label = "All Logs",
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_all_logs"
    ),
    BottomNavItem(
        route = SubahRoutes.MANAGE_SENDERS,
        label = "Senders",
        selectedIcon = Icons.Filled.People,
        unselectedIcon = Icons.Outlined.People,
        testTag = "nav_manage_senders"
    ),
    BottomNavItem(
        route = SubahRoutes.SETTINGS,
        label = "Settings",
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
)

@Composable
fun SubahCatcherRoot(
    settingsViewModel: SettingsViewModel
) {
    val application = LocalContext.current.applicationContext as Application
    val factory = remember(application) { SubahViewModelFactory(application) }

    val dashboardViewModel: DashboardViewModel = viewModel(factory = factory)
    val logsViewModel: LogsViewModel = viewModel(factory = factory)
    val manageSendersViewModel: ManageSendersViewModel = viewModel(factory = factory)
    val liveCaptureViewModel: LiveCaptureViewModel = viewModel(factory = factory)
    val exportViewModel: ExportViewModel = viewModel(factory = factory)

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var exportSheetScope by remember { mutableStateOf<ExportScope?>(null) }

    LaunchedEffect(Unit) {
        exportViewModel.exportMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val topLevelRoutes = remember { bottomNavItems.map { it.route }.toSet() }
    val showBottomBar = currentDestination?.route in topLevelRoutes

    exportSheetScope?.let { scope ->
        val extraScopes = buildList {
            add(ExportScope.AllLogs)
            add(ExportScope.AppOnly(SupportedApp.WHATSAPP))
            add(ExportScope.AppOnly(SupportedApp.MESSENGER))
            add(ExportScope.AppOnly(SupportedApp.INSTAGRAM))
            if (scope is ExportScope.GroupOnly || scope is ExportScope.SenderOnly) {
                add(0, scope)
            }
        }
        ExportBottomSheet(
            exportViewModel = exportViewModel,
            initialScope = scope,
            availableScopes = extraScopes,
            onDismiss = { exportSheetScope = null }
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = if (showBottomBar) {
            WindowInsets.statusBars
        } else {
            WindowInsets(0, 0, 0, 0)
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    bottomNavItems.forEach { item ->
                        val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label
                                )
                            },
                            label = {
                                Text(
                                    text = item.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag(item.testTag)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = SubahRoutes.DASHBOARD,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(SubahRoutes.DASHBOARD) {
                DashboardScreen(
                    viewModel = dashboardViewModel,
                    onOpenAppLogs = { app ->
                        navController.navigate(SubahRoutes.appLogsRoute(app))
                    },
                    onOpenLiveCapture = {
                        navController.navigate(SubahRoutes.LIVE_CAPTURE)
                    },
                    onOpenConversation = { convId ->
                        navController.navigate(SubahRoutes.conversationDetailRoute(convId))
                    },
                    onOpenExport = { exportSheetScope = ExportScope.AllLogs },
                    onOpenManageSenders = {
                        navController.navigate(SubahRoutes.MANAGE_SENDERS) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }

            composable(SubahRoutes.APPLICATIONS) {
                ApplicationsScreen(
                    viewModel = logsViewModel,
                    onOpenAppLogs = { app ->
                        navController.navigate(SubahRoutes.appLogsRoute(app))
                    },
                    onOpenConversation = { convId ->
                        navController.navigate(SubahRoutes.conversationDetailRoute(convId))
                    }
                )
            }

            composable(SubahRoutes.ALL_LOGS) {
                AllLogsScreen(
                    viewModel = logsViewModel,
                    onOpenConversation = { convId ->
                        navController.navigate(SubahRoutes.conversationDetailRoute(convId))
                    },
                    onOpenExport = { scope -> exportSheetScope = scope }
                )
            }

            composable(SubahRoutes.MANAGE_SENDERS) {
                ManageSendersScreen(
                    viewModel = manageSendersViewModel,
                    onExportSender = { scope -> exportSheetScope = scope }
                )
            }

            composable(SubahRoutes.SETTINGS) {
                SettingsScreen(
                    viewModel = settingsViewModel,
                    onOpenManageSenders = {
                        navController.navigate(SubahRoutes.MANAGE_SENDERS) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenExport = { scope -> exportSheetScope = scope },
                    onShowMessage = { msg ->
                        coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                    }
                )
            }

            composable(
                route = SubahRoutes.APP_LOGS,
                arguments = listOf(navArgument("packageName") { type = NavType.StringType })
            ) { backStackEntry ->
                val pkg = backStackEntry.arguments?.getString("packageName")
                val app = SupportedApp.fromPackageName(pkg) ?: SupportedApp.WHATSAPP
                AppLogsScreen(
                    supportedApp = app,
                    viewModel = logsViewModel,
                    onBack = { navController.popBackStack() },
                    onOpenConversation = { convId ->
                        navController.navigate(SubahRoutes.conversationDetailRoute(convId))
                    },
                    onExportApp = { scope -> exportSheetScope = scope }
                )
            }

            composable(
                route = SubahRoutes.CONVERSATION_DETAIL,
                arguments = listOf(navArgument("conversationId") { type = NavType.LongType })
            ) { backStackEntry ->
                val convId = backStackEntry.arguments?.getLong("conversationId") ?: 0L
                val convFactory = remember(application, convId) {
                    SubahViewModelFactory(application, conversationId = convId)
                }
                val convViewModel: ConversationDetailViewModel = viewModel(factory = convFactory)
                ConversationDetailScreen(
                    viewModel = convViewModel,
                    onBack = { navController.popBackStack() },
                    onExportGroup = { scope -> exportSheetScope = scope }
                )
            }

            composable(SubahRoutes.LIVE_CAPTURE) {
                LiveCaptureScreen(
                    viewModel = liveCaptureViewModel,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
