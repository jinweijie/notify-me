package com.jinweijie.notifyme.data.delivery

import com.jinweijie.notifyme.data.delivery.HttpDeliveryHelper.FORM_MEDIA_TYPE
import com.jinweijie.notifyme.data.delivery.HttpDeliveryHelper.JSON_MEDIA_TYPE
import com.jinweijie.notifyme.data.delivery.HttpDeliveryHelper.PLAIN_MEDIA_TYPE
import com.jinweijie.notifyme.domain.model.CapturedEvent
import com.jinweijie.notifyme.domain.model.HttpMethod
import com.jinweijie.notifyme.domain.model.WebhookChannel
import com.jinweijie.notifyme.domain.model.WebhookContentType
import com.jinweijie.notifyme.domain.template.RenderMode
import com.jinweijie.notifyme.domain.template.RenderedMessage
import com.jinweijie.notifyme.domain.template.TemplateRenderer
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class WebhookSender(private val client: OkHttpClient) : DeliverySender<WebhookChannel> {
    override suspend fun send(
        channel: WebhookChannel,
        event: CapturedEvent,
        rendered: RenderedMessage,
    ): DeliveryResult {
        val rawUrl = channel.url.trim()
        if (rawUrl.isEmpty()) {
            return DeliveryResult(false, retryable = false, errorMessage = "Webhook URL is required")
        }

        val renderedUrl = TemplateRenderer.renderPayloadTemplate(
            template = rawUrl,
            event = event,
            rendered = rendered,
            mode = RenderMode.URL_ENCODED,
        )

        val (mediaType, renderMode) = when (channel.contentType) {
            WebhookContentType.JSON -> JSON_MEDIA_TYPE to RenderMode.JSON_VALUE
            WebhookContentType.FORM_URLENCODED -> FORM_MEDIA_TYPE to RenderMode.URL_ENCODED
            WebhookContentType.PLAIN_TEXT -> PLAIN_MEDIA_TYPE to RenderMode.PLAIN
        }

        val request = runCatching {
            val builder = Request.Builder().url(renderedUrl)

            var hasCustomContentType = false
            for (header in channel.headers) {
                val name = header.name.trim()
                if (name.isEmpty()) continue
                if (name.equals("Content-Type", ignoreCase = true)) {
                    hasCustomContentType = true
                }
                val renderedHeaderVal = TemplateRenderer.renderPayloadTemplate(
                    template = header.value,
                    event = event,
                    rendered = rendered,
                    mode = RenderMode.PLAIN,
                )
                builder.header(name, TemplateRenderer.sanitizeSingleLineHeader(renderedHeaderVal))
            }

            when (channel.method) {
                HttpMethod.GET -> builder.get()
                HttpMethod.POST, HttpMethod.PUT -> {
                    val template = channel.bodyTemplate.ifBlank {
                        when (channel.contentType) {
                            WebhookContentType.JSON -> WebhookChannel.DEFAULT_WEBHOOK_JSON_TEMPLATE
                            WebhookContentType.FORM_URLENCODED -> WebhookChannel.DEFAULT_WEBHOOK_FORM_TEMPLATE
                            WebhookContentType.PLAIN_TEXT -> "{{SUBJECT}}\n{{CONTENT}}"
                        }
                    }
                    val renderedBody = TemplateRenderer.renderPayloadTemplate(
                        template = template,
                        event = event,
                        rendered = rendered,
                        mode = renderMode,
                    )
                    val requestBody = renderedBody.toRequestBody(if (hasCustomContentType) null else mediaType)
                    if (channel.method == HttpMethod.POST) {
                        builder.post(requestBody)
                    } else {
                        builder.put(requestBody)
                    }
                }
            }
            builder.build()
        }.getOrElse {
            return DeliveryResult(false, retryable = false, errorMessage = "Invalid Webhook request: ${it.message}")
        }

        return HttpDeliveryHelper.executeRequest(client, request)
    }
}
