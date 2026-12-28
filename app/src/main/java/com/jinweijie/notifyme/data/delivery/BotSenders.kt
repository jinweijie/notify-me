package com.jinweijie.notifyme.data.delivery

import com.jinweijie.notifyme.data.delivery.HttpDeliveryHelper.JSON_MEDIA_TYPE
import com.jinweijie.notifyme.data.delivery.HttpDeliveryHelper.boolField
import com.jinweijie.notifyme.data.delivery.HttpDeliveryHelper.intField
import com.jinweijie.notifyme.data.delivery.HttpDeliveryHelper.json
import com.jinweijie.notifyme.data.delivery.HttpDeliveryHelper.parseJsonObjectOrNull
import com.jinweijie.notifyme.data.delivery.HttpDeliveryHelper.stringField
import com.jinweijie.notifyme.domain.crypto.HmacSigner
import com.jinweijie.notifyme.domain.model.CapturedEvent
import com.jinweijie.notifyme.domain.model.DingTalkChannel
import com.jinweijie.notifyme.domain.model.DiscordChannel
import com.jinweijie.notifyme.domain.model.EventType
import com.jinweijie.notifyme.domain.model.FeishuChannel
import com.jinweijie.notifyme.domain.model.SlackChannel
import com.jinweijie.notifyme.domain.model.TelegramChannel
import com.jinweijie.notifyme.domain.model.TelegramParseMode
import com.jinweijie.notifyme.domain.model.WeComChannel
import com.jinweijie.notifyme.domain.template.RenderedMessage
import com.jinweijie.notifyme.domain.template.TemplateRenderer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.Instant

@Serializable
private data class TelegramSendMessagePayload(
    @SerialName("chat_id") val chatId: String,
    val text: String,
    @SerialName("parse_mode") val parseMode: String? = null,
    @SerialName("message_thread_id") val messageThreadId: Long? = null,
    @SerialName("disable_notification") val disableNotification: Boolean? = null,
)

class TelegramSender(private val client: OkHttpClient) : DeliverySender<TelegramChannel> {
    override suspend fun send(
        channel: TelegramChannel,
        event: CapturedEvent,
        rendered: RenderedMessage,
    ): DeliveryResult {
        val token = channel.botToken.trim()
        val chatId = channel.chatId.trim()
        if (token.isEmpty() || chatId.isEmpty()) {
            return DeliveryResult(false, retryable = false, errorMessage = "Telegram Bot Token and Chat ID are required")
        }
        val base = channel.apiBaseUrl.trim().trimEnd('/').ifEmpty { "https://api.telegram.org" }
        val endpoint = "$base/bot$token/sendMessage"

        val (text, parseMode) = when (channel.parseMode) {
            TelegramParseMode.HTML -> {
                val safeTitle = TemplateRenderer.escapeHtml(rendered.subject)
                val safeBody = TemplateRenderer.escapeHtml(rendered.content)
                "<b>$safeTitle</b>\n$safeBody" to "HTML"
            }
            TelegramParseMode.MARKDOWN_V2 -> {
                "${rendered.subject}\n${rendered.content}" to "MarkdownV2"
            }
            TelegramParseMode.PLAIN -> {
                "${rendered.subject}\n${rendered.content}" to null
            }
        }

        val payload = TelegramSendMessagePayload(
            chatId = chatId,
            text = text.take(4096),
            parseMode = parseMode,
            messageThreadId = channel.messageThreadId.trim().toLongOrNull(),
            disableNotification = if (channel.disableNotification) true else null,
        )
        val request = runCatching {
            Request.Builder()
                .url(endpoint)
                .post(json.encodeToString(payload).toRequestBody(JSON_MEDIA_TYPE))
                .build()
        }.getOrElse {
            return DeliveryResult(false, retryable = false, errorMessage = "Invalid Telegram API URL: ${it.message}")
        }

        return HttpDeliveryHelper.executeRequest(client, request) { _, respBody ->
            val obj = parseJsonObjectOrNull(respBody)
            if (obj?.boolField("ok") == false) {
                "Telegram error: ${obj.stringField("description") ?: respBody}"
            } else {
                null
            }
        }
    }
}

@Serializable
private data class DiscordEmbedFooter(val text: String)

@Serializable
private data class DiscordEmbed(
    val title: String,
    val description: String,
    val color: Int,
    val timestamp: String,
    val footer: DiscordEmbedFooter? = null,
)

@Serializable
private data class DiscordPayload(
    val username: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    val content: String? = null,
    val embeds: List<DiscordEmbed>? = null,
)

class DiscordSender(private val client: OkHttpClient) : DeliverySender<DiscordChannel> {
    override suspend fun send(
        channel: DiscordChannel,
        event: CapturedEvent,
        rendered: RenderedMessage,
    ): DeliveryResult {
        val url = channel.webhookUrl.trim()
        if (url.isEmpty()) {
            return DeliveryResult(false, retryable = false, errorMessage = "Discord webhook URL is required")
        }
        val color = when (event.type) {
            EventType.SMS, EventType.MMS -> 0x2563EB
            EventType.INCOMING_CALL -> 0x0F766E
            EventType.MISSED_CALL -> 0xDC2626
        }
        val footerText = listOfNotNull(
            event.simSlotLabel.takeIf { it.isNotBlank() },
            event.simDisplayName?.takeIf { it.isNotBlank() },
            rendered.eventTypeLabel,
        ).joinToString(" · ").ifBlank { "NotifyMe" }

        val payload = if (channel.useEmbed) {
            DiscordPayload(
                username = channel.username.trim().ifEmpty { null },
                avatarUrl = channel.avatarUrl.trim().ifEmpty { null },
                embeds = listOf(
                    DiscordEmbed(
                        title = rendered.subject.take(256),
                        description = rendered.content.take(4096),
                        color = color,
                        timestamp = Instant.ofEpochMilli(event.timestampMs).toString(),
                        footer = DiscordEmbedFooter(footerText),
                    )
                ),
            )
        } else {
            DiscordPayload(
                username = channel.username.trim().ifEmpty { null },
                avatarUrl = channel.avatarUrl.trim().ifEmpty { null },
                content = "**${rendered.subject}**\n${rendered.content}".take(2000),
            )
        }

        val request = runCatching {
            Request.Builder()
                .url(url)
                .post(json.encodeToString(payload).toRequestBody(JSON_MEDIA_TYPE))
                .build()
        }.getOrElse {
            return DeliveryResult(false, retryable = false, errorMessage = "Invalid Discord webhook URL: ${it.message}")
        }

        return HttpDeliveryHelper.executeRequest(client, request)
    }
}

@Serializable
private data class SlackTextObj(
    val type: String,
    val text: String,
)

@Serializable
private data class SlackBlock(
    val type: String,
    val text: SlackTextObj? = null,
    val elements: List<SlackTextObj>? = null,
)

@Serializable
private data class SlackPayload(
    val text: String,
    val blocks: List<SlackBlock>,
)

class SlackSender(private val client: OkHttpClient) : DeliverySender<SlackChannel> {
    override suspend fun send(
        channel: SlackChannel,
        event: CapturedEvent,
        rendered: RenderedMessage,
    ): DeliveryResult {
        val url = channel.webhookUrl.trim()
        if (url.isEmpty()) {
            return DeliveryResult(false, retryable = false, errorMessage = "Slack webhook URL is required")
        }
        val meta = listOfNotNull(
            rendered.eventTypeLabel,
            event.simSlotLabel.takeIf { it.isNotBlank() },
            rendered.formattedTime,
        ).joinToString(" · ")

        val payload = SlackPayload(
            text = "${rendered.subject}\n${rendered.content}",
            blocks = listOf(
                SlackBlock(type = "header", text = SlackTextObj("plain_text", rendered.subject.take(150))),
                SlackBlock(type = "section", text = SlackTextObj("mrkdwn", rendered.content.take(3000))),
                SlackBlock(type = "context", elements = listOf(SlackTextObj("mrkdwn", meta))),
            ),
        )
        val request = runCatching {
            Request.Builder()
                .url(url)
                .post(json.encodeToString(payload).toRequestBody(JSON_MEDIA_TYPE))
                .build()
        }.getOrElse {
            return DeliveryResult(false, retryable = false, errorMessage = "Invalid Slack webhook URL: ${it.message}")
        }

        return HttpDeliveryHelper.executeRequest(client, request)
    }
}

@Serializable
private data class WeComTextBody(
    val content: String,
    @SerialName("mentioned_list") val mentionedList: List<String>? = null,
)

@Serializable
private data class WeComMarkdownBody(val content: String)

@Serializable
private data class WeComPayload(
    val msgtype: String,
    val text: WeComTextBody? = null,
    val markdown: WeComMarkdownBody? = null,
)

class WeComSender(private val client: OkHttpClient) : DeliverySender<WeComChannel> {
    override suspend fun send(
        channel: WeComChannel,
        event: CapturedEvent,
        rendered: RenderedMessage,
    ): DeliveryResult {
        val raw = channel.webhookUrlOrKey.trim()
        if (raw.isEmpty()) {
            return DeliveryResult(false, retryable = false, errorMessage = "WeCom webhook URL or key is required")
        }
        val url = if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) {
            raw
        } else {
            "https://qyapi.weixin.qq.com/cgi-bin/webhook/send?key=$raw"
        }
        val payload = if (channel.useMarkdown) {
            WeComPayload(
                msgtype = "markdown",
                markdown = WeComMarkdownBody("### ${rendered.subject}\n${rendered.content}"),
            )
        } else {
            WeComPayload(
                msgtype = "text",
                text = WeComTextBody(
                    content = "${rendered.subject}\n${rendered.content}",
                    mentionedList = if (channel.mentionAll) listOf("@all") else null,
                ),
            )
        }
        val request = runCatching {
            Request.Builder()
                .url(url)
                .post(json.encodeToString(payload).toRequestBody(JSON_MEDIA_TYPE))
                .build()
        }.getOrElse {
            return DeliveryResult(false, retryable = false, errorMessage = "Invalid WeCom URL: ${it.message}")
        }

        return HttpDeliveryHelper.executeRequest(client, request) { _, respBody ->
            val obj = parseJsonObjectOrNull(respBody)
            val errCode = obj?.intField("errcode")
            if (errCode != null && errCode != 0) {
                "WeCom error ($errCode): ${obj.stringField("errmsg") ?: respBody}"
            } else {
                null
            }
        }
    }
}

@Serializable
private data class FeishuTextContent(val text: String)

@Serializable
private data class FeishuPayload(
    @SerialName("msg_type") val msgType: String = "text",
    val content: FeishuTextContent,
    val timestamp: String? = null,
    val sign: String? = null,
)

class FeishuSender(
    private val client: OkHttpClient,
    private val clockSeconds: () -> Long = { System.currentTimeMillis() / 1000L },
) : DeliverySender<FeishuChannel> {
    override suspend fun send(
        channel: FeishuChannel,
        event: CapturedEvent,
        rendered: RenderedMessage,
    ): DeliveryResult {
        val url = channel.webhookUrl.trim()
        if (url.isEmpty()) {
            return DeliveryResult(false, retryable = false, errorMessage = "Feishu webhook URL is required")
        }
        val secret = channel.signingSecret.trim()
        val ts = if (secret.isNotEmpty()) clockSeconds() else null
        val sign = if (ts != null) HmacSigner.signFeishu(ts, secret) else null

        val payload = FeishuPayload(
            content = FeishuTextContent("${rendered.subject}\n${rendered.content}"),
            timestamp = ts?.toString(),
            sign = sign,
        )
        val request = runCatching {
            Request.Builder()
                .url(url)
                .post(json.encodeToString(payload).toRequestBody(JSON_MEDIA_TYPE))
                .build()
        }.getOrElse {
            return DeliveryResult(false, retryable = false, errorMessage = "Invalid Feishu URL: ${it.message}")
        }

        return HttpDeliveryHelper.executeRequest(client, request) { _, respBody ->
            val obj = parseJsonObjectOrNull(respBody)
            val code = obj?.intField("code") ?: obj?.intField("StatusCode")
            if (code != null && code != 0) {
                val msg = obj?.stringField("msg") ?: obj?.stringField("StatusMessage") ?: respBody
                "Feishu error ($code): $msg"
            } else {
                null
            }
        }
    }
}

@Serializable
private data class DingTalkText(val content: String)

@Serializable
private data class DingTalkMarkdown(val title: String, val text: String)

@Serializable
private data class DingTalkPayload(
    val msgtype: String,
    val text: DingTalkText? = null,
    val markdown: DingTalkMarkdown? = null,
)

class DingTalkSender(
    private val client: OkHttpClient,
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
) : DeliverySender<DingTalkChannel> {
    override suspend fun send(
        channel: DingTalkChannel,
        event: CapturedEvent,
        rendered: RenderedMessage,
    ): DeliveryResult {
        val baseUrl = channel.webhookUrl.trim()
        if (baseUrl.isEmpty()) {
            return DeliveryResult(false, retryable = false, errorMessage = "DingTalk webhook URL is required")
        }
        val parsed = baseUrl.toHttpUrlOrNull()
            ?: return DeliveryResult(false, retryable = false, errorMessage = "Invalid DingTalk webhook URL")

        val finalUrl = if (channel.signingSecret.isNotBlank()) {
            val ts = clockMillis()
            val encodedSign = HmacSigner.signDingTalk(ts, channel.signingSecret.trim())
            parsed.newBuilder()
                .setQueryParameter("timestamp", ts.toString())
                .setEncodedQueryParameter("sign", encodedSign)
                .build()
        } else {
            parsed
        }

        val payload = if (channel.useMarkdown) {
            DingTalkPayload(
                msgtype = "markdown",
                markdown = DingTalkMarkdown(
                    title = rendered.subject.ifBlank { "NotifyMe" },
                    text = "### ${rendered.subject}\n\n${rendered.content}",
                ),
            )
        } else {
            DingTalkPayload(
                msgtype = "text",
                text = DingTalkText("${rendered.subject}\n${rendered.content}"),
            )
        }

        val request = Request.Builder()
            .url(finalUrl)
            .post(json.encodeToString(payload).toRequestBody(JSON_MEDIA_TYPE))
            .build()

        return HttpDeliveryHelper.executeRequest(client, request) { _, respBody ->
            val obj = parseJsonObjectOrNull(respBody)
            val errCode = obj?.intField("errcode")
            if (errCode != null && errCode != 0) {
                "DingTalk error ($errCode): ${obj.stringField("errmsg") ?: respBody}"
            } else {
                null
            }
        }
    }
}
