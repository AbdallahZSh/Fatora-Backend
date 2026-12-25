package com.abdellahshabat.fatora.voice.service

import com.abdellahshabat.fatora.voice.config.AppConfig
import com.abdellahshabat.fatora.voice.model.CustomerRef
import com.abdellahshabat.fatora.voice.model.RawParsedTransaction
import com.abdellahshabat.fatora.voice.model.TransactionType
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.slf4j.LoggerFactory
import java.util.Base64

/**
 * Direct audio/text -> structured transaction JSON using Google AI Studio's Gemini REST API (Free Tier).
 *
 * Uses structured output (responseMimeType = "application/json" + responseSchema) and
 * deliberately omits deprecated sampling parameters (temperature / topP / topK / penalties)
 * for full compatibility with Gemini 3.5 Flash-Lite / 3.8 Flash models.
 */
class GeminiVoiceParser(
    private val config: AppConfig,
    private val httpClient: HttpClient,
    private val json: Json = defaultJson
) : VoiceTransactionParser {

    override val providerName: String = "gemini"

    private val logger = LoggerFactory.getLogger(GeminiVoiceParser::class.java)

    override suspend fun parseAudio(
        audioBytes: ByteArray,
        mimeType: String,
        customers: List<CustomerRef>,
        dialect: String
    ): RawParsedTransaction {
        val apiKey = requireApiKey()
        val normalizedMime = normalizeAudioMimeType(mimeType)
        val encodedAudio = Base64.getEncoder().encodeToString(audioBytes)

        val requestBody = buildRequestBody(
            systemPrompt = buildSystemPrompt(customers, dialect),
            userParts = buildJsonArray {
                add(buildJsonObject {
                    put("text", "استمع للتسجيل الصوتي العربي واستخرج تفاصيل المعاملة المالية الواحدة بدقة.")
                })
                add(buildJsonObject {
                    putJsonObject("inlineData") {
                        put("mimeType", normalizedMime)
                        put("data", encodedAudio)
                    }
                })
            }
        )

        return executeGeminiCall(apiKey, requestBody)
    }

    override suspend fun parseText(
        text: String,
        customers: List<CustomerRef>,
        dialect: String
    ): RawParsedTransaction {
        val apiKey = requireApiKey()

        val requestBody = buildRequestBody(
            systemPrompt = buildSystemPrompt(customers, dialect),
            userParts = buildJsonArray {
                add(buildJsonObject {
                    put("text", "استخرج تفاصيل المعاملة المالية الواحدة من النص التالي:\n\"$text\"")
                })
            }
        )

        return executeGeminiCall(apiKey, requestBody)
    }

    private fun requireApiKey(): String {
        return config.geminiApiKey?.takeIf { it.isNotBlank() }
            ?: throw VoiceParsingException(
                code = "GEMINI_NOT_CONFIGURED",
                httpStatus = 503,
                message = "GEMINI_API_KEY environment variable is not set.",
                messageAr = "مفتاح Gemini API غير مضبوط على السيرفر. أضف GEMINI_API_KEY في متغيرات البيئة."
            )
    }

    private suspend fun executeGeminiCall(apiKey: String, requestBody: JsonObject): RawParsedTransaction {
        val endpoint = "${config.geminiBaseUrl.trimEnd('/')}/models/${config.geminiModel}:generateContent"

        val response = try {
            httpClient.post(endpoint) {
                contentType(ContentType.Application.Json)
                header("x-goog-api-key", apiKey)
                setBody(json.encodeToString(JsonObject.serializer(), requestBody))
            }
        } catch (ex: Exception) {
            logger.error("Failed calling Gemini API", ex)
            throw VoiceParsingException(
                code = "GEMINI_NETWORK_ERROR",
                httpStatus = 502,
                message = "Failed to reach Gemini API: ${ex.message}",
                messageAr = "تعذر الاتصال بخدمة Gemini لتحليل الصوت. تأكد من اتصال الإنترنت وحاول مرة أخرى.",
                cause = ex
            )
        }

        val rawBody = response.bodyAsText()
        if (!response.status.isSuccess()) {
            logger.warn("Gemini API returned HTTP {}: {}", response.status.value, rawBody.take(500))
            throw when (response.status.value) {
                401, 403 -> VoiceParsingException(
                    code = "GEMINI_AUTH_ERROR",
                    httpStatus = 502,
                    message = "Gemini API key rejected (HTTP ${response.status.value}).",
                    messageAr = "مفتاح Gemini API غير صالح أو لا يملك صلاحية الوصول."
                )
                429 -> VoiceParsingException(
                    code = "GEMINI_RATE_LIMITED",
                    httpStatus = 429,
                    message = "Gemini Free Tier rate limit reached.",
                    messageAr = "تم تجاوز الحد المجاني المؤقت لخدمة Gemini. انتظر لحظة وحاول مجدداً."
                )
                else -> VoiceParsingException(
                    code = "GEMINI_API_ERROR",
                    httpStatus = 502,
                    message = "Gemini API error HTTP ${response.status.value}",
                    messageAr = "حدث خطأ من خدمة Gemini أثناء تحليل التسجيل. حاول مرة أخرى."
                )
            }
        }

        val modelText = extractCandidateText(rawBody)
        val parsed = try {
            json.decodeFromString(GeminiExtractedPayload.serializer(), modelText)
        } catch (ex: Exception) {
            logger.error("Failed decoding Gemini JSON payload: {}", modelText.take(500), ex)
            throw VoiceParsingException(
                code = "GEMINI_INVALID_JSON",
                httpStatus = 502,
                message = "Gemini returned invalid structured JSON.",
                messageAr = "لم نتمكن من قراءة نتيجة التحليل الصوتي. حاول تسجيل الجملة بشكل أوضح.",
                cause = ex
            )
        }

        val txType = parsed.type?.trim()?.uppercase()?.let { rawType ->
            runCatching { TransactionType.valueOf(rawType) }.getOrNull()
        }

        val normalizedAmount = parsed.amountInShekels?.trim()?.takeIf { it.isNotEmpty() && it != "null" }

        return RawParsedTransaction(
            transcript = parsed.transcript.trim(),
            type = txType,
            amountInShekels = normalizedAmount,
            customerName = parsed.customerName?.trim()?.takeIf { it.isNotEmpty() && it != "null" },
            product = parsed.product?.trim()?.takeIf { it.isNotEmpty() && it != "null" },
            currency = "ILS",
            confidence = parsed.confidence.coerceIn(0.0, 1.0),
            provider = providerName
        )
    }

    private fun extractCandidateText(rawBody: String): String {
        val root = try {
            json.parseToJsonElement(rawBody) as? JsonObject
        } catch (ex: Exception) {
            null
        } ?: throw VoiceParsingException(
            code = "GEMINI_INVALID_RESPONSE",
            httpStatus = 502,
            message = "Gemini response was not a valid JSON object.",
            messageAr = "استجابة غير صالحة من خدمة Gemini."
        )

        val candidates = root["candidates"] as? JsonArray
        val firstCandidate = candidates?.firstOrNull() as? JsonObject
        val content = firstCandidate?.get("content") as? JsonObject
        val parts = content?.get("parts") as? JsonArray
        val textPart = parts
            ?.mapNotNull { (it as? JsonObject)?.get("text") as? JsonPrimitive }
            ?.firstOrNull { it.isString }
            ?.content

        if (textPart.isNullOrBlank()) {
            throw VoiceParsingException(
                code = "GEMINI_EMPTY_RESPONSE",
                httpStatus = 502,
                message = "Gemini returned no text content.",
                messageAr = "لم يتمكن الذكاء الاصطناعي من استخراج كلام واضح من التسجيل."
            )
        }

        return textPart
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
    }

    private fun buildRequestBody(systemPrompt: String, userParts: JsonArray): JsonObject {
        return buildJsonObject {
            putJsonObject("systemInstruction") {
                putJsonArray("parts") {
                    add(buildJsonObject { put("text", systemPrompt) })
                }
            }
            putJsonArray("contents") {
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", userParts)
                })
            }
            putJsonObject("generationConfig") {
                put("responseMimeType", "application/json")
                put("responseSchema", responseSchemaJson())
            }
        }
    }

    private fun responseSchemaJson(): JsonObject = buildJsonObject {
        put("type", "OBJECT")
        putJsonObject("properties") {
            putJsonObject("transcript") {
                put("type", "STRING")
                put("description", "Exact Arabic transcription of what the speaker said.")
            }
            putJsonObject("type") {
                put("type", "STRING")
                put("nullable", true)
                putJsonArray("enum") {
                    add(JsonPrimitive("DEBT"))
                    add(JsonPrimitive("PAYMENT"))
                    add(JsonPrimitive("PAID"))
                }
                put("description", "Transaction type: DEBT (دين), PAYMENT (تسديد دين), or PAID (بيع نقدي).")
            }
            putJsonObject("amountInShekels") {
                put("type", "STRING")
                put("nullable", true)
                put("description", "Positive monetary amount in ILS/Shekels as decimal string with max 2 decimals, e.g. '35.00' or '12.50'. Null if missing.")
            }
            putJsonObject("customerName") {
                put("type", "STRING")
                put("nullable", true)
                put("description", "Customer name in Arabic (e.g. 'أبو أحمد', 'أم محمد'). Prefer exact spelling from the provided customers list. Null if anonymous cash sale or not mentioned.")
            }
            putJsonObject("product") {
                put("type", "STRING")
                put("nullable", true)
                put("description", "Optional item/product or note mentioned (e.g. 'سكر وشاي', 'خبز'). Null if not mentioned.")
            }
            putJsonObject("confidence") {
                put("type", "NUMBER")
                put("description", "Confidence score between 0.0 and 1.0.")
            }
        }
        putJsonArray("required") {
            add(JsonPrimitive("transcript"))
            add(JsonPrimitive("type"))
            add(JsonPrimitive("amountInShekels"))
            add(JsonPrimitive("customerName"))
            add(JsonPrimitive("product"))
            add(JsonPrimitive("confidence"))
        }
    }


private fun buildSystemPrompt(customers: List<CustomerRef>, dialect: String): String {
    val customersSection = if (customers.isNotEmpty()) {
        val namesList = customers.take(200).joinToString(separator = "\n") {
            "- ${it.name}"
        }
        """
        قائمة الزبائن المسجلين حالياً في المحل:
        إذا كان الاسم المنطوق مطابقاً أو مشابهاً لأحدهم، استخدم الاسم بنفس التهجئة الموجودة في القائمة.
        $namesList
        """.trimIndent()
    } else {
        "لا توجد قائمة زبائن مرسلة مع الطلب."
    }

    return """
        أنت مساعد ذكي لتطبيق محاسبة محل اسمه "فاتورة" (Fatora) في فلسطين.

        اللهجة المتوقعة: $dialect (فلسطينية / شامية / عربية فصحى).

        مهمتك:
        تحليل تسجيل صوتي أو نص واحد واستخراج معاملة مالية واحدة.
        أعد JSON فقط حسب الـ schema المطلوب.

        أنواع المعاملات الثلاثة:

        1. DEBT (دين):
           عندما يأخذ الزبون أغراضاً من المحل ويسجل ثمنها على الحساب،
           ولا يدفع ثمنها وقت الشراء.

           أمثلة:
           - "خالد أخذ أغراض بخمسين شيكل على الحساب"
           - "سجل على أبو أحمد 35 شيكل"
           - "حط عالدفتر لرامي 20 شيكل"
           - "أحمد أخذ عشرة شيكل ولسه ما دفع"

        2. PAYMENT (تسديد دين سابق):
           عندما يدفع الزبون مبلغاً مقابل دين مسجل عليه من عملية شراء سابقة.
           يمكن أن يكون الدفع جزئياً أو تسديداً لكامل الدين.

           أمثلة:
           - "خالد دفعلي عشرين من حسابه"
           - "دفعت لسامي خمسة وعشرين من الدين"
           - "محمد رجعلي عشرة شيكل"
           - "سدد محمد كل اللي عليه خمسين شيكل"
           - "خالد دفع كامل دينه"

        3. PAID (بيع نقدي):
           عندما يشتري الزبون أغراضاً جديدة ويدفع ثمنها في نفس وقت الشراء.
           يجب تسجيلها كعملية بيع نقدي مستقلة في سجل معاملات الزبون.
           لا تعتبر هذه العملية تسديداً لدين سابق.

           أمثلة:
           - "أبو محمد اشترى أغراض بخمسين شيكل ودفع كاش"
           - "خالد أخذ بضاعة بعشرين شيكل ودفع ثمنها فوراً"
           - "سارة اشترت نقدي بثلاثين شيكل"
           - "بعت لمحمد أغراض بعشرة شيكل كاش"
           - "فاتورة جديدة لأحمد بخمسة وأربعين شيكل دفعها"

        قواعد حاسمة لتحديد النوع:

        - شراء أغراض مع الدفع في نفس الوقت = PAID.
        - شراء أغراض على الحساب دون دفع = DEBT.
        - دفع مبلغ مقابل دين سابق = PAYMENT.
        - تسديد كامل الدين السابق يبقى PAYMENT وليس PAID.
        - لا تصنف العملية PAID لمجرد أن الزبون دفع مبلغاً.
        - لا تصنف العملية PAYMENT إذا كان الكلام عن شراء جديد مدفوع نقداً.
        - إذا لم يتضح هل الدفع لشراء جديد أم لدين سابق، لا تخترع السياق.
          استخدم النوع الأقرب للمعنى وقلّل confidence.

        قواعد استخراج البيانات:

        - استخرج مبلغ المعاملة بدقة.
        - العملة الافتراضية دائماً شيكل (ILS).
        - amountInShekels يجب أن يكون نصاً عشرياً مثل "35.00".
        - لا تضع رمز العملة داخل amountInShekels.
        - "عشرين ونص" تعني "20.50".
        - "عشرة وربع" تعني "10.25".
        - "خمسين أغورة" تعني "0.50".
        - استخرج اسم الزبون إذا ذُكر.
        - استخدم الاسم الموجود في قائمة الزبائن عند وجود تطابق.
        - إذا لم يُذكر اسم الزبون، اجعل customerName = null.
        - إذا لم يُذكر منتج أو وصف، اجعل product = null.
        - لا تخترع مبلغاً أو اسماً أو منتجاً.
        - إذا كانت المعلومات غير واضحة، قلّل confidence.

        $customersSection
    """.trimIndent()
}


    private fun normalizeAudioMimeType(rawMime: String): String {
        val clean = rawMime.substringBefore(';').trim().lowercase()
        return when (clean) {
            "audio/x-m4a", "audio/m4a", "audio/mp4a-latm" -> "audio/mp4"
            "audio/x-wav", "audio/wave" -> "audio/wav"
            "audio/mp3" -> "audio/mpeg"
            "audio/aac", "audio/x-aac" -> "audio/aac"
            "audio/ogg", "application/ogg", "audio/opus" -> "audio/ogg"
            "audio/flac", "audio/x-flac" -> "audio/flac"
            "audio/webm" -> "audio/webm"
            "audio/mp4", "audio/wav", "audio/mpeg", "audio/pcm" -> clean
            else -> clean.ifBlank { "audio/mp4" }
        }
    }

    @Serializable
    private data class GeminiExtractedPayload(
        val transcript: String = "",
        val type: String? = null,
        val amountInShekels: String? = null,
        val customerName: String? = null,
        val product: String? = null,
        val confidence: Double = 0.0
    )

    companion object {
        val defaultJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
            explicitNulls = true
        }
    }
}
