package com.example.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.SubahCatcherApp
import com.example.model.SupportedApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SubahNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onListenerConnected() {
        super.onListenerConnected()
        LiveCaptureBus.setListenerConnected(true)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        LiveCaptureBus.setListenerConnected(false)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return

        // Strictly filter to ONLY the three supported official package names
        if (SupportedApp.fromPackageName(sbn.packageName) == null) return

        val app = applicationContext as? SubahCatcherApp ?: return
        val parsedItems = NotificationParser.parse(sbn)
        if (parsedItems.isEmpty()) return

        serviceScope.launch {
            val isMonitoringEnabled = app.preferences.monitoringEnabled.first()
            if (!isMonitoringEnabled) return@launch
            app.repository.ingestNotificationItems(parsedItems, emitLiveEvents = true)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        LiveCaptureBus.setListenerConnected(false)
        serviceScope.cancel()
    }
}
