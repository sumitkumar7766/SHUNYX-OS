package com.shunyx.os.navigation

import android.app.Activity
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.shunyx.os.AppContainer
import com.shunyx.os.domain.command.TerminalAction
import com.shunyx.os.domain.command.TerminalDestination
import com.shunyx.os.domain.model.SystemPermissionType
import com.shunyx.os.domain.model.UserPreferences
import com.shunyx.os.feature.apps.AppsModalHost
import com.shunyx.os.feature.apps.AppsScreen
import com.shunyx.os.feature.files.FilesScreen
import com.shunyx.os.feature.apps.AppsTab
import com.shunyx.os.feature.apps.AppsViewModel
import com.shunyx.os.feature.controls.ControlCenterScreen
import com.shunyx.os.feature.controls.ControlCenterViewModel
import com.shunyx.os.feature.home.HomeScreen
import com.shunyx.os.feature.home.HomeViewModel
import com.shunyx.os.feature.hud.CyberHudScreen
import com.shunyx.os.feature.hud.CyberHudViewModel
import com.shunyx.os.feature.notifications.NotificationsScreen
import com.shunyx.os.feature.notifications.NotificationsViewModel
import com.shunyx.os.feature.security.PerformanceScreen
import com.shunyx.os.feature.security.RecoveryCenterScreen
import com.shunyx.os.feature.security.SecurityDashboardScreen
import com.shunyx.os.feature.security.SecurityViewModel
import com.shunyx.os.feature.settings.AboutScreen
import com.shunyx.os.feature.settings.SettingsScreen
import com.shunyx.os.feature.settings.SettingsViewModel
import com.shunyx.os.feature.system.SystemStatusScreen
import com.shunyx.os.feature.terminal.TerminalScreen
import com.shunyx.os.feature.terminal.TerminalViewModel
import com.shunyx.os.ui.components.Cyber3DBackdrop
import com.shunyx.os.ui.components.CyberBottomBar
import com.shunyx.os.ui.components.CyberButton
import com.shunyx.os.ui.components.CyberKeyboard
import com.shunyx.os.ui.components.CyberKeyboardController
import com.shunyx.os.ui.components.LocalCyberKeyboardController
import com.shunyx.os.ui.components.CyberNavDestinationItem
import com.shunyx.os.ui.components.MatrixBackground
import com.shunyx.os.ui.components.ProvideCyberHaptics

@Composable
fun ShunyxRootApp(
    container: AppContainer,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    val preferences by container.settingsRepository.preferencesFlow
        .collectAsStateWithLifecycle(initialValue = UserPreferences())
    val statusSnapshot by container.systemStatusRepository.statusFlow
        .collectAsStateWithLifecycle()

    val view = LocalView.current
    LaunchedEffect(preferences.immersiveModeEnabled, view) {
        val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (preferences.immersiveModeEnabled) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val topLevelNavItems = remember {
        listOf(
            CyberNavDestinationItem(Screen.Home.route, "Core", Icons.Outlined.Home),
            CyberNavDestinationItem(Screen.Terminal.route, "Term", Icons.Outlined.Terminal),
            CyberNavDestinationItem(Screen.CyberHud.route, "HUD", Icons.Outlined.MonitorHeart),
            CyberNavDestinationItem(Screen.ControlCenter.route, "Ctrl", Icons.Outlined.Tune),
            CyberNavDestinationItem(Screen.Settings.route, "Sets", Icons.Outlined.Settings)
        )
    }

    val topLevelRoutes = remember(topLevelNavItems) {
        topLevelNavItems.map { it.route }.toSet()
    }
    val showBottomBar = currentRoute == null || currentRoute in topLevelRoutes

    val navigateToTopLevel: (String) -> Unit = remember(navController) {
        { targetRoute ->
            navController.navigate(targetRoute) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val homeViewModel: HomeViewModel = viewModel(
        factory = remember(container) {
            HomeViewModel.Factory(
                systemStatusRepository = container.systemStatusRepository,
                settingsRepository = container.settingsRepository,
                managedAppRepository = container.managedAppRepository,
                discoveryRepository = container.discoveryRepository
            )
        }
    )

    val appsViewModel: AppsViewModel = viewModel(
        factory = remember(container) {
            AppsViewModel.Factory(
                discoveryRepository = container.discoveryRepository,
                managedAppRepository = container.managedAppRepository,
                aliasRepository = container.aliasRepository,
                settingsRepository = container.settingsRepository,
                pinAuthManager = container.pinAuthenticationManager,
                importUseCase = container.appImportUseCase,
                launchUseCase = container.launchAppUseCase,
                securityUseCase = container.manageAppSecurityUseCase
            )
        }
    )

    val terminalViewModel: TerminalViewModel = viewModel(
        factory = remember(container) {
            TerminalViewModel.Factory(
                commandEngine = container.commandEngine,
                systemStatusRepository = container.systemStatusRepository,
                systemControlRepository = container.systemControlRepository,
                settingsRepository = container.settingsRepository,
                discoveryRepository = container.discoveryRepository,
                managedAppRepository = container.managedAppRepository,
                aliasRepository = container.aliasRepository,
                pinAuthManager = container.pinAuthenticationManager
            )
        }
    )

    val cyberHudViewModel: CyberHudViewModel = viewModel(
        factory = remember(container) {
            CyberHudViewModel.Factory(
                systemStatusRepository = container.systemStatusRepository,
                systemControlRepository = container.systemControlRepository,
                settingsRepository = container.settingsRepository
            )
        }
    )

    val controlCenterViewModel: ControlCenterViewModel = viewModel(
        factory = remember(container) {
            ControlCenterViewModel.Factory(container.systemControlRepository)
        }
    )

    val notificationsViewModel: NotificationsViewModel = viewModel(
        factory = remember(container) {
            NotificationsViewModel.Factory(
                settingsRepository = container.settingsRepository,
                systemControlRepository = container.systemControlRepository,
                discoveryRepository = container.discoveryRepository
            )
        }
    )

    val settingsViewModel: SettingsViewModel = viewModel(
        factory = remember(container) {
            SettingsViewModel.Factory(
                settingsRepository = container.settingsRepository,
                systemStatusRepository = container.systemStatusRepository,
                managedAppRepository = container.managedAppRepository,
                aliasRepository = container.aliasRepository,
                credentialRepository = container.credentialRepository,
                pinAuthManager = container.pinAuthenticationManager
            )
        }
    )

    val securityViewModel: SecurityViewModel = viewModel(
        factory = remember(container) {
            SecurityViewModel.Factory(
                securityEngine = container.securityEngine,
                managedAppRepository = container.managedAppRepository,
                settingsRepository = container.settingsRepository,
                systemControlRepository = container.systemControlRepository,
                permissionAuditManager = container.permissionAuditManager,
                deviceOwnerFeasibilityEvaluator = container.deviceOwnerFeasibilityEvaluator
            )
        }
    )

    val appsUiState by appsViewModel.uiState.collectAsStateWithLifecycle()

    val dispatchTerminalAction: (TerminalAction) -> Unit = remember(
        navigateToTopLevel,
        appsViewModel,
        controlCenterViewModel,
        navController
    ) {
        { action ->
            when (action) {
                is TerminalAction.Navigate -> {
                    when (action.destination) {
                        TerminalDestination.HOME -> navigateToTopLevel(Screen.Home.route)
                        TerminalDestination.APPS -> navigateToTopLevel(Screen.Apps.route)
                        TerminalDestination.CYBER_HUD -> navigateToTopLevel(Screen.CyberHud.route)
                        TerminalDestination.CONTROL_CENTER -> navigateToTopLevel(Screen.ControlCenter.route)
                        TerminalDestination.SETTINGS,
                        TerminalDestination.SETTINGS_SECURITY -> navigateToTopLevel(Screen.Settings.route)
                        TerminalDestination.SYSTEM_STATUS -> navController.navigate(Screen.SystemStatus.route) {
                            launchSingleTop = true
                        }
                        TerminalDestination.NOTIFICATIONS -> navController.navigate(Screen.Notifications.route) {
                            launchSingleTop = true
                        }
                        TerminalDestination.FILES -> navController.navigate(Screen.Files.route) {
                            launchSingleTop = true
                        }
                        TerminalDestination.SECURITY_DASHBOARD -> navController.navigate(Screen.SecurityDashboard.route) {
                            launchSingleTop = true
                        }
                        TerminalDestination.RECOVERY_CENTER -> navController.navigate(Screen.RecoveryCenter.route) {
                            launchSingleTop = true
                        }
                        TerminalDestination.PERFORMANCE_ENGINE -> navController.navigate(Screen.PerformanceEngine.route) {
                            launchSingleTop = true
                        }
                    }
                }
                is TerminalAction.OpenImportSetup -> appsViewModel.openImportFlow(action.app)
                is TerminalAction.OpenImportPicker -> {
                    appsViewModel.onSelectTab(AppsTab.DISCOVER)
                    appsViewModel.onSearchQueryChange(action.matches.firstOrNull()?.appName.orEmpty())
                    navigateToTopLevel(Screen.Apps.route)
                }
                TerminalAction.OpenBulkImport -> appsViewModel.openBulkImport()
                is TerminalAction.LaunchApp -> appsViewModel.requestTerminalLaunch(action.app)
                is TerminalAction.LockApp -> appsViewModel.requestEnableProtection(action.app)
                is TerminalAction.UnlockApp -> appsViewModel.requestDisableProtection(action.app)
                is TerminalAction.RemoveApp -> appsViewModel.requestRemoveApp(action.app)
                is TerminalAction.ChangeAppPin -> appsViewModel.requestChangePin(action.app)
                is TerminalAction.OpenAliasCreator -> appsViewModel.openAliasManager(
                    prefillPackageName = action.targetApp?.packageName,
                    prefillAlias = action.prefillAlias.orEmpty()
                )
                is TerminalAction.SetBrightnessPercent -> {
                    controlCenterViewModel.requestPermissionDialog(SystemPermissionType.WRITE_SETTINGS)
                    navigateToTopLevel(Screen.ControlCenter.route)
                }
                TerminalAction.ToggleDnd -> {
                    controlCenterViewModel.requestPermissionDialog(SystemPermissionType.DND_POLICY_ACCESS)
                    navigateToTopLevel(Screen.ControlCenter.route)
                }
                is TerminalAction.DeleteAlias,
                TerminalAction.ToggleMatrix,
                is TerminalAction.SetVolumePercent,
                TerminalAction.ToggleFlashlight,
                is TerminalAction.OpenSystemSettings -> Unit
            }
        }
    }

    val cyberKeyboardController = remember { CyberKeyboardController() }
    LaunchedEffect(currentRoute) {
        cyberKeyboardController.detach()
    }

    ProvideCyberHaptics(enabled = preferences.hapticFeedbackEnabled) {
        CompositionLocalProvider(LocalCyberKeyboardController provides cyberKeyboardController) {
        Box(modifier = modifier.fillMaxSize()) {
            MatrixBackground(
                enabled = preferences.matrixEnabled,
                powerMode = preferences.matrixPowerMode,
                batterySaverProfile = preferences.batterySaverProfileEnabled
            )
            Cyber3DBackdrop(
                enabled = preferences.matrixEnabled,
                batterySaverProfile = preferences.batterySaverProfileEnabled
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .align(Alignment.TopCenter)
                    .pointerInput(currentRoute) {
                        var totalDrag = 0f
                        detectVerticalDragGestures(
                            onDragStart = { totalDrag = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                if (dragAmount > 0f) {
                                    totalDrag += dragAmount
                                    if (totalDrag > 36f && currentRoute != Screen.ControlCenter.route) {
                                        totalDrag = 0f
                                        navigateToTopLevel(Screen.ControlCenter.route)
                                    }
                                }
                            }
                        )
                    }
            )
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (showBottomBar) {
                        CyberBottomBar(
                            items = topLevelNavItems,
                            currentRoute = currentRoute,
                            onSelect = navigateToTopLevel
                        )
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = Screen.Home.route,
                    enterTransition = {
                        fadeIn(animationSpec = tween(180)) +
                            scaleIn(initialScale = 0.94f, animationSpec = tween(200)) +
                            slideInHorizontally(initialOffsetX = { it / 8 }, animationSpec = tween(200))
                    },
                    exitTransition = {
                        fadeOut(animationSpec = tween(150)) +
                            scaleOut(targetScale = 0.96f, animationSpec = tween(180)) +
                            slideOutHorizontally(targetOffsetX = { -it / 10 }, animationSpec = tween(180))
                    },
                    popEnterTransition = {
                        fadeIn(animationSpec = tween(180)) +
                            scaleIn(initialScale = 0.96f, animationSpec = tween(200))
                    },
                    popExitTransition = {
                        fadeOut(animationSpec = tween(150)) +
                            scaleOut(targetScale = 0.94f, animationSpec = tween(180))
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                        .imePadding()
                ) {
                    composable(Screen.Home.route) {
                        HomeScreen(
                            viewModel = homeViewModel,
                            onNavigate = { route ->
                                if (route in topLevelRoutes) {
                                    navigateToTopLevel(route)
                                } else {
                                    navController.navigate(route) {
                                        launchSingleTop = true
                                    }
                                }
                            },
                            onLaunchApp = appsViewModel::requestLaunch
                        )
                    }

                    composable(Screen.Terminal.route) {
                        TerminalScreen(
                            viewModel = terminalViewModel,
                            onTerminalAction = dispatchTerminalAction
                        )
                    }

                    composable(Screen.Apps.route) {
                        AppsScreen(viewModel = appsViewModel)
                    }

                    composable(Screen.CyberHud.route) {
                        CyberHudScreen(
                            viewModel = cyberHudViewModel,
                            onOpenControlCenter = { navigateToTopLevel(Screen.ControlCenter.route) },
                            onOpenSystemStatus = {
                                navController.navigate(Screen.SystemStatus.route) { launchSingleTop = true }
                            },
                            onOpenNotifications = {
                                navController.navigate(Screen.Notifications.route) { launchSingleTop = true }
                            }
                        )
                    }

                    composable(Screen.ControlCenter.route) {
                        ControlCenterScreen(
                            viewModel = controlCenterViewModel,
                            onOpenNotifications = {
                                navController.navigate(Screen.Notifications.route) { launchSingleTop = true }
                            }
                        )
                    }

                    composable(Screen.SystemStatus.route) {
                        SystemStatusScreen(
                            viewModel = cyberHudViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Screen.Notifications.route) {
                        NotificationsScreen(
                            viewModel = notificationsViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Screen.Files.route) {
                        FilesScreen(
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Screen.Settings.route) {
                        SettingsScreen(
                            viewModel = settingsViewModel,
                            onOpenAbout = {
                                navController.navigate(Screen.About.route) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenBulkImport = appsViewModel::openBulkImport,
                            onOpenAliasManager = { appsViewModel.openAliasManager() },
                            onClearTerminalHistory = terminalViewModel::clearTerminal,
                            onOpenControlCenter = { navigateToTopLevel(Screen.ControlCenter.route) },
                            onOpenNotifications = {
                                navController.navigate(Screen.Notifications.route) { launchSingleTop = true }
                            },
                            onOpenSecurityDashboard = {
                                navController.navigate(Screen.SecurityDashboard.route) { launchSingleTop = true }
                            },
                            onOpenRecoveryCenter = {
                                navController.navigate(Screen.RecoveryCenter.route) { launchSingleTop = true }
                            },
                            onOpenPerformanceEngine = {
                                navController.navigate(Screen.PerformanceEngine.route) { launchSingleTop = true }
                            }
                        )
                    }

                    composable(Screen.SecurityDashboard.route) {
                        SecurityDashboardScreen(
                            viewModel = securityViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenRecovery = {
                                navController.navigate(Screen.RecoveryCenter.route) { launchSingleTop = true }
                            },
                            onOpenPerformance = {
                                navController.navigate(Screen.PerformanceEngine.route) { launchSingleTop = true }
                            }
                        )
                    }

                    composable(Screen.RecoveryCenter.route) {
                        RecoveryCenterScreen(
                            viewModel = securityViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenAppsManager = { navigateToTopLevel(Screen.Apps.route) }
                        )
                    }

                    composable(Screen.PerformanceEngine.route) {
                        PerformanceScreen(
                            viewModel = securityViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Screen.About.route) {
                        AboutScreen(
                            device = statusSnapshot.device,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }

            cyberKeyboardController.activeTarget?.let { target ->
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    CyberButton(
                        text = "HIDE KEYBOARD",
                        onClick = { cyberKeyboardController.detach() },
                        modifier = Modifier.fillMaxWidth()
                    )
                    CyberKeyboard(
                        onCharacter = target.onCharacter,
                        onBackspace = target.onBackspace,
                        onEnter = target.onEnter
                    )
                }
            }

            AppsModalHost(
                uiState = appsUiState,
                viewModel = appsViewModel
            )
        }
        }
    }
}
