package com.jinweijie.notifyme.receiver

import com.jinweijie.notifyme.domain.model.CallForwardMode
import com.jinweijie.notifyme.domain.model.EventType

data class CallEventEmission(
    val type: EventType,
    val number: String,
    val subId: Int,
)

data class PersistedCallState(
    val lastState: String = STATE_IDLE,
    val ringingNumber: String? = null,
    val ringingSubId: Int = -1,
    val wasAnswered: Boolean = false,
    val lastIncomingNumber: String? = null,
    val lastIncomingAtMs: Long = 0L,
    val lastMissedNumber: String? = null,
    val lastMissedAtMs: Long = 0L,
) {
    companion object {
        const val STATE_IDLE = "IDLE"
        const val STATE_RINGING = "RINGING"
        const val STATE_OFFHOOK = "OFFHOOK"
    }
}

interface CallStateStore {
    fun load(): PersistedCallState
    fun save(state: PersistedCallState)
}

class InMemoryCallStateStore : CallStateStore {
    @Volatile
    private var state = PersistedCallState()
    override fun load(): PersistedCallState = state
    override fun save(state: PersistedCallState) {
        this.state = state
    }
}

/**
 * Stateful PHONE_STATE machine that handles:
 * 1. Android 9+ two-stage RINGING broadcasts (first without EXTRA_INCOMING_NUMBER, second with it).
 * 2. Deduplication window for repeated RINGING broadcasts.
 * 3. Accurate INCOMING_CALL vs MISSED_CALL (RINGING -> IDLE without OFFHOOK) classification.
 * 4. Private/hidden callers where EXTRA_INCOMING_NUMBER is present but empty/null.
 */
class CallStateTracker(
    private val store: CallStateStore,
    private val dedupeWindowMs: Long = 6_000L,
) {
    @Synchronized
    fun onPhoneStateChanged(
        stateStr: String?,
        hasIncomingNumberExtra: Boolean,
        incomingNumber: String?,
        subId: Int,
        mode: CallForwardMode,
        nowMs: Long = System.currentTimeMillis(),
    ): CallEventEmission? {
        if (stateStr.isNullOrBlank()) return null
        val prev = store.load()

        return when (stateStr) {
            PersistedCallState.STATE_RINGING -> {
                // On Android 9+, the first RINGING broadcast omits EXTRA_INCOMING_NUMBER;
                // wait for the second broadcast that carries the extra (even if empty for private number).
                if (!hasIncomingNumberExtra) {
                    store.save(
                        prev.copy(
                            lastState = PersistedCallState.STATE_RINGING,
                            ringingSubId = if (subId >= 0) subId else prev.ringingSubId,
                            wasAnswered = false,
                        )
                    )
                    return null
                }

                val resolvedNumber = incomingNumber?.trim().orEmpty().ifEmpty { UNKNOWN_CALLER }
                val effectiveSubId = if (subId >= 0) subId else prev.ringingSubId
                val isDuplicate = prev.lastIncomingNumber == resolvedNumber &&
                    (nowMs - prev.lastIncomingAtMs) < dedupeWindowMs

                val shouldEmitIncoming = !isDuplicate &&
                    (mode == CallForwardMode.INCOMING_ONLY || mode == CallForwardMode.BOTH)

                store.save(
                    prev.copy(
                        lastState = PersistedCallState.STATE_RINGING,
                        ringingNumber = resolvedNumber,
                        ringingSubId = effectiveSubId,
                        wasAnswered = false,
                        lastIncomingNumber = if (shouldEmitIncoming) resolvedNumber else prev.lastIncomingNumber,
                        lastIncomingAtMs = if (shouldEmitIncoming) nowMs else prev.lastIncomingAtMs,
                    )
                )

                if (shouldEmitIncoming) {
                    CallEventEmission(
                        type = EventType.INCOMING_CALL,
                        number = resolvedNumber,
                        subId = effectiveSubId,
                    )
                } else {
                    null
                }
            }

            PersistedCallState.STATE_OFFHOOK -> {
                store.save(
                    prev.copy(
                        lastState = PersistedCallState.STATE_OFFHOOK,
                        wasAnswered = true,
                    )
                )
                null
            }

            PersistedCallState.STATE_IDLE -> {
                val wasRingingUnanswered = prev.lastState == PersistedCallState.STATE_RINGING && !prev.wasAnswered
                val caller = prev.ringingNumber ?: incomingNumber?.trim()?.takeIf { it.isNotEmpty() } ?: UNKNOWN_CALLER
                val effectiveSubId = if (prev.ringingSubId >= 0) prev.ringingSubId else subId
                val isDuplicateMissed = prev.lastMissedNumber == caller &&
                    (nowMs - prev.lastMissedAtMs) < dedupeWindowMs

                val shouldEmitMissed = wasRingingUnanswered &&
                    !isDuplicateMissed &&
                    (mode == CallForwardMode.MISSED_ONLY || mode == CallForwardMode.BOTH)

                store.save(
                    prev.copy(
                        lastState = PersistedCallState.STATE_IDLE,
                        ringingNumber = null,
                        ringingSubId = -1,
                        wasAnswered = false,
                        lastMissedNumber = if (shouldEmitMissed) caller else prev.lastMissedNumber,
                        lastMissedAtMs = if (shouldEmitMissed) nowMs else prev.lastMissedAtMs,
                    )
                )

                if (shouldEmitMissed) {
                    CallEventEmission(
                        type = EventType.MISSED_CALL,
                        number = caller,
                        subId = effectiveSubId,
                    )
                } else {
                    null
                }
            }

            else -> null
        }
    }

    companion object {
        const val UNKNOWN_CALLER = "Unknown / Private"
    }
}
