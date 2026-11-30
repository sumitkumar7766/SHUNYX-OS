package com.shunyx.os.navigation

sealed class Screen(val route: String) {
    data object Home : Screen("home")
    data object Files : Screen("files")
    data object Terminal : Screen("terminal")
    data object Apps : Screen("apps")
    data object CyberHud : Screen("hud")
    data object ControlCenter : Screen("controls")
    data object SystemStatus : Screen("system_status")
    data object Notifications : Screen("notifications")
    data object Settings : Screen("settings")
    data object SecurityDashboard : Screen("security_dashboard")
    data object RecoveryCenter : Screen("recovery_center")
    data object PerformanceEngine : Screen("performance_engine")
    data object About : Screen("about")
}
