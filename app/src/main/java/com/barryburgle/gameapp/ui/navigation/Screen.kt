package com.barryburgle.gameapp.ui.navigation

sealed class Screen(val route: String) {
    object InputScreen : Screen("sessions")
    object OutputScreen : Screen("dashboard")
    object RadarScreen : Screen("radar")
    object StatsScreen : Screen("stats")
    object ToolScreen : Screen("settings")
}
