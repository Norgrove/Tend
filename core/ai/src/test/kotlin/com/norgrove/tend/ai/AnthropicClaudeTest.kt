package com.norgrove.tend.ai

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress

/**
 * The real SDK path against a local stand-in for the API: the request Tend sends, and how it
 * reads the reply. No network leaves the machine.
 */
class AnthropicClaudeTest {
    private lateinit var server: HttpServer
    private var status = 200
    private var reply = ""
    private val bodies = mutableListOf<JsonObject>()
    private val betas = mutableListOf<String?>()

    @Before fun start() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/v1/messages") { ex ->
            bodies += Json.parseToJsonElement(ex.requestBody.readBytes().decodeToString()).jsonObject
            betas += ex.requestHeaders.getFirst("anthropic-beta")
            val bytes = reply.toByteArray()
            ex.responseHeaders.add("content-type", "application/json")
            ex.sendResponseHeaders(status, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    @After fun stop() = server.stop(0)

    private fun claude() = AnthropicClaude({ "test-key" }, "http://127.0.0.1:${server.address.port}")

    private fun message(content: String, stop: String = "end_turn", searches: Int = 0) = """
        {"id":"msg_1","type":"message","role":"assistant","model":"claude-haiku-5-5","stop_reason":"$stop","stop_sequence":null,
         "content":[$content],
         "usage":{"input_tokens":1200,"output_tokens":80,"server_tool_use":{"web_search_requests":$searches}}}
    """.trimIndent()

    @Test fun aStructuredRequestCarriesTheSchemaAndEffort() = runBlocking {
        reply = message("""{"type":"text","text":"{\"observation\":\"a\",\"suggestion\":\"b\"}"}""")
        val r = claude().ask(AiRequest(AiModel.HAIKU, "system", "user", schema = Prompts.reflectSchema))
        assertEquals("""{"observation":"a","suggestion":"b"}""", r.text)
        assertEquals(1200L, r.inputTokens)
        val body = bodies.single()
        assertEquals("claude-haiku-5-5", body["model"]!!.jsonPrimitive.content)
        val output = body["output_config"]!!.jsonObject
        assertEquals("low", output["effort"]!!.jsonPrimitive.content)
        assertEquals("json_schema", output["format"]!!.jsonObject["type"]!!.jsonPrimitive.content)
        assertTrue(output["format"]!!.jsonObject["schema"]!!.jsonObject.containsKey("properties"))
        assertEquals(null, betas.single())
    }

    @Test fun sonnetSearchesAndAsksForFallbacks() = runBlocking {
        reply = message("""{"type":"text","text":"Searching."},{"type":"text","text":"{\"steps\":[]}"}""", searches = 3)
        val r = claude().ask(AiRequest(AiModel.SONNET, "system", "user", webSearches = 6))
        assertEquals("""{"steps":[]}""", r.text)
        assertEquals(3L, r.searches)
        val body = bodies.single()
        val tool = body["tools"]!!.jsonArray.single().jsonObject
        assertEquals("web_search_20260209", tool["type"]!!.jsonPrimitive.content)
        assertEquals(6, tool["max_uses"]!!.jsonPrimitive.content.toInt())
        assertEquals("default", body["fallbacks"]!!.jsonPrimitive.content)
        assertTrue(betas.single()!!.contains("server-side-fallback-2026-07-01"))
    }

    @Test fun haikuUsesTheBasicSearch() = runBlocking {
        reply = message("""{"type":"text","text":"{}"}""")
        claude().ask(AiRequest(AiModel.HAIKU, "s", "u", webSearches = 3))
        assertEquals("web_search_20250305", bodies.single()["tools"]!!.jsonArray.single().jsonObject["type"]!!.jsonPrimitive.content)
    }

    @Test fun aRefusalIsAKindNo() = runBlocking {
        reply = message("""{"type":"text","text":""}""", stop = "refusal")
        try { claude().ask(AiRequest(AiModel.HAIKU, "s", "u")); fail() } catch (e: AiProblem) { assertEquals(AiProblem.Kind.DECLINED, e.kind) }
    }

    @Test fun aWrongKeyIsSaidPlainly() = runBlocking {
        status = 401
        reply = """{"type":"error","error":{"type":"authentication_error","message":"invalid x-api-key"}}"""
        try { claude().ask(AiRequest(AiModel.HAIKU, "s", "u")); fail() } catch (e: AiProblem) { assertEquals(AiProblem.Kind.BAD_KEY, e.kind) }
    }

    @Test fun noKeyMeansNoCall() = runBlocking {
        try { AnthropicClaude({ null }, null).ask(AiRequest(AiModel.HAIKU, "s", "u")); fail() } catch (e: AiProblem) { assertEquals(AiProblem.Kind.NO_KEY, e.kind) }
        assertTrue(bodies.isEmpty())
    }
}
