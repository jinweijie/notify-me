package com.jinweijie.notifyme.domain.model

data class SmtpPreset(
    val id: String,
    val label: String,
    val host: String,
    val port: Int,
    val securityMode: SmtpSecurityMode,
)

data class WebhookTemplatePreset(
    val id: String,
    val label: String,
    val urlHint: String,
    val method: HttpMethod,
    val contentType: WebhookContentType,
    val headers: List<HeaderEntry>,
    val bodyTemplate: String,
)

object ChannelPresets {
    val smtpPresets: List<SmtpPreset> = listOf(
        SmtpPreset("gmail", "Gmail", "smtp.gmail.com", 465, SmtpSecurityMode.SSL_TLS),
        SmtpPreset("outlook", "Outlook / Office 365", "smtp.office365.com", 587, SmtpSecurityMode.STARTTLS),
        SmtpPreset("icloud", "iCloud Mail", "smtp.mail.me.com", 587, SmtpSecurityMode.STARTTLS),
        SmtpPreset("qq", "QQ Mail", "smtp.qq.com", 465, SmtpSecurityMode.SSL_TLS),
        SmtpPreset("163", "163 Mail", "smtp.163.com", 465, SmtpSecurityMode.SSL_TLS),
        SmtpPreset("126", "126 Mail", "smtp.126.com", 465, SmtpSecurityMode.SSL_TLS),
        SmtpPreset("fastmail", "Fastmail", "smtp.fastmail.com", 465, SmtpSecurityMode.SSL_TLS),
    )

    val webhookPresets: List<WebhookTemplatePreset> = listOf(
        WebhookTemplatePreset(
            id = "generic_json",
            label = "Generic JSON",
            urlHint = "https://example.com/webhook",
            method = HttpMethod.POST,
            contentType = WebhookContentType.JSON,
            headers = emptyList(),
            bodyTemplate = WebhookChannel.DEFAULT_WEBHOOK_JSON_TEMPLATE,
        ),
        WebhookTemplatePreset(
            id = "form_urlencoded",
            label = "Form URL-Encoded",
            urlHint = "https://example.com/notify",
            method = HttpMethod.POST,
            contentType = WebhookContentType.FORM_URLENCODED,
            headers = emptyList(),
            bodyTemplate = WebhookChannel.DEFAULT_WEBHOOK_FORM_TEMPLATE,
        ),
        WebhookTemplatePreset(
            id = "pushplus",
            label = "PushPlus",
            urlHint = "https://www.pushplus.plus/send",
            method = HttpMethod.POST,
            contentType = WebhookContentType.JSON,
            headers = emptyList(),
            bodyTemplate = """{"token":"YOUR_PUSHPLUS_TOKEN","title":"{{SUBJECT}}","content":"{{CONTENT}}","template":"txt"}""",
        ),
        WebhookTemplatePreset(
            id = "pushdeer",
            label = "PushDeer",
            urlHint = "https://api2.pushdeer.com/message/push",
            method = HttpMethod.POST,
            contentType = WebhookContentType.JSON,
            headers = emptyList(),
            bodyTemplate = """{"pushkey":"YOUR_PUSHKEY","text":"{{SUBJECT}}","desp":"{{CONTENT}}","type":"text"}""",
        ),
        WebhookTemplatePreset(
            id = "home_assistant",
            label = "Home Assistant",
            urlHint = "http://homeassistant.local:8123/api/services/notify/mobile_app",
            method = HttpMethod.POST,
            contentType = WebhookContentType.JSON,
            headers = listOf(HeaderEntry("Authorization", "Bearer YOUR_LONG_LIVED_TOKEN", isSecret = true)),
            bodyTemplate = """{"title":"{{SUBJECT}}","message":"{{CONTENT}}"}""",
        ),
    )

    fun createDefaultChannel(kind: ChannelKind): ChannelConfig = when (kind) {
        ChannelKind.BARK -> BarkChannel()
        ChannelKind.EMAIL -> EmailChannel()
        ChannelKind.TELEGRAM -> TelegramChannel()
        ChannelKind.NTFY -> NtfyChannel()
        ChannelKind.GOTIFY -> GotifyChannel()
        ChannelKind.PUSHOVER -> PushoverChannel()
        ChannelKind.SERVERCHAN -> ServerChanChannel()
        ChannelKind.DISCORD -> DiscordChannel()
        ChannelKind.SLACK -> SlackChannel()
        ChannelKind.WECOM -> WeComChannel()
        ChannelKind.FEISHU -> FeishuChannel()
        ChannelKind.DINGTALK -> DingTalkChannel()
        ChannelKind.WEBHOOK -> WebhookChannel()
    }
}
