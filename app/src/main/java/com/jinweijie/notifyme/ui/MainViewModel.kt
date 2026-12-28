package com.jinweijie.notifyme.ui

import com.jinweijie.notifyme.NotifyMeApp
import com.jinweijie.notifyme.data.db.DeliveryStats
import com.jinweijie.notifyme.data.db.EventWithAttempts
import com.jinweijie.notifyme.data.delivery.DeliveryResult
import com.jinweijie.notifyme.data.settings.ConfigBackupCodec
import com.jinweijie.notifyme.data.settings.ConfigImportResult
import com.jinweijie.notifyme.domain.model.AppSettings
import com.jinweijie.notifyme.domain.model.CallForwardMode
import com.jinweijie.notifyme.domain.model.CaptureSource
import com.jinweijie.notifyme.domain.model.CapturedEvent
import com.jinweijie.notifyme.domain.model.ChannelConfig
import com.jinweijie.notifyme.domain.model.EventType
import com.jinweijie.notifyme.domain.model.FilterRule
import com.jinweijie.notifyme.domain.model.TemplateConfig
import com.jinweijie.notifyme.service.MonitorForegroundService
import com.jinweijie.notifyme.util.PermissionChecker
import com.jinweijie.notifyme.util.ReadinessSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

data class ChannelTestUiState(
    val testing: Boolean = false,
    val result: DeliveryResult? = null,
)

class MainController(private val app: NotifyMeApp) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val settings: StateFlow<AppSettings> = app.settingsStore.settings

    private val startOfDayMs: Long
        get() = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    val stats: StateFlow<DeliveryStats> = app.database.historyDao()
        .observeStats(startOfDayMs)
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), DeliveryStats())

    val history: StateFlow<List<EventWithAttempts>> = app.database.historyDao()
        .observeRecentEvents(200)
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _readiness = MutableStateFlow(
        PermissionChecker.snapshot(app, MonitorForegroundService.isRunning.value)
    )
    val readiness: StateFlow<ReadinessSnapshot> = _readiness.asStateFlow()

    private val _testStates = MutableStateFlow<Map<String, ChannelTestUiState>>(emptyMap())
    val testStates: StateFlow<Map<String, ChannelTestUiState>> = _testStates.asStateFlow()

    init {
        scope.launch {
            MonitorForegroundService.isRunning.collect { running ->
                _readiness.value = PermissionChecker.snapshot(app, running)
            }
        }
    }

    fun refreshReadiness() {
        _readiness.value = PermissionChecker.snapshot(app, MonitorForegroundService.isRunning.value)
    }

    fun setMasterEnabled(enabled: Boolean) {
        app.settingsStore.update { it.copy(masterEnabled = enabled) }
        app.syncKeepAliveService()
        refreshReadiness()
    }

    fun setKeepAliveEnabled(enabled: Boolean) {
        app.settingsStore.update { it.copy(keepAliveEnabled = enabled) }
        app.syncKeepAliveService()
        refreshReadiness()
    }

    fun setInboxFallbackEnabled(enabled: Boolean) {
        app.settingsStore.update { it.copy(inboxFallbackEnabled = enabled) }
        if (enabled && MonitorForegroundService.isRunning.value) {
            app.smsInboxObserver.register()
        } else if (!enabled) {
            app.smsInboxObserver.unregister()
        }
    }

    fun setCaptureMmsTextEnabled(enabled: Boolean) {
        app.settingsStore.update { it.copy(captureMmsTextEnabled = enabled) }
    }

    fun setCallForwardMode(mode: CallForwardMode) {
        app.settingsStore.update { it.copy(callForwardMode = mode) }
    }

    fun setContactLookupEnabled(enabled: Boolean) {
        app.settingsStore.update { it.copy(contactLookupEnabled = enabled) }
    }

    fun setMaxRetries(retries: Int) {
        app.settingsStore.update { it.copy(maxRetries = retries.coerceIn(1, 10)) }
    }

    fun setHistoryRetentionDays(days: Int) {
        app.settingsStore.update { it.copy(historyRetentionDays = days.coerceIn(1, 365)) }
    }

    fun setThemeMode(mode: String) {
        app.settingsStore.update { it.copy(themeMode = mode) }
    }

    fun setLanguage(lang: String) {
        app.settingsStore.update { it.copy(language = lang) }
    }

    fun updateTemplates(templates: TemplateConfig) {
        app.settingsStore.update { it.copy(templates = templates) }
    }

    fun upsertChannel(channel: ChannelConfig) {
        app.settingsStore.update { current ->
            val exists = current.channels.any { it.id == channel.id }
            val next = if (exists) {
                current.channels.map { if (it.id == channel.id) channel else it }
            } else {
                current.channels + channel
            }
            current.copy(channels = next)
        }
    }

    fun toggleChannel(channelId: String, enabled: Boolean) {
        app.settingsStore.update { current ->
            val next = current.channels.map { ch ->
                if (ch.id != channelId) ch else setChannelEnabled(ch, enabled)
            }
            current.copy(channels = next)
        }
    }

    fun duplicateChannel(channel: ChannelConfig) {
        val copy = cloneChannelWithNewId(channel, UUID.randomUUID().toString(), "${channel.name} (Copy)")
        upsertChannel(copy)
    }

    fun deleteChannel(channelId: String) {
        app.settingsStore.update { current ->
            current.copy(channels = current.channels.filterNot { it.id == channelId })
        }
        _testStates.value = _testStates.value - channelId
    }

    fun upsertRule(rule: FilterRule) {
        app.settingsStore.update { current ->
            val exists = current.filterRules.any { it.id == rule.id }
            val next = if (exists) {
                current.filterRules.map { if (it.id == rule.id) rule else it }
            } else {
                current.filterRules + rule
            }
            current.copy(filterRules = next)
        }
    }

    fun toggleRule(ruleId: String, enabled: Boolean) {
        app.settingsStore.update { current ->
            current.copy(
                filterRules = current.filterRules.map {
                    if (it.id == ruleId) it.copy(enabled = enabled) else it
                }
            )
        }
    }

    fun deleteRule(ruleId: String) {
        app.settingsStore.update { current ->
            current.copy(filterRules = current.filterRules.filterNot { it.id == ruleId })
        }
    }

    fun testChannel(channel: ChannelConfig, onFinished: ((DeliveryResult) -> Unit)? = null) {
        _testStates.value = _testStates.value + (channel.id to ChannelTestUiState(testing = true))
        scope.launch {
            val sampleEvent = CapturedEvent(
                type = EventType.SMS,
                source = CaptureSource.SIMULATED,
                sender = "+15550199",
                contactName = "NotifyMe Test",
                message = "Test notification from NotifyMe v2.0 (\"quotes\", \\slash, line1\nline2 ✅)",
                simSlot = 1,
                simDisplayName = "SIM 1",
                timestampMs = System.currentTimeMillis(),
            )
            val result = app.deliveryDispatcher.dispatch(
                channel = channel,
                event = sampleEvent,
                templates = settings.value.templates,
            )
            _testStates.value = _testStates.value + (channel.id to ChannelTestUiState(testing = false, result = result))
            onFinished?.invoke(result)
        }
    }

    fun simulateEvent(
        type: EventType,
        sender: String,
        message: String,
        simSlot: Int?,
        onDone: (enqueued: Int, blockedReason: String?) -> Unit,
    ) {
        scope.launch(Dispatchers.IO) {
            val event = CapturedEvent(
                type = type,
                source = CaptureSource.SIMULATED,
                sender = sender.trim().ifEmpty { "+15550100" },
                message = message,
                simSlot = simSlot,
                simDisplayName = simSlot?.let { "SIM $it" },
                timestampMs = System.currentTimeMillis(),
            )
            val outcome = app.ingestionPipeline.ingest(event)
            launch(Dispatchers.Main) {
                onDone(outcome.enqueuedCount, outcome.blockedReason)
            }
        }
    }

    fun retryAttempt(attemptId: String) {
        scope.launch(Dispatchers.IO) {
            app.deliveryScheduler.retryAttempt(attemptId, settings.value.maxRetries)
        }
    }

    fun retryAllFailed(onCount: (Int) -> Unit) {
        scope.launch(Dispatchers.IO) {
            val count = app.deliveryScheduler.retryAllFailed(settings.value.maxRetries)
            launch(Dispatchers.Main) { onCount(count) }
        }
    }

    fun clearHistory() {
        scope.launch(Dispatchers.IO) {
            app.database.historyDao().clearAll()
        }
    }

    fun sweepInboxNow(onDone: () -> Unit) {
        scope.launch(Dispatchers.IO) {
            app.smsInboxObserver.sweepNow()
            launch(Dispatchers.Main) { onDone() }
        }
    }

    fun exportConfigJson(includeSecrets: Boolean): String =
        ConfigBackupCodec.exportJson(settings.value, includeSecrets = includeSecrets)

    fun importConfigJson(rawJson: String): Result<ConfigImportResult> {
        val parsed = ConfigBackupCodec.importJson(rawJson)
        parsed.onSuccess { res ->
            app.settingsStore.replace(res.settings)
            app.syncKeepAliveService()
            refreshReadiness()
        }
        return parsed
    }

    private fun setChannelEnabled(ch: ChannelConfig, enabled: Boolean): ChannelConfig = when (ch) {
        is com.jinweijie.notifyme.domain.model.BarkChannel -> ch.copy(enabled = enabled)
        is com.jinweijie.notifyme.domain.model.EmailChannel -> ch.copy(enabled = enabled)
        is com.jinweijie.notifyme.domain.model.TelegramChannel -> ch.copy(enabled = enabled)
        is com.jinweijie.notifyme.domain.model.NtfyChannel -> ch.copy(enabled = enabled)
        is com.jinweijie.notifyme.domain.model.GotifyChannel -> ch.copy(enabled = enabled)
        is com.jinweijie.notifyme.domain.model.PushoverChannel -> ch.copy(enabled = enabled)
        is com.jinweijie.notifyme.domain.model.ServerChanChannel -> ch.copy(enabled = enabled)
        is com.jinweijie.notifyme.domain.model.DiscordChannel -> ch.copy(enabled = enabled)
        is com.jinweijie.notifyme.domain.model.SlackChannel -> ch.copy(enabled = enabled)
        is com.jinweijie.notifyme.domain.model.WeComChannel -> ch.copy(enabled = enabled)
        is com.jinweijie.notifyme.domain.model.FeishuChannel -> ch.copy(enabled = enabled)
        is com.jinweijie.notifyme.domain.model.DingTalkChannel -> ch.copy(enabled = enabled)
        is com.jinweijie.notifyme.domain.model.WebhookChannel -> ch.copy(enabled = enabled)
    }

    private fun cloneChannelWithNewId(ch: ChannelConfig, newId: String, newName: String): ChannelConfig = when (ch) {
        is com.jinweijie.notifyme.domain.model.BarkChannel -> ch.copy(id = newId, name = newName)
        is com.jinweijie.notifyme.domain.model.EmailChannel -> ch.copy(id = newId, name = newName)
        is com.jinweijie.notifyme.domain.model.TelegramChannel -> ch.copy(id = newId, name = newName)
        is com.jinweijie.notifyme.domain.model.NtfyChannel -> ch.copy(id = newId, name = newName)
        is com.jinweijie.notifyme.domain.model.GotifyChannel -> ch.copy(id = newId, name = newName)
        is com.jinweijie.notifyme.domain.model.PushoverChannel -> ch.copy(id = newId, name = newName)
        is com.jinweijie.notifyme.domain.model.ServerChanChannel -> ch.copy(id = newId, name = newName)
        is com.jinweijie.notifyme.domain.model.DiscordChannel -> ch.copy(id = newId, name = newName)
        is com.jinweijie.notifyme.domain.model.SlackChannel -> ch.copy(id = newId, name = newName)
        is com.jinweijie.notifyme.domain.model.WeComChannel -> ch.copy(id = newId, name = newName)
        is com.jinweijie.notifyme.domain.model.FeishuChannel -> ch.copy(id = newId, name = newName)
        is com.jinweijie.notifyme.domain.model.DingTalkChannel -> ch.copy(id = newId, name = newName)
        is com.jinweijie.notifyme.domain.model.WebhookChannel -> ch.copy(id = newId, name = newName)
    }
}
