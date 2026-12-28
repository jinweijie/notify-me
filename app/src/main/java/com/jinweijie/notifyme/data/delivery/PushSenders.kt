package com.jinweijie.notifyme.data.delivery

import com.jinweijie.notifyme.data.delivery.HttpDeliveryHelper.JSON_MEDIA_TYPE
import com.jinweijie.notifyme.data.delivery.HttpDeliveryHelper.intField
import com.jinweijie.notifyme.data.delivery.HttpDeliveryHelper.json
import com.jinweijie.notifyme.data.delivery.HttpDeliveryHelper.parseJsonObjectOrNull
import com.jinweijie.notifyme.data.delivery.HttpDeliveryHelper.stringField
import com.jinweijie.notifyme.domain.model.BarkChannel
import com.jinweijie.notifyme.domain.model.CapturedEvent
import com.jinweijie.notifyme.domain.model.GotifyChannel
import com.jinweijie.notifyme.domain.model.NtfyAuthMode
import com.jinweijie.notifyme.domain.model.NtfyChannel
import com.jinweijie.notifyme.domain.model.PushoverChannel
import com.jinweijie.notifyme.domain.model.ServerChanChannel
import com.jinweijie.notifyme.domain.template.RenderedMessage
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

@Serializable
private data class BarkPayload(
    @SerialName("device_key") val deviceKey: String,
    val title: String,
    val body: String,
    val group: String? = null,
    val icon: String? = null,
    val sound: String? = null,
    val level: String? = null,
    val isArchive: Int? = null,
    val autoCopy: Int? = null,
)

class BarkSender(private val client: OkHttpClient) : DeliverySender<BarkChannel> {
    override suspend fun send(
        channel: BarkChannel,
        event: CapturedEvent,
        rendered: RenderedMessage,
    ): DeliveryResult {
        val baseUrl = channel.serverUrl.trim().trimEnd('/')
        val deviceKey = channel.deviceKey.trim()
        if (baseUrl.isEmpty()) {
            return DeliveryResult(false, retryable = false, errorMessage = "Bark server URL is required")
        }
        if (deviceKey.isEmpty()) {
            return DeliveryResult(false, retryable = false, errorMessage = "Bark device key is required")
        }
        val pushUrl = if (baseUrl.endsWith("/push", ignoreCase = true)) baseUrl else "$baseUrl/push"
        val payload = BarkPayload(
            deviceKey = deviceKey,
            title = rendered.subject.ifBlank { "NotifyMe" },
            body = rendered.content.ifBlank { "(empty)" },
            group = channel.group.trim().ifEmpty { null },
            icon = channel.iconUrl.trim().ifEmpty { null },
            sound = channel.sound.trim().ifEmpty { null },
            level = channel.level.trim().ifEmpty { null },
            isArchive = if (channel.isArchive) 1 else 0,
            autoCopy = if (channel.autoCopy) 1 else null,
        )
        val bodyStr = json.encodeToString(payload)
        val request = runCatching {
            Request.Builder()
                .url(pushUrl)
                .post(bodyStr.toRequestBody(JSON_MEDIA_TYPE))
                .build()
        }.getOrElse {
            return DeliveryResult(false, retryable = false, errorMessage = "Invalid Bark URL: ${it.message}")
        }

        return HttpDeliveryHelper.executeRequest(client, request) { _, respBody ->
            val obj = parseJsonObjectOrNull(respBody)
            val code = obj?.intField("code")
            if (code != null && code != 200) {
                "Bark error (code $code): ${obj.stringField("message") ?: respBody}"
            } else {
                null
            }
        }
    }
}

@Serializable
private data class NtfyPayload(
    val topic: String,
    val title: String,
    val message: String,
    val priority: Int? = null,
    val tags: List<String>? = null,
)

class NtfySender(private val client: OkHttpClient) : DeliverySender<NtfyChannel> {
    override suspend fun send(
        channel: NtfyChannel,
        event: CapturedEvent,
        rendered: RenderedMessage,
    ): DeliveryResult {
        val baseUrl = channel.serverUrl.trim().trimEnd('/')
        val topic = channel.topic.trim()
        if (baseUrl.isEmpty() || topic.isEmpty()) {
            return DeliveryResult(false, retryable = false, errorMessage = "ntfy server URL and topic are required")
        }
        val tagsList = channel.tags
            .split(',', ' ')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .takeIf { it.isNotEmpty() }

        val payload = NtfyPayload(
            topic = topic,
            title = rendered.subject.ifBlank { "NotifyMe" },
            message = rendered.content.ifBlank { "(empty)" },
            priority = channel.priority.coerceIn(1, 5),
            tags = tagsList,
        )
        val request = runCatching {
            val builder = Request.Builder()
                .url(baseUrl)
                .post(json.encodeToString(payload).toRequestBody(JSON_MEDIA_TYPE))
            when (channel.authMode) {
                NtfyAuthMode.NONE -> Unit
                NtfyAuthMode.BEARER_TOKEN -> {
                    if (channel.token.isNotBlank()) {
                        builder.header("Authorization", "Bearer ${channel.token.trim()}")
                    }
                }
                NtfyAuthMode.BASIC_AUTH -> {
                    if (channel.username.isNotBlank()) {
                        builder.header("Authorization", Credentials.basic(channel.username, channel.password))
                    }
                }
            }
            builder.build()
        }.getOrElse {
            return DeliveryResult(false, retryable = false, errorMessage = "Invalid ntfy URL: ${it.message}")
        }

        return HttpDeliveryHelper.executeRequest(client, request)
    }
}

@Serializable
private data class GotifyPayload(
    val title: String,
    val message: String,
    val priority: Int,
)

class GotifySender(private val client: OkHttpClient) : DeliverySender<GotifyChannel> {
    override suspend fun send(
        channel: GotifyChannel,
        event: CapturedEvent,
        rendered: RenderedMessage,
    ): DeliveryResult {
        val baseUrl = channel.serverUrl.trim().trimEnd('/')
        val token = channel.appToken.trim()
        if (baseUrl.isEmpty() || token.isEmpty()) {
            return DeliveryResult(false, retryable = false, errorMessage = "Gotify server URL and App Token are required")
        }
        val endpoint = if (baseUrl.endsWith("/message", ignoreCase = true)) baseUrl else "$baseUrl/message"
        val payload = GotifyPayload(
            title = rendered.subject.ifBlank { "NotifyMe" },
            message = rendered.content.ifBlank { "(empty)" },
            priority = channel.priority.coerceIn(0, 10),
        )
        val request = runCatching {
            Request.Builder()
                .url(endpoint)
                .header("X-Gotify-Key", token)
                .post(json.encodeToString(payload).toRequestBody(JSON_MEDIA_TYPE))
                .build()
        }.getOrElse {
            return DeliveryResult(false, retryable = false, errorMessage = "Invalid Gotify URL: ${it.message}")
        }

        return HttpDeliveryHelper.executeRequest(client, request)
    }
}

@Serializable
private data class PushoverPayload(
    val token: String,
    val user: String,
    val title: String,
    val message: String,
    val priority: Int,
    val device: String? = null,
    val sound: String? = null,
    val retry: Int? = null,
    val expire: Int? = null,
)

class PushoverSender(
    private val client: OkHttpClient,
    private val apiUrl: String = "https://api.pushover.net/1/messages.json",
) : DeliverySender<PushoverChannel> {
    override suspend fun send(
        channel: PushoverChannel,
        event: CapturedEvent,
        rendered: RenderedMessage,
    ): DeliveryResult {
        val token = channel.apiToken.trim()
        val user = channel.userKey.trim()
        if (token.isEmpty() || user.isEmpty()) {
            return DeliveryResult(false, retryable = false, errorMessage = "Pushover API token and user key are required")
        }
        val prio = channel.priority.coerceIn(-2, 2)
        val payload = PushoverPayload(
            token = token,
            user = user,
            title = rendered.subject.ifBlank { "NotifyMe" },
            message = rendered.content.ifBlank { "(empty)" },
            priority = prio,
            device = channel.device.trim().ifEmpty { null },
            sound = channel.sound.trim().ifEmpty { null },
            retry = if (prio == 2) 60 else null,
            expire = if (prio == 2) 3600 else null,
        )
        val request = Request.Builder()
            .url(apiUrl)
            .post(json.encodeToString(payload).toRequestBody(JSON_MEDIA_TYPE))
            .build()

        return HttpDeliveryHelper.executeRequest(client, request) { _, respBody ->
            val obj = parseJsonObjectOrNull(respBody)
            val status = obj?.intField("status")
            if (status != null && status != 1) {
                "Pushover error: $respBody"
            } else {
                null
            }
        }
    }
}

@Serializable
private data class ServerChanPayload(
    val title: String,
    val desp: String,
)

class ServerChanSender(private val client: OkHttpClient) : DeliverySender<ServerChanChannel> {
    override suspend fun send(
        channel: ServerChanChannel,
        event: CapturedEvent,
        rendered: RenderedMessage,
    ): DeliveryResult {
        val key = channel.sendKey.trim()
        val customUrl = channel.customApiUrl.trim()
        val url = resolveServerChanUrl(key, customUrl)
            ?: return DeliveryResult(false, retryable = false, errorMessage = "ServerChan SendKey is required")

        val payload = ServerChanPayload(
            title = rendered.subject.ifBlank { "NotifyMe" }.take(256),
            desp = rendered.content.ifBlank { "(empty)" },
        )
        val request = runCatching {
            Request.Builder()
                .url(url)
                .post(json.encodeToString(payload).toRequestBody(JSON_MEDIA_TYPE))
                .build()
        }.getOrElse {
            return DeliveryResult(false, retryable = false, errorMessage = "Invalid ServerChan URL: ${it.message}")
        }

        return HttpDeliveryHelper.executeRequest(client, request) { _, respBody ->
            val obj = parseJsonObjectOrNull(respBody)
            val code = obj?.intField("code")
            if (code != null && code != 0) {
                "ServerChan error (code $code): ${obj.stringField("message") ?: respBody}"
            } else {
                null
            }
        }
    }

    companion object {
        private val SCTP_REGEX = Regex("^sctp(\\d+)t", RegexOption.IGNORE_CASE)

        fun resolveServerChanUrl(sendKey: String, customApiUrl: String): String? {
            if (customApiUrl.isNotBlank()) return customApiUrl
            if (sendKey.isBlank()) return null
            val match = SCTP_REGEX.find(sendKey)
            return if (match != null) {
                val uid = match.groupValues[1]
                "https://$uid.push.ft07.com/send/$sendKey.send"
            } else {
                "https://sctapi.ftqq.com/$sendKey.send"
            }
        }
    }
}
