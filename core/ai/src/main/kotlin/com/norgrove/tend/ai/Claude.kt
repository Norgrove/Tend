package com.norgrove.tend.ai

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.errors.AnthropicIoException
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.errors.RateLimitException
import com.anthropic.errors.UnauthorizedException
import com.anthropic.models.messages.JsonOutputFormat
import com.anthropic.models.messages.MessageCreateParams
import com.anthropic.models.messages.OutputConfig
import com.anthropic.models.messages.StopReason
import com.anthropic.models.messages.WebSearchTool20250305
import com.anthropic.models.messages.WebSearchTool20260209
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** The two models the architecture names: Haiku for quick sorting and rechecks, Sonnet for drafts and reflections. */
enum class AiModel(val id: String, val inPerMillion: Double, val outPerMillion: Double) {
    HAIKU("claude-haiku-5-5", 0.10, 0.50),
    SONNET("claude-sonnet-5-5", 2.00, 10.00),
}

/** One request: a system prompt, the user's turn, and the shape of the answer. */
data class AiRequest(
    val model: AiModel,
    val system: String,
    val user: String,
    /** A JSON schema for the answer, or null when the answer is JSON asked for in words (web search calls). */
    val schema: Map<String, Any>? = null,
    val webSearches: Int = 0,
    val maxTokens: Long = 4000,
    val effort: OutputConfig.Effort = OutputConfig.Effort.LOW,
)

data class AiReply(val text: String, val inputTokens: Long, val outputTokens: Long, val searches: Long) {
    /** In millionths of a dollar: tokens at the model's price, plus $10 per 1,000 searches. */
    fun costMicros(model: AiModel): Long =
        (inputTokens * model.inPerMillion + outputTokens * model.outPerMillion + searches * 10_000).toLong()
}

/** Why a call didn't work, in words Tend can show. Nothing changes when one fails. */
class AiProblem(val kind: Kind, cause: Throwable? = null) : Exception(kind.name, cause) {
    enum class Kind(val line: String) {
        NO_KEY("Add your Claude key in Settings first."),
        BAD_KEY("Claude didn't accept that key. Check it in Settings."),
        BUSY("Claude's busy just now. Try again in a minute."),
        OFFLINE("Couldn't reach Claude. Nothing's changed."),
        DECLINED("Claude couldn't help with that one."),
        UNREADABLE("Claude's answer didn't come through clearly. Try again."),
        OVER_LIMIT("Claude's done for this month, to keep within your limit."),
    }
}

/** The way out to Claude. A fake stands in for it in tests, so nothing there touches the network. */
interface Claude {
    suspend fun ask(request: AiRequest): AiReply
}

/** The real thing: the Anthropic SDK, straight from the phone to the Claude API. */
@Singleton
class AnthropicClaude internal constructor(private val keyOf: () -> String?, private val baseUrl: String?) : Claude {
    @Inject constructor(key: ClaudeKey) : this({ key.read() }, null)

    private var client: AnthropicClient? = null
    private var clientKey: String? = null

    private fun client(): AnthropicClient {
        val k = keyOf() ?: throw AiProblem(AiProblem.Kind.NO_KEY)
        if (client == null || clientKey != k) {
            client = AnthropicOkHttpClient.builder().apiKey(k).apply { baseUrl?.let { baseUrl(it) } }.maxRetries(1).build()
            clientKey = k
        }
        return client!!
    }

    override suspend fun ask(request: AiRequest): AiReply = withContext(Dispatchers.IO) {
        val b = MessageCreateParams.builder()
            .model(request.model.id)
            .maxTokens(request.maxTokens)
            .system(request.system)
            .addUserMessage(request.user)
        val output = OutputConfig.builder().effort(request.effort)
        request.schema?.let { schema ->
            val s = JsonOutputFormat.Schema.builder()
            schema.forEach { (k, v) -> s.putAdditionalProperty(k, JsonValue.from(v)) }
            output.format(JsonOutputFormat.builder().schema(s.build()).build())
        }
        b.outputConfig(output.build())
        if (request.model == AiModel.SONNET) {
            // If Sonnet declines on a safety category, the API routes the request to a suitable model instead.
            b.putAdditionalHeader("anthropic-beta", "server-side-fallback-2026-07-01")
            b.putAdditionalBodyProperty("fallbacks", JsonValue.from("default"))
        }
        if (request.webSearches > 0) {
            // Sonnet takes the newer search with filtering; Haiku the basic one.
            if (request.model == AiModel.SONNET) {
                b.addTool(WebSearchTool20260209.builder().maxUses(request.webSearches.toLong()).build())
            } else {
                b.addTool(WebSearchTool20250305.builder().maxUses(request.webSearches.toLong()).build())
            }
        }
        val message = try {
            client().messages().create(b.build())
        } catch (e: UnauthorizedException) {
            throw AiProblem(AiProblem.Kind.BAD_KEY, e)
        } catch (e: RateLimitException) {
            throw AiProblem(AiProblem.Kind.BUSY, e)
        } catch (e: AnthropicServiceException) {
            throw AiProblem(if (e.statusCode() >= 500) AiProblem.Kind.BUSY else AiProblem.Kind.UNREADABLE, e)
        } catch (e: AnthropicIoException) {
            throw AiProblem(AiProblem.Kind.OFFLINE, e)
        }
        if (message.stopReason().orElse(null) == StopReason.REFUSAL) throw AiProblem(AiProblem.Kind.DECLINED)
        // With web search the answer is the last text block, after the searches and their results.
        val text = message.content().mapNotNull { it.text().orElse(null)?.text() }.lastOrNull { it.isNotBlank() }
            ?: throw AiProblem(AiProblem.Kind.UNREADABLE)
        val usage = message.usage()
        val searches = usage.serverToolUse().map { it.webSearchRequests() }.orElse(0L)
        AiReply(text, usage.inputTokens(), usage.outputTokens(), searches)
    }
}
