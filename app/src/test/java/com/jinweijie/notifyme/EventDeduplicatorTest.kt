package com.jinweijie.notifyme

import com.jinweijie.notifyme.domain.model.EventType
import com.jinweijie.notifyme.receiver.EventDeduplicator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EventDeduplicatorTest {

    @Test
    fun deduplicatesBroadcastAndInboxFallbackAcrossPhoneFormatDifferences() {
        val dedup = EventDeduplicator(windowMs = 120_000L)
        val fp1 = dedup.computeFingerprint(EventType.SMS, "+86 138-0013-8000", "Code: 998877\r\n")
        val fp2 = dedup.computeFingerprint(EventType.SMS, "13800138000", "Code: 998877")
        assertEquals(fp1, fp2)

        assertFalse(dedup.isDuplicateInMemory(fp1, nowMs = 1_000L))
        assertTrue(dedup.isDuplicateInMemory(fp2, nowMs = 5_000L))
        // After window expires, same message is allowed again
        assertFalse(dedup.isDuplicateInMemory(fp2, nowMs = 200_000L))
    }

    @Test
    fun mmsAndSmsShareTextDedupeNamespace() {
        val dedup = EventDeduplicator()
        val fpSms = dedup.computeFingerprint(EventType.SMS, "Bank", "Long alert")
        val fpMms = dedup.computeFingerprint(EventType.MMS, "bank", "Long alert")
        assertEquals(fpSms, fpMms)
    }
}
