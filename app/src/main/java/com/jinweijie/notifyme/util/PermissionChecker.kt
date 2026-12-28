package com.jinweijie.notifyme.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat

data class ReadinessSnapshot(
    val smsGranted: Boolean = false,
    val phoneAndCallLogGranted: Boolean = false,
    val notificationsGranted: Boolean = true,
    val contactsGranted: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false,
    val keepAliveServiceRunning: Boolean = false,
) {
    val coreReady: Boolean
        get() = smsGranted && phoneAndCallLogGranted
}

object PermissionChecker {
    fun snapshot(context: Context, keepAliveRunning: Boolean): ReadinessSnapshot {
        val sms = has(context, Manifest.permission.RECEIVE_SMS) &&
            has(context, Manifest.permission.READ_SMS)
        val phone = has(context, Manifest.permission.READ_PHONE_STATE) &&
            has(context, Manifest.permission.READ_CALL_LOG)
        val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            has(context, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }
        val contacts = has(context, Manifest.permission.READ_CONTACTS)
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batteryIgnored = pm?.isIgnoringBatteryOptimizations(context.packageName) == true

        return ReadinessSnapshot(
            smsGranted = sms,
            phoneAndCallLogGranted = phone,
            notificationsGranted = notif,
            contactsGranted = contacts,
            batteryOptimizationIgnored = batteryIgnored,
            keepAliveServiceRunning = keepAliveRunning,
        )
    }

    private fun has(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
