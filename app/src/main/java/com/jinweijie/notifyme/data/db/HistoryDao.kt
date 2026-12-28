package com.jinweijie.notifyme.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: CapturedEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttempts(attempts: List<DeliveryAttemptEntity>)

    @Update
    suspend fun updateAttempt(attempt: DeliveryAttemptEntity)

    @Query("SELECT * FROM captured_events WHERE id = :eventId LIMIT 1")
    suspend fun getEventById(eventId: String): CapturedEventEntity?

    @Query("SELECT * FROM delivery_attempts WHERE id = :attemptId LIMIT 1")
    suspend fun getAttemptById(attemptId: String): DeliveryAttemptEntity?

    @Query("SELECT COUNT(*) FROM captured_events WHERE fingerprint = :fingerprint AND timestampMs >= :sinceMs")
    suspend fun countByFingerprintSince(fingerprint: String, sinceMs: Long): Int

    @Transaction
    @Query("SELECT * FROM captured_events ORDER BY timestampMs DESC LIMIT :limit")
    fun observeRecentEvents(limit: Int = 200): Flow<List<EventWithAttempts>>

    @Query("SELECT * FROM delivery_attempts WHERE status IN ('PENDING', 'RETRYING', 'SENDING')")
    suspend fun getIncompleteAttempts(): List<DeliveryAttemptEntity>

    @Query("SELECT * FROM delivery_attempts WHERE status = 'FAILED'")
    suspend fun getFailedAttempts(): List<DeliveryAttemptEntity>

    @Query(
        """
        SELECT
            (SELECT COUNT(*) FROM delivery_attempts WHERE status = 'SUCCESS' AND updatedAtMs >= :startOfDayMs) AS todaySuccess,
            (SELECT COUNT(*) FROM delivery_attempts WHERE status IN ('PENDING', 'RETRYING', 'SENDING')) AS pendingCount,
            (SELECT COUNT(*) FROM delivery_attempts WHERE status = 'FAILED') AS failedCount
        """
    )
    fun observeStats(startOfDayMs: Long): Flow<DeliveryStats>

    @Query("DELETE FROM captured_events WHERE timestampMs < :cutoffMs")
    suspend fun deleteEventsOlderThan(cutoffMs: Long): Int

    @Query("DELETE FROM captured_events")
    suspend fun clearAll()
}
