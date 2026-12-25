
package com.abdellahshabat.fatora.voice

import com.abdellahshabat.fatora.voice.config.AppConfig
import com.abdellahshabat.fatora.voice.plugins.configureHTTPAndMonitoring
import com.abdellahshabat.fatora.voice.plugins.configureSerialization
import com.abdellahshabat.fatora.voice.plugins.configureStatusPages
import com.abdellahshabat.fatora.voice.routes.voiceRoutes
import com.abdellahshabat.fatora.voice.service.ArabicRuleBasedParser
import com.abdellahshabat.fatora.voice.service.GeminiVoiceParser
import com.abdellahshabat.fatora.voice.service.VoiceTransactionService
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped
import io.ktor.server.netty.EngineMain
import io.ktor.server.routing.routing
import org.slf4j.LoggerFactory

fun main(args: Array<String>) {
    EngineMain.main(args)
}

/**
 * Validate production security configuration.
 * التحقق من إعدادات الحماية في بيئة الإنتاج.
 */
internal fun validateProductionConfig(config: AppConfig) {
    if (config.isProduction && config.appApiKey.isNullOrBlank()) {
        throw IllegalStateException(
            "APP_API_KEY must be configured when APP_ENV=production"
        )
    }
}

fun Application.module(
    config: AppConfig = AppConfig(),
    voiceService: VoiceTransactionService? = null
) {
    val logger = LoggerFactory.getLogger("FatoraVoiceBackend")

validateProductionConfig(config)

    configureSerialization()
    configureStatusPages()
    configureHTTPAndMonitoring(config)

    val resolvedService = voiceService ?: run {
        val httpClient = HttpClient(CIO) {
            install(HttpTimeout) {
                requestTimeoutMillis = config.requestTimeoutMs
                connectTimeoutMillis = 10_000L
                socketTimeoutMillis = config.requestTimeoutMs
            }
        }

        monitor.subscribe(ApplicationStopped) {
            httpClient.close()
        }

        val geminiParser = GeminiVoiceParser(config = config, httpClient = httpClient)
        val ruleBasedParser = ArabicRuleBasedParser()

        VoiceTransactionService(
            config = config,
            geminiParser = geminiParser,
            ruleBasedParser = ruleBasedParser
        )
    }

    logger.info(
        "Fatora Voice Backend initialized | geminiConfigured={} | model={} | fallback={} | apiKeyProtected={} | environment={}",
        config.isGeminiConfigured,
        config.geminiModel,
        config.enableRuleBasedFallback,
        config.appApiKey != null,
        config.appEnvironment
    )

    routing {
        voiceRoutes(config = config, service = resolvedService)
    }
}
