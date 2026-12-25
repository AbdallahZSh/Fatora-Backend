package com.abdellahshabat.fatora.voice.routes

import com.abdellahshabat.fatora.voice.config.AppConfig
import com.abdellahshabat.fatora.voice.model.ApiError
import com.abdellahshabat.fatora.voice.model.CustomerRef
import com.abdellahshabat.fatora.voice.model.HealthResponse
import com.abdellahshabat.fatora.voice.model.ParseTextRequest
import com.abdellahshabat.fatora.voice.plugins.AppJson
import com.abdellahshabat.fatora.voice.plugins.VoiceRateLimit
import com.abdellahshabat.fatora.voice.service.VoiceParsingException
import com.abdellahshabat.fatora.voice.service.VoiceTransactionService
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.PartData
import io.ktor.http.content.forEachPart
import io.ktor.server.application.ApplicationCall
import io.ktor.server.plugins.ratelimit.rateLimit
import io.ktor.server.request.header
import io.ktor.server.request.receive
import io.ktor.server.request.receiveMultipart
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.utils.io.readRemaining
import kotlinx.io.readByteArray
import kotlinx.serialization.builtins.ListSerializer
import java.security.MessageDigest

private const val MAX_CUSTOMERS = 500
private const val MAX_CUSTOMER_ID_LENGTH = 128
private const val MAX_CUSTOMER_NAME_LENGTH = 100
private const val MAX_TEXT_LENGTH = 1000

private val ALLOWED_AUDIO_EXTENSIONS = setOf(
    "m4a",
    "mp4",
    "wav",
    "ogg",
    "opus",
    "mp3",
    "webm",
    "aac",
    "flac"
)

private val EXTENSION_TO_MIME = mapOf(
    "m4a" to "audio/mp4",
    "mp4" to "audio/mp4",
    "wav" to "audio/wav",
    "ogg" to "audio/ogg",
    "opus" to "audio/ogg",
    "mp3" to "audio/mpeg",
    "webm" to "audio/webm",
    "aac" to "audio/aac",
    "flac" to "audio/flac"
)

private val ALLOWED_AUDIO_MIME_TYPES = setOf(
    "audio/mp4",
    "audio/wav",
    "audio/x-wav",
    "audio/ogg",
    "audio/mpeg",
    "audio/webm",
    "audio/aac",
    "audio/flac",
    "application/ogg"
)

fun Route.voiceRoutes(
    config: AppConfig,
    service: VoiceTransactionService
) {
    // فحص حالة السيرفر
    get("/health") {
        call.respond(
            HttpStatusCode.OK,
            HealthResponse(
                status = "ok",
                service = "fatora-voice-backend",
                version = "1.0.0",
                geminiConfigured = config.isGeminiConfigured,
                geminiModel = config.geminiModel,
                ruleBasedFallbackEnabled = config.enableRuleBasedFallback
            )
        )
    }

    route("/api/v1/voice") {
        rateLimit(VoiceRateLimit) {

            // POST /api/v1/voice/parse-audio
            post("/parse-audio") {
                if (!verifyApiKeyIfConfigured(call, config)) {
                    return@post
                }

                val multipart = call.receiveMultipart(
                    formFieldLimit = config.maxAudioSizeBytes + 1024L * 1024L
                )

                var audioBytes: ByteArray? = null
                var audioMimeType: String? = null
                var audioFileName: String? = null
                var customersJson: String? = null
                var dialect = "palestinian"

                multipart.forEachPart { part ->
                    try {
                        when (part) {
                            is PartData.FileItem -> {
                                // لا نقبل أي ملف إلا إذا كان اسمه audio
                                if (part.name != "audio") {
                                    throw VoiceParsingException(
                                        code = "INVALID_FILE_FIELD",
                                        httpStatus = 400,
                                        message = "The uploaded file field must be named 'audio'.",
                                        messageAr = "اسم حقل الملف الصوتي يجب أن يكون audio."
                                    )
                                }

                                // منع إرسال أكثر من ملف صوتي
                                if (audioBytes != null) {
                                    throw VoiceParsingException(
                                        code = "DUPLICATE_AUDIO",
                                        httpStatus = 400,
                                        message = "Only one audio file is allowed.",
                                        messageAr = "يسمح بإرسال ملف صوتي واحد فقط."
                                    )
                                }

                                audioFileName = part.originalFileName
                                audioMimeType = part.contentType?.toString()

                                /*
                                 * نقرأ الحد الأقصى + بايت واحد فقط.
                                 * إذا وصلنا إلى بايت إضافي فهذا يعني أن الملف تجاوز الحد.
                                 */
                                val bytes = part.provider()
                                    .readRemaining(config.maxAudioSizeBytes + 1L)
                                    .readByteArray()

                                if (bytes.size.toLong() > config.maxAudioSizeBytes) {
                                    throw VoiceParsingException(
                                        code = "AUDIO_TOO_LARGE",
                                        httpStatus = 413,
                                        message = "Audio file exceeds the configured maximum size.",
                                        messageAr = "حجم التسجيل الصوتي كبير جداً. الحد الأقصى المسموح هو ${
                                            config.maxAudioSizeBytes / (1024L * 1024L)
                                        } ميجابايت."
                                    )
                                }

                                audioBytes = bytes
                            }

                            is PartData.FormItem -> {
                                when (part.name) {
                                    "customers" -> customersJson = part.value

                                    "dialect" -> {
                                        part.value.trim()
                                            .takeIf { it.isNotEmpty() }
                                            ?.let { dialect = it }
                                    }
                                }
                            }

                            else -> Unit
                        }
                    } finally {
                        part.dispose()
                    }
                }

                val bytes = audioBytes

                if (bytes == null || bytes.isEmpty()) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        ApiError(
                            code = "MISSING_AUDIO",
                            message = "Multipart field 'audio' is required and cannot be empty.",
                            messageAr = "يرجى إرفاق ملف صوتي صالح في الحقل audio."
                        )
                    )
                    return@post
                }

                val resolvedMime = resolveAudioMimeType(
                    rawMime = audioMimeType,
                    fileName = audioFileName
                )

                if (resolvedMime == null) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        ApiError(
                            code = "UNSUPPORTED_AUDIO_FORMAT",
                            message = "Unsupported audio format. Allowed extensions: ${
                                ALLOWED_AUDIO_EXTENSIONS.joinToString()
                            }",
                            messageAr = "صيغة الملف الصوتي غير مدعومة. الصيغ المدعومة: ${
                                ALLOWED_AUDIO_EXTENSIONS.joinToString(", ")
                            }"
                        )
                    )
                    return@post
                }

                val customers = parseCustomersJson(customersJson)

                val result = service.parseAudio(
                    audioBytes = bytes,
                    mimeType = resolvedMime,
                    customers = customers,
                    dialect = dialect
                )

                call.respond(HttpStatusCode.OK, result)
            }

            // POST /api/v1/voice/parse-text
            post("/parse-text") {
                if (!verifyApiKeyIfConfigured(call, config)) {
                    return@post
                }

                val request = call.receive<ParseTextRequest>()

                if (request.text.isBlank()) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        ApiError(
                            code = "EMPTY_TEXT",
                            message = "Field 'text' cannot be empty.",
                            messageAr = "يرجى إرسال نص المعاملة."
                        )
                    )
                    return@post
                }

                if (request.text.length > MAX_TEXT_LENGTH) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        ApiError(
                            code = "TEXT_TOO_LONG",
                            message = "Field 'text' exceeds maximum length of $MAX_TEXT_LENGTH characters.",
                            messageAr = "النص المرسل طويل جداً (الحد الأقصى 1000 حرف)."
                        )
                    )
                    return@post
                }

                // التحقق من قائمة الزبائن في parse-text أيضاً
                val customers = validateCustomers(request.customers)

                val result = service.parseText(
                    text = request.text,
                    customers = customers,
                    dialect = request.dialect.ifBlank { "palestinian" }
                )

                call.respond(HttpStatusCode.OK, result)
            }
        }
    }
}

private suspend fun verifyApiKeyIfConfigured(
    call: ApplicationCall,
    config: AppConfig
): Boolean {
    val expected = config.appApiKey ?: return true
    val provided = call.request.header("X-API-Key") ?: ""

    val matches = MessageDigest.isEqual(
        expected.toByteArray(Charsets.UTF_8),
        provided.toByteArray(Charsets.UTF_8)
    )

    if (!matches) {
        call.respond(
            HttpStatusCode.Unauthorized,
            ApiError(
                code = "UNAUTHORIZED",
                message = "Missing or invalid X-API-Key header.",
                messageAr = "مفتاح الوصول (X-API-Key) مفقود أو غير صحيح."
            )
        )
        return false
    }

    return true
}

private fun parseCustomersJson(raw: String?): List<CustomerRef> {
    if (raw.isNullOrBlank()) {
        return emptyList()
    }

    val customers = try {
        AppJson.decodeFromString(
            ListSerializer(CustomerRef.serializer()),
            raw
        )
    } catch (ex: Exception) {
        throw VoiceParsingException(
            code = "INVALID_CUSTOMERS_JSON",
            httpStatus = 400,
            message = "Multipart field 'customers' must be a valid JSON array of {id, name}.",
            messageAr = "حقل قائمة الزبائن customers يجب أن يكون مصفوفة JSON صالحة.",
            cause = ex
        )
    }

    return validateCustomers(customers)
}

private fun validateCustomers(
    customers: List<CustomerRef>
): List<CustomerRef> {

    if (customers.size > MAX_CUSTOMERS) {
        throw VoiceParsingException(
            code = "TOO_MANY_CUSTOMERS",
            httpStatus = 400,
            message = "Maximum allowed customers is $MAX_CUSTOMERS.",
            messageAr = "عدد الزبائن المرسل أكبر من الحد المسموح."
        )
    }

    val seenIds = mutableSetOf<String>()

    customers.forEach { customer ->
        val id = customer.id.trim()
        val name = customer.name.trim()

        if (id.isBlank() || name.isBlank()) {
            throw VoiceParsingException(
                code = "INVALID_CUSTOMER",
                httpStatus = 400,
                message = "Each customer must have a non-empty id and name.",
                messageAr = "كل زبون يجب أن يحتوي على رقم واسم صالحين."
            )
        }

        if (id.length > MAX_CUSTOMER_ID_LENGTH) {
            throw VoiceParsingException(
                code = "INVALID_CUSTOMER",
                httpStatus = 400,
                message = "Customer ID is too long.",
                messageAr = "رقم أحد الزبائن أطول من الحد المسموح."
            )
        }

        if (name.length > MAX_CUSTOMER_NAME_LENGTH) {
            throw VoiceParsingException(
                code = "INVALID_CUSTOMER",
                httpStatus = 400,
                message = "Customer name is too long.",
                messageAr = "اسم أحد الزبائن أطول من الحد المسموح."
            )
        }

        if (!seenIds.add(id)) {
            throw VoiceParsingException(
                code = "DUPLICATE_CUSTOMER_ID",
                httpStatus = 400,
                message = "Duplicate customer ID was provided.",
                messageAr = "يوجد رقم زبون مكرر في القائمة المرسلة."
            )
        }
    }

    return customers
}

private fun resolveAudioMimeType(
    rawMime: String?,
    fileName: String?
): String? {
    val cleanMime = rawMime
        ?.substringBefore(';')
        ?.trim()
        ?.lowercase()

    if (!cleanMime.isNullOrBlank() &&
        cleanMime != "application/octet-stream"
    ) {
        if (cleanMime !in ALLOWED_AUDIO_MIME_TYPES) {
            return null
        }

        return if (cleanMime == "application/ogg") {
            "audio/ogg"
        } else {
            cleanMime
        }
    }

    val extension = fileName
        ?.substringAfterLast('.', "")
        ?.lowercase()

    return extension?.let { EXTENSION_TO_MIME[it] }
}