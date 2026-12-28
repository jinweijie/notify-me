package com.jinweijie.notifyme.receiver

import com.jinweijie.notifyme.domain.model.EventType
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

class EventDeduplicator(
    private val windowMs: Long = DEFAULT_WINDOW_MS,
) {
    private val recentFingerprints = ConcurrentHashMap<String, Long>()

    fun computeFingerprint(type: EventType, sender: String, message: String): String {
        val normType = when (type) {
            EventType.SMS, EventType.MMS -> "TEXT"
            else -> type.name
        }
        val normSender = normalizeSender(sender)
        val normMessage = message.trim().replace("\r\n", "\n")
        val raw = "$normType|$normSender|$normMessage"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun isDuplicateInMemory(fingerprint: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        pruneOld(nowMs)
        val previous = recentFingerprints[fingerprint]
        if (previous != null && nowMs - previous <= windowMs) {
            return true
        }
        recentFingerprints[fingerprint] = nowMs
        return false
    }

    fun recordInMemory(fingerprint: String, nowMs: Long = System.currentTimeMillis()) {
        pruneOld(nowMs)
        recentFingerprints[fingerprint] = nowMs
    }

    fun clear() {
        recentFingerprints.clear()
    }

    private fun pruneOld(nowMs: Long) {
        if (recentFingerprints.size > 128) {
            val cutoff = nowMs - windowMs
            recentFingerprints.entries.removeIf { it.value < cutoff }
        }
    }

    companion object {
        const val DEFAULT_WINDOW_MS = 120_000L

        fun normalizeSender(sender: String): String {
            val trimmed = sender.trim()
            val digitsOnly = trimmed.filter { it.isDigit() }
            // For numeric phone numbers, strip spaces/hyphens and compare tail to unify +86 vs local format
            return if (digitsOnly.length >= 7 && trimmed.all { it.isDigit() || it in "+- ()" }) {
                digitsOnly.takeLast(11)
            } else {
                trimmed.lowercase()
            }
        }
    }
}
