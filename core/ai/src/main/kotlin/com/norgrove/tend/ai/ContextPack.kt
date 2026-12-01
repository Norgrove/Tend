package com.norgrove.tend.ai

import com.norgrove.tend.data.TendSnapshot
import com.norgrove.tend.data.db.NoteAboutMe
import com.norgrove.tend.data.toSpec
import com.norgrove.tend.rules.Copy
import com.norgrove.tend.rules.DayType
import com.norgrove.tend.rules.ProjectState
import com.norgrove.tend.rules.Projects
import com.norgrove.tend.rules.Seasons
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * The short context pack every Claude call carries, built from the database. Claude remembers
 * nothing between calls: this is all it knows. Jake can read it in Settings, exactly as sent.
 * It never includes the activity log, wake times or thoughts beyond the one in hand.
 */
object ContextPack {
    fun build(snap: TendSnapshot, notes: List<NoteAboutMe>, today: LocalDate): String = buildString {
        appendLine("Today is ${Copy.weekday(today.dayOfWeek)} ${Copy.dayMonth(today)} ${today.year}.")
        appendLine()
        appendLine("The usual week:")
        val pattern = snap.week.associateBy { it.weekday }
        DayOfWeek.entries.forEach { d ->
            val p = pattern[d.value]
            val kind = when (p?.type) {
                DayType.OFFICE -> "office day" + (p.fixedWake?.let { ", up at ${Copy.time(it)}" } ?: "") + (p.commute?.let { ", ${it.lowercase()} in" } ?: "")
                DayType.HOME -> "home day"
                else -> "weekend"
            }
            appendLine("- ${Copy.weekday(d)}: $kind")
        }
        appendLine("Home days aim to be up by ${Copy.time(snap.ramp.homeTarget)}.")
        val seasons = snap.seasonSpecs().filter { !it.end.isBefore(today) }
        if (seasons.isNotEmpty()) {
            appendLine()
            appendLine("Seasons coming up:")
            seasons.forEach { appendLine("- ${it.name} (${it.kind.label.lowercase()}): ${Seasons.when_(it)} ${it.start.year}" + if (it.confirmed) "" else ", not settled yet") }
        }
        val projects = snap.projects.filter { it.state == ProjectState.ACTIVE || it.state == ProjectState.WAITING }
        if (projects.isNotEmpty()) {
            appendLine()
            appendLine("Projects on the go:")
            projects.forEach { p ->
                val label = Projects.targetLabel(p.toSpec(), snap.seasonSpecs(), today)?.let { " ($it)" } ?: ""
                appendLine("- ${p.name}$label")
            }
        }
        if (notes.isNotEmpty()) {
            appendLine()
            appendLine("Notes from ${snap.profile?.name ?: "them"}:")
            notes.forEach { appendLine("- ${it.text}") }
        }
    }.trim()
}
