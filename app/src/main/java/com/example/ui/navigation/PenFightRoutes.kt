package com.example.ui.navigation

/**
 * Type-safe route identifiers for Pen Fight screen navigation.
 */
object PenFightRoutes {
    const val ROUTE_HOME = "home"
    const val ROUTE_ARENA_STAGE = "arena_stage"
    const val ROUTE_RULES = "rules"
    const val ROUTE_PRACTICE = "practice"
    const val ROUTE_SETTINGS = "settings"
    const val ROUTE_SHOP = "shop"
    const val ARG_PEN_ID = "penId"
    const val ROUTE_PEN_DETAILS = "pen_details/{$ARG_PEN_ID}"
    const val ROUTE_LEADERBOARD = "leaderboard"
    const val ROUTE_VICTORY = "victory"
    const val ROUTE_DEFEAT = "defeat"

    fun penDetailsRoute(penId: String): String = "pen_details/$penId"
}
