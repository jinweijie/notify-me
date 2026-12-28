package com.jinweijie.notifyme.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat

data class SimInfo(
    val slot: Int? = null, // 1-based (1, 2, ...)
    val displayName: String? = null,
    val isDualSim: Boolean = false,
)

object SimInfoResolver {
    fun extractSubscriptionId(intent: Intent?): Int {
        if (intent == null) return SubscriptionManager.INVALID_SUBSCRIPTION_ID
        val keys = listOf(
            SubscriptionManager.EXTRA_SUBSCRIPTION_INDEX,
            "subscription",
            "sub_id",
            "simId",
        )
        for (key in keys) {
            val value = intent.getIntExtra(key, Int.MIN_VALUE)
            if (value != Int.MIN_VALUE && value >= 0) {
                return value
            }
        }
        return SubscriptionManager.INVALID_SUBSCRIPTION_ID
    }

    fun extractDirectSlotHint(intent: Intent?): Int? {
        if (intent == null) return null
        val keys = listOf("android.telephony.extra.SLOT_INDEX", "slot", "phone", "simSlot")
        for (key in keys) {
            val value = intent.getIntExtra(key, Int.MIN_VALUE)
            if (value in 0..3) {
                return value + 1
            }
        }
        return null
    }

    @SuppressLint("MissingPermission")
    fun resolve(context: Context, subId: Int, fallbackSlotHint: Int? = null): SimInfo {
        val hasPhoneState = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE,
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPhoneState) {
            return SimInfo(slot = fallbackSlotHint, displayName = null, isDualSim = false)
        }

        return runCatching {
            val sm = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
                ?: return SimInfo(slot = fallbackSlotHint)
            val activeList = sm.activeSubscriptionInfoList.orEmpty()
            val isDual = activeList.size > 1
            val info = if (subId >= 0) {
                sm.getActiveSubscriptionInfo(subId)
                    ?: activeList.firstOrNull { it.subscriptionId == subId }
            } else {
                null
            }
            val slot = when {
                info != null && info.simSlotIndex >= 0 -> info.simSlotIndex + 1
                fallbackSlotHint != null -> fallbackSlotHint
                activeList.size == 1 && activeList[0].simSlotIndex >= 0 -> activeList[0].simSlotIndex + 1
                else -> null
            }
            val displayName = info?.displayName?.toString()?.takeIf { it.isNotBlank() }
                ?: info?.carrierName?.toString()?.takeIf { it.isNotBlank() }
            SimInfo(
                slot = if (isDual || slot != null) slot else null,
                displayName = displayName,
                isDualSim = isDual,
            )
        }.getOrElse {
            SimInfo(slot = fallbackSlotHint)
        }
    }

    @SuppressLint("MissingPermission")
    fun resolveFromSubId(context: Context, subId: Int): SimInfo =
        resolve(context, subId, fallbackSlotHint = null)

    fun activeSimSummary(context: Context): List<SimInfo> {
        val hasPhoneState = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPhoneState) return emptyList()
        return runCatching {
            val sm = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
                ?: return emptyList()
            val activeList = sm.activeSubscriptionInfoList.orEmpty()
            val isDual = activeList.size > 1
            activeList.map { info ->
                SimInfo(
                    slot = if (info.simSlotIndex >= 0) info.simSlotIndex + 1 else null,
                    displayName = info.displayName?.toString()?.takeIf { it.isNotBlank() }
                        ?: info.carrierName?.toString()?.takeIf { it.isNotBlank() },
                    isDualSim = isDual,
                )
            }.sortedBy { it.slot ?: Int.MAX_VALUE }
        }.getOrDefault(emptyList())
    }
}
