
package com.abdellahshabat.fatora.voice.config

/**
 * Runtime configuration loaded from environment variables.
 * إعدادات التطبيق التي يتم قراءتها من متغيرات البيئة.
 */
data class AppConfig(
    val port: Int = System.getenv("PORT")?.toIntOrNull() ?: 8080,
    val host: String = System.getenv("HOST") ?: "0.0.0.0",

    val geminiApiKey: String? = System.getenv("GEMINI_API_KEY")?.trim()?.takeIf { it.isNotEmpty() },
    val geminiModel: String = System.getenv("GEMINI_MODEL")?.trim()?.takeIf { it.isNotEmpty() }
        ?: DEFAULT_GEMINI_MODEL,
    val geminiBaseUrl: String = System.getenv("GEMINI_BASE_URL")?.trim()?.takeIf { it.isNotEmpty() }
        ?: DEFAULT_GEMINI_BASE_URL,

    val appApiKey: String? = System.getenv("APP_API_KEY")?.trim()?.takeIf { it.isNotEmpty() },

    // Application environment: development or production
    // بيئة التشغيل: تطوير أو إنتاج
    val appEnvironment: String = System.getenv("APP_ENV")?.trim()?.lowercase()
        ?: "development",

    val maxAudioSizeBytes: Long = System.getenv("MAX_AUDIO_SIZE_BYTES")?.toLongOrNull()
        ?: DEFAULT_MAX_AUDIO_SIZE_BYTES,
    val requestTimeoutMs: Long = System.getenv("REQUEST_TIMEOUT_MS")?.toLongOrNull()
        ?: DEFAULT_REQUEST_TIMEOUT_MS,
    val rateLimitPerMinute: Int = System.getenv("RATE_LIMIT_PER_MINUTE")?.toIntOrNull()
        ?: DEFAULT_RATE_LIMIT_PER_MINUTE,
    val enableRuleBasedFallback: Boolean = System.getenv("ENABLE_RULE_BASED_FALLBACK")
        ?.toBooleanStrictOrNull() ?: true
) {
    val isGeminiConfigured: Boolean
        get() = !geminiApiKey.isNullOrBlank()

    // Check whether the application runs in production.
    // التحقق مما إذا كان التطبيق يعمل في بيئة الإنتاج.
    val isProduction: Boolean
        get() = appEnvironment == "production"

    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-3.5-flash-lite"
        const val DEFAULT_GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        const val DEFAULT_MAX_AUDIO_SIZE_BYTES = 10L * 1024L * 1024L // 10 MB
        const val DEFAULT_REQUEST_TIMEOUT_MS = 25_000L
        const val DEFAULT_RATE_LIMIT_PER_MINUTE = 30
    }
}
