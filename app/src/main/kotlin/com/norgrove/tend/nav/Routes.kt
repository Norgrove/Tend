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

@Serializable data class ProjectRoute(val projectId: Long) : NavKey

/** A new project, optionally named from a thought. */
@Serializable data class ProjectSetupRoute(val prefill: String? = null) : NavKey

/** A season: new when [seasonId] is 0, optionally named from a thought. */
@Serializable data class SeasonRoute(val seasonId: Long = 0L, val prefill: String? = null) : NavKey

@Serializable data object ClaudeRoute : NavKey

/** Kept thoughts: the grid, or one thought open when [openId] isn't 0. */
@Serializable data class ThoughtsRoute(val openId: Long = 0L) : NavKey
