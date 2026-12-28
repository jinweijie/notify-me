package com.jinweijie.notifyme.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.jinweijie.notifyme.NotifyMeApp
import com.jinweijie.notifyme.data.db.DeliveryStatus
import com.jinweijie.notifyme.domain.model.CaptureSource
import com.jinweijie.notifyme.domain.model.CapturedEvent
import com.jinweijie.notifyme.domain.model.EventType

class ForwardDeliveryWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val attemptId = inputData.getString(KEY_ATTEMPT_ID) ?: return Result.failure()
        val app = applicationContext as? NotifyMeApp ?: return Result.failure()
        val dao = app.database.historyDao()

        val attempt = dao.getAttemptById(attemptId) ?: return Result.success()
        if (attempt.status == DeliveryStatus.SUCCESS.name) {
            return Result.success()
        }

        val eventEntity = dao.getEventById(attempt.eventId) ?: return Result.failure()
        val settings = app.settingsStore.current()
        val channel = settings.channels.firstOrNull { it.id == attempt.channelId }
            ?: run {
                dao.updateAttempt(
                    attempt.copy(
                        status = DeliveryStatus.FAILED.name,
                        errorMessage = "Channel no longer exists",
                        updatedAtMs = System.currentTimeMillis(),
                    )
                )
                return Result.failure()
            }

        val nextAttemptNumber = attempt.attemptCount + 1
        val nowStart = System.currentTimeMillis()
        dao.updateAttempt(
            attempt.copy(
                status = DeliveryStatus.SENDING.name,
                attemptCount = nextAttemptNumber,
                updatedAtMs = nowStart,
            )
        )

        val event = CapturedEvent(
            id = eventEntity.id,
            type = runCatching { EventType.valueOf(eventEntity.type) }.getOrDefault(EventType.SMS),
            source = runCatching { CaptureSource.valueOf(eventEntity.source) }.getOrDefault(CaptureSource.BROADCAST),
            sender = eventEntity.sender,
            contactName = eventEntity.contactName,
            message = eventEntity.message,
            simSlot = eventEntity.simSlot,
            simDisplayName = eventEntity.simDisplayName,
            timestampMs = eventEntity.timestampMs,
        )

        val deliveryResult = app.deliveryDispatcher.dispatch(channel, event, settings.templates)
        val nowDone = System.currentTimeMillis()

        if (deliveryResult.success) {
            dao.updateAttempt(
                attempt.copy(
                    status = DeliveryStatus.SUCCESS.name,
                    attemptCount = nextAttemptNumber,
                    httpStatusCode = deliveryResult.httpStatusCode,
                    latencyMs = deliveryResult.latencyMs,
                    responseSnippet = deliveryResult.responseSnippet,
                    errorMessage = null,
                    updatedAtMs = nowDone,
                )
            )
            return Result.success()
        }

        val maxAttempts = attempt.maxAttempts.coerceAtLeast(1)
        val canRetry = deliveryResult.retryable && nextAttemptNumber < maxAttempts
        if (canRetry) {
            dao.updateAttempt(
                attempt.copy(
                    status = DeliveryStatus.RETRYING.name,
                    attemptCount = nextAttemptNumber,
                    httpStatusCode = deliveryResult.httpStatusCode,
                    latencyMs = deliveryResult.latencyMs,
                    responseSnippet = deliveryResult.responseSnippet,
                    errorMessage = deliveryResult.errorMessage,
                    updatedAtMs = nowDone,
                )
            )
            return Result.retry()
        }

        dao.updateAttempt(
            attempt.copy(
                status = DeliveryStatus.FAILED.name,
                attemptCount = nextAttemptNumber,
                httpStatusCode = deliveryResult.httpStatusCode,
                latencyMs = deliveryResult.latencyMs,
                responseSnippet = deliveryResult.responseSnippet,
                errorMessage = deliveryResult.errorMessage,
                updatedAtMs = nowDone,
            )
        )
        return Result.failure()
    }

    companion object {
        const val KEY_ATTEMPT_ID = "attempt_id"
    }
}
