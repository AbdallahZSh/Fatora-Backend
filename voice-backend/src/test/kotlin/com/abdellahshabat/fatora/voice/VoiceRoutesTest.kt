package com.abdellahshabat.fatora.voice

import com.abdellahshabat.fatora.voice.config.AppConfig
import com.abdellahshabat.fatora.voice.model.CustomerRef
import com.abdellahshabat.fatora.voice.model.RawParsedTransaction
import com.abdellahshabat.fatora.voice.model.TransactionType
import com.abdellahshabat.fatora.voice.model.VoiceParseResponse
import com.abdellahshabat.fatora.voice.plugins.AppJson
import com.abdellahshabat.fatora.voice.service.VoiceTransactionParser
import com.abdellahshabat.fatora.voice.service.VoiceTransactionService
import kotlin.test.assertFailsWith
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VoiceRoutesTest {

    private val fakeGeminiParser = object : VoiceTransactionParser {
        override val providerName: String = "gemini"

        override suspend fun parseAudio(
            audioBytes: ByteArray,
            mimeType: String,
            customers: List<CustomerRef>,
            dialect: String
        ) = RawParsedTransaction(
            transcript = "سجل دين على أبو أحمد 35 شيكل",
            type = TransactionType.DEBT,
            amountInShekels = "35",
            customerName = "ابو احمد",
            product = "سكر",
            confidence = 0.96,
            provider = "gemini"
        )

        override suspend fun parseText(
            text: String,
            customers: List<CustomerRef>,
            dialect: String
        ) = RawParsedTransaction(
            transcript = text,
            type = TransactionType.PAYMENT,
            amountInShekels = "50.00",
            customerName = "أم محمد",
            product = null,
            confidence = 0.94,
            provider = "gemini"
        )
    }

    @Test
    fun `GET health returns ok status`() = testApplication {
        application {
            module(config = AppConfig(geminiApiKey = null))
        }
        val response = client.get("/health")
        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(response.bodyAsText().contains("\"status\":\"ok\""))
    }

    @Test
    fun `POST parse-text works free with rule-based parser when no Gemini key`() = testApplication {
        application {
            module(config = AppConfig(geminiApiKey = null))
        }
        val response = client.post("/api/v1/voice/parse-text") {
            contentType(ContentType.Application.Json)
            setBody(
                """
                {
                  "text": "سجل دين على أبو أحمد 35 شيكل",
                  "customers": [{"id": "uuid-1", "name": "أبو أحمد"}]
                }
                """.trimIndent()
            )
        }
        val responseBody = response.bodyAsText()

println("AUDIO RESPONSE STATUS: ${response.status}")
println("AUDIO RESPONSE BODY: $responseBody")

assertEquals(HttpStatusCode.OK, response.status)

val parsed = AppJson.decodeFromString(
    VoiceParseResponse.serializer(),
    responseBody
)
        assertTrue(parsed.success)
        assertEquals("rule-based", parsed.provider)
        assertEquals(TransactionType.DEBT, parsed.transaction.type)
        assertEquals(3500L, parsed.transaction.amount)
        assertEquals("35.00", parsed.transaction.amountInShekels)
        assertEquals("uuid-1", parsed.transaction.matchedCustomerId)
        assertFalse(parsed.transaction.isNewCustomer)
        assertTrue(parsed.needsConfirmation)
    }

    @Test
    fun `POST parse-audio returns Room-ready transaction with matched customer`() = testApplication {
        val config = AppConfig(geminiApiKey = "fake-key")
        val service = VoiceTransactionService(config = config, geminiParser = fakeGeminiParser)
        application {
            module(config = config, voiceService = service)
        }

        val response = client.submitFormWithBinaryData(
            url = "/api/v1/voice/parse-audio",
            formData = formData {
                append(
    key = "audio",
    value = byteArrayOf(0x00, 0x01, 0x02, 0x03),
    headers = Headers.build {
        append(HttpHeaders.ContentType, "audio/mp4")
        append(
            HttpHeaders.ContentDisposition,
            "form-data; name=\"audio\"; filename=\"recording.m4a\""
        )
    }
)
                append("customers", """[{"id":"c-1","name":"أبو أحمد"},{"id":"c-2","name":"أم محمد"}]""")
                append("dialect", "palestinian")
            }
        )

        assertEquals(HttpStatusCode.OK, response.status)
        val parsed = AppJson.decodeFromString(VoiceParseResponse.serializer(), response.bodyAsText())
        assertTrue(parsed.success)
        assertEquals("gemini", parsed.provider)
        assertEquals(TransactionType.DEBT, parsed.transaction.type)
        assertEquals("دين", parsed.transaction.typeLabelAr)
        assertEquals(3500L, parsed.transaction.amount)
        assertEquals("c-1", parsed.transaction.matchedCustomerId)
        assertEquals("أبو أحمد", parsed.transaction.matchedCustomerName)
        assertEquals("سكر", parsed.transaction.product)
    }

    @Test
    fun `POST parse-audio rejects missing audio with 400`() = testApplication {
        application {
            module(config = AppConfig(geminiApiKey = "fake-key"))
        }
        val response = client.submitFormWithBinaryData(
            url = "/api/v1/voice/parse-audio",
            formData = formData {
                append("dialect", "palestinian")
            }
        )
        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertTrue(response.bodyAsText().contains("MISSING_AUDIO"))
    }

    @Test
    fun `POST parse-audio enforces APP_API_KEY when configured`() = testApplication {
        val config = AppConfig(geminiApiKey = "fake-key", appApiKey = "secret-mobile-key")
        val service = VoiceTransactionService(config = config, geminiParser = fakeGeminiParser)
        application {
            module(config = config, voiceService = service)
        }

        val unauthorized = client.post("/api/v1/voice/parse-text") {
            contentType(ContentType.Application.Json)
            setBody("""{"text": "بيع نقدي 20 شيكل"}""")
        }
        assertEquals(HttpStatusCode.Unauthorized, unauthorized.status)

        val authorized = client.post("/api/v1/voice/parse-text") {
            contentType(ContentType.Application.Json)
            header("X-API-Key", "secret-mobile-key")
            setBody("""{"text": "أم محمد سددت 50 شيكل"}""")
        }
        assertEquals(HttpStatusCode.OK, authorized.status)
    }

    @Test
    fun `POST parse-text rejects empty text with 400`() = testApplication {
        application {
            module(config = AppConfig(geminiApiKey = null))
        }

        val response = client.post("/api/v1/voice/parse-text") {
            contentType(ContentType.Application.Json)
            setBody("""{"text":"   "}""")
        }

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertTrue(response.bodyAsText().contains("EMPTY_TEXT"))
    }

    @Test
    fun `POST parse-audio rejects unsupported format with 400`() = testApplication {
        application {
            module(config = AppConfig(geminiApiKey = "fake-key"))
        }

        val response = client.submitFormWithBinaryData(
            url = "/api/v1/voice/parse-audio",
            formData = formData {
                append(
                    key = "audio",
                    value = byteArrayOf(0x01, 0x02, 0x03),
                    headers = Headers.build {
                        append(HttpHeaders.ContentType, "application/pdf")
                        append(
                            HttpHeaders.ContentDisposition,
                            "form-data; name=\"audio\"; filename=\"recording.pdf\""
                        )
                    }
                )
            }
        )

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertTrue(response.bodyAsText().contains("UNSUPPORTED_AUDIO_FORMAT"))
    }

    @Test
    fun `POST parse-audio rejects oversized audio with 413`() = testApplication {
        val config = AppConfig(
            geminiApiKey = "fake-key",
            maxAudioSizeBytes = 4L
        )

        application {
            module(config = config)
        }

        val response = client.submitFormWithBinaryData(
            url = "/api/v1/voice/parse-audio",
            formData = formData {
                append(
                    key = "audio",
                    value = byteArrayOf(1, 2, 3, 4, 5),
                    headers = Headers.build {
                        append(HttpHeaders.ContentType, "audio/mp4")
                        append(
                            HttpHeaders.ContentDisposition,
                            "form-data; name=\"audio\"; filename=\"recording.m4a\""
                        )
                    }
                )
            }
        )

        assertEquals(HttpStatusCode.PayloadTooLarge, response.status)
        assertTrue(response.bodyAsText().contains("AUDIO_TOO_LARGE"))
    }

    @Test
    fun `POST parse-audio rejects duplicate customer IDs with 400`() = testApplication {
        val config = AppConfig(geminiApiKey = "fake-key")

        application {
            module(config = config)
        }

        val response = client.submitFormWithBinaryData(
            url = "/api/v1/voice/parse-audio",
            formData = formData {
                append(
                    key = "audio",
                    value = byteArrayOf(1, 2, 3, 4),
                    headers = Headers.build {
                        append(HttpHeaders.ContentType, "audio/mp4")
                        append(
                            HttpHeaders.ContentDisposition,
                            "form-data; name=\"audio\"; filename=\"recording.m4a\""
                        )
                    }
                )

                append(
                    "customers",
                    """[{"id":"c-1","name":"أحمد"},{"id":"c-1","name":"محمد"}]"""
                )
            }
        )

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertTrue(response.bodyAsText().contains("DUPLICATE_CUSTOMER_ID"))
    }

    @Test
    fun `POST parse-audio rejects customer with empty name with 400`() = testApplication {
        val config = AppConfig(geminiApiKey = "fake-key")

        application {
            module(config = config)
        }

        val response = client.submitFormWithBinaryData(
            url = "/api/v1/voice/parse-audio",
            formData = formData {
                append(
                    key = "audio",
                    value = byteArrayOf(1, 2, 3, 4),
                    headers = Headers.build {
                        append(HttpHeaders.ContentType, "audio/mp4")
                        append(
                            HttpHeaders.ContentDisposition,
                            "form-data; name=\"audio\"; filename=\"recording.m4a\""
                        )
                    }
                )

                append(
                    "customers",
                    """[{"id":"c-1","name":""}]"""
                )
            }
        )

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertTrue(response.bodyAsText().contains("INVALID_CUSTOMER"))
    }
@Test
fun `production environment requires app api key`() {
    val config = AppConfig(
        appEnvironment = "production",
        appApiKey = null
    )

    val exception = assertFailsWith<IllegalStateException> {
        validateProductionConfig(config)
    }

    assertEquals(
        "APP_API_KEY must be configured when APP_ENV=production",
        exception.message
    )
}

@Test
fun `development environment allows missing app api key`() {
    val config = AppConfig(
        appEnvironment = "development",
        appApiKey = null
    )

    validateProductionConfig(config)
}
}
