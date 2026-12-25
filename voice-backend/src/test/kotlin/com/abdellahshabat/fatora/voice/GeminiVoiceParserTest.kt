package com.abdellahshabat.fatora.voice

import com.abdellahshabat.fatora.voice.config.AppConfig
import com.abdellahshabat.fatora.voice.model.CustomerRef
import com.abdellahshabat.fatora.voice.model.TransactionType
import com.abdellahshabat.fatora.voice.service.GeminiVoiceParser
import com.abdellahshabat.fatora.voice.service.VoiceParsingException
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GeminiVoiceParserTest {

    private val config = AppConfig(
        geminiApiKey = "test-key-123",
        geminiModel = "gemini-3.5-flash-lite"
    )

    @Test
    fun `sends inline audio without deprecated sampling params and parses structured JSON`() = runBlocking {
        var capturedUrl = ""
        var capturedApiKey = ""
        var capturedBody = ""

        val mockEngine = MockEngine { request ->
            capturedUrl = request.url.toString()
            capturedApiKey = request.headers["x-goog-api-key"] ?: ""
            capturedBody = request.body.toByteArray().toString(Charsets.UTF_8)

            respond(
                content = """
                    {
                      "candidates": [
                        {
                          "content": {
                            "parts": [
                              {
                                "text": "{\"transcript\":\"سجل دين على أبو أحمد خمسة وثلاثين شيكل خبز\",\"type\":\"DEBT\",\"amountInShekels\":\"35.00\",\"customerName\":\"أبو أحمد\",\"product\":\"خبز\",\"confidence\":0.95}"
                              }
                            ]
                          }
                        }
                      ]
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            )
        }

        val parser = GeminiVoiceParser(config, HttpClient(mockEngine))
        val result = parser.parseAudio(
            audioBytes = byteArrayOf(1, 2, 3, 4),
            mimeType = "audio/x-m4a",
            customers = listOf(CustomerRef("c1", "أبو أحمد")),
            dialect = "palestinian"
        )

        assertTrue(capturedUrl.endsWith("/models/gemini-3.5-flash-lite:generateContent"))
        assertEquals("test-key-123", capturedApiKey)
        assertTrue(capturedBody.contains("\"mimeType\":\"audio/mp4\""))
        assertTrue(capturedBody.contains("\"responseMimeType\":\"application/json\""))
        assertFalse(capturedBody.contains("\"temperature\""))
        assertFalse(capturedBody.contains("\"topP\""))
        assertFalse(capturedBody.contains("\"topK\""))

        assertEquals(TransactionType.DEBT, result.type)
        assertEquals("35.00", result.amountInShekels)
        assertEquals("أبو أحمد", result.customerName)
        assertEquals("خبز", result.product)
        assertEquals("gemini", result.provider)
    }

    @Test
    fun `maps HTTP 429 from Gemini to GEMINI_RATE_LIMITED`() = runBlocking {
        val mockEngine = MockEngine {
            respond(
                content = """{"error":{"code":429,"message":"Quota exceeded"}}""",
                status = HttpStatusCode.TooManyRequests,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            )
        }

        val parser = GeminiVoiceParser(config, HttpClient(mockEngine))
        val ex = assertThrows<VoiceParsingException> {
            parser.parseText("بيع نقدي 20", emptyList(), "palestinian")
        }
        assertEquals("GEMINI_RATE_LIMITED", ex.code)
        assertEquals(429, ex.httpStatus)
    }

    @Test
    fun `maps HTTP 401 from Gemini to GEMINI_AUTH_ERROR`() = runBlocking {
        val mockEngine = MockEngine {
            respond(
                content = """{"error":{"code":401,"message":"Invalid API key"}}""",
                status = HttpStatusCode.Unauthorized,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            )
        }

        val parser = GeminiVoiceParser(config, HttpClient(mockEngine))
        val ex = assertThrows<VoiceParsingException> {
            parser.parseText("بيع نقدي 20", emptyList(), "palestinian")
        }
        assertEquals("GEMINI_AUTH_ERROR", ex.code)
        assertEquals(502, ex.httpStatus)
    }
}
