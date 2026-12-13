package com.tagforge.app.core.automation

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Non-root Home Assistant HTTP integration supporting both Webhooks (/api/webhook/{id})
 * and REST Service Calls (/api/services/{domain}/{service}).
 */
object HomeAssistantExecutor {

    suspend fun executeWebhook(step: ActionStep.HomeAssistantWebhook): StepExecutionResult =
        withContext(Dispatchers.IO) {
            val cleanBase = step.baseUrl.trim().trimEnd('/')
            val webhook = step.webhookId.trim()
            if (cleanBase.isBlank() || webhook.isBlank()) {
                return@withContext StepExecutionResult(
                    stepTitle = step.displayTitle,
                    success = false,
                    detail = "Укажите URL Home Assistant и Webhook ID"
                )
            }

            val endpoint = "$cleanBase/api/webhook/$webhook"
            val body = step.payloadJson.trim().ifBlank { "{}" }
            postJson(
                stepTitle = step.displayTitle,
                endpoint = endpoint,
                jsonBody = body,
                bearerToken = null
            )
        }

    suspend fun executeService(step: ActionStep.HomeAssistantServiceCall): StepExecutionResult =
        withContext(Dispatchers.IO) {
            val cleanBase = step.baseUrl.trim().trimEnd('/')
            val domain = step.domain.trim()
            val service = step.service.trim()
            if (cleanBase.isBlank() || domain.isBlank() || service.isBlank()) {
                return@withContext StepExecutionResult(
                    stepTitle = step.displayTitle,
                    success = false,
                    detail = "Укажите URL Home Assistant, домен и сервис"
                )
            }

            val endpoint = "$cleanBase/api/services/$domain/$service"
            val escapedEntity = step.entityId.trim().replace("\"", "\\\"")
            val body = if (escapedEntity.isNotBlank()) {
                """{"entity_id":"$escapedEntity"}"""
            } else {
                "{}"
            }
            postJson(
                stepTitle = step.displayTitle,
                endpoint = endpoint,
                jsonBody = body,
                bearerToken = step.bearerToken.trim().takeIf { it.isNotEmpty() }
            )
        }

    private fun postJson(
        stepTitle: String,
        endpoint: String,
        jsonBody: String,
        bearerToken: String?
    ): StepExecutionResult = runCatching {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 6_000
            readTimeout = 6_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            if (bearerToken != null) {
                setRequestProperty("Authorization", "Bearer $bearerToken")
            }
        }
        try {
            connection.outputStream.use { out ->
                out.write(jsonBody.toByteArray(Charsets.UTF_8))
            }
            val code = connection.responseCode
            val ok = code in 200..299
            StepExecutionResult(
                stepTitle = stepTitle,
                success = ok,
                detail = if (ok) "HTTP $code OK ($endpoint)" else "HTTP $code — проверьте URL/токен"
            )
        } finally {
            connection.disconnect()
        }
    }.getOrElse { ex ->
        StepExecutionResult(
            stepTitle = stepTitle,
            success = false,
            detail = "Сеть недоступна: ${ex.localizedMessage ?: ex.javaClass.simpleName}"
        )
    }
}
