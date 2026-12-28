package com.jinweijie.notifyme.ui.screens

import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jinweijie.notifyme.data.db.DeliveryStatus
import com.jinweijie.notifyme.data.db.EventWithAttempts
import com.jinweijie.notifyme.domain.model.EventType
import com.jinweijie.notifyme.domain.template.TemplateRenderer
import com.jinweijie.notifyme.ui.MainController
import com.jinweijie.notifyme.ui.components.OptionChips
import com.jinweijie.notifyme.ui.components.StatusPill
import com.jinweijie.notifyme.ui.i18n.AppStrings

@Composable
fun DashboardScreen(
    controller: MainController,
    strings: AppStrings,
    onRequestSmsPermission: () -> Unit,
    onRequestPhonePermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onRequestBatteryOptimization: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToChannels: () -> Unit,
) {
    val settings by controller.settings.collectAsState()
    val stats by controller.stats.collectAsState()
    val readiness by controller.readiness.collectAsState()
    val history by controller.history.collectAsState()
    val context = LocalContext.current

    var checklistExpanded by rememberSaveable { mutableStateOf(!readiness.coreReady || !readiness.batteryOptimizationIgnored) }
    var showSimulateDialog by remember { mutableStateOf(false) }

    val enabledChannelsCount = settings.channels.count { it.enabled }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { Spacer(Modifier.height(4.dp)) }

            // Master status card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (settings.masterEnabled) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = if (settings.masterEnabled) strings.forwardingActive else strings.forwardingPaused,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "$enabledChannelsCount ${strings.activeChannelsSummary}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.clickable { onNavigateToChannels() },
                            )
                        }
                        Switch(
                            checked = settings.masterEnabled,
                            onCheckedChange = { controller.setMasterEnabled(it) },
                        )
                    }
                }
            }

            // Stats Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatTile(
                        label = strings.statToday,
                        value = stats.todaySuccess.toString(),
                        accent = MaterialTheme.colorScheme.secondary,
                        onClick = onNavigateToHistory,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = strings.statPending,
                        value = stats.pendingCount.toString(),
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = onNavigateToHistory,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = strings.statFailed,
                        value = stats.failedCount.toString(),
                        accent = if (stats.failedCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = onNavigateToHistory,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Readiness & Reliability Checklist
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { checklistExpanded = !checklistExpanded },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = strings.readinessChecklist,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                val readyCount = listOf(
                                    readiness.smsGranted,
                                    readiness.phoneAndCallLogGranted,
                                    readiness.notificationsGranted,
                                    readiness.batteryOptimizationIgnored,
                                ).count { it }
                                StatusPill(
                                    text = "$readyCount/4",
                                    containerColor = if (readyCount == 4) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.errorContainer
                                    },
                                    contentColor = if (readyCount == 4) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    },
                                )
                            }
                            Icon(
                                imageVector = if (checklistExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                            )
                        }

                        AnimatedVisibility(visible = checklistExpanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                HorizontalDivider()
                                ChecklistRow(
                                    ok = readiness.smsGranted,
                                    title = strings.permSmsTitle,
                                    subtitle = strings.permSmsSubtitle,
                                    okLabel = strings.grantedLabel,
                                    actionLabel = strings.grantAction,
                                    onAction = onRequestSmsPermission,
                                )
                                ChecklistRow(
                                    ok = readiness.phoneAndCallLogGranted,
                                    title = strings.permPhoneTitle,
                                    subtitle = strings.permPhoneSubtitle,
                                    okLabel = strings.grantedLabel,
                                    actionLabel = strings.grantAction,
                                    onAction = onRequestPhonePermission,
                                )
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    ChecklistRow(
                                        ok = readiness.notificationsGranted,
                                        title = strings.permNotifTitle,
                                        subtitle = strings.permNotifSubtitle,
                                        okLabel = strings.grantedLabel,
                                        actionLabel = strings.grantAction,
                                        onAction = onRequestNotificationPermission,
                                    )
                                }
                                ChecklistRow(
                                    ok = readiness.batteryOptimizationIgnored,
                                    title = strings.permBatteryTitle,
                                    subtitle = strings.permBatterySubtitle,
                                    okLabel = strings.grantedLabel,
                                    actionLabel = strings.configureAction,
                                    onAction = onRequestBatteryOptimization,
                                )
                                ChecklistRow(
                                    ok = readiness.contactsGranted,
                                    title = strings.permContactsTitle,
                                    subtitle = strings.permContactsSubtitle,
                                    okLabel = strings.grantedLabel,
                                    actionLabel = strings.grantAction,
                                    onAction = onRequestContactsPermission,
                                )
                                HorizontalDivider()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = strings.keepAliveTitle,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                            )
                                            StatusPill(
                                                text = if (readiness.keepAliveServiceRunning) strings.runningLabel else strings.stoppedLabel,
                                                containerColor = if (readiness.keepAliveServiceRunning) {
                                                    MaterialTheme.colorScheme.secondaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceVariant
                                                },
                                                contentColor = if (readiness.keepAliveServiceRunning) {
                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                            )
                                        }
                                        Text(
                                            text = strings.keepAliveSubtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Switch(
                                        checked = settings.keepAliveEnabled,
                                        onCheckedChange = { controller.setKeepAliveEnabled(it) },
                                    )
                                }

                                // OEM tip card (especially helpful for MIUI/HyperOS)
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    ),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            Icon(
                                                Icons.Default.Info,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text(
                                                text = strings.oemReliabilityTip,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(onClick = onOpenAppInfo) {
                                                Text(strings.openAppInfo)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    controller.sweepInboxNow {
                                                        Toast.makeText(context, "Inbox sweep completed", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            ) {
                                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.size(4.dp))
                                                Text(strings.sweepInboxNow)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Quick Action: Simulate Event
            item {
                Button(
                    onClick = { showSimulateDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.size(6.dp))
                    Text(strings.simulateEvent)
                }
            }

            // Recent Activity Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = strings.recentActivity,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (history.isNotEmpty()) {
                        TextButton(onClick = onNavigateToHistory) {
                            Text(strings.viewAll)
                        }
                    }
                }
            }

            if (history.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = strings.noRecentActivity,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                items(history.take(5), key = { it.event.id }) { item ->
                    RecentActivityCard(item = item, strings = strings, onClick = onNavigateToHistory)
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showSimulateDialog) {
        SimulateEventDialog(
            strings = strings,
            onDismiss = { showSimulateDialog = false },
            onSubmit = { type, sender, message, simSlot ->
                showSimulateDialog = false
                controller.simulateEvent(type, sender, message, simSlot) { enqueued, blocked ->
                    val toastMsg = if (blocked != null) {
                        blocked
                    } else {
                        "Queued for $enqueued channel(s)"
                    }
                    Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
                }
            },
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ChecklistRow(
    ok: Boolean,
    title: String,
    subtitle: String,
    okLabel: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (ok) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (ok) {
            StatusPill(
                text = okLabel,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        } else {
            OutlinedButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecentActivityCard(
    item: EventWithAttempts,
    strings: AppStrings,
    onClick: () -> Unit,
) {
    val ev = item.event
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (!ev.contactName.isNullOrBlank()) "${ev.contactName} (${ev.sender})" else ev.sender,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = TemplateRenderer.formatTimestamp(ev.timestampMs).substringAfter(' '),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = ev.message,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                StatusPill(
                    text = ev.type,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                ev.simSlot?.let { slot ->
                    StatusPill(
                        text = "SIM $slot",
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (ev.filteredReason != null) {
                    StatusPill(
                        text = strings.filteredBadge,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    item.attempts.forEach { att ->
                        val status = runCatching { DeliveryStatus.valueOf(att.status) }.getOrDefault(DeliveryStatus.PENDING)
                        val (bg, fg) = when (status) {
                            DeliveryStatus.SUCCESS -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                            DeliveryStatus.FAILED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                            else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                        }
                        StatusPill(
                            text = "${att.channelName}: ${att.status}",
                            containerColor = bg,
                            contentColor = fg,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SimulateEventDialog(
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSubmit: (EventType, String, String, Int?) -> Unit,
) {
    var selectedType by remember { mutableStateOf(EventType.SMS) }
    var sender by remember { mutableStateOf("+15550199") }
    var message by remember { mutableStateOf("Your \"Verify\" code is 849201.\nDo not share \\ keep safe.") }
    var simSlot by remember { mutableStateOf<Int?>(1) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.simulateDialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OptionChips(
                    title = strings.eventTypesLabel,
                    options = listOf(
                        EventType.SMS to "SMS",
                        EventType.MMS to "MMS",
                        EventType.INCOMING_CALL to "Call",
                        EventType.MISSED_CALL to "Missed",
                    ),
                    selected = selectedType,
                    onSelect = { selectedType = it },
                )
                OptionChips(
                    title = strings.simSlotLabel,
                    options = listOf(
                        null to strings.simAll,
                        1 to strings.simSlot1,
                        2 to strings.simSlot2,
                    ),
                    selected = simSlot,
                    onSelect = { simSlot = it },
                )
                OutlinedTextField(
                    value = sender,
                    onValueChange = { sender = it },
                    label = { Text(strings.simulateSenderLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (selectedType == EventType.SMS || selectedType == EventType.MMS) {
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text(strings.simulateMessageLabel) },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val body = if (selectedType == EventType.SMS || selectedType == EventType.MMS) message else sender
                    onSubmit(selectedType, sender, body, simSlot)
                }
            ) {
                Text(strings.simulateSend)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelAction)
            }
        },
    )
}
