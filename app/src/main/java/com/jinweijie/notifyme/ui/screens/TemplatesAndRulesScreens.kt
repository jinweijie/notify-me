package com.jinweijie.notifyme.ui.screens

import android.widget.Toast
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jinweijie.notifyme.domain.filter.RuleEngine
import com.jinweijie.notifyme.domain.model.CaptureSource
import com.jinweijie.notifyme.domain.model.CapturedEvent
import com.jinweijie.notifyme.domain.model.EventType
import com.jinweijie.notifyme.domain.model.FilterAction
import com.jinweijie.notifyme.domain.model.FilterRule
import com.jinweijie.notifyme.domain.model.MatchMode
import com.jinweijie.notifyme.domain.model.TemplateConfig
import com.jinweijie.notifyme.domain.template.TemplateRenderer
import com.jinweijie.notifyme.ui.MainController
import com.jinweijie.notifyme.ui.components.OptionChips
import com.jinweijie.notifyme.ui.components.StatusPill
import com.jinweijie.notifyme.ui.components.TemplateTokenChips
import com.jinweijie.notifyme.ui.i18n.AppStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplatesScreen(
    controller: MainController,
    strings: AppStrings,
    onBack: () -> Unit,
) {
    val settings by controller.settings.collectAsState()
    val context = LocalContext.current
    var smsSubject by remember(settings.templates) { mutableStateOf(settings.templates.smsSubject) }
    var smsContent by remember(settings.templates) { mutableStateOf(settings.templates.smsContent) }
    var callSubject by remember(settings.templates) { mutableStateOf(settings.templates.incomingCallSubject) }
    var callContent by remember(settings.templates) { mutableStateOf(settings.templates.incomingCallContent) }
    var missedSubject by remember(settings.templates) { mutableStateOf(settings.templates.missedCallSubject) }
    var missedContent by remember(settings.templates) { mutableStateOf(settings.templates.missedCallContent) }
    var activeField by remember { mutableStateOf(0) }

    val draftConfig = TemplateConfig(
        smsSubject = smsSubject,
        smsContent = smsContent,
        incomingCallSubject = callSubject,
        incomingCallContent = callContent,
        missedCallSubject = missedSubject,
        missedCallContent = missedContent,
    )

    val sampleSms = remember {
        CapturedEvent(
            type = EventType.SMS,
            source = CaptureSource.SIMULATED,
            sender = "+15550199",
            contactName = "Bank Alert",
            message = "Your verification code is 492810.",
            simSlot = 1,
            simDisplayName = "SIM 1",
        )
    }
    val preview = TemplateRenderer.renderEvent(sampleSms, draftConfig)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.templatesTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backAction)
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            val defaults = TemplateConfig()
                            smsSubject = defaults.smsSubject
                            smsContent = defaults.smsContent
                            callSubject = defaults.incomingCallSubject
                            callContent = defaults.incomingCallContent
                            missedSubject = defaults.missedCallSubject
                            missedContent = defaults.missedCallContent
                        }
                    ) {
                        Text(strings.resetDefaults)
                    }
                    Button(
                        onClick = {
                            controller.updateTemplates(draftConfig)
                            Toast.makeText(context, "Templates saved", Toast.LENGTH_SHORT).show()
                            onBack()
                        },
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        Text(strings.saveAction)
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(strings.availableVariables, style = MaterialTheme.typography.labelLarge)
                TemplateTokenChips(
                    tokens = TemplateRenderer.availableTokens,
                    onInsert = { token ->
                        when (activeField) {
                            0 -> smsSubject += token
                            1 -> smsContent += token
                            2 -> callSubject += token
                            3 -> callContent += token
                            4 -> missedSubject += token
                            else -> missedContent += token
                        }
                    },
                )

                OutlinedTextField(
                    value = smsSubject,
                    onValueChange = { activeField = 0; smsSubject = it },
                    label = { Text(strings.smsSubjectLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = smsContent,
                    onValueChange = { activeField = 1; smsContent = it },
                    label = { Text(strings.smsContentLabel) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                HorizontalDivider()
                OutlinedTextField(
                    value = callSubject,
                    onValueChange = { activeField = 2; callSubject = it },
                    label = { Text(strings.incomingCallSubjectLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = callContent,
                    onValueChange = { activeField = 3; callContent = it },
                    label = { Text(strings.incomingCallContentLabel) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                HorizontalDivider()
                OutlinedTextField(
                    value = missedSubject,
                    onValueChange = { activeField = 4; missedSubject = it },
                    label = { Text(strings.missedCallSubjectLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = missedContent,
                    onValueChange = { activeField = 5; missedContent = it },
                    label = { Text(strings.missedCallContentLabel) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )

                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(strings.livePreview, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Text(preview.subject, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(preview.content, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterRulesScreen(
    controller: MainController,
    strings: AppStrings,
    onBack: () -> Unit,
) {
    val settings by controller.settings.collectAsState()
    var editingRule by remember { mutableStateOf<FilterRule?>(null) }

    // Inline quick rule tester
    var testSender by remember { mutableStateOf("10086") }
    var testMessage by remember { mutableStateOf("Your OTP code is 123456") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.filterRulesTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backAction)
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editingRule = FilterRule(name = "New Rule") },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(strings.addRule) },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { Spacer(Modifier.height(4.dp)) }

                // Quick Rule Tester Card
                item {
                    val sample = CapturedEvent(
                        type = EventType.SMS,
                        source = CaptureSource.SIMULATED,
                        sender = testSender,
                        message = testMessage,
                        simSlot = 1,
                    )
                    val eval = RuleEngine.evaluate(sample, settings)
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(strings.ruleTestSection, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = testSender,
                                    onValueChange = { testSender = it },
                                    label = { Text("Sender") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = testMessage,
                                    onValueChange = { testMessage = it },
                                    label = { Text("Message") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.4f),
                                )
                            }
                            val resultText = if (eval.matchedChannels.isNotEmpty()) {
                                "FORWARD → ${eval.matchedChannels.joinToString { it.name }}"
                            } else {
                                "BLOCKED: ${eval.blockedReason ?: "No channel matched"}"
                            }
                            Text(
                                text = resultText,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (eval.matchedChannels.isNotEmpty()) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                            )
                        }
                    }
                }

                if (settings.filterRules.isEmpty()) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = strings.noRulesYet,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                } else {
                    items(settings.filterRules, key = { it.id }) { rule ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(rule.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        StatusPill(
                                            text = rule.action.name,
                                            containerColor = if (rule.action == FilterAction.BLOCK) {
                                                MaterialTheme.colorScheme.errorContainer
                                            } else {
                                                MaterialTheme.colorScheme.secondaryContainer
                                            },
                                            contentColor = if (rule.action == FilterAction.BLOCK) {
                                                MaterialTheme.colorScheme.onErrorContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            },
                                        )
                                    }
                                    val summary = buildList {
                                        add(rule.matchMode.name)
                                        if (rule.senderPattern.isNotBlank()) add("Sender: ${rule.senderPattern}")
                                        if (rule.contentPattern.isNotBlank()) add("Body: ${rule.contentPattern}")
                                        rule.simSlotFilter?.let { add("SIM $it") }
                                    }.joinToString(" · ")
                                    Text(
                                        text = summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(
                                        checked = rule.enabled,
                                        onCheckedChange = { controller.toggleRule(rule.id, it) },
                                    )
                                    IconButton(onClick = { editingRule = rule }) {
                                        Icon(Icons.Default.Edit, contentDescription = strings.editAction)
                                    }
                                    IconButton(onClick = { controller.deleteRule(rule.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = strings.deleteAction, tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(84.dp)) }
            }
        }
    }

    editingRule?.let { initial ->
        FilterRuleEditorDialog(
            initial = initial,
            strings = strings,
            onSave = { saved ->
                controller.upsertRule(saved)
                editingRule = null
            },
            onDismiss = { editingRule = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterRuleEditorDialog(
    initial: FilterRule,
    strings: AppStrings,
    onSave: (FilterRule) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initial.name) }
    var action by remember { mutableStateOf(initial.action) }
    var matchMode by remember { mutableStateOf(initial.matchMode) }
    var senderPattern by remember { mutableStateOf(initial.senderPattern) }
    var contentPattern by remember { mutableStateOf(initial.contentPattern) }
    var ignoreCase by remember { mutableStateOf(initial.ignoreCase) }
    var simSlot by remember { mutableStateOf(initial.simSlotFilter) }
    var eventTypes by remember { mutableStateOf(initial.eventTypes) }

    val senderRegexError = if (matchMode == MatchMode.REGEX) RuleEngine.validateRegex(senderPattern) else null
    val contentRegexError = if (matchMode == MatchMode.REGEX) RuleEngine.validateRegex(contentPattern) else null
    val canSave = name.isNotBlank() && senderRegexError == null && contentRegexError == null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.filterRulesTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.ruleNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OptionChips(
                    title = strings.ruleActionLabel,
                    options = listOf(
                        FilterAction.BLOCK to strings.ruleActionBlock,
                        FilterAction.ALLOW to strings.ruleActionAllow,
                    ),
                    selected = action,
                    onSelect = { action = it },
                )
                OptionChips(
                    title = strings.ruleMatchModeLabel,
                    options = listOf(
                        MatchMode.CONTAINS to "Contains",
                        MatchMode.EXACT to "Exact",
                        MatchMode.REGEX to "Regex",
                    ),
                    selected = matchMode,
                    onSelect = { matchMode = it },
                )
                OutlinedTextField(
                    value = senderPattern,
                    onValueChange = { senderPattern = it },
                    label = { Text(strings.ruleSenderPattern) },
                    isError = senderRegexError != null,
                    supportingText = senderRegexError?.let { { Text(it) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = contentPattern,
                    onValueChange = { contentPattern = it },
                    label = { Text(strings.ruleContentPattern) },
                    isError = contentRegexError != null,
                    supportingText = contentRegexError?.let { { Text(it) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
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
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EventType.entries.forEach { ev ->
                        val selected = ev in eventTypes
                        FilterChip(
                            selected = selected,
                            onClick = {
                                eventTypes = if (selected) (eventTypes - ev).ifEmpty { setOf(ev) } else eventTypes + ev
                            },
                            label = { Text(ev.name) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(strings.ruleIgnoreCase)
                    Switch(checked = ignoreCase, onCheckedChange = { ignoreCase = it })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = canSave,
                onClick = {
                    onSave(
                        initial.copy(
                            name = name.trim(),
                            action = action,
                            matchMode = matchMode,
                            senderPattern = senderPattern.trim(),
                            contentPattern = contentPattern.trim(),
                            ignoreCase = ignoreCase,
                            simSlotFilter = simSlot,
                            eventTypes = eventTypes,
                        )
                    )
                },
            ) {
                Text(strings.saveAction)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancelAction) }
        },
    )
}
