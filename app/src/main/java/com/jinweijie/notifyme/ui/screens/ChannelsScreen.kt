package com.jinweijie.notifyme.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jinweijie.notifyme.domain.model.ChannelConfig
import com.jinweijie.notifyme.domain.model.ChannelKind
import com.jinweijie.notifyme.domain.model.ChannelPresets
import com.jinweijie.notifyme.ui.ChannelTestUiState
import com.jinweijie.notifyme.ui.MainController
import com.jinweijie.notifyme.ui.components.StatusPill
import com.jinweijie.notifyme.ui.components.channelEndpointSummary
import com.jinweijie.notifyme.ui.components.channelKindDisplayName
import com.jinweijie.notifyme.ui.components.channelKindIcon
import com.jinweijie.notifyme.ui.i18n.AppStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelsScreen(
    controller: MainController,
    strings: AppStrings,
) {
    val settings by controller.settings.collectAsState()
    val testStates by controller.testStates.collectAsState()

    var showPicker by remember { mutableStateOf(false) }
    var editingChannel by remember { mutableStateOf<ChannelConfig?>(null) }
    var deletingChannel by remember { mutableStateOf<ChannelConfig?>(null) }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showPicker = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(strings.addChannel) },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (settings.channels.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Spacer(Modifier.height(40.dp))
                    Text(
                        text = strings.noChannelsTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = strings.noChannelsSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item { Spacer(Modifier.height(4.dp)) }
                    items(settings.channels, key = { it.id }) { channel ->
                        ChannelCard(
                            channel = channel,
                            testState = testStates[channel.id],
                            strings = strings,
                            onToggle = { controller.toggleChannel(channel.id, it) },
                            onTest = { controller.testChannel(channel) },
                            onEdit = { editingChannel = channel },
                            onDuplicate = { controller.duplicateChannel(channel) },
                            onDelete = { deletingChannel = channel },
                        )
                    }
                    item { Spacer(Modifier.height(84.dp)) }
                }
            }
        }
    }

    if (showPicker) {
        ModalBottomSheet(onDismissRequest = { showPicker = false }) {
            ChannelKindPickerContent(
                strings = strings,
                onSelect = { kind ->
                    showPicker = false
                    editingChannel = ChannelPresets.createDefaultChannel(kind)
                },
            )
        }
    }

    editingChannel?.let { channel ->
        ChannelEditorDialog(
            initial = channel,
            templates = settings.templates,
            strings = strings,
            onTest = { draft, cb -> controller.testChannel(draft, cb) },
            onSave = { saved ->
                controller.upsertChannel(saved)
                editingChannel = null
            },
            onDismiss = { editingChannel = null },
        )
    }

    deletingChannel?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingChannel = null },
            title = { Text(strings.deleteAction) },
            text = { Text("Delete '${target.name}'?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        controller.deleteChannel(target.id)
                        deletingChannel = null
                    }
                ) {
                    Text(strings.deleteAction, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingChannel = null }) {
                    Text(strings.cancelAction)
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChannelCard(
    channel: ChannelConfig,
    testState: ChannelTestUiState?,
    strings: AppStrings,
    onToggle: (Boolean) -> Unit,
    onTest: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = channelKindIcon(channel.kind),
                    contentDescription = null,
                    tint = if (channel.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${channelKindDisplayName(channel.kind)} · ${channelEndpointSummary(channel)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Switch(
                    checked = channel.enabled,
                    onCheckedChange = onToggle,
                )
            }

            // Filter summary badges
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                channel.filter.eventTypes.forEach { evType ->
                    StatusPill(
                        text = evType.name,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                channel.filter.simSlotFilter?.let { slot ->
                    StatusPill(
                        text = "SIM $slot",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            // Inline test result feedback
            testState?.result?.let { res ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (res.success) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        },
                    ),
                ) {
                    val summary = if (res.success) {
                        val codePart = res.httpStatusCode?.let { "HTTP $it · " } ?: ""
                        "${strings.testSuccessPrefix} · $codePart${res.latencyMs}ms"
                    } else {
                        "${strings.testFailedPrefix} (${res.latencyMs}ms): ${res.errorMessage ?: "Unknown error"}"
                    }
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (res.success) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                OutlinedButton(
                    onClick = onTest,
                    enabled = testState?.testing != true,
                ) {
                    if (testState?.testing == true) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.size(6.dp))
                        Text(strings.testingLabel)
                    } else {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(strings.testAction)
                    }
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = strings.editAction)
                    }
                    IconButton(onClick = onDuplicate) {
                        Icon(Icons.Default.ContentCopy, contentDescription = strings.duplicateAction)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = strings.deleteAction,
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChannelKindPickerContent(
    strings: AppStrings,
    onSelect: (ChannelKind) -> Unit,
) {
    val groups = listOf(
        strings.categoryPush to listOf(
            ChannelKind.BARK,
            ChannelKind.NTFY,
            ChannelKind.GOTIFY,
            ChannelKind.PUSHOVER,
            ChannelKind.SERVERCHAN,
        ),
        strings.categoryBots to listOf(
            ChannelKind.TELEGRAM,
            ChannelKind.DISCORD,
            ChannelKind.SLACK,
            ChannelKind.WECOM,
            ChannelKind.FEISHU,
            ChannelKind.DINGTALK,
        ),
        strings.categoryEmail to listOf(ChannelKind.EMAIL),
        strings.categoryWebhook to listOf(ChannelKind.WEBHOOK),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = strings.addChannel,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        groups.forEach { (title, kinds) ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    kinds.forEach { kind ->
                        OutlinedButton(onClick = { onSelect(kind) }) {
                            Icon(
                                imageVector = channelKindIcon(kind),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.size(6.dp))
                            Text(channelKindDisplayName(kind))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
