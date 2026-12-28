package com.jinweijie.notifyme.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.jinweijie.notifyme.data.db.DeliveryStatus
import com.jinweijie.notifyme.data.db.HistoryDao
import java.util.concurrent.TimeUnit

class DeliveryScheduler(
    private val context: Context,
    private val historyDao: HistoryDao,
) {
    private val workManager: WorkManager
        get() = WorkManager.getInstance(context.applicationContext)

    fun enqueueAttempt(attemptId: String) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<ForwardDeliveryWorker>()
            .setInputData(workDataOf(ForwardDeliveryWorker.KEY_ATTEMPT_ID to attemptId))
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .addTag(TAG_DELIVERY)
            .build()

        workManager.enqueueUniqueWork(
            "delivery_$attemptId",
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    suspend fun retryAttempt(attemptId: String, maxRetries: Int) {
        val attempt = historyDao.getAttemptById(attemptId) ?: return
        historyDao.updateAttempt(
            attempt.copy(
                status = DeliveryStatus.PENDING.name,
                attemptCount = 0,
                maxAttempts = maxRetries.coerceAtLeast(1),
                errorMessage = null,
                updatedAtMs = System.currentTimeMillis(),
            )
        )
        enqueueAttempt(attemptId)
    }

    suspend fun retryAllFailed(maxRetries: Int): Int {
        val failed = historyDao.getFailedAttempts()
        val now = System.currentTimeMillis()
        for (attempt in failed) {
            historyDao.updateAttempt(
                attempt.copy(
                    status = DeliveryStatus.PENDING.name,
                    attemptCount = 0,
                    maxAttempts = maxRetries.coerceAtLeast(1),
                    errorMessage = null,
                    updatedAtMs = now,
                )
            )
            enqueueAttempt(attempt.id)
        }
        return failed.size
    }

    suspend fun schedulePendingDeliveries() {
        val incomplete = historyDao.getIncompleteAttempts()
        for (attempt in incomplete) {
            enqueueAttempt(attempt.id)
        }
    }

    companion object {
        private const val TAG_DELIVERY = "notifyme_delivery"
    }
}
