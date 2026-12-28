package com.jinweijie.notifyme.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jinweijie.notifyme.data.delivery.DeliveryResult
import com.jinweijie.notifyme.domain.model.BarkChannel
import com.jinweijie.notifyme.domain.model.CaptureSource
import com.jinweijie.notifyme.domain.model.CapturedEvent
import com.jinweijie.notifyme.domain.model.ChannelConfig
import com.jinweijie.notifyme.domain.model.ChannelFilter
import com.jinweijie.notifyme.domain.model.ChannelPresets
import com.jinweijie.notifyme.domain.model.DingTalkChannel
import com.jinweijie.notifyme.domain.model.DiscordChannel
import com.jinweijie.notifyme.domain.model.EmailChannel
import com.jinweijie.notifyme.domain.model.EventType
import com.jinweijie.notifyme.domain.model.FeishuChannel
import com.jinweijie.notifyme.domain.model.GotifyChannel
import com.jinweijie.notifyme.domain.model.HeaderEntry
import com.jinweijie.notifyme.domain.model.HttpMethod
import com.jinweijie.notifyme.domain.model.NtfyAuthMode
import com.jinweijie.notifyme.domain.model.NtfyChannel
import com.jinweijie.notifyme.domain.model.PushoverChannel
import com.jinweijie.notifyme.domain.model.ServerChanChannel
import com.jinweijie.notifyme.domain.model.SlackChannel
import com.jinweijie.notifyme.domain.model.SmtpSecurityMode
import com.jinweijie.notifyme.domain.model.TelegramChannel
import com.jinweijie.notifyme.domain.model.TelegramParseMode
import com.jinweijie.notifyme.domain.model.TemplateConfig
import com.jinweijie.notifyme.domain.model.WeComChannel
import com.jinweijie.notifyme.domain.model.WebhookChannel
import com.jinweijie.notifyme.domain.model.WebhookContentType
import com.jinweijie.notifyme.domain.template.RenderMode
import com.jinweijie.notifyme.domain.template.TemplateRenderer
import com.jinweijie.notifyme.ui.components.OptionChips
import com.jinweijie.notifyme.ui.components.SecretOutlinedTextField
import com.jinweijie.notifyme.ui.components.channelKindDisplayName
import com.jinweijie.notifyme.ui.i18n.AppStrings

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChannelEditorDialog(
    initial: ChannelConfig,
    templates: TemplateConfig,
    strings: AppStrings,
    onTest: (ChannelConfig, (DeliveryResult) -> Unit) -> Unit,
    onSave: (ChannelConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(initial.id) { mutableStateOf(initial) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<DeliveryResult?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(channelKindDisplayName(draft.kind)) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = strings.cancelAction)
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = {
                                testing = true
                                testResult = null
                                onTest(draft) { res ->
                                    testing = false
                                    testResult = res
                                }
                            },
                            enabled = !testing,
                        ) {
                            if (testing) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text(strings.testAction)
                            }
                        }
                        Button(
                            onClick = { onSave(draft) },
                            modifier = Modifier.padding(end = 8.dp),
                        ) {
                            Text(strings.saveAction)
                        }
                    },
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                testResult?.let { res ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (res.success) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.errorContainer
                            },
                        ),
                    ) {
                        val msg = if (res.success) {
                            val codePart = res.httpStatusCode?.let { "HTTP $it · " } ?: ""
                            "${strings.testSuccessPrefix} · $codePart${res.latencyMs}ms"
                        } else {
                            "${strings.testFailedPrefix} (${res.latencyMs}ms): ${res.errorMessage ?: "Unknown error"}"
                        }
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (res.success) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            },
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                // Channel Name
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { draft = updateCommon(draft, name = it) },
                    label = { Text(strings.channelName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                // Channel-specific fields
                when (val ch = draft) {
                    is BarkChannel -> BarkFields(ch) { draft = it }
                    is EmailChannel -> EmailFields(ch, strings) { draft = it }
                    is TelegramChannel -> TelegramFields(ch) { draft = it }
                    is NtfyChannel -> NtfyFields(ch) { draft = it }
                    is GotifyChannel -> GotifyFields(ch) { draft = it }
                    is PushoverChannel -> PushoverFields(ch) { draft = it }
                    is ServerChanChannel -> ServerChanFields(ch) { draft = it }
                    is DiscordChannel -> DiscordFields(ch) { draft = it }
                    is SlackChannel -> SlackFields(ch) { draft = it }
                    is WeComChannel -> WeComFields(ch) { draft = it }
                    is FeishuChannel -> FeishuFields(ch) { draft = it }
                    is DingTalkChannel -> DingTalkFields(ch) { draft = it }
                    is WebhookChannel -> WebhookFields(ch, templates, strings) { draft = it }
                }

                HorizontalDivider()

                // Channel-level Filter section
                Text(
                    text = strings.channelFilterSection,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = strings.eventTypesLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        EventType.entries.forEach { evType ->
                            val selected = evType in draft.filter.eventTypes
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val nextSet = if (selected) {
                                        (draft.filter.eventTypes - evType).ifEmpty { setOf(evType) }
                                    } else {
                                        draft.filter.eventTypes + evType
                                    }
                                    draft = updateCommon(draft, filter = draft.filter.copy(eventTypes = nextSet))
                                },
                                label = { Text(evType.name) },
                            )
                        }
                    }
                }
                OptionChips(
                    title = strings.simSlotLabel,
                    options = listOf(
                        null to strings.simAll,
                        1 to strings.simSlot1,
                        2 to strings.simSlot2,
                    ),
                    selected = draft.filter.simSlotFilter,
                    onSelect = { slot ->
                        draft = updateCommon(draft, filter = draft.filter.copy(simSlotFilter = slot))
                    },
                )

                HorizontalDivider()

                // Optional per-channel template override
                Text(
                    text = strings.customTemplatesOptional,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                OutlinedTextField(
                    value = draft.customSubjectTemplate.orEmpty(),
                    onValueChange = {
                        draft = updateCommon(draft, customSubject = it.ifBlank { null })
                    },
                    label = { Text(strings.subjectTemplateOverride) },
                    placeholder = { Text(templates.smsSubject) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = draft.customContentTemplate.orEmpty(),
                    onValueChange = {
                        draft = updateCommon(draft, customContent = it.ifBlank { null })
                    },
                    label = { Text(strings.contentTemplateOverride) },
                    placeholder = { Text(templates.smsContent) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun BarkFields(ch: BarkChannel, onChange: (BarkChannel) -> Unit) {
    OutlinedTextField(
        value = ch.serverUrl,
        onValueChange = { onChange(ch.copy(serverUrl = it)) },
        label = { Text("Bark Server URL") },
        placeholder = { Text("https://api.day.app") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    SecretOutlinedTextField(
        value = ch.deviceKey,
        onValueChange = { onChange(ch.copy(deviceKey = it)) },
        label = { "Device Key" }.invoke(),
    )
    OutlinedTextField(
        value = ch.group,
        onValueChange = { onChange(ch.copy(group = it)) },
        label = { Text("Group (optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OptionChips(
        title = "Interruption Level",
        options = listOf(
            "active" to "Active",
            "timeSensitive" to "Time Sensitive",
            "passive" to "Passive",
            "critical" to "Critical",
        ),
        selected = ch.level,
        onSelect = { onChange(ch.copy(level = it)) },
    )
    OutlinedTextField(
        value = ch.sound,
        onValueChange = { onChange(ch.copy(sound = it)) },
        label = { Text("Sound (optional, e.g. minuet)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = ch.iconUrl,
        onValueChange = { onChange(ch.copy(iconUrl = it)) },
        label = { Text("Icon URL (optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    SwitchRow("Archive in Bark history", ch.isArchive) { onChange(ch.copy(isArchive = it)) }
    SwitchRow("Auto-copy message on iOS", ch.autoCopy) { onChange(ch.copy(autoCopy = it)) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmailFields(ch: EmailChannel, strings: AppStrings, onChange: (EmailChannel) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = strings.smtpPresetLabel,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ChannelPresets.smtpPresets.forEach { preset ->
                AssistChip(
                    onClick = {
                        onChange(
                            ch.copy(
                                smtpHost = preset.host,
                                smtpPort = preset.port,
                                securityMode = preset.securityMode,
                            )
                        )
                    },
                    label = { Text(preset.label) },
                )
            }
        }
    }
    OutlinedTextField(
        value = ch.smtpHost,
        onValueChange = { onChange(ch.copy(smtpHost = it)) },
        label = { Text("SMTP Host") },
        placeholder = { Text("smtp.gmail.com") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = ch.smtpPort.toString(),
        onValueChange = { v -> v.filter { it.isDigit() }.toIntOrNull()?.let { onChange(ch.copy(smtpPort = it)) } },
        label = { Text("SMTP Port") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OptionChips(
        title = "Security",
        options = listOf(
            SmtpSecurityMode.SSL_TLS to "SSL/TLS (465)",
            SmtpSecurityMode.STARTTLS to "STARTTLS (587)",
            SmtpSecurityMode.NONE to "None (25)",
        ),
        selected = ch.securityMode,
        onSelect = { mode ->
            val suggestedPort = when (mode) {
                SmtpSecurityMode.SSL_TLS -> 465
                SmtpSecurityMode.STARTTLS -> 587
                SmtpSecurityMode.NONE -> 25
            }
            onChange(ch.copy(securityMode = mode, smtpPort = suggestedPort))
        },
    )
    OutlinedTextField(
        value = ch.username,
        onValueChange = { onChange(ch.copy(username = it)) },
        label = { Text("Username") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    SecretOutlinedTextField(
        value = ch.password,
        onValueChange = { onChange(ch.copy(password = it)) },
        label = "Password / App Password",
    )
    OutlinedTextField(
        value = ch.fromAddress,
        onValueChange = { onChange(ch.copy(fromAddress = it)) },
        label = { Text("From Address (optional, defaults to Username)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = ch.recipients,
        onValueChange = { onChange(ch.copy(recipients = it)) },
        label = { Text("Recipients (comma-separated)") },
        placeholder = { Text("alice@example.com, bob@example.com") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun TelegramFields(ch: TelegramChannel, onChange: (TelegramChannel) -> Unit) {
    SecretOutlinedTextField(
        value = ch.botToken,
        onValueChange = { onChange(ch.copy(botToken = it)) },
        label = "Bot Token (from @BotFather)",
    )
    OutlinedTextField(
        value = ch.chatId,
        onValueChange = { onChange(ch.copy(chatId = it)) },
        label = { Text("Chat ID (User / Group / Channel)") },
        placeholder = { Text("123456789 or -1001234567890") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = ch.messageThreadId,
        onValueChange = { onChange(ch.copy(messageThreadId = it)) },
        label = { Text("Topic Thread ID (optional)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OptionChips(
        title = "Parse Mode",
        options = listOf(
            TelegramParseMode.HTML to "HTML (Safe)",
            TelegramParseMode.PLAIN to "Plain Text",
            TelegramParseMode.MARKDOWN_V2 to "MarkdownV2",
        ),
        selected = ch.parseMode,
        onSelect = { onChange(ch.copy(parseMode = it)) },
    )
    OutlinedTextField(
        value = ch.apiBaseUrl,
        onValueChange = { onChange(ch.copy(apiBaseUrl = it)) },
        label = { Text("API Base URL (optional proxy)") },
        placeholder = { Text("https://api.telegram.org") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    SwitchRow("Send silently (disable notification sound)", ch.disableNotification) {
        onChange(ch.copy(disableNotification = it))
    }
}

@Composable
private fun NtfyFields(ch: NtfyChannel, onChange: (NtfyChannel) -> Unit) {
    OutlinedTextField(
        value = ch.serverUrl,
        onValueChange = { onChange(ch.copy(serverUrl = it)) },
        label = { Text("Server URL") },
        placeholder = { Text("https://ntfy.sh") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = ch.topic,
        onValueChange = { onChange(ch.copy(topic = it)) },
        label = { Text("Topic") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OptionChips(
        title = "Authentication",
        options = listOf(
            NtfyAuthMode.NONE to "None",
            NtfyAuthMode.BEARER_TOKEN to "Access Token",
            NtfyAuthMode.BASIC_AUTH to "Basic Auth",
        ),
        selected = ch.authMode,
        onSelect = { onChange(ch.copy(authMode = it)) },
    )
    when (ch.authMode) {
        NtfyAuthMode.BEARER_TOKEN -> {
            SecretOutlinedTextField(
                value = ch.token,
                onValueChange = { onChange(ch.copy(token = it)) },
                label = "Bearer Token (tk_...)",
            )
        }
        NtfyAuthMode.BASIC_AUTH -> {
            OutlinedTextField(
                value = ch.username,
                onValueChange = { onChange(ch.copy(username = it)) },
                label = { Text("Username") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            SecretOutlinedTextField(
                value = ch.password,
                onValueChange = { onChange(ch.copy(password = it)) },
                label = "Password",
            )
        }
        NtfyAuthMode.NONE -> Unit
    }
    OptionChips(
        title = "Priority",
        options = listOf(1 to "Min", 2 to "Low", 3 to "Default", 4 to "High", 5 to "Urgent"),
        selected = ch.priority,
        onSelect = { onChange(ch.copy(priority = it)) },
    )
    OutlinedTextField(
        value = ch.tags,
        onValueChange = { onChange(ch.copy(tags = it)) },
        label = { Text("Tags / Emoji (comma-separated, optional)") },
        placeholder = { Text("bell, telephone_receiver") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun GotifyFields(ch: GotifyChannel, onChange: (GotifyChannel) -> Unit) {
    OutlinedTextField(
        value = ch.serverUrl,
        onValueChange = { onChange(ch.copy(serverUrl = it)) },
        label = { Text("Gotify Server URL") },
        placeholder = { Text("https://gotify.example.com") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    SecretOutlinedTextField(
        value = ch.appToken,
        onValueChange = { onChange(ch.copy(appToken = it)) },
        label = "Application Token",
    )
    OptionChips(
        title = "Priority",
        options = listOf(2 to "Low (2)", 5 to "Normal (5)", 8 to "High (8)", 10 to "Max (10)"),
        selected = ch.priority,
        onSelect = { onChange(ch.copy(priority = it)) },
    )
}

@Composable
private fun PushoverFields(ch: PushoverChannel, onChange: (PushoverChannel) -> Unit) {
    SecretOutlinedTextField(
        value = ch.apiToken,
        onValueChange = { onChange(ch.copy(apiToken = it)) },
        label = "Application API Token",
    )
    SecretOutlinedTextField(
        value = ch.userKey,
        onValueChange = { onChange(ch.copy(userKey = it)) },
        label = "User / Group Key",
    )
    OutlinedTextField(
        value = ch.device,
        onValueChange = { onChange(ch.copy(device = it)) },
        label = { Text("Device Name (optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OptionChips(
        title = "Priority",
        options = listOf(-1 to "Quiet (-1)", 0 to "Normal (0)", 1 to "High (1)", 2 to "Emergency (2)"),
        selected = ch.priority,
        onSelect = { onChange(ch.copy(priority = it)) },
    )
    OutlinedTextField(
        value = ch.sound,
        onValueChange = { onChange(ch.copy(sound = it)) },
        label = { Text("Sound (optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ServerChanFields(ch: ServerChanChannel, onChange: (ServerChanChannel) -> Unit) {
    SecretOutlinedTextField(
        value = ch.sendKey,
        onValueChange = { onChange(ch.copy(sendKey = it)) },
        label = "SendKey (SCT... or sctp...)",
        supportingText = "Supports both ServerChan Turbo (SCT...) and ServerChan³ (sctp...)",
    )
    OutlinedTextField(
        value = ch.customApiUrl,
        onValueChange = { onChange(ch.copy(customApiUrl = it)) },
        label = { Text("Custom API URL (optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun DiscordFields(ch: DiscordChannel, onChange: (DiscordChannel) -> Unit) {
    SecretOutlinedTextField(
        value = ch.webhookUrl,
        onValueChange = { onChange(ch.copy(webhookUrl = it)) },
        label = "Discord Webhook URL",
        placeholder = "https://discord.com/api/webhooks/...",
    )
    OutlinedTextField(
        value = ch.username,
        onValueChange = { onChange(ch.copy(username = it)) },
        label = { Text("Display Username (optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = ch.avatarUrl,
        onValueChange = { onChange(ch.copy(avatarUrl = it)) },
        label = { Text("Avatar URL (optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    SwitchRow("Use Rich Embed card", ch.useEmbed) { onChange(ch.copy(useEmbed = it)) }
}

@Composable
private fun SlackFields(ch: SlackChannel, onChange: (SlackChannel) -> Unit) {
    SecretOutlinedTextField(
        value = ch.webhookUrl,
        onValueChange = { onChange(ch.copy(webhookUrl = it)) },
        label = "Slack Incoming Webhook URL",
        placeholder = "https://hooks.slack.com/services/...",
    )
}

@Composable
private fun WeComFields(ch: WeComChannel, onChange: (WeComChannel) -> Unit) {
    SecretOutlinedTextField(
        value = ch.webhookUrlOrKey,
        onValueChange = { onChange(ch.copy(webhookUrlOrKey = it)) },
        label = "WeCom Webhook URL or Key",
        supportingText = "Paste full https://qyapi.weixin.qq.com/... URL or just the key",
    )
    SwitchRow("Use Markdown format", ch.useMarkdown) { onChange(ch.copy(useMarkdown = it)) }
    if (!ch.useMarkdown) {
        SwitchRow("Mention @all", ch.mentionAll) { onChange(ch.copy(mentionAll = it)) }
    }
}

@Composable
private fun FeishuFields(ch: FeishuChannel, onChange: (FeishuChannel) -> Unit) {
    SecretOutlinedTextField(
        value = ch.webhookUrl,
        onValueChange = { onChange(ch.copy(webhookUrl = it)) },
        label = "Feishu / Lark Webhook URL",
        placeholder = "https://open.feishu.cn/open-apis/bot/v2/hook/...",
    )
    SecretOutlinedTextField(
        value = ch.signingSecret,
        onValueChange = { onChange(ch.copy(signingSecret = it)) },
        label = "Signing Secret (optional HMAC-SHA256)",
    )
}

@Composable
private fun DingTalkFields(ch: DingTalkChannel, onChange: (DingTalkChannel) -> Unit) {
    SecretOutlinedTextField(
        value = ch.webhookUrl,
        onValueChange = { onChange(ch.copy(webhookUrl = it)) },
        label = "DingTalk Webhook URL",
        placeholder = "https://oapi.dingtalk.com/robot/send?access_token=...",
    )
    SecretOutlinedTextField(
        value = ch.signingSecret,
        onValueChange = { onChange(ch.copy(signingSecret = it)) },
        label = "Signing Secret (SEC... optional HMAC-SHA256)",
    )
    SwitchRow("Use Markdown format", ch.useMarkdown) { onChange(ch.copy(useMarkdown = it)) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WebhookFields(
    ch: WebhookChannel,
    templates: TemplateConfig,
    strings: AppStrings,
    onChange: (WebhookChannel) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = strings.webhookPresetLabel,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ChannelPresets.webhookPresets.forEach { preset ->
                AssistChip(
                    onClick = {
                        onChange(
                            ch.copy(
                                method = preset.method,
                                contentType = preset.contentType,
                                headers = if (preset.headers.isNotEmpty()) preset.headers else ch.headers,
                                bodyTemplate = preset.bodyTemplate,
                                url = ch.url.ifBlank { preset.urlHint },
                            )
                        )
                    },
                    label = { Text(preset.label) },
                )
            }
        }
    }

    OutlinedTextField(
        value = ch.url,
        onValueChange = { onChange(ch.copy(url = it)) },
        label = { Text("Endpoint URL") },
        placeholder = { Text("https://example.com/webhook") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )

    OptionChips(
        title = "HTTP Method",
        options = listOf(HttpMethod.POST to "POST", HttpMethod.PUT to "PUT", HttpMethod.GET to "GET"),
        selected = ch.method,
        onSelect = { onChange(ch.copy(method = it)) },
    )

    if (ch.method != HttpMethod.GET) {
        OptionChips(
            title = "Content-Type",
            options = listOf(
                WebhookContentType.JSON to "JSON",
                WebhookContentType.FORM_URLENCODED to "Form URL-Encoded",
                WebhookContentType.PLAIN_TEXT to "Plain Text",
            ),
            selected = ch.contentType,
            onSelect = { ct ->
                val defaultBody = when (ct) {
                    WebhookContentType.JSON -> WebhookChannel.DEFAULT_WEBHOOK_JSON_TEMPLATE
                    WebhookContentType.FORM_URLENCODED -> WebhookChannel.DEFAULT_WEBHOOK_FORM_TEMPLATE
                    WebhookContentType.PLAIN_TEXT -> "{{SUBJECT}}\n{{CONTENT}}"
                }
                onChange(ch.copy(contentType = ct, bodyTemplate = defaultBody))
            },
        )
        OutlinedTextField(
            value = ch.bodyTemplate,
            onValueChange = { onChange(ch.copy(bodyTemplate = it)) },
            label = { Text("Body Template (values auto-escaped)") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    // Headers key-value editor
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(strings.headersLabel, style = MaterialTheme.typography.labelLarge)
            OutlinedButton(
                onClick = { onChange(ch.copy(headers = ch.headers + HeaderEntry("", "", isSecret = false))) }
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text(strings.addHeader)
            }
        }
        ch.headers.forEachIndexed { idx, header ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedTextField(
                    value = header.name,
                    onValueChange = { name ->
                        val updated = ch.headers.toMutableList()
                        updated[idx] = header.copy(name = name)
                        onChange(ch.copy(headers = updated))
                    },
                    label = { Text("Key") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = header.value,
                    onValueChange = { value ->
                        val updated = ch.headers.toMutableList()
                        updated[idx] = header.copy(value = value)
                        onChange(ch.copy(headers = updated))
                    },
                    label = { Text("Value") },
                    singleLine = true,
                    modifier = Modifier.weight(1.3f),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Checkbox(
                        checked = header.isSecret,
                        onCheckedChange = { sec ->
                            val updated = ch.headers.toMutableList()
                            updated[idx] = header.copy(isSecret = sec)
                            onChange(ch.copy(headers = updated))
                        },
                    )
                    Text(strings.secretLabel, style = MaterialTheme.typography.labelSmall)
                }
                IconButton(
                    onClick = {
                        val updated = ch.headers.toMutableList().apply { removeAt(idx) }
                        onChange(ch.copy(headers = updated))
                    }
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    // Live Preview
    if (ch.method != HttpMethod.GET) {
        val sampleEvent = remember {
            CapturedEvent(
                type = EventType.SMS,
                source = CaptureSource.SIMULATED,
                sender = "+15550199",
                contactName = "Alice",
                message = "Code \"1234\"\nLine 2",
                simSlot = 1,
                simDisplayName = "Carrier",
            )
        }
        val rendered = TemplateRenderer.renderEvent(sampleEvent, templates, ch)
        val mode = when (ch.contentType) {
            WebhookContentType.JSON -> RenderMode.JSON_VALUE
            WebhookContentType.FORM_URLENCODED -> RenderMode.URL_ENCODED
            WebhookContentType.PLAIN_TEXT -> RenderMode.PLAIN
        }
        val previewBody = TemplateRenderer.renderPayloadTemplate(ch.bodyTemplate, sampleEvent, rendered, mode)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(strings.livePreview, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    text = previewBody,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun updateCommon(
    ch: ChannelConfig,
    name: String = ch.name,
    filter: ChannelFilter = ch.filter,
    customSubject: String? = ch.customSubjectTemplate,
    customContent: String? = ch.customContentTemplate,
): ChannelConfig = when (ch) {
    is BarkChannel -> ch.copy(name = name, filter = filter, customSubjectTemplate = customSubject, customContentTemplate = customContent)
    is EmailChannel -> ch.copy(name = name, filter = filter, customSubjectTemplate = customSubject, customContentTemplate = customContent)
    is TelegramChannel -> ch.copy(name = name, filter = filter, customSubjectTemplate = customSubject, customContentTemplate = customContent)
    is NtfyChannel -> ch.copy(name = name, filter = filter, customSubjectTemplate = customSubject, customContentTemplate = customContent)
    is GotifyChannel -> ch.copy(name = name, filter = filter, customSubjectTemplate = customSubject, customContentTemplate = customContent)
    is PushoverChannel -> ch.copy(name = name, filter = filter, customSubjectTemplate = customSubject, customContentTemplate = customContent)
    is ServerChanChannel -> ch.copy(name = name, filter = filter, customSubjectTemplate = customSubject, customContentTemplate = customContent)
    is DiscordChannel -> ch.copy(name = name, filter = filter, customSubjectTemplate = customSubject, customContentTemplate = customContent)
    is SlackChannel -> ch.copy(name = name, filter = filter, customSubjectTemplate = customSubject, customContentTemplate = customContent)
    is WeComChannel -> ch.copy(name = name, filter = filter, customSubjectTemplate = customSubject, customContentTemplate = customContent)
    is FeishuChannel -> ch.copy(name = name, filter = filter, customSubjectTemplate = customSubject, customContentTemplate = customContent)
    is DingTalkChannel -> ch.copy(name = name, filter = filter, customSubjectTemplate = customSubject, customContentTemplate = customContent)
    is WebhookChannel -> ch.copy(name = name, filter = filter, customSubjectTemplate = customSubject, customContentTemplate = customContent)
}
