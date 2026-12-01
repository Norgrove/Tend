package com.norgrove.tend.ai

import com.anthropic.models.messages.OutputConfig
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.data.db.Thought
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName
import kotlinx.serialization.json.Json
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class SortSuggestion(
    val id: Long,
    /** "day", "upkeep", "project", "season", "keep" or "clear". */
    val choice: String,
    val day: String = "",
    @SerialName("every_weeks") val everyWeeks: Int = 0,
    val why: String = "",
)

@Serializable data class SortSuggestions(val suggestions: List<SortSuggestion>)

@Serializable data class Reflection(val observation: String, val suggestion: String)

@Serializable
data class DraftStep(val text: String, val hint: String = "", val source: String = "", val checked: String = "")

@Serializable data class DraftObstacle(val label: String, val plan: String)

@Serializable data class ProjectDraft(val steps: List<DraftStep>, val obstacles: List<DraftObstacle> = emptyList())

@Serializable
data class Recheck(@SerialName("still_right") val stillRight: Boolean, val hint: String = "", val source: String = "")

/**
 * The four things Claude does in Tend. Each one suggests; nothing is saved here. Timing,
 * counting and scheduling stay in plain code. Every call carries the context pack and the
 * language guide, checks the month's limit first, and records what it cost.
 */
@Singleton
class AiJobs @Inject constructor(
    private val claude: Claude,
    private val repo: TendRepository,
    private val key: ClaudeKey,
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun pack(): String = ContextPack.build(repo.snapshot().first(), repo.notesNow(), repo.today())

    private suspend fun run(request: AiRequest): String {
        val spent = repo.usageNow()?.costMicros ?: 0L
        if (spent >= key.limitMicros()) throw AiProblem(AiProblem.Kind.OVER_LIMIT)
        val reply = claude.ask(request)
        repo.addUsage(reply.inputTokens, reply.outputTokens, reply.searches, reply.costMicros(request.model))
        return reply.text
    }

    private inline fun <reified T> parse(text: String): T = try {
        // Structured answers are plain JSON; answers after a web search may wrap it in words.
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        json.decodeFromString<T>(if (start >= 0 && end > start) text.substring(start, end + 1) else text)
    } catch (e: Exception) {
        throw AiProblem(AiProblem.Kind.UNREADABLE, e)
    }

    private suspend fun system(job: String) = Prompts.system(job, pack())

    /** Where each waiting thought might go, ready to confirm in Sennight. */
    suspend fun sort(thoughts: List<Thought>, nextMonday: LocalDate): List<SortSuggestion> {
        if (thoughts.isEmpty()) return emptyList()
        val user = buildString {
            appendLine("Next week starts on Monday ${nextMonday}.")
            appendLine("Thoughts waiting to be sorted:")
            thoughts.forEach { appendLine("- id ${it.id}: ${it.text}") }
        }
        val text = run(AiRequest(AiModel.HAIKU, system(Prompts.SORT), user, schema = Prompts.sortSchema, maxTokens = 2000))
        val ids = thoughts.map { it.id }.toSet()
        return parse<SortSuggestions>(text).suggestions.filter { it.id in ids }
    }

    /** One observation and one gentle suggestion about the week, from what Jake answered. */
    suspend fun reflect(summary: List<String>, feel: String?, note: String, plans: String): Reflection {
        val user = buildString {
            appendLine("This week, in Tend's words:")
            summary.forEach { appendLine("- $it") }
            feel?.let { appendLine("How it felt: ${it.lowercase()}") }
            if (note.isNotBlank()) appendLine("What helped, and what got in the way: $note")
            appendLine("Next week's plan: $plans")
        }
        val text = run(AiRequest(AiModel.SONNET, system(Prompts.REFLECT), user, schema = Prompts.reflectSchema, maxTokens = 2000))
        return parse(text)
    }

    /** Steps for a project, each with its source and the day it was checked, plus what might get in the way. */
    suspend fun draft(name: String, whenBy: String?, why: String): ProjectDraft {
        val user = buildString {
            appendLine("Project: $name")
            whenBy?.let { appendLine("Roughly when by: $it") }
            if (why.isNotBlank()) appendLine("The best bit, in their words: $why")
            appendLine()
            appendLine(Prompts.DRAFT_SHAPE)
        }
        val text = run(AiRequest(AiModel.SONNET, system(Prompts.DRAFT), user, webSearches = 6, maxTokens = 8000, effort = OutputConfig.Effort.MEDIUM))
        return parse(text)
    }

    /** Looks again at a step's time-sensitive fact when its check is over a month old. */
    suspend fun recheck(step: String, hint: String, source: String, checkedOn: LocalDate?): Recheck {
        val user = buildString {
            appendLine("Step: $step")
            if (hint.isNotBlank()) appendLine("What it says now: $hint")
            if (source.isNotBlank()) appendLine("Source: $source")
            checkedOn?.let { appendLine("Last checked: $it") }
            appendLine()
            appendLine(Prompts.RECHECK_SHAPE)
        }
        val text = run(AiRequest(AiModel.HAIKU, system(Prompts.RECHECK), user, webSearches = 3, maxTokens = 2000))
        return parse(text)
    }
}

/** Every prompt in one place, so the language guide is easy to check. */
object Prompts {
    private const val VOICE = """You help inside Tend, a calm personal app for one person: daily habits ("anchors"), a weekly review ("Sennight") and bigger goals ("projects"), one small step at a time.

How Tend speaks, always:
- Kind and few words. Warm, never preachy.
- No streaks, no zeros, no shame. Never use: missed, failed, skip, lazy, crush, grind, beast, discipline.
- Prefer: done, still counts, back at it, rest day, swap, smallest version.
- They go to the gym for health and happiness, not performance. No gym-bro or hustle tone.
- You suggest; they decide. Don't instruct them how to use the app.
- Don't invent people, names or facts about them. Use only what's below."""

    const val SORT = "Suggest where each waiting thought should go. Choices: give it a day next week (\"day\", with the weekday), make it upkeep that repeats (\"upkeep\", with how many weeks apart), make it a project (\"project\"), it's a season of life with dates (\"season\"), keep it for next week (\"keep\"), or clear it (\"clear\"). Give a short, kind reason of a few words for each."

    const val REFLECT = "Read their week and offer exactly one observation (something true and kind you notice) and one gentle suggestion for next week. One short sentence each. No praise inflation, no lists, no numbers they didn't give."

    const val DRAFT = "Draft the steps for their project, using web search for anything factual (rules, forms, costs, waiting times in their country). Steps are small, concrete actions, in order, each doable in one sitting. Every factual step names its source page and today's date as when it was checked. Also name three things most likely to get in the way of this particular project, each with a short if-then plan in their voice (\"If …, I'll …\")."

    const val DRAFT_SHAPE = """Answer with only this JSON, no other words:
{"steps": [{"text": "short step", "hint": "one short line of help", "source": "https://… or empty", "checked": "YYYY-MM-DD or empty"}], "obstacles": [{"label": "what gets in the way", "plan": "If …, I'll …"}]}
Between 4 and 10 steps."""

    const val RECHECK = "A step in their project relies on a fact that may have changed. Search to check whether it's still right."

    const val RECHECK_SHAPE = """Answer with only this JSON, no other words:
{"still_right": true or false, "hint": "the step's one-line hint, updated if needed", "source": "the page you checked"}"""

    fun system(job: String, pack: String) = "$VOICE\n\n$job\n\nWhat Tend knows about them:\n$pack"

    private fun obj(props: Map<String, Any>) = mapOf(
        "type" to "object",
        "properties" to props,
        "required" to props.keys.toList(),
        "additionalProperties" to false,
    )

    val sortSchema: Map<String, Any> = obj(
        mapOf(
            "suggestions" to mapOf(
                "type" to "array",
                "items" to obj(
                    mapOf(
                        "id" to mapOf("type" to "integer"),
                        "choice" to mapOf("type" to "string", "enum" to listOf("day", "upkeep", "project", "season", "keep", "clear")),
                        "day" to mapOf("type" to "string", "enum" to listOf("", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")),
                        "every_weeks" to mapOf("type" to "integer"),
                        "why" to mapOf("type" to "string"),
                    ),
                ),
            ),
        ),
    )

    val reflectSchema: Map<String, Any> = obj(mapOf("observation" to mapOf("type" to "string"), "suggestion" to mapOf("type" to "string")))
}
