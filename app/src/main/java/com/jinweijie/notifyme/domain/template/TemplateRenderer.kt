package com.jinweijie.notifyme.domain.template

import com.jinweijie.notifyme.domain.model.CapturedEvent
import com.jinweijie.notifyme.domain.model.ChannelConfig
import com.jinweijie.notifyme.domain.model.EventType
import com.jinweijie.notifyme.domain.model.TemplateConfig
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class RenderMode {
    PLAIN,
    JSON_VALUE,
    URL_ENCODED,
    HTML,
}

data class RenderedMessage(
    val subject: String,
    val content: String,
    val formattedTime: String,
    val eventTypeLabel: String,
)

object TemplateRenderer {
    private val defaultTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US)

    val availableTokens: List<String> = listOf(
        "{{TYPE}}",
        "{{SENDER}}",
        "{{CONTACT}}",
        "{{SENDER_DISPLAY}}",
        "{{MESSAGE}}",
        "{{TIME}}",
        "{{SIM_SLOT}}",
        "{{SIM_NAME}}",
    )

    fun eventTypeLabel(type: EventType): String = when (type) {
        EventType.SMS -> "SMS"
        EventType.MMS -> "MMS"
        EventType.INCOMING_CALL -> "Call"
        EventType.MISSED_CALL -> "Missed Call"
    }

    fun formatTimestamp(
        timestampMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String = defaultTimeFormatter.format(Instant.ofEpochMilli(timestampMs).atZone(zoneId))

    fun renderEvent(
        event: CapturedEvent,
        templates: TemplateConfig,
        channel: ChannelConfig? = null,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): RenderedMessage {
        val (defaultSubject, defaultContent) = when (event.type) {
            EventType.SMS, EventType.MMS -> templates.smsSubject to templates.smsContent
            EventType.INCOMING_CALL -> templates.incomingCallSubject to templates.incomingCallContent
            EventType.MISSED_CALL -> templates.missedCallSubject to templates.missedCallContent
        }
        val subjectTemplate = channel?.customSubjectTemplate?.takeIf { it.isNotBlank() } ?: defaultSubject
        val contentTemplate = channel?.customContentTemplate?.takeIf { it.isNotBlank() } ?: defaultContent

        val formattedTime = formatTimestamp(event.timestampMs, zoneId)
        val typeLabel = eventTypeLabel(event.type)
        val baseVars = buildVariables(event, formattedTime, typeLabel, subject = "", content = "")

        val renderedSubject = renderTemplate(subjectTemplate, baseVars, RenderMode.PLAIN)
        val renderedContent = renderTemplate(contentTemplate, baseVars, RenderMode.PLAIN)

        return RenderedMessage(
            subject = renderedSubject,
            content = renderedContent,
            formattedTime = formattedTime,
            eventTypeLabel = typeLabel,
        )
    }

    fun renderPayloadTemplate(
        template: String,
        event: CapturedEvent,
        rendered: RenderedMessage,
        mode: RenderMode,
    ): String {
        val vars = buildVariables(
            event = event,
            formattedTime = rendered.formattedTime,
            typeLabel = rendered.eventTypeLabel,
            subject = rendered.subject,
            content = rendered.content,
        )
        return renderTemplate(template, vars, mode)
    }

    fun renderTemplate(
        template: String,
        variables: Map<String, String>,
        mode: RenderMode,
    ): String {
        var result = template
        for ((token, rawValue) in variables) {
            if (result.contains(token)) {
                result = result.replace(token, encodeValue(rawValue, mode))
            }
        }
        return result
    }

    fun sanitizeSingleLineHeader(text: String): String {
        return text.replace("\r\n", " ")
            .replace('\r', ' ')
            .replace('\n', ' ')
            .trim()
    }

    fun escapeJsonStringValue(value: String): String {
        val sb = StringBuilder(value.length + 16)
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append(String.format(Locale.US, "\\u%04x", ch.code))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }

    fun escapeHtml(value: String): String {
        val sb = StringBuilder(value.length + 16)
        for (ch in value) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun encodeValue(value: String, mode: RenderMode): String = when (mode) {
        RenderMode.PLAIN -> value
        RenderMode.JSON_VALUE -> escapeJsonStringValue(value)
        RenderMode.URL_ENCODED -> URLEncoder.encode(value, StandardCharsets.UTF_8.name())
        RenderMode.HTML -> escapeHtml(value)
    }

    private fun buildVariables(
        event: CapturedEvent,
        formattedTime: String,
        typeLabel: String,
        subject: String,
        content: String,
    ): Map<String, String> {
        val simSlotText = event.simSlotLabel
        val simNameText = event.simDisplayName.orEmpty()
        val contactText = event.contactName.orEmpty()
        val messageWithSim = if (simSlotText.isNotEmpty() && !event.message.startsWith("$simSlotText:")) {
            event.message
        } else {
            event.message
        }

        // Order matters: {{SUBJECT}} and {{CONTENT}} first so substituted message text cannot be re-expanded.
        return linkedMapOf(
            "{{SUBJECT}}" to subject,
            "{{CONTENT}}" to content,
            "{{TYPE}}" to typeLabel,
            "<TYPE>" to typeLabel,
            "{{SENDER_DISPLAY}}" to event.senderDisplay,
            "{{SENDER}}" to event.sender,
            "<SENDER>" to event.sender,
            "{{CONTACT}}" to contactText,
            "{{MESSAGE}}" to messageWithSim,
            "<MESSAGE>" to messageWithSim,
            "{{TIME}}" to formattedTime,
            "{{TIMESTAMP}}" to formattedTime,
            "<TIMESTAMP>" to formattedTime,
            "{{SIM_SLOT}}" to simSlotText,
            "{{SIM_NAME}}" to simNameText,
        )
    }
}
