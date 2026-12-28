package com.jinweijie.notifyme.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.jinweijie.notifyme.NotifyMeApp
import com.jinweijie.notifyme.domain.model.CaptureSource
import com.jinweijie.notifyme.domain.model.CapturedEvent
import com.jinweijie.notifyme.domain.model.EventType
import com.jinweijie.notifyme.util.SimInfoResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = runCatching {
            Telephony.Sms.Intents.getMessagesFromIntent(intent)
        }.getOrNull()
        if (messages.isNullOrEmpty()) return

        val subId = SimInfoResolver.extractSubscriptionId(intent)
        val slotHint = SimInfoResolver.extractDirectSlotHint(intent)
        val simInfo = SimInfoResolver.resolve(context, subId, slotHint)

        // Concatenate multi-part SMS segments grouped by originating sender
        val grouped = LinkedHashMap<String, StringBuilder>()
        val timestamps = HashMap<String, Long>()
        for (sms in messages) {
            val sender = sms?.originatingAddress?.trim().orEmpty().ifEmpty { "Unknown" }
            val body = sms?.messageBody ?: ""
            grouped.getOrPut(sender) { StringBuilder() }.append(body)
            val ts = sms?.timestampMillis?.takeIf { it > 0L } ?: System.currentTimeMillis()
            timestamps.putIfAbsent(sender, ts)
        }

        val app = context.applicationContext as? NotifyMeApp ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                for ((sender, bodyBuilder) in grouped) {
                    val event = CapturedEvent(
                        type = EventType.SMS,
                        source = CaptureSource.BROADCAST,
                        sender = sender,
                        message = bodyBuilder.toString(),
                        simSlot = simInfo.slot,
                        simDisplayName = simInfo.displayName,
                        timestampMs = timestamps[sender] ?: System.currentTimeMillis(),
                    )
                    app.ingestionPipeline.ingest(event)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to ingest incoming SMS: ${e.javaClass.simpleName}")
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "SmsReceiver"
    }
}
