package com.jinweijie.notifyme.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Http
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.jinweijie.notifyme.domain.model.BarkChannel
import com.jinweijie.notifyme.domain.model.ChannelConfig
import com.jinweijie.notifyme.domain.model.ChannelKind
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
import com.jinweijie.notifyme.domain.model.WeComChannel
import com.jinweijie.notifyme.domain.model.WebhookChannel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> OptionChips(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { (value, label) ->
                FilterChip(
                    selected = selected == value,
                    onClick = { onSelect(value) },
                    label = { Text(label) },
                )
            }
        }
    }
}

@Composable
fun SecretOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    supportingText: String? = null,
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        supportingText = supportingText?.let { { Text(it) } },
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    imageVector = if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = null,
                )
            }
        },
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(999.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TemplateTokenChips(
    tokens: List<String>,
    onInsert: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        tokens.forEach { token ->
            AssistChip(
                onClick = { onInsert(token) },
                label = { Text(token, style = MaterialTheme.typography.labelSmall) },
            )
        }
    }
}

fun channelKindDisplayName(kind: ChannelKind): String = when (kind) {
    ChannelKind.BARK -> "Bark"
    ChannelKind.EMAIL -> "Email (SMTP)"
    ChannelKind.TELEGRAM -> "Telegram Bot"
    ChannelKind.NTFY -> "ntfy"
    ChannelKind.GOTIFY -> "Gotify"
    ChannelKind.PUSHOVER -> "Pushover"
    ChannelKind.SERVERCHAN -> "ServerChan (Server酱)"
    ChannelKind.DISCORD -> "Discord"
    ChannelKind.SLACK -> "Slack"
    ChannelKind.WECOM -> "WeCom (企业微信)"
    ChannelKind.FEISHU -> "Feishu / Lark (飞书)"
    ChannelKind.DINGTALK -> "DingTalk (钉钉)"
    ChannelKind.WEBHOOK -> "Webhook / HTTP"
}

fun channelKindIcon(kind: ChannelKind): ImageVector = when (kind) {
    ChannelKind.BARK, ChannelKind.NTFY, ChannelKind.GOTIFY, ChannelKind.PUSHOVER, ChannelKind.SERVERCHAN ->
        Icons.Default.NotificationsActive
    ChannelKind.EMAIL -> Icons.Default.AlternateEmail
    ChannelKind.TELEGRAM -> Icons.AutoMirrored.Filled.Send
    ChannelKind.DISCORD, ChannelKind.SLACK -> Icons.Default.Forum
    ChannelKind.WECOM, ChannelKind.FEISHU, ChannelKind.DINGTALK -> Icons.Default.ChatBubbleOutline
    ChannelKind.WEBHOOK -> Icons.Default.Http
}

fun channelEndpointSummary(channel: ChannelConfig): String = when (channel) {
    is BarkChannel -> channel.serverUrl.ifBlank { "https://api.day.app" }
    is EmailChannel -> listOf(channel.smtpHost, channel.recipients)
        .filter { it.isNotBlank() }
        .joinToString(" → ")
        .ifBlank { "Unconfigured SMTP" }
    is TelegramChannel -> if (channel.chatId.isNotBlank()) "Chat ID: ${channel.chatId}" else "Unconfigured Telegram"
    is NtfyChannel -> "${channel.serverUrl.trimEnd('/')}/${channel.topic}".ifBlank { "Unconfigured ntfy" }
    is GotifyChannel -> channel.serverUrl.ifBlank { "Unconfigured Gotify" }
    is PushoverChannel -> channel.device.ifBlank { "All Pushover devices" }
    is ServerChanChannel -> if (channel.sendKey.startsWith("sctp", ignoreCase = true)) {
        "ServerChan³"
    } else {
        "ServerChan Turbo"
    }
    is DiscordChannel -> if (channel.useEmbed) "Discord Embed Webhook" else "Discord Plain Webhook"
    is SlackChannel -> "Slack Incoming Webhook"
    is WeComChannel -> if (channel.useMarkdown) "WeCom Markdown Bot" else "WeCom Text Bot"
    is FeishuChannel -> if (channel.signingSecret.isNotBlank()) "Feishu Bot (HMAC Signed)" else "Feishu Bot"
    is DingTalkChannel -> if (channel.signingSecret.isNotBlank()) "DingTalk Bot (HMAC Signed)" else "DingTalk Bot"
    is WebhookChannel -> "${channel.method.name} ${channel.url.ifBlank { "(no URL)" }}"
}

@Composable
fun ChannelKindHeader(kind: ChannelKind, title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = channelKindIcon(kind),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
