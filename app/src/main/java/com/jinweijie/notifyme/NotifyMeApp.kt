package com.jinweijie.notifyme

import android.app.Application
import com.jinweijie.notifyme.data.db.NotifyMeDatabase
import com.jinweijie.notifyme.data.delivery.DeliveryDispatcher
import com.jinweijie.notifyme.data.settings.LegacyMigrator
import com.jinweijie.notifyme.data.settings.SettingsStore
import com.jinweijie.notifyme.receiver.CallStateTracker
import com.jinweijie.notifyme.receiver.EventDeduplicator
import com.jinweijie.notifyme.receiver.EventIngestionPipeline
import com.jinweijie.notifyme.receiver.SharedPrefsCallStateStore
import com.jinweijie.notifyme.receiver.SmsInboxObserver
import com.jinweijie.notifyme.service.MonitorForegroundService
import com.jinweijie.notifyme.worker.DeliveryScheduler

class NotifyMeApp : Application() {

    lateinit var settingsStore: SettingsStore
        private set
    lateinit var database: NotifyMeDatabase
        private set
    lateinit var deliveryDispatcher: DeliveryDispatcher
        private set
    lateinit var deliveryScheduler: DeliveryScheduler
        private set
    lateinit var eventDeduplicator: EventDeduplicator
        private set
    lateinit var callStateTracker: CallStateTracker
        private set
    lateinit var ingestionPipeline: EventIngestionPipeline
        private set
    lateinit var smsInboxObserver: SmsInboxObserver
        private set

    override fun onCreate() {
        super.onCreate()
        settingsStore = SettingsStore(this)
        LegacyMigrator.migrateIfNeeded(this, settingsStore)

        database = NotifyMeDatabase.build(this)
        deliveryDispatcher = DeliveryDispatcher()
        deliveryScheduler = DeliveryScheduler(this, database.historyDao())
        eventDeduplicator = EventDeduplicator()
        callStateTracker = CallStateTracker(SharedPrefsCallStateStore(this))
        ingestionPipeline = EventIngestionPipeline(
            context = this,
            settingsStore = settingsStore,
            historyDao = database.historyDao(),
            scheduler = deliveryScheduler,
            deduplicator = eventDeduplicator,
        )
        smsInboxObserver = SmsInboxObserver(
            context = this,
            settingsStore = settingsStore,
            pipeline = ingestionPipeline,
        )

        syncKeepAliveService()
    }

    fun syncKeepAliveService() {
        val current = settingsStore.current()
        if (current.masterEnabled && current.keepAliveEnabled) {
            runCatching { MonitorForegroundService.start(this) }
        } else {
            runCatching { MonitorForegroundService.stop(this) }
        }
    }
}
