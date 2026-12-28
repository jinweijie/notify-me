package com.jinweijie.notifyme

import com.jinweijie.notifyme.data.settings.ConfigBackupCodec
import com.jinweijie.notifyme.domain.model.AppSettings
import com.jinweijie.notifyme.domain.model.BarkChannel
import com.jinweijie.notifyme.domain.model.EmailChannel
import com.jinweijie.notifyme.domain.model.FeishuChannel
import com.jinweijie.notifyme.domain.model.HeaderEntry
import com.jinweijie.notifyme.domain.model.WebhookChannel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigBackupCodecTest {

    private val sampleSettings = AppSettings(
        themeMode = "dark",
        language = "zh",
        channels = listOf(
            BarkChannel(id = "b1", deviceKey = "MY_BARK_SECRET"),
            EmailChannel(id = "e1", smtpHost = "smtp.gmail.com", password = "MY_SMTP_PASSWORD"),
            FeishuChannel(id = "f1", webhookUrl = "https://open.feishu.cn/hook/abc", signingSecret = "MY_HMAC_SECRET"),
            WebhookChannel(
                id = "w1",
                url = "https://example.com/hook",
                headers = listOf(
                    HeaderEntry("Authorization", "Bearer TOP_SECRET", isSecret = true),
                    HeaderEntry("X-Env", "prod", isSecret = false),
                ),
            ),
        ),
    )

    @Test
    fun redactedExportStripsAllSecretsAndPreservesNonSecrets() {
        val json = ConfigBackupCodec.exportJson(sampleSettings, includeSecrets = false)
        assertFalse(json.contains("MY_BARK_SECRET"))
        assertFalse(json.contains("MY_SMTP_PASSWORD"))
        assertFalse(json.contains("MY_HMAC_SECRET"))
        assertFalse(json.contains("TOP_SECRET"))
        assertTrue(json.contains("prod"))

        val imported = ConfigBackupCodec.importJson(json).getOrThrow()
        assertTrue(imported.secretsWereRedacted)
        assertEquals(4, imported.channelCount)
        assertEquals("", (imported.settings.channels[0] as BarkChannel).deviceKey)
        assertEquals("prod", (imported.settings.channels[3] as WebhookChannel).headers[1].value)
    }

    @Test
    fun fullExportRoundTripsAllSecrets() {
        val json = ConfigBackupCodec.exportJson(sampleSettings, includeSecrets = true)
        val imported = ConfigBackupCodec.importJson(json).getOrThrow()
        assertFalse(imported.secretsWereRedacted)
        assertEquals("MY_BARK_SECRET", (imported.settings.channels[0] as BarkChannel).deviceKey)
        assertEquals("MY_SMTP_PASSWORD", (imported.settings.channels[1] as EmailChannel).password)
        assertEquals("MY_HMAC_SECRET", (imported.settings.channels[2] as FeishuChannel).signingSecret)
        assertEquals("Bearer TOP_SECRET", (imported.settings.channels[3] as WebhookChannel).headers[0].value)
    }

    @Test
    fun malformedJsonReturnsFailure() {
        assertTrue(ConfigBackupCodec.importJson("{not valid json").isFailure)
    }
}
