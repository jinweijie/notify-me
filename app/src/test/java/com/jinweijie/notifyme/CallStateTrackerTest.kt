package com.jinweijie.notifyme

import com.jinweijie.notifyme.domain.model.CallForwardMode
import com.jinweijie.notifyme.domain.model.EventType
import com.jinweijie.notifyme.receiver.CallStateTracker
import com.jinweijie.notifyme.receiver.InMemoryCallStateStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CallStateTrackerTest {

    @Test
    fun handlesAndroid9DoubleRingingAndDetectsMissedCall() {
        val tracker = CallStateTracker(InMemoryCallStateStore(), dedupeWindowMs = 6_000L)

        // 1. First RINGING broadcast on Android 9+ lacks EXTRA_INCOMING_NUMBER
        val e1 = tracker.onPhoneStateChanged("RINGING", hasIncomingNumberExtra = false, incomingNumber = null, subId = 1, mode = CallForwardMode.BOTH, nowMs = 1_000L)
        assertNull(e1)

        // 2. Second RINGING broadcast carries the actual number -> emits INCOMING_CALL
        val e2 = tracker.onPhoneStateChanged("RINGING", hasIncomingNumberExtra = true, incomingNumber = "+15551234", subId = 1, mode = CallForwardMode.BOTH, nowMs = 1_050L)
        assertEquals(EventType.INCOMING_CALL, e2?.type)
        assertEquals("+15551234", e2?.number)

        // 3. Duplicate RINGING within 6s is ignored
        val e3 = tracker.onPhoneStateChanged("RINGING", hasIncomingNumberExtra = true, incomingNumber = "+15551234", subId = 1, mode = CallForwardMode.BOTH, nowMs = 2_000L)
        assertNull(e3)

        // 4. Caller hangs up (IDLE without OFFHOOK) -> emits MISSED_CALL
        val e4 = tracker.onPhoneStateChanged("IDLE", hasIncomingNumberExtra = false, incomingNumber = null, subId = -1, mode = CallForwardMode.BOTH, nowMs = 15_000L)
        assertEquals(EventType.MISSED_CALL, e4?.type)
        assertEquals("+15551234", e4?.number)
        assertEquals(1, e4?.subId)
    }

    @Test
    fun answeredCallDoesNotEmitMissedCall() {
        val tracker = CallStateTracker(InMemoryCallStateStore())

        val incoming = tracker.onPhoneStateChanged("RINGING", true, "+15559999", 2, CallForwardMode.BOTH, nowMs = 1_000L)
        assertEquals(EventType.INCOMING_CALL, incoming?.type)

        val offhook = tracker.onPhoneStateChanged("OFFHOOK", false, null, -1, CallForwardMode.BOTH, nowMs = 3_000L)
        assertNull(offhook)

        val idle = tracker.onPhoneStateChanged("IDLE", false, null, -1, CallForwardMode.BOTH, nowMs = 40_000L)
        assertNull(idle)
    }

    @Test
    fun missedOnlyModeSuppressesRingingAndEmitsMissed() {
        val tracker = CallStateTracker(InMemoryCallStateStore())

        assertNull(tracker.onPhoneStateChanged("RINGING", true, "", 1, CallForwardMode.MISSED_ONLY, nowMs = 1_000L))
        val missed = tracker.onPhoneStateChanged("IDLE", false, null, -1, CallForwardMode.MISSED_ONLY, nowMs = 9_000L)
        assertEquals(EventType.MISSED_CALL, missed?.type)
        assertEquals(CallStateTracker.UNKNOWN_CALLER, missed?.number)
    }
}
