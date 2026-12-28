package com.jinweijie.notifyme.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class DeliveryStatus {
    PENDING,
    SENDING,
    SUCCESS,
    RETRYING,
    FAILED,
}

@Entity(
    tableName = "captured_events",
    indices = [
        Index(value = ["fingerprint", "timestampMs"]),
        Index(value = ["timestampMs"]),
    ],
)
data class CapturedEventEntity(
    @PrimaryKey val id: String,
    val type: String, // EventType.name
    val source: String, // CaptureSource.name
    val sender: String,
    val contactName: String?,
    val message: String,
    val simSlot: Int?,
    val simDisplayName: String?,
    val timestampMs: Long,
    val fingerprint: String,
    val filteredReason: String? = null,
)

@Entity(
    tableName = "delivery_attempts",
    foreignKeys = [
        ForeignKey(
            entity = CapturedEventEntity::class,
            parentColumns = ["id"],
            childColumns = ["eventId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["eventId"]),
        Index(value = ["status"]),
        Index(value = ["updatedAtMs"]),
    ],
)
data class DeliveryAttemptEntity(
    @PrimaryKey val id: String,
    val eventId: String,
    val channelId: String,
    val channelName: String,
    val channelKind: String, // ChannelKind.name
    val status: String, // DeliveryStatus.name
    val attemptCount: Int = 0,
    val maxAttempts: Int = 5,
    val httpStatusCode: Int? = null,
    val latencyMs: Long? = null,
    val responseSnippet: String? = null,
    val errorMessage: String? = null,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

data class EventWithAttempts(
    @Embedded val event: CapturedEventEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "eventId",
    )
    val attempts: List<DeliveryAttemptEntity>,
)

data class DeliveryStats(
    val todaySuccess: Int = 0,
    val pendingCount: Int = 0,
    val failedCount: Int = 0,
)
