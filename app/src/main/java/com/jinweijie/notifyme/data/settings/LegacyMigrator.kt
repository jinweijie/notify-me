package com.jinweijie.notifyme.data.settings

import android.content.Context
import android.content.SharedPreferences
import com.jinweijie.notifyme.domain.model.AppSettings
import com.jinweijie.notifyme.domain.model.BarkChannel
import com.jinweijie.notifyme.domain.model.ChannelConfig
import com.jinweijie.notifyme.domain.model.EmailChannel
import com.jinweijie.notifyme.domain.model.HeaderEntry
import com.jinweijie.notifyme.domain.model.HttpMethod
import com.jinweijie.notifyme.domain.model.SmtpSecurityMode
import com.jinweijie.notifyme.domain.model.TemplateConfig
import com.jinweijie.notifyme.domain.model.WebhookChannel
import com.jinweijie.notifyme.domain.model.WebhookContentType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class LegacyAppConfigSnapshot(
    val smsSubjectTemplate: String?,
    val smsContentTemplate: String?,
    val phoneSubjectTemplate: String?,
    val phoneContentTemplate: String?,
    val barkEnabled: Boolean,
    val barkEndpoint: String?,
    val barkDeviceKey: String?,
    val emailEnabled: Boolean,
    val emailSmtp: String?,
    val emailPort: String?,
    val emailUseSsl: Boolean,
    val emailUsername: String?,
    val emailPassword: String?,
    val emailRecipient: String?,
    val webhookEnabled: Boolean,
    val webhookEndpoint: String?,
    val webhookHeadersJson: String?,
    val webhookBodyTemplate: String?,
    val webhookFormUrlEncoded: Boolean,
    val httpEnabled: Boolean,
    val httpEndpoint: String?,
    val httpHeadersJson: String?,
    val httpBodyTemplate: String?,
    val httpFormUrlEncoded: Boolean,
)

object LegacyMigrator {
    private const val LEGACY_PREFS_NAME = "AppConfig"
    private const val MIGRATED_KEY = "migrated_to_v2"

    fun migrateIfNeeded(context: Context, settingsStore: SettingsStore): Boolean {
        val prefs = context.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(MIGRATED_KEY, false)) return false
        if (prefs.all.isEmpty()) {
            prefs.edit().putBoolean(MIGRATED_KEY, true).apply()
            return false
        }
        val snapshot = readSnapshot(prefs)
        val migrated = buildMigratedSettings(snapshot, settingsStore.current())
        if (migrated != null) {
            settingsStore.replace(migrated)
        }
        prefs.edit().putBoolean(MIGRATED_KEY, true).apply()
        return migrated != null
    }

    internal fun readSnapshot(prefs: SharedPreferences): LegacyAppConfigSnapshot =
        LegacyAppConfigSnapshot(
            smsSubjectTemplate = prefs.getString("sms_subject_template", null),
            smsContentTemplate = prefs.getString("sms_content_template", null),
            phoneSubjectTemplate = prefs.getString("phone_subject_template", null),
            phoneContentTemplate = prefs.getString("phone_content_template", null),
            barkEnabled = prefs.getBoolean("enable_bark", false),
            barkEndpoint = prefs.getString("endpoint", null),
            barkDeviceKey = prefs.getString("device_key", null),
            emailEnabled = prefs.getBoolean("enable_email", false),
            emailSmtp = prefs.getString("email_smtp", null),
            emailPort = prefs.getString("email_port", null),
            emailUseSsl = prefs.getBoolean("email_use_ssl", false),
            emailUsername = prefs.getString("email_username", null),
            emailPassword = prefs.getString("email_password", null),
            emailRecipient = prefs.getString("email_recipient", null),
            webhookEnabled = prefs.getBoolean("enable_webhook", false),
            webhookEndpoint = prefs.getString("webhook_endpoint", null),
            webhookHeadersJson = prefs.getString("webhook_headers", null),
            webhookBodyTemplate = prefs.getString("webhook_body_template", null),
            webhookFormUrlEncoded = prefs.getBoolean("webhook_post_as_form_url_encoded", false),
            httpEnabled = prefs.getBoolean("enable_http", false),
            httpEndpoint = prefs.getString("http_endpoint", null),
            httpHeadersJson = prefs.getString("http_headers", null),
            httpBodyTemplate = prefs.getString("http_body_template", null),
            httpFormUrlEncoded = prefs.getBoolean("http_post_as_form_url_encoded", false),
        )

    fun buildMigratedSettings(
        legacy: LegacyAppConfigSnapshot,
        base: AppSettings = AppSettings(),
    ): AppSettings? {
        val channels = mutableListOf<ChannelConfig>()

        if (!legacy.barkEndpoint.isNullOrBlank() || !legacy.barkDeviceKey.isNullOrBlank()) {
            channels += BarkChannel(
                id = "migrated_bark",
                name = "Bark",
                enabled = legacy.barkEnabled,
                serverUrl = legacy.barkEndpoint.orEmpty().trim().ifEmpty { "https://api.day.app" },
                deviceKey = legacy.barkDeviceKey.orEmpty().trim(),
            )
        }

        if (!legacy.emailSmtp.isNullOrBlank() || !legacy.emailUsername.isNullOrBlank()) {
            channels += EmailChannel(
                id = "migrated_email",
                name = "Email (SMTP)",
                enabled = legacy.emailEnabled,
                smtpHost = legacy.emailSmtp.orEmpty().trim(),
                smtpPort = legacy.emailPort?.trim()?.toIntOrNull()
                    ?: if (legacy.emailUseSsl) 465 else 587,
                securityMode = if (legacy.emailUseSsl) SmtpSecurityMode.SSL_TLS else SmtpSecurityMode.STARTTLS,
                username = legacy.emailUsername.orEmpty().trim(),
                password = legacy.emailPassword.orEmpty(),
                fromAddress = legacy.emailUsername.orEmpty().trim(),
                recipients = legacy.emailRecipient.orEmpty().trim(),
            )
        }

        if (!legacy.webhookEndpoint.isNullOrBlank()) {
            channels += WebhookChannel(
                id = "migrated_webhook",
                name = "Webhook",
                enabled = legacy.webhookEnabled,
                url = legacy.webhookEndpoint.trim(),
                method = HttpMethod.POST,
                headers = parseLegacyHeadersJson(legacy.webhookHeadersJson),
                contentType = if (legacy.webhookFormUrlEncoded) {
                    WebhookContentType.FORM_URLENCODED
                } else {
                    WebhookContentType.JSON
                },
                bodyTemplate = resolveLegacyBody(
                    legacy.webhookBodyTemplate,
                    legacy.webhookFormUrlEncoded,
                ),
            )
        }

        if (!legacy.httpEndpoint.isNullOrBlank()) {
            channels += WebhookChannel(
                id = "migrated_http",
                name = "HTTP Endpoint",
                enabled = legacy.httpEnabled,
                url = legacy.httpEndpoint.trim(),
                method = HttpMethod.POST,
                headers = parseLegacyHeadersJson(legacy.httpHeadersJson),
                contentType = if (legacy.httpFormUrlEncoded) {
                    WebhookContentType.FORM_URLENCODED
                } else {
                    WebhookContentType.JSON
                },
                bodyTemplate = resolveLegacyBody(
                    legacy.httpBodyTemplate,
                    legacy.httpFormUrlEncoded,
                ),
            )
        }

        val hasTemplates = !legacy.smsSubjectTemplate.isNullOrBlank() ||
            !legacy.smsContentTemplate.isNullOrBlank() ||
            !legacy.phoneSubjectTemplate.isNullOrBlank() ||
            !legacy.phoneContentTemplate.isNullOrBlank()

        if (channels.isEmpty() && !hasTemplates) return null

        val templates = base.templates.copy(
            smsSubject = legacy.smsSubjectTemplate?.takeIf { it.isNotBlank() }
                ?: TemplateConfig.DEFAULT_SMS_SUBJECT,
            smsContent = legacy.smsContentTemplate?.takeIf { it.isNotBlank() }
                ?: TemplateConfig.DEFAULT_SMS_CONTENT,
            incomingCallSubject = legacy.phoneSubjectTemplate?.takeIf { it.isNotBlank() }
                ?: TemplateConfig.DEFAULT_INCOMING_CALL_SUBJECT,
            incomingCallContent = legacy.phoneContentTemplate?.takeIf { it.isNotBlank() }
                ?: TemplateConfig.DEFAULT_INCOMING_CALL_CONTENT,
        )

        return base.copy(
            templates = templates,
            channels = base.channels + channels,
        )
    }

    private fun resolveLegacyBody(template: String?, formUrlEncoded: Boolean): String {
        if (formUrlEncoded) {
            return WebhookChannel.DEFAULT_WEBHOOK_FORM_TEMPLATE
        }
        return template?.takeIf { it.isNotBlank() }
            ?: """{"type":"<TYPE>","sender":"<SENDER>","message":"<MESSAGE>","timestamp":"<TIMESTAMP>"}"""
    }

    internal fun parseLegacyHeadersJson(rawJson: String?): List<HeaderEntry> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val obj = Json.parseToJsonElement(rawJson).jsonObject
            obj.entries.map { (k, v) ->
                val isSecret = k.contains("auth", ignoreCase = true) ||
                    k.contains("token", ignoreCase = true) ||
                    k.contains("key", ignoreCase = true) ||
                    k.contains("secret", ignoreCase = true)
                HeaderEntry(
                    name = k.trim(),
                    value = v.jsonPrimitive.content,
                    isSecret = isSecret,
                )
            }.filter { it.name.isNotBlank() }
        }.getOrDefault(emptyList())
    }
}
