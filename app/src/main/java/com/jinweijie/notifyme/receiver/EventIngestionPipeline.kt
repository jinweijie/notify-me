package com.jinweijie.notifyme.receiver

import android.content.Context
import com.jinweijie.notifyme.data.db.CapturedEventEntity
import com.jinweijie.notifyme.data.db.DeliveryAttemptEntity
import com.jinweijie.notifyme.data.db.DeliveryStatus
import com.jinweijie.notifyme.data.db.HistoryDao
import com.jinweijie.notifyme.data.settings.SettingsStore
import com.jinweijie.notifyme.domain.filter.RuleEngine
import com.jinweijie.notifyme.domain.model.CaptureSource
import com.jinweijie.notifyme.domain.model.CapturedEvent
import com.jinweijie.notifyme.util.ContactResolver
import com.jinweijie.notifyme.worker.DeliveryScheduler
import java.util.UUID

data class IngestionOutcome(
    val deduplicated: Boolean = false,
    val enqueuedCount: Int = 0,
    val blockedReason: String? = null,
)

class EventIngestionPipeline(
    private val context: Context,
    private val settingsStore: SettingsStore,
    private val historyDao: HistoryDao,
    private val scheduler: DeliveryScheduler,
    private val deduplicator: EventDeduplicator,
) {
    suspend fun ingest(rawEvent: CapturedEvent): IngestionOutcome {
        val settings = settingsStore.current()
        val nowMs = System.currentTimeMillis()
        val fingerprint = deduplicator.computeFingerprint(
            type = rawEvent.type,
            sender = rawEvent.sender,
            message = rawEvent.message,
        )

        // Deduplicate broadcast + inbox fallback (never dedupe manual simulated events)
        if (rawEvent.source != CaptureSource.SIMULATED) {
            val dupMem = deduplicator.isDuplicateInMemory(fingerprint, nowMs)
            if (dupMem) {
                return IngestionOutcome(deduplicated = true)
            }
            val dupDb = historyDao.countByFingerprintSince(
                fingerprint = fingerprint,
                sinceMs = nowMs - EventDeduplicator.DEFAULT_WINDOW_MS,
            ) > 0
            if (dupDb) {
                deduplicator.recordInMemory(fingerprint, nowMs)
                return IngestionOutcome(deduplicated = true)
            }
        }

        val contactName = rawEvent.contactName ?: if (settings.contactLookupEnabled) {
            ContactResolver.lookupDisplayName(context, rawEvent.sender)
        } else {
            null
        }
        val enrichedEvent = rawEvent.copy(contactName = contactName)
        val evaluation = RuleEngine.evaluate(enrichedEvent, settings)

        val eventEntity = CapturedEventEntity(
            id = enrichedEvent.id,
            type = enrichedEvent.type.name,
            source = enrichedEvent.source.name,
            sender = enrichedEvent.sender,
            contactName = enrichedEvent.contactName,
            message = enrichedEvent.message,
            simSlot = enrichedEvent.simSlot,
            simDisplayName = enrichedEvent.simDisplayName,
            timestampMs = enrichedEvent.timestampMs,
            fingerprint = fingerprint,
            filteredReason = if (evaluation.matchedChannels.isEmpty()) evaluation.blockedReason else null,
        )
        historyDao.insertEvent(eventEntity)

        if (evaluation.matchedChannels.isEmpty()) {
            return IngestionOutcome(
                deduplicated = false,
                enqueuedCount = 0,
                blockedReason = evaluation.blockedReason,
            )
        }

        val maxAttempts = settings.maxRetries.coerceIn(1, 10)
        val attempts = evaluation.matchedChannels.map { channel ->
            DeliveryAttemptEntity(
                id = UUID.randomUUID().toString(),
                eventId = enrichedEvent.id,
                channelId = channel.id,
                channelName = channel.name,
                channelKind = channel.kind.name,
                status = DeliveryStatus.PENDING.name,
                attemptCount = 0,
                maxAttempts = maxAttempts,
                createdAtMs = nowMs,
                updatedAtMs = nowMs,
            )
        }
        historyDao.insertAttempts(attempts)

        for (attempt in attempts) {
            scheduler.enqueueAttempt(attempt.id)
        }

        // Opportunistic retention cleanup
        if (settings.historyRetentionDays > 0) {
            val cutoff = nowMs - settings.historyRetentionDays * 86_400_000L
            runCatching { historyDao.deleteEventsOlderThan(cutoff) }
        }

        return IngestionOutcome(
            deduplicated = false,
            enqueuedCount = attempts.size,
        )
    }
}
