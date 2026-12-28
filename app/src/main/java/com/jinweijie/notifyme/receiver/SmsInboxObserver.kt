package com.jinweijie.notifyme.receiver

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import android.util.Log
import androidx.core.content.ContextCompat
import com.jinweijie.notifyme.data.settings.SettingsStore
import com.jinweijie.notifyme.domain.model.CaptureSource
import com.jinweijie.notifyme.domain.model.CapturedEvent
import com.jinweijie.notifyme.domain.model.EventType
import com.jinweijie.notifyme.util.SimInfoResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Safety-net observer on content://sms and content://mms.
 * Catches SMS whose SMS_RECEIVED broadcast was suppressed by OEM OTP protection,
 * Direct Boot lock, or carrier SMS->MMS conversion. EventDeduplicator ensures
 * messages already captured by SmsReceiver are never forwarded twice.
 */
class SmsInboxObserver(
    private val context: Context,
    private val settingsStore: SettingsStore,
    private val pipeline: EventIngestionPipeline,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val handler = Handler(Looper.getMainLooper())

    private var smsObserver: ContentObserver? = null
    private var mmsObserver: ContentObserver? = null
    private var debounceJob: Job? = null
    @Volatile
    private var registered = false

    fun register() {
        if (registered) return
        if (!hasReadSmsPermission()) return
        initializeCursorsIfNeeded()

        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                scheduleSweep(delayMs = 1_200L)
            }
        }
        val mmsObs = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                scheduleSweep(delayMs = 1_800L)
            }
        }

        runCatching {
            context.contentResolver.registerContentObserver(
                Uri.parse("content://sms"),
                true,
                observer,
            )
            context.contentResolver.registerContentObserver(
                Uri.parse("content://mms"),
                true,
                mmsObs,
            )
            smsObserver = observer
            mmsObserver = mmsObs
            registered = true
        }.onFailure {
            Log.w(TAG, "Unable to register SMS/MMS observer: ${it.javaClass.simpleName}")
        }
    }

    fun unregister() {
        if (!registered) return
        debounceJob?.cancel()
        smsObserver?.let { runCatching { context.contentResolver.unregisterContentObserver(it) } }
        mmsObserver?.let { runCatching { context.contentResolver.unregisterContentObserver(it) } }
        smsObserver = null
        mmsObserver = null
        registered = false
    }

    fun triggerImmediateSweep() {
        if (!hasReadSmsPermission()) return
        initializeCursorsIfNeeded()
        scheduleSweep(delayMs = 300L)
    }

    private fun scheduleSweep(delayMs: Long) {
        debounceJob?.cancel()
        debounceJob = scope.launch {
            delay(delayMs)
            sweepNow()
        }
    }

    suspend fun sweepNow() {
        val settings = settingsStore.current()
        if (!settings.masterEnabled || !settings.inboxFallbackEnabled) return
        if (!hasReadSmsPermission()) return
        initializeCursorsIfNeeded()

        sweepSmsInbox()
        if (settings.captureMmsTextEnabled) {
            sweepMmsInbox()
        }
    }

    private suspend fun sweepSmsInbox() {
        val nowMs = System.currentTimeMillis()
        val storedDateMs = prefs.getLong(KEY_LAST_SMS_DATE_MS, nowMs)
        // Bound catch-up window to last 10 minutes so old history is never replayed
        val minDateMs = maxOf(storedDateMs - OVERLAP_MS, nowMs - MAX_CATCHUP_MS)
        var newestDateMs = storedDateMs

        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
            Telephony.Sms.SUBSCRIPTION_ID,
        )

        val events = mutableListOf<CapturedEvent>()
        runCatching {
            context.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                projection,
                "${Telephony.Sms.DATE} > ?",
                arrayOf(minDateMs.toString()),
                "${Telephony.Sms.DATE} ASC",
            )?.use { cursor ->
                val addressIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
                val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)
                val subIdx = cursor.getColumnIndex(Telephony.Sms.SUBSCRIPTION_ID)

                while (cursor.moveToNext()) {
                    val sender = if (addressIdx >= 0) cursor.getString(addressIdx).orEmpty().trim() else ""
                    val body = if (bodyIdx >= 0) cursor.getString(bodyIdx).orEmpty() else ""
                    val dateMs = if (dateIdx >= 0) cursor.getLong(dateIdx) else nowMs
                    val subId = if (subIdx >= 0) cursor.getInt(subIdx) else -1
                    if (dateMs > newestDateMs) newestDateMs = dateMs
                    if (body.isBlank()) continue

                    val simInfo = SimInfoResolver.resolveFromSubId(context, subId)
                    events += CapturedEvent(
                        type = EventType.SMS,
                        source = CaptureSource.INBOX_FALLBACK,
                        sender = sender.ifEmpty { "Unknown" },
                        message = body,
                        simSlot = simInfo.slot,
                        simDisplayName = simInfo.displayName,
                        timestampMs = dateMs,
                    )
                }
            }
        }

        prefs.edit().putLong(KEY_LAST_SMS_DATE_MS, maxOf(newestDateMs, storedDateMs)).apply()
        for (event in events) {
            pipeline.ingest(event)
        }
    }

    private suspend fun sweepMmsInbox() {
        val nowSec = System.currentTimeMillis() / 1000L
        val storedDateSec = prefs.getLong(KEY_LAST_MMS_DATE_SEC, nowSec)
        val minDateSec = maxOf(storedDateSec - 30L, nowSec - (MAX_CATCHUP_MS / 1000L))
        var newestDateSec = storedDateSec

        val events = mutableListOf<CapturedEvent>()
        runCatching {
            context.contentResolver.query(
                Uri.parse("content://mms/inbox"),
                arrayOf("_id", "date", "sub_id"),
                "date > ?",
                arrayOf(minDateSec.toString()),
                "date ASC",
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex("_id")
                val dateIdx = cursor.getColumnIndex("date")
                val subIdx = cursor.getColumnIndex("sub_id")

                while (cursor.moveToNext()) {
                    val mmsId = if (idIdx >= 0) cursor.getLong(idIdx) else continue
                    val dateSec = if (dateIdx >= 0) cursor.getLong(dateIdx) else nowSec
                    val subId = if (subIdx >= 0) cursor.getInt(subIdx) else -1
                    if (dateSec > newestDateSec) newestDateSec = dateSec

                    val text = readMmsPlainText(mmsId)
                    if (text.isBlank()) continue
                    val sender = readMmsSender(mmsId).ifEmpty { "Unknown" }
                    val simInfo = SimInfoResolver.resolveFromSubId(context, subId)

                    events += CapturedEvent(
                        type = EventType.MMS,
                        source = CaptureSource.INBOX_FALLBACK,
                        sender = sender,
                        message = text,
                        simSlot = simInfo.slot,
                        simDisplayName = simInfo.displayName,
                        timestampMs = dateSec * 1000L,
                    )
                }
            }
        }

        prefs.edit().putLong(KEY_LAST_MMS_DATE_SEC, maxOf(newestDateSec, storedDateSec)).apply()
        for (event in events) {
            pipeline.ingest(event)
        }
    }

    private fun readMmsPlainText(mmsId: Long): String {
        val sb = StringBuilder()
        runCatching {
            context.contentResolver.query(
                Uri.parse("content://mms/part"),
                arrayOf("_id", "ct", "text", "_data"),
                "mid = ?",
                arrayOf(mmsId.toString()),
                null,
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex("_id")
                val ctIdx = cursor.getColumnIndex("ct")
                val textIdx = cursor.getColumnIndex("text")
                val dataIdx = cursor.getColumnIndex("_data")
                while (cursor.moveToNext()) {
                    val ct = if (ctIdx >= 0) cursor.getString(ctIdx) else null
                    if (ct != "text/plain") continue
                    val dataPath = if (dataIdx >= 0) cursor.getString(dataIdx) else null
                    val partText = if (!dataPath.isNullOrBlank() && idIdx >= 0) {
                        val partId = cursor.getLong(idIdx)
                        runCatching {
                            context.contentResolver.openInputStream(Uri.parse("content://mms/part/$partId"))
                                ?.bufferedReader()
                                ?.use { it.readText() }
                        }.getOrNull()
                    } else if (textIdx >= 0) {
                        cursor.getString(textIdx)
                    } else {
                        null
                    }
                    if (!partText.isNullOrBlank()) {
                        if (sb.isNotEmpty()) sb.append('\n')
                        sb.append(partText)
                    }
                }
            }
        }
        return sb.toString()
    }

    private fun readMmsSender(mmsId: Long): String {
        return runCatching {
            context.contentResolver.query(
                Uri.parse("content://mms/$mmsId/addr"),
                arrayOf("address", "type"),
                "type = 137", // PduHeaders.FROM
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)?.trim().orEmpty()
                } else {
                    ""
                }
            }.orEmpty()
        }.getOrDefault("")
    }

    private fun initializeCursorsIfNeeded() {
        val nowMs = System.currentTimeMillis()
        if (!prefs.contains(KEY_LAST_SMS_DATE_MS)) {
            prefs.edit()
                .putLong(KEY_LAST_SMS_DATE_MS, nowMs)
                .putLong(KEY_LAST_MMS_DATE_SEC, nowMs / 1000L)
                .apply()
        }
    }

    private fun hasReadSmsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    companion object {
        private const val TAG = "SmsInboxObserver"
        private const val PREFS_NAME = "notifyme_inbox_cursor"
        private const val KEY_LAST_SMS_DATE_MS = "last_sms_date_ms"
        private const val KEY_LAST_MMS_DATE_SEC = "last_mms_date_sec"
        private const val OVERLAP_MS = 30_000L
        private const val MAX_CATCHUP_MS = 10 * 60_000L
    }
}
