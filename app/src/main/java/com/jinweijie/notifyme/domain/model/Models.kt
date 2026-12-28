package com.jinweijie.notifyme.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class EventType {
    SMS,
    MMS,
    INCOMING_CALL,
    MISSED_CALL,
}

@Serializable
enum class CaptureSource {
    BROADCAST,
    INBOX_FALLBACK,
    SIMULATED,
}

@Serializable
data class CapturedEvent(
    val id: String = UUID.randomUUID().toString(),
    val type: EventType,
    val source: CaptureSource = CaptureSource.BROADCAST,
    val sender: String,
    val contactName: String? = null,
    val message: String,
    val simSlot: Int? = null, // 1-based (1, 2, ...) or null if unknown / single-SIM
    val simDisplayName: String? = null,
    val timestampMs: Long = System.currentTimeMillis(),
) {
    val senderDisplay: String
        get() = if (!contactName.isNullOrBlank()) "$contactName ($sender)" else sender

    val simSlotLabel: String
        get() = simSlot?.let { "SIM $it" } ?: ""
}

@Serializable
enum class CallForwardMode {
    INCOMING_ONLY,
    MISSED_ONLY,
    BOTH,
}

@Serializable
data class TemplateConfig(
    val smsSubject: String = DEFAULT_SMS_SUBJECT,
    val smsContent: String = DEFAULT_SMS_CONTENT,
    val incomingCallSubject: String = DEFAULT_INCOMING_CALL_SUBJECT,
    val incomingCallContent: String = DEFAULT_INCOMING_CALL_CONTENT,
    val missedCallSubject: String = DEFAULT_MISSED_CALL_SUBJECT,
    val missedCallContent: String = DEFAULT_MISSED_CALL_CONTENT,
) {
    companion object {
        const val DEFAULT_SMS_SUBJECT = "[{{TYPE}}] {{SENDER_DISPLAY}}"
        const val DEFAULT_SMS_CONTENT = "{{MESSAGE}}"
        const val DEFAULT_INCOMING_CALL_SUBJECT = "[{{TYPE}}] {{SENDER_DISPLAY}}"
        const val DEFAULT_INCOMING_CALL_CONTENT = "Incoming call from {{SENDER_DISPLAY}} @ {{TIME}}"
        const val DEFAULT_MISSED_CALL_SUBJECT = "[{{TYPE}}] {{SENDER_DISPLAY}}"
        const val DEFAULT_MISSED_CALL_CONTENT = "Missed call from {{SENDER_DISPLAY}} @ {{TIME}}"
    }
}

@Serializable
data class ChannelFilter(
    val eventTypes: Set<EventType> = setOf(
        EventType.SMS,
        EventType.MMS,
        EventType.INCOMING_CALL,
        EventType.MISSED_CALL,
    ),
    val simSlotFilter: Int? = null, // null = all SIMs; 1 = SIM 1; 2 = SIM 2
)

@Serializable
enum class FilterAction {
    ALLOW,
    BLOCK,
}

@Serializable
enum class MatchMode {
    CONTAINS,
    EXACT,
    REGEX,
}

@Serializable
data class FilterRule(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val enabled: Boolean = true,
    val action: FilterAction = FilterAction.BLOCK,
    val eventTypes: Set<EventType> = EventType.entries.toSet(),
    val simSlotFilter: Int? = null,
    val senderPattern: String = "",
    val contentPattern: String = "",
    val matchMode: MatchMode = MatchMode.CONTAINS,
    val ignoreCase: Boolean = true,
    val targetChannelIds: Set<String> = emptySet(), // empty = applies to all channels
)

@Serializable
enum class ChannelKind {
    BARK,
    EMAIL,
    TELEGRAM,
    NTFY,
    GOTIFY,
    PUSHOVER,
    SERVERCHAN,
    DISCORD,
    SLACK,
    WECOM,
    FEISHU,
    DINGTALK,
    WEBHOOK,
}

@Serializable
enum class SmtpSecurityMode {
    SSL_TLS,
    STARTTLS,
    NONE,
}

@Serializable
enum class HttpMethod {
    POST,
    PUT,
    GET,
}

@Serializable
enum class WebhookContentType {
    JSON,
    FORM_URLENCODED,
    PLAIN_TEXT,
}

@Serializable
enum class NtfyAuthMode {
    NONE,
    BEARER_TOKEN,
    BASIC_AUTH,
}

@Serializable
enum class TelegramParseMode {
    PLAIN,
    HTML,
    MARKDOWN_V2,
}

@Serializable
data class HeaderEntry(
    val name: String,
    val value: String,
    val isSecret: Boolean = false,
)

@Serializable
sealed interface ChannelConfig {
    val id: String
    val name: String
    val enabled: Boolean
    val filter: ChannelFilter
    val customSubjectTemplate: String?
    val customContentTemplate: String?
    val kind: ChannelKind
}

@Serializable
@SerialName("bark")
data class BarkChannel(
    override val id: String = UUID.randomUUID().toString(),
    override val name: String = "Bark",
    override val enabled: Boolean = true,
    override val filter: ChannelFilter = ChannelFilter(),
    override val customSubjectTemplate: String? = null,
    override val customContentTemplate: String? = null,
    val serverUrl: String = "https://api.day.app",
    val deviceKey: String = "",
    val group: String = "NotifyMe",
    val iconUrl: String = "",
    val sound: String = "",
    val level: String = "active", // active | timeSensitive | passive | critical
    val isArchive: Boolean = true,
    val autoCopy: Boolean = false,
) : ChannelConfig {
    override val kind: ChannelKind get() = ChannelKind.BARK
}

@Serializable
@SerialName("email")
data class EmailChannel(
    override val id: String = UUID.randomUUID().toString(),
    override val name: String = "Email (SMTP)",
    override val enabled: Boolean = true,
    override val filter: ChannelFilter = ChannelFilter(),
    override val customSubjectTemplate: String? = null,
    override val customContentTemplate: String? = null,
    val smtpHost: String = "",
    val smtpPort: Int = 465,
    val securityMode: SmtpSecurityMode = SmtpSecurityMode.SSL_TLS,
    val username: String = "",
    val password: String = "",
    val fromAddress: String = "",
    val recipients: String = "",
) : ChannelConfig {
    override val kind: ChannelKind get() = ChannelKind.EMAIL
}

@Serializable
@SerialName("telegram")
data class TelegramChannel(
    override val id: String = UUID.randomUUID().toString(),
    override val name: String = "Telegram Bot",
    override val enabled: Boolean = true,
    override val filter: ChannelFilter = ChannelFilter(),
    override val customSubjectTemplate: String? = null,
    override val customContentTemplate: String? = null,
    val botToken: String = "",
    val chatId: String = "",
    val messageThreadId: String = "",
    val parseMode: TelegramParseMode = TelegramParseMode.HTML,
    val disableNotification: Boolean = false,
    val apiBaseUrl: String = "https://api.telegram.org",
) : ChannelConfig {
    override val kind: ChannelKind get() = ChannelKind.TELEGRAM
}

@Serializable
@SerialName("ntfy")
data class NtfyChannel(
    override val id: String = UUID.randomUUID().toString(),
    override val name: String = "ntfy",
    override val enabled: Boolean = true,
    override val filter: ChannelFilter = ChannelFilter(),
    override val customSubjectTemplate: String? = null,
    override val customContentTemplate: String? = null,
    val serverUrl: String = "https://ntfy.sh",
    val topic: String = "",
    val authMode: NtfyAuthMode = NtfyAuthMode.NONE,
    val token: String = "",
    val username: String = "",
    val password: String = "",
    val priority: Int = 3, // 1..5
    val tags: String = "",
) : ChannelConfig {
    override val kind: ChannelKind get() = ChannelKind.NTFY
}

@Serializable
@SerialName("gotify")
data class GotifyChannel(
    override val id: String = UUID.randomUUID().toString(),
    override val name: String = "Gotify",
    override val enabled: Boolean = true,
    override val filter: ChannelFilter = ChannelFilter(),
    override val customSubjectTemplate: String? = null,
    override val customContentTemplate: String? = null,
    val serverUrl: String = "",
    val appToken: String = "",
    val priority: Int = 5, // 0..10
) : ChannelConfig {
    override val kind: ChannelKind get() = ChannelKind.GOTIFY
}

@Serializable
@SerialName("pushover")
data class PushoverChannel(
    override val id: String = UUID.randomUUID().toString(),
    override val name: String = "Pushover",
    override val enabled: Boolean = true,
    override val filter: ChannelFilter = ChannelFilter(),
    override val customSubjectTemplate: String? = null,
    override val customContentTemplate: String? = null,
    val apiToken: String = "",
    val userKey: String = "",
    val device: String = "",
    val priority: Int = 0, // -2..2
    val sound: String = "",
) : ChannelConfig {
    override val kind: ChannelKind get() = ChannelKind.PUSHOVER
}

@Serializable
@SerialName("serverchan")
data class ServerChanChannel(
    override val id: String = UUID.randomUUID().toString(),
    override val name: String = "ServerChan",
    override val enabled: Boolean = true,
    override val filter: ChannelFilter = ChannelFilter(),
    override val customSubjectTemplate: String? = null,
    override val customContentTemplate: String? = null,
    val sendKey: String = "",
    val customApiUrl: String = "",
) : ChannelConfig {
    override val kind: ChannelKind get() = ChannelKind.SERVERCHAN
}

@Serializable
@SerialName("discord")
data class DiscordChannel(
    override val id: String = UUID.randomUUID().toString(),
    override val name: String = "Discord",
    override val enabled: Boolean = true,
    override val filter: ChannelFilter = ChannelFilter(),
    override val customSubjectTemplate: String? = null,
    override val customContentTemplate: String? = null,
    val webhookUrl: String = "",
    val username: String = "NotifyMe",
    val avatarUrl: String = "",
    val useEmbed: Boolean = true,
) : ChannelConfig {
    override val kind: ChannelKind get() = ChannelKind.DISCORD
}

@Serializable
@SerialName("slack")
data class SlackChannel(
    override val id: String = UUID.randomUUID().toString(),
    override val name: String = "Slack",
    override val enabled: Boolean = true,
    override val filter: ChannelFilter = ChannelFilter(),
    override val customSubjectTemplate: String? = null,
    override val customContentTemplate: String? = null,
    val webhookUrl: String = "",
) : ChannelConfig {
    override val kind: ChannelKind get() = ChannelKind.SLACK
}

@Serializable
@SerialName("wecom")
data class WeComChannel(
    override val id: String = UUID.randomUUID().toString(),
    override val name: String = "WeCom",
    override val enabled: Boolean = true,
    override val filter: ChannelFilter = ChannelFilter(),
    override val customSubjectTemplate: String? = null,
    override val customContentTemplate: String? = null,
    val webhookUrlOrKey: String = "",
    val useMarkdown: Boolean = false,
    val mentionAll: Boolean = false,
) : ChannelConfig {
    override val kind: ChannelKind get() = ChannelKind.WECOM
}

@Serializable
@SerialName("feishu")
data class FeishuChannel(
    override val id: String = UUID.randomUUID().toString(),
    override val name: String = "Feishu / Lark",
    override val enabled: Boolean = true,
    override val filter: ChannelFilter = ChannelFilter(),
    override val customSubjectTemplate: String? = null,
    override val customContentTemplate: String? = null,
    val webhookUrl: String = "",
    val signingSecret: String = "",
) : ChannelConfig {
    override val kind: ChannelKind get() = ChannelKind.FEISHU
}

@Serializable
@SerialName("dingtalk")
data class DingTalkChannel(
    override val id: String = UUID.randomUUID().toString(),
    override val name: String = "DingTalk",
    override val enabled: Boolean = true,
    override val filter: ChannelFilter = ChannelFilter(),
    override val customSubjectTemplate: String? = null,
    override val customContentTemplate: String? = null,
    val webhookUrl: String = "",
    val signingSecret: String = "",
    val useMarkdown: Boolean = true,
) : ChannelConfig {
    override val kind: ChannelKind get() = ChannelKind.DINGTALK
}

@Serializable
@SerialName("webhook")
data class WebhookChannel(
    override val id: String = UUID.randomUUID().toString(),
    override val name: String = "Webhook / HTTP",
    override val enabled: Boolean = true,
    override val filter: ChannelFilter = ChannelFilter(),
    override val customSubjectTemplate: String? = null,
    override val customContentTemplate: String? = null,
    val url: String = "",
    val method: HttpMethod = HttpMethod.POST,
    val headers: List<HeaderEntry> = emptyList(),
    val contentType: WebhookContentType = WebhookContentType.JSON,
    val bodyTemplate: String = DEFAULT_WEBHOOK_JSON_TEMPLATE,
) : ChannelConfig {
    override val kind: ChannelKind get() = ChannelKind.WEBHOOK

    companion object {
        const val DEFAULT_WEBHOOK_JSON_TEMPLATE =
            """{"type":"{{TYPE}}","sender":"{{SENDER}}","contact":"{{CONTACT}}","subject":"{{SUBJECT}}","message":"{{MESSAGE}}","sim":"{{SIM_SLOT}}","timestamp":"{{TIME}}"}"""
        const val DEFAULT_WEBHOOK_FORM_TEMPLATE =
            "type={{TYPE}}&sender={{SENDER}}&subject={{SUBJECT}}&message={{MESSAGE}}&timestamp={{TIME}}"
    }
}

@Serializable
data class AppSettings(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val masterEnabled: Boolean = true,
    val themeMode: String = "system", // "system" | "light" | "dark"
    val language: String = "system", // "system" | "en" | "zh"
    val keepAliveEnabled: Boolean = true,
    val inboxFallbackEnabled: Boolean = true,
    val captureMmsTextEnabled: Boolean = true,
    val callForwardMode: CallForwardMode = CallForwardMode.BOTH,
    val contactLookupEnabled: Boolean = true,
    val maxRetries: Int = 5,
    val historyRetentionDays: Int = 30,
    val templates: TemplateConfig = TemplateConfig(),
    val channels: List<ChannelConfig> = emptyList(),
    val filterRules: List<FilterRule> = emptyList(),
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}
