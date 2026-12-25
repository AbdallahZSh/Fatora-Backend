package com.abdellahshabat.fatora.voice.plugins

import com.abdellahshabat.fatora.voice.config.AppConfig
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.plugins.ratelimit.RateLimit
import io.ktor.server.plugins.ratelimit.RateLimitName
import io.ktor.server.request.path
import org.slf4j.event.Level
import kotlin.time.Duration.Companion.minutes

val VoiceRateLimit = RateLimitName("voice-api")

fun Application.configureHTTPAndMonitoring(config: AppConfig) {
    install(CallLogging) {
        level = Level.INFO
        filter { call -> call.request.path().startsWith("/api") || call.request.path() == "/health" }
    }

    install(CORS) {
        anyHost()
        allowHeader(HttpHeaders.ContentType)
        allowHeader(HttpHeaders.Authorization)
        allowHeader("X-API-Key")
        allowMethod(HttpMethod.Get)
        allowMethod(HttpMethod.Post)
        allowMethod(HttpMethod.Options)
    }

    install(RateLimit) {
        register(VoiceRateLimit) {
            rateLimiter(limit = config.rateLimitPerMinute, refillPeriod = 1.minutes)
        }
    }
}
