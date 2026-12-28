package com.jinweijie.notifyme

import com.jinweijie.notifyme.domain.model.CapturedEvent
import com.jinweijie.notifyme.domain.model.EventType
import com.jinweijie.notifyme.domain.model.TemplateConfig
import com.jinweijie.notifyme.domain.model.WebhookChannel
import com.jinweijie.notifyme.domain.template.RenderMode
import com.jinweijie.notifyme.domain.template.TemplateRenderer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class TemplateRendererTest {

    @Test
    fun jsonEscapingProducesValidJsonForQuotesBackslashesNewlinesAndControlChars() {
        val trickyMessage = "OTP \"849201\"\nLine 2\r\nPath C:\\Temp\\file\tTab\u0007Bell ✅ 你好"
        val event = CapturedEvent(
            type = EventType.SMS,
            sender = "+1555\"0199",
            contactName = "Bank \"Main\"",
            message = trickyMessage,
            simSlot = 1,
            simDisplayName = "Carrier",
            timestampMs = 1_700_000_000_000L,
        )
        val rendered = TemplateRenderer.renderEvent(event, TemplateConfig(), zoneId = ZoneOffset.UTC)
        val payload = TemplateRenderer.renderPayloadTemplate(
            template = WebhookChannel.DEFAULT_WEBHOOK_JSON_TEMPLATE,
            event = event,
            rendered = rendered,
            mode = RenderMode.JSON_VALUE,
        )

        val parsed = Json.parseToJsonElement(payload).jsonObject
        assertEquals("SMS", parsed["type"]?.jsonPrimitive?.content)
        assertEquals("+1555\"0199", parsed["sender"]?.jsonPrimitive?.content)
        assertEquals(trickyMessage, parsed["message"]?.jsonPrimitive?.content)
        assertEquals("SIM 1", parsed["sim"]?.jsonPrimitive?.content)
    }

    @Test
    fun supportsLegacyAngleBracketPlaceholders() {
        val event = CapturedEvent(
            type = EventType.SMS,
            sender = "10086",
            message = "Balance: 50.00",
            timestampMs = 1_700_000_000_000L,
        )
        val rendered = TemplateRenderer.renderEvent(event, TemplateConfig(), zoneId = ZoneOffset.UTC)
        val legacyTemplate = """{"type":"<TYPE>","sender":"<SENDER>","message":"<MESSAGE>","timestamp":"<TIMESTAMP>"}"""
        val payload = TemplateRenderer.renderPayloadTemplate(
            template = legacyTemplate,
            event = event,
            rendered = rendered,
            mode = RenderMode.JSON_VALUE,
        )
        val parsed = Json.parseToJsonElement(payload).jsonObject
        assertEquals("SMS", parsed["type"]?.jsonPrimitive?.content)
        assertEquals("10086", parsed["sender"]?.jsonPrimitive?.content)
        assertEquals("Balance: 50.00", parsed["message"]?.jsonPrimitive?.content)
        assertEquals("2023-11-14 22:13:20", parsed["timestamp"]?.jsonPrimitive?.content)
    }

    @Test
    fun urlEncodingEncodesFormValuesSafely() {
        val event = CapturedEvent(
            type = EventType.SMS,
            sender = "+86 13800138000",
            message = "a=1&b=2\nnext",
            timestampMs = 1_700_000_000_000L,
        )
        val rendered = TemplateRenderer.renderEvent(event, TemplateConfig(), zoneId = ZoneOffset.UTC)
        val body = TemplateRenderer.renderPayloadTemplate(
            template = WebhookChannel.DEFAULT_WEBHOOK_FORM_TEMPLATE,
            event = event,
            rendered = rendered,
            mode = RenderMode.URL_ENCODED,
        )
        assertTrue(body.contains("sender=%2B86+13800138000"))
        assertTrue(body.contains("message=a%3D1%26b%3D2%0Anext"))
    }

    @Test
    fun sanitizeSingleLineHeaderRemovesNewlines() {
        val raw = "[SMS] Alice\r\nInjected-Header: evil\nLine3"
        val clean = TemplateRenderer.sanitizeSingleLineHeader(raw)
        assertFalse(clean.contains('\n'))
        assertFalse(clean.contains('\r'))
        assertEquals("[SMS] Alice Injected-Header: evil Line3", clean)
    }

    @Test
    fun htmlEscapingProtectsTelegramMessages() {
        val escaped = TemplateRenderer.escapeHtml("Code <1234> & \"test\"")
        assertEquals("Code &lt;1234&gt; &amp; &quot;test&quot;", escaped)
    }
}
