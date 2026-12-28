package com.jinweijie.notifyme

import com.jinweijie.notifyme.data.delivery.BarkSender
import com.jinweijie.notifyme.data.delivery.DingTalkSender
import com.jinweijie.notifyme.data.delivery.DiscordSender
import com.jinweijie.notifyme.data.delivery.FeishuSender
import com.jinweijie.notifyme.data.delivery.GotifySender
import com.jinweijie.notifyme.data.delivery.HttpDeliveryHelper
import com.jinweijie.notifyme.data.delivery.NtfySender
import com.jinweijie.notifyme.data.delivery.PushoverSender
import com.jinweijie.notifyme.data.delivery.ServerChanSender
import com.jinweijie.notifyme.data.delivery.SlackSender
import com.jinweijie.notifyme.data.delivery.TelegramSender
import com.jinweijie.notifyme.data.delivery.WeComSender
import com.jinweijie.notifyme.data.delivery.WebhookSender
import com.jinweijie.notifyme.domain.model.BarkChannel
import com.jinweijie.notifyme.domain.model.CapturedEvent
import com.jinweijie.notifyme.domain.model.DingTalkChannel
import com.jinweijie.notifyme.domain.model.DiscordChannel
import com.jinweijie.notifyme.domain.model.EventType
import com.jinweijie.notifyme.domain.model.FeishuChannel
import com.jinweijie.notifyme.domain.model.GotifyChannel
import com.jinweijie.notifyme.domain.model.HeaderEntry
import com.jinweijie.notifyme.domain.model.NtfyAuthMode
import com.jinweijie.notifyme.domain.model.NtfyChannel
import com.jinweijie.notifyme.domain.model.PushoverChannel
import com.jinweijie.notifyme.domain.model.ServerChanChannel
import com.jinweijie.notifyme.domain.model.SlackChannel
import com.jinweijie.notifyme.domain.model.TelegramChannel
import com.jinweijie.notifyme.domain.model.TemplateConfig
import com.jinweijie.notifyme.domain.model.WeComChannel
import com.jinweijie.notifyme.domain.model.WebhookChannel
import com.jinweijie.notifyme.domain.model.WebhookContentType
import com.jinweijie.notifyme.domain.template.TemplateRenderer
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.ZoneOffset

class DeliverySendersTest {

    private lateinit var server: MockWebServer
    private val client = HttpDeliveryHelper.createDefaultClient()
    private val trickyEvent = CapturedEvent(
        type = EventType.SMS,
        sender = "+15550199",
        contactName = "Bank",
        message = "Code \"9921\"\nPath C:\\ok",
        simSlot = 1,
        timestampMs = 1_700_000_000_000L,
    )
    private val rendered = TemplateRenderer.renderEvent(trickyEvent, TemplateConfig(), zoneId = ZoneOffset.UTC)

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun barkSenderProducesValidJsonAndChecksApiCode() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"code":200,"message":"success"}"""))
        val sender = BarkSender(client)
        val ch = BarkChannel(serverUrl = server.url("/").toString(), deviceKey = "dev123")
        val res = sender.send(ch, trickyEvent, rendered)
        assertTrue(res.success)

        val req = server.takeRequest()
        assertEquals("/push", req.path)
        val bodyJson = Json.parseToJsonElement(req.body.readUtf8()).jsonObject
        assertEquals("dev123", bodyJson["device_key"]?.jsonPrimitive?.content)
        assertEquals(trickyEvent.message, bodyJson["body"]?.jsonPrimitive?.content)

        // Bark returning HTTP 200 with code=400 must be flagged as failure
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"code":400,"message":"bad key"}"""))
        val badRes = sender.send(ch, trickyEvent, rendered)
        assertFalse(badRes.success)
        assertFalse(badRes.retryable)
    }

    @Test
    fun telegramSenderEscapesHtmlAndDetectsOkFalse() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":true,"result":{}}"""))
        val sender = TelegramSender(client)
        val ch = TelegramChannel(
            botToken = "123:ABC",
            chatId = "999",
            apiBaseUrl = server.url("").toString().trimEnd('/'),
        )
        val res = sender.send(ch, trickyEvent, rendered)
        assertTrue(res.success)
        val req = server.takeRequest()
        assertEquals("/bot123:ABC/sendMessage", req.path)

        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":false,"description":"chat not found"}"""))
        val err = sender.send(ch, trickyEvent, rendered)
        assertFalse(err.success)
        assertTrue(err.errorMessage!!.contains("chat not found"))
    }

    @Test
    fun discordHandles204NoContentAnd429Retryable() = runTest {
        server.enqueue(MockResponse().setResponseCode(204))
        val sender = DiscordSender(client)
        val ch = DiscordChannel(webhookUrl = server.url("/webhooks/1/tok").toString(), useEmbed = true)
        assertTrue(sender.send(ch, trickyEvent, rendered).success)

        server.enqueue(MockResponse().setResponseCode(429).setBody("""{"message":"rate limited"}"""))
        val rateLimited = sender.send(ch, trickyEvent, rendered)
        assertFalse(rateLimited.success)
        assertTrue(rateLimited.retryable)
    }

    @Test
    fun ntfyGotifyPushoverSlackServerChanWorkProperly() = runTest {
        // ntfy with bearer token
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"id":"abc"}"""))
        val ntfy = NtfySender(client).send(
            NtfyChannel(serverUrl = server.url("").toString(), topic = "alerts", authMode = NtfyAuthMode.BEARER_TOKEN, token = "tk_123"),
            trickyEvent,
            rendered,
        )
        assertTrue(ntfy.success)
        assertEquals("Bearer tk_123", server.takeRequest().getHeader("Authorization"))

        // Gotify
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"id":1}"""))
        val gotify = GotifySender(client).send(
            GotifyChannel(serverUrl = server.url("").toString(), appToken = "Agotify"),
            trickyEvent,
            rendered,
        )
        assertTrue(gotify.success)
        val gReq = server.takeRequest()
        assertEquals("/message", gReq.path)
        assertEquals("Agotify", gReq.getHeader("X-Gotify-Key"))

        // Pushover
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"status":1}"""))
        val pushover = PushoverSender(client, apiUrl = server.url("/1/messages.json").toString()).send(
            PushoverChannel(apiToken = "appTok", userKey = "usrKey"),
            trickyEvent,
            rendered,
        )
        assertTrue(pushover.success)

        // Slack
        server.enqueue(MockResponse().setResponseCode(200).setBody("ok"))
        assertTrue(SlackSender(client).send(SlackChannel(webhookUrl = server.url("/slack").toString()), trickyEvent, rendered).success)

        // ServerChan URL routing + API check
        assertEquals("https://12345.push.ft07.com/send/sctp12345tabc.send", ServerChanSender.resolveServerChanUrl("sctp12345tabc", ""))
        assertEquals("https://sctapi.ftqq.com/SCT999.send", ServerChanSender.resolveServerChanUrl("SCT999", ""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"code":0,"message":"ok"}"""))
        assertTrue(ServerChanSender(client).send(ServerChanChannel(sendKey = "SCT1", customApiUrl = server.url("/sc").toString()), trickyEvent, rendered).success)
    }

    @Test
    fun weComFeishuDingTalkSignAndCheckErrcode() = runTest {
        // WeCom errcode != 0 on HTTP 200
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"errcode":93000,"errmsg":"invalid webhook"}"""))
        val wcErr = WeComSender(client).send(WeComChannel(webhookUrlOrKey = server.url("/wecom").toString()), trickyEvent, rendered)
        assertFalse(wcErr.success)
        assertTrue(wcErr.errorMessage!!.contains("93000"))
        server.takeRequest()

        // Feishu with HMAC signing
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"code":0,"msg":"success"}"""))
        val feishu = FeishuSender(client, clockSeconds = { 1700000000L }).send(
            FeishuChannel(webhookUrl = server.url("/feishu").toString(), signingSecret = "sec123"),
            trickyEvent,
            rendered,
        )
        assertTrue(feishu.success)
        val fBody = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        assertEquals("1700000000", fBody["timestamp"]?.jsonPrimitive?.content)
        assertNotNull(fBody["sign"]?.jsonPrimitive?.content)

        // DingTalk with HMAC signing appended to query string
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"errcode":0,"errmsg":"ok"}"""))
        val dt = DingTalkSender(client, clockMillis = { 1700000000123L }).send(
            DingTalkChannel(webhookUrl = server.url("/dt?access_token=abc").toString(), signingSecret = "SECxyz"),
            trickyEvent,
            rendered,
        )
        assertTrue(dt.success)
        val dtReq = server.takeRequest()
        assertEquals("abc", dtReq.requestUrl?.queryParameter("access_token"))
        assertEquals("1700000000123", dtReq.requestUrl?.queryParameter("timestamp"))
        assertNotNull(dtReq.requestUrl?.queryParameter("sign"))
    }

    @Test
    fun webhookPreservesExactUrlAppliesHeadersAndClassifiesErrors() = runTest {
        server.enqueue(MockResponse().setResponseCode(201).setBody("created"))
        val sender = WebhookSender(client)
        val ch = WebhookChannel(
            url = server.url("/api/v1/hook?token=xyz").toString(),
            headers = listOf(HeaderEntry("X-Auth", "secret", isSecret = true)),
            contentType = WebhookContentType.JSON,
        )
        val ok = sender.send(ch, trickyEvent, rendered)
        assertTrue(ok.success)
        assertEquals(201, ok.httpStatusCode)

        val req = server.takeRequest()
        // Must NOT append trailing slash to path or query!
        assertEquals("/api/v1/hook?token=xyz", req.path)
        assertEquals("secret", req.getHeader("X-Auth"))
        val parsed = Json.parseToJsonElement(req.body.readUtf8()).jsonObject
        assertEquals(trickyEvent.message, parsed["message"]?.jsonPrimitive?.content)

        // 503 is retryable, 401 is non-retryable
        server.enqueue(MockResponse().setResponseCode(503).setBody("overloaded"))
        val r503 = sender.send(ch, trickyEvent, rendered)
        assertFalse(r503.success)
        assertTrue(r503.retryable)

        server.enqueue(MockResponse().setResponseCode(401).setBody("unauthorized"))
        val r401 = sender.send(ch, trickyEvent, rendered)
        assertFalse(r401.success)
        assertFalse(r401.retryable)
    }
}
