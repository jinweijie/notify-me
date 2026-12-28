package com.jinweijie.notifyme.data.delivery

import com.jinweijie.notifyme.domain.model.CapturedEvent
import com.jinweijie.notifyme.domain.model.ChannelConfig
import com.jinweijie.notifyme.domain.template.RenderedMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

data class DeliveryResult(
    val success: Boolean,
    val retryable: Boolean = false,
    val httpStatusCode: Int? = null,
    val latencyMs: Long = 0L,
    val responseSnippet: String? = null,
    val errorMessage: String? = null,
)

interface DeliverySender<in T : ChannelConfig> {
    suspend fun send(
        channel: T,
        event: CapturedEvent,
        rendered: RenderedMessage,
    ): DeliveryResult
}

object HttpDeliveryHelper {
    val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    val FORM_MEDIA_TYPE = "application/x-www-form-urlencoded; charset=utf-8".toMediaType()
    val PLAIN_MEDIA_TYPE = "text/plain; charset=utf-8".toMediaType()

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        explicitNulls = false
    }

    fun createDefaultClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    fun isRetryableHttpCode(code: Int): Boolean =
        code == 408 || code == 425 || code == 429 || code in 500..599

    suspend fun executeRequest(
        client: OkHttpClient,
        request: Request,
        validateBody: ((code: Int, body: String) -> String?)? = null,
    ): DeliveryResult = withContext(Dispatchers.IO) {
        val startNs = System.nanoTime()
        try {
            client.newCall(request).execute().use { response ->
                val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
                val code = response.code
                val rawBody = runCatching {
                    response.body?.string()?.take(MAX_BODY_CAPTURE)
                }.getOrDefault("") ?: ""
                val snippet = rawBody.take(MAX_SNIPPET_LENGTH).ifBlank { null }

                if (code !in 200..299) {
                    val detail = snippet?.let { "HTTP $code: $it" } ?: "HTTP $code ${response.message}"
                    return@withContext DeliveryResult(
                        success = false,
                        retryable = isRetryableHttpCode(code),
                        httpStatusCode = code,
                        latencyMs = latencyMs,
                        responseSnippet = snippet,
                        errorMessage = detail,
                    )
                }

                if (validateBody != null && rawBody.isNotBlank()) {
                    val apiError = validateBody(code, rawBody)
                    if (apiError != null) {
                        val transient = apiError.contains("rate", ignoreCase = true) ||
                            apiError.contains("limit", ignoreCase = true) ||
                            apiError.contains("timeout", ignoreCase = true) ||
                            apiError.contains("busy", ignoreCase = true)
                        return@withContext DeliveryResult(
                            success = false,
                            retryable = transient,
                            httpStatusCode = code,
                            latencyMs = latencyMs,
                            responseSnippet = snippet,
                            errorMessage = apiError,
                        )
                    }
                }

                DeliveryResult(
                    success = true,
                    retryable = false,
                    httpStatusCode = code,
                    latencyMs = latencyMs,
                    responseSnippet = snippet,
                )
            }
        } catch (e: IOException) {
            val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
            DeliveryResult(
                success = false,
                retryable = true,
                latencyMs = latencyMs,
                errorMessage = "${e.javaClass.simpleName}: ${e.message ?: "Network error"}",
            )
        } catch (e: IllegalArgumentException) {
            val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
            DeliveryResult(
                success = false,
                retryable = false,
                latencyMs = latencyMs,
                errorMessage = "Invalid configuration: ${e.message}",
            )
        } catch (e: Exception) {
            val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
            DeliveryResult(
                success = false,
                retryable = false,
                latencyMs = latencyMs,
                errorMessage = "${e.javaClass.simpleName}: ${e.message ?: "Unexpected error"}",
            )
        }
    }

    fun parseJsonObjectOrNull(body: String): JsonObject? = runCatching {
        val el: JsonElement = json.parseToJsonElement(body)
        el.jsonObject
    }.getOrNull()

    fun JsonObject.intField(name: String): Int? = (this[name] as? JsonPrimitive)?.intOrNull
    fun JsonObject.boolField(name: String): Boolean? = (this[name] as? JsonPrimitive)?.booleanOrNull
    fun JsonObject.stringField(name: String): String? = (this[name] as? JsonPrimitive)?.contentOrNull

    private const val MAX_BODY_CAPTURE = 4096
    private const val MAX_SNIPPET_LENGTH = 512
}
