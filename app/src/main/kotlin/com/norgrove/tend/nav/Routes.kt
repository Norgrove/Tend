package com.norgrove.tend.nav

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable data object SetupRoute : NavKey

@Serializable data object MainRoute : NavKey

/** New habit when [anchorId] is 0, otherwise editing that anchor. */
@Serializable data class HabitRoute(val anchorId: Long = 0L) : NavKey

@Serializable data object SettingsRoute : NavKey

@Serializable data object WeekRoute : NavKey

/** New upkeep when [upkeepId] is 0, otherwise editing it. */
@Serializable data class UpkeepRoute(val upkeepId: Long = 0L) : NavKey

@Serializable data object SennightRoute : NavKey
