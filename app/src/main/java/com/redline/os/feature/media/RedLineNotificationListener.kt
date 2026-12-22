package com.redline.os.feature.media

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.redline.os.feature.calls.CallBridgeController
import com.redline.os.feature.calls.NotificationTickerController
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Unified NotificationListenerService powering:
 * - MediaSessionManager.getActiveSessions() for Mochy / Spotify / YT Music
 * - Incoming Call detection (SIM + WhatsApp / Telegram) -> CallBridgeController
 * - Ephemeral 3.4s Taskbar notification ticker -> NotificationTickerController
 */
@AndroidEntryPoint
class RedLineNotificationListener : NotificationListenerService() {

    @Inject
    lateinit var callBridge: CallBridgeController

    @Inject
    lateinit var notifTicker: NotificationTickerController

    override fun onListenerConnected() {
        super.onListenerConnected()
        if (::callBridge.isInitialized) {
            runCatching {
                activeNotifications?.forEach { callBridge.onNotificationPosted(it) }
            }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (::callBridge.isInitialized) {
            callBridge.onNotificationPosted(sbn)
        }
        if (::notifTicker.isInitialized) {
            notifTicker.onNotificationPosted(sbn)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (::callBridge.isInitialized) {
            callBridge.onNotificationRemoved(sbn)
        }
    }
}
