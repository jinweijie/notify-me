package com.jinweijie.notifyme

import com.jinweijie.notifyme.data.settings.LegacyAppConfigSnapshot
import com.jinweijie.notifyme.data.settings.LegacyMigrator
import com.jinweijie.notifyme.domain.model.BarkChannel
import com.jinweijie.notifyme.domain.model.EmailChannel
import com.jinweijie.notifyme.domain.model.SmtpSecurityMode
import com.jinweijie.notifyme.domain.model.WebhookChannel
import com.jinweijie.notifyme.domain.model.WebhookContentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LegacyMigratorTest {

    @Test
    fun migratesAllFourV15ChannelsAndTemplates() {
        val snapshot = LegacyAppConfigSnapshot(
            smsSubjectTemplate = "SMS from {{SENDER}}",
            smsContentTemplate = "{{MESSAGE}} @ {{TIME}}",
            phoneSubjectTemplate = "Call {{SENDER}}",
            phoneContentTemplate = "Ringing {{MESSAGE}}",
            barkEnabled = true,
            barkEndpoint = "https://bark.example.com/",
            barkDeviceKey = "secret_bark_key",
            emailEnabled = true,
            emailSmtp = "smtp.qq.com",
            emailPort = "465",
            emailUseSsl = true,
            emailUsername = "user@qq.com",
            emailPassword = "app_password",
            emailRecipient = "dest@example.com",
            webhookEnabled = true,
            webhookEndpoint = "https://hook.example.com/sms",
            webhookHeadersJson = """{"Authorization":"Bearer abc","X-Custom":"1"}""",
            webhookBodyTemplate = """{"msg":"<MESSAGE>"}""",
            webhookFormUrlEncoded = false,
            httpEnabled = false,
            httpEndpoint = "http://192.168.1.10:8080/push",
            httpHeadersJson = "",
            httpBodyTemplate = "",
            httpFormUrlEncoded = true,
        )

        val migrated = LegacyMigrator.buildMigratedSettings(snapshot)
        assertNotNull(migrated)
        assertEquals("SMS from {{SENDER}}", migrated!!.templates.smsSubject)
        assertEquals(4, migrated.channels.size)

        val bark = migrated.channels[0] as BarkChannel
        assertTrue(bark.enabled)
        assertEquals("secret_bark_key", bark.deviceKey)

        val email = migrated.channels[1] as EmailChannel
        assertEquals(465, email.smtpPort)
        assertEquals(SmtpSecurityMode.SSL_TLS, email.securityMode)
        assertEquals("app_password", email.password)

        val webhook = migrated.channels[2] as WebhookChannel
        assertEquals(WebhookContentType.JSON, webhook.contentType)
        assertEquals(2, webhook.headers.size)
        assertTrue(webhook.headers.first { it.name == "Authorization" }.isSecret)

        val http = migrated.channels[3] as WebhookChannel
        assertEquals(false, http.enabled)
        assertEquals(WebhookContentType.FORM_URLENCODED, http.contentType)
    }

    @Test
    fun emptySnapshotReturnsNull() {
        val empty = LegacyAppConfigSnapshot(
            null, null, null, null,
            false, null, null,
            false, null, null, false, null, null, null,
            false, null, null, null, false,
            false, null, null, null, false,
        )
        assertNull(LegacyMigrator.buildMigratedSettings(empty))
    }
}
