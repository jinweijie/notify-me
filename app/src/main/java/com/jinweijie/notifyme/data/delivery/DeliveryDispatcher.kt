package com.jinweijie.notifyme.data.delivery

import com.jinweijie.notifyme.domain.model.BarkChannel
import com.jinweijie.notifyme.domain.model.CapturedEvent
import com.jinweijie.notifyme.domain.model.ChannelConfig
import com.jinweijie.notifyme.domain.model.DingTalkChannel
import com.jinweijie.notifyme.domain.model.DiscordChannel
import com.jinweijie.notifyme.domain.model.EmailChannel
import com.jinweijie.notifyme.domain.model.FeishuChannel
import com.jinweijie.notifyme.domain.model.GotifyChannel
import com.jinweijie.notifyme.domain.model.NtfyChannel
import com.jinweijie.notifyme.domain.model.PushoverChannel
import com.jinweijie.notifyme.domain.model.ServerChanChannel
import com.jinweijie.notifyme.domain.model.SlackChannel
import com.jinweijie.notifyme.domain.model.TelegramChannel
import com.jinweijie.notifyme.domain.model.TemplateConfig
import com.jinweijie.notifyme.domain.model.WeComChannel
import com.jinweijie.notifyme.domain.model.WebhookChannel
import com.jinweijie.notifyme.domain.template.TemplateRenderer
import okhttp3.OkHttpClient

class DeliveryDispatcher(
    client: OkHttpClient = HttpDeliveryHelper.createDefaultClient(),
) {
    private val barkSender = BarkSender(client)
    private val emailSender = EmailSender()
    private val telegramSender = TelegramSender(client)
    private val ntfySender = NtfySender(client)
    private val gotifySender = GotifySender(client)
    private val pushoverSender = PushoverSender(client)
    private val serverChanSender = ServerChanSender(client)
    private val discordSender = DiscordSender(client)
    private val slackSender = SlackSender(client)
    private val weComSender = WeComSender(client)
    private val feishuSender = FeishuSender(client)
    private val dingTalkSender = DingTalkSender(client)
    private val webhookSender = WebhookSender(client)

    suspend fun dispatch(
        channel: ChannelConfig,
        event: CapturedEvent,
        templates: TemplateConfig,
    ): DeliveryResult {
        val rendered = TemplateRenderer.renderEvent(event, templates, channel)
        return when (channel) {
            is BarkChannel -> barkSender.send(channel, event, rendered)
            is EmailChannel -> emailSender.send(channel, event, rendered)
            is TelegramChannel -> telegramSender.send(channel, event, rendered)
            is NtfyChannel -> ntfySender.send(channel, event, rendered)
            is GotifyChannel -> gotifySender.send(channel, event, rendered)
            is PushoverChannel -> pushoverSender.send(channel, event, rendered)
            is ServerChanChannel -> serverChanSender.send(channel, event, rendered)
            is DiscordChannel -> discordSender.send(channel, event, rendered)
            is SlackChannel -> slackSender.send(channel, event, rendered)
            is WeComChannel -> weComSender.send(channel, event, rendered)
            is FeishuChannel -> feishuSender.send(channel, event, rendered)
            is DingTalkChannel -> dingTalkSender.send(channel, event, rendered)
            is WebhookChannel -> webhookSender.send(channel, event, rendered)
        }
    }
}
