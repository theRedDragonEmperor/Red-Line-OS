package com.redline.os.feature.media

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.redline.os.feature.calls.CallBridgeController
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Grants MediaSessionManager.getActiveSessions() access for Mochy / Spotify / YT Music
 * AND forwards incoming Call notifications (SIM + WhatsApp / Telegram) to CallBridgeController.
 */
@AndroidEntryPoint
class RedLineNotificationListener : NotificationListenerService() {

    @Inject
    lateinit var callBridge: CallBridgeController

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (::callBridge.isInitialized) {
            callBridge.onNotificationPosted(sbn)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (::callBridge.isInitialized) {
            callBridge.onNotificationRemoved(sbn)
        }
    }
}
