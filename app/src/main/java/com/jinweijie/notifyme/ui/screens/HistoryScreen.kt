package com.jinweijie.notifyme.ui.screens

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
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jinweijie.notifyme.data.db.DeliveryAttemptEntity
import com.jinweijie.notifyme.data.db.DeliveryStatus
import com.jinweijie.notifyme.data.db.EventWithAttempts
import com.jinweijie.notifyme.domain.model.CaptureSource
import com.jinweijie.notifyme.domain.template.TemplateRenderer
import com.jinweijie.notifyme.ui.MainController
import com.jinweijie.notifyme.ui.components.StatusPill
import com.jinweijie.notifyme.ui.i18n.AppStrings

private enum class HistoryFilter {
    ALL, SUCCESS, PENDING, FAILED, FILTERED
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    controller: MainController,
    strings: AppStrings,
) {
    val allHistory by controller.history.collectAsState()
    val stats by controller.stats.collectAsState()
    val context = LocalContext.current

    var query by rememberSaveable { mutableStateOf("") }
    var activeFilter by rememberSaveable { mutableStateOf(HistoryFilter.ALL) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val filtered = remember(allHistory, query, activeFilter) {
        allHistory.filter { item ->
            val ev = item.event
            val matchesFilter = when (activeFilter) {
                HistoryFilter.ALL -> true
                HistoryFilter.SUCCESS -> item.attempts.any { it.status == DeliveryStatus.SUCCESS.name }
                HistoryFilter.PENDING -> item.attempts.any {
                    it.status == DeliveryStatus.PENDING.name ||
                        it.status == DeliveryStatus.RETRYING.name ||
                        it.status == DeliveryStatus.SENDING.name
                }
                HistoryFilter.FAILED -> item.attempts.any { it.status == DeliveryStatus.FAILED.name }
                HistoryFilter.FILTERED -> ev.filteredReason != null
            }
            if (!matchesFilter) return@filter false
            val q = query.trim()
            if (q.isEmpty()) return@filter true
            ev.sender.contains(q, ignoreCase = true) ||
                (ev.contactName?.contains(q, ignoreCase = true) == true) ||
                ev.message.contains(q, ignoreCase = true) ||
                item.attempts.any {
                    it.channelName.contains(q, ignoreCase = true) ||
                        (it.errorMessage?.contains(q, ignoreCase = true) == true)
                }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { Spacer(Modifier.height(4.dp)) }

            // Search + Clear row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(strings.searchHistoryHint) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    if (allHistory.isNotEmpty()) {
                        IconButton(onClick = { showClearConfirm = true }) {
                            Icon(
                                Icons.Default.DeleteSweep,
                                contentDescription = strings.clearHistory,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            // Filter Chips
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(
                        HistoryFilter.ALL to strings.filterAll,
                        HistoryFilter.SUCCESS to strings.filterSuccess,
                        HistoryFilter.PENDING to strings.filterPending,
                        HistoryFilter.FAILED to strings.filterFailed,
                        HistoryFilter.FILTERED to strings.filterFiltered,
                    ).forEach { (f, label) ->
                        FilterChip(
                            selected = activeFilter == f,
                            onClick = { activeFilter = f },
                            label = { Text(label) },
                        )
                    }
                }
            }

            // Retry All Failed banner
            if (stats.failedCount > 0) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${stats.failedCount} ${strings.statFailed}",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Button(
                                onClick = {
                                    controller.retryAllFailed { count ->
                                        Toast.makeText(context, "Retrying $count failed deliveries", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(6.dp))
                                Text(strings.retryAllFailed)
                            }
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = strings.noHistoryYet,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                items(filtered, key = { it.event.id }) { item ->
                    HistoryEventCard(
                        item = item,
                        strings = strings,
                        onRetry = { attemptId -> controller.retryAttempt(attemptId) },
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(strings.clearHistory) },
            text = { Text(strings.clearHistoryConfirm) },
            confirmButton = {
                TextButton(
                    onClick = {
                        controller.clearHistory()
                        showClearConfirm = false
                    }
                ) {
                    Text(strings.deleteAction, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(strings.cancelAction)
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryEventCard(
    item: EventWithAttempts,
    strings: AppStrings,
    onRetry: (String) -> Unit,
) {
    var expanded by remember(item.event.id) { mutableStateOf(false) }
    val ev = item.event

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (!ev.contactName.isNullOrBlank()) "${ev.contactName} (${ev.sender})" else ev.sender,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = TemplateRenderer.formatTimestamp(ev.timestampMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                )
            }

            Text(
                text = ev.message,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = if (expanded) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis,
            )

            // Metadata pills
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
                    val simText = if (!ev.simDisplayName.isNullOrBlank()) "SIM $slot · ${ev.simDisplayName}" else "SIM $slot"
                    StatusPill(
                        text = simText,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (ev.source == CaptureSource.INBOX_FALLBACK.name) {
                    StatusPill(
                        text = strings.inboxFallbackBadge,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                } else if (ev.source == CaptureSource.SIMULATED.name) {
                    StatusPill(
                        text = strings.simulatedBadge,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (ev.filteredReason != null) {
                    StatusPill(
                        text = "${strings.filteredBadge}: ${ev.filteredReason}",
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Delivery attempts summary / details
            if (item.attempts.isNotEmpty()) {
                HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item.attempts.forEach { att ->
                        AttemptRow(
                            attempt = att,
                            expanded = expanded,
                            strings = strings,
                            onRetry = { onRetry(att.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AttemptRow(
    attempt: DeliveryAttemptEntity,
    expanded: Boolean,
    strings: AppStrings,
    onRetry: () -> Unit,
) {
    val status = runCatching { DeliveryStatus.valueOf(attempt.status) }.getOrDefault(DeliveryStatus.PENDING)
    val (bg, fg) = when (status) {
        DeliveryStatus.SUCCESS -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        DeliveryStatus.FAILED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${attempt.channelName} (${attempt.channelKind})",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                )
                val meta = buildList {
                    attempt.httpStatusCode?.let { add("HTTP $it") }
                    attempt.latencyMs?.let { add("${it}ms") }
                    add("Try ${attempt.attemptCount}/${attempt.maxAttempts}")
                }.joinToString(" · ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StatusPill(text = attempt.status, containerColor = bg, contentColor = fg)
                if (status == DeliveryStatus.FAILED) {
                    OutlinedButton(onClick = onRetry) {
                        Text(strings.retryAction)
                    }
                }
            }
        }

        AnimatedVisibility(visible = expanded || status == DeliveryStatus.FAILED) {
            val detail = attempt.errorMessage ?: attempt.responseSnippet
            if (!detail.isNullOrBlank()) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = if (status == DeliveryStatus.FAILED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}
