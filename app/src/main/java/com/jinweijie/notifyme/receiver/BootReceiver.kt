package com.jinweijie.notifyme.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.UserManager
import android.util.Log
import com.jinweijie.notifyme.NotifyMeApp
import com.jinweijie.notifyme.service.MonitorForegroundService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val userManager = context.getSystemService(Context.USER_SERVICE) as? UserManager
        if (userManager != null && !userManager.isUserUnlocked) {
            Log.i(TAG, "User storage still locked; skipping boot init until unlocked")
            return
        }

        val app = context.applicationContext as? NotifyMeApp ?: return
        val settings = app.settingsStore.current()

        if (settings.masterEnabled && settings.keepAliveEnabled) {
            runCatching {
                MonitorForegroundService.start(context)
            }.onFailure {
                Log.w(TAG, "Could not start keep-alive service on boot: ${it.javaClass.simpleName}")
            }
        }

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                app.deliveryScheduler.schedulePendingDeliveries()
                if (settings.inboxFallbackEnabled) {
                    app.smsInboxObserver.sweepNow()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Boot catch-up error: ${e.javaClass.simpleName}")
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "BootReceiver"
    }
}
