package com.jinweijie.notifyme.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import android.util.Log
import com.jinweijie.notifyme.NotifyMeApp
import com.jinweijie.notifyme.domain.model.CaptureSource
import com.jinweijie.notifyme.domain.model.CapturedEvent
import com.jinweijie.notifyme.util.SimInfoResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SharedPrefsCallStateStore(context: Context) : CallStateStore {
    private val prefs = context.applicationContext.getSharedPreferences(
        "notifyme_call_state",
        Context.MODE_PRIVATE,
    )

    override fun load(): PersistedCallState = PersistedCallState(
        lastState = prefs.getString("last_state", PersistedCallState.STATE_IDLE)
            ?: PersistedCallState.STATE_IDLE,
        ringingNumber = prefs.getString("ringing_number", null),
        ringingSubId = prefs.getInt("ringing_sub_id", -1),
        wasAnswered = prefs.getBoolean("was_answered", false),
        lastIncomingNumber = prefs.getString("last_incoming_number", null),
        lastIncomingAtMs = prefs.getLong("last_incoming_at_ms", 0L),
        lastMissedNumber = prefs.getString("last_missed_number", null),
        lastMissedAtMs = prefs.getLong("last_missed_at_ms", 0L),
    )

    override fun save(state: PersistedCallState) {
        prefs.edit()
            .putString("last_state", state.lastState)
            .putString("ringing_number", state.ringingNumber)
            .putInt("ringing_sub_id", state.ringingSubId)
            .putBoolean("was_answered", state.wasAnswered)
            .putString("last_incoming_number", state.lastIncomingNumber)
            .putLong("last_incoming_at_ms", state.lastIncomingAtMs)
            .putString("last_missed_number", state.lastMissedNumber)
            .putLong("last_missed_at_ms", state.lastMissedAtMs)
            .apply()
    }
}

class CallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val app = context.applicationContext as? NotifyMeApp ?: return
        val stateStr = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
        @Suppress("DEPRECATION")
        val hasNumberExtra = intent.hasExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
        @Suppress("DEPRECATION")
        val incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
        val subId = SimInfoResolver.extractSubscriptionId(intent)
        val slotHint = SimInfoResolver.extractDirectSlotHint(intent)

        val settings = app.settingsStore.current()
        val emission = app.callStateTracker.onPhoneStateChanged(
            stateStr = stateStr,
            hasIncomingNumberExtra = hasNumberExtra,
            incomingNumber = incomingNumber,
            subId = subId,
            mode = settings.callForwardMode,
        ) ?: return

        val simInfo = SimInfoResolver.resolve(context, emission.subId, slotHint)
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val event = CapturedEvent(
                    type = emission.type,
                    source = CaptureSource.BROADCAST,
                    sender = emission.number,
                    message = emission.number,
                    simSlot = simInfo.slot,
                    simDisplayName = simInfo.displayName,
                    timestampMs = System.currentTimeMillis(),
                )
                app.ingestionPipeline.ingest(event)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to ingest call event: ${e.javaClass.simpleName}")
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "CallReceiver"
    }
}
