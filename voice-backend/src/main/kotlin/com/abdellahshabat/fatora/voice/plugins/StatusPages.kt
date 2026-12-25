package com.abdellahshabat.fatora.voice.plugins

import com.abdellahshabat.fatora.voice.model.ApiError
import com.abdellahshabat.fatora.voice.service.VoiceParsingException
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import kotlinx.serialization.SerializationException
import org.slf4j.LoggerFactory

fun Application.configureStatusPages() {
    val logger = LoggerFactory.getLogger("StatusPages")

    install(StatusPages) {
        exception<VoiceParsingException> { call, cause ->
            val status = HttpStatusCode.fromValue(cause.httpStatus)
            call.respond(
                status,
                ApiError(
                    code = cause.code,
                    message = cause.message,
                    messageAr = cause.messageAr
                )
            )
        }

        exception<SerializationException> { call, cause ->
            call.respond(
                HttpStatusCode.BadRequest,
                ApiError(
                    code = "INVALID_JSON",
                    message = cause.message ?: "Malformed JSON body",
                    messageAr = "صيغة البيانات المرسلة (JSON) غير صالحة."
                )
            )
        }

        exception<BadRequestException> { call, cause ->
            call.respond(
                HttpStatusCode.BadRequest,
                ApiError(
                    code = "BAD_REQUEST",
                    message = cause.message ?: "Invalid request",
                    messageAr = "الطلب المرسل غير صالح. تحقق من الحقول المطلوبة."
                )
            )
        }

        exception<IllegalArgumentException> { call, cause ->
            call.respond(
                HttpStatusCode.BadRequest,
                ApiError(
                    code = "VALIDATION_ERROR",
                    message = cause.message ?: "Validation failed",
                    messageAr = cause.message ?: "بيانات غير صحيحة."
                )
            )
        }

        status(HttpStatusCode.TooManyRequests) { call, status ->
            call.respond(
                status,
                ApiError(
                    code = "RATE_LIMITED",
                    message = "Too many requests. Please slow down.",
                    messageAr = "طلبات كثيرة جداً في وقت قصير. انتظر لحظة وحاول مرة أخرى."
                )
            )
        }

        exception<Throwable> { call, cause ->
            logger.error("Unhandled server error", cause)
            call.respond(
                HttpStatusCode.InternalServerError,
                ApiError(
                    code = "INTERNAL_ERROR",
                    message = "Internal server error",
                    messageAr = "حدث خطأ غير متوقع في السيرفر. حاول مرة أخرى."
                )
            )
        }
    }
}
