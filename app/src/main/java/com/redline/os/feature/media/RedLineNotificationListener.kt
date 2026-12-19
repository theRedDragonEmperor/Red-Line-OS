package com.redline.os.feature.media

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Required by Android to grant MediaSessionManager.getActiveSessions() access
 * so RedLine OS can auto-detect Mochy, Spotify, YT Music, Podcasts, etc.
 */
class RedLineNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) = Unit
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = Unit
}
