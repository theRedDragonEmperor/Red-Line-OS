package com.redline.os.feature.calls

import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import android.service.notification.StatusBarNotification
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

data class PhoneNotificationToast(
    val key: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val contentIntent: PendingIntent? = null,
    val postedAtMs: Long = System.currentTimeMillis()
)

/**
 * Surfaces incoming phone notifications (WhatsApp, Messages, Gmail, Instagram, etc.)
 * inside the empty black area of Taskbar Layer 2 for ~3.4 seconds with tap-to-open.
 * Filters out calls (handled by CallBridgeController), media sessions, ongoing system
 * services, group summaries, and RedLine OS's own notifications.
 */
@Singleton
class NotificationTickerController @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var dismissJob: Job? = null
    private val appLabelCache = ConcurrentHashMap<String, String>()

    private val _activeNotification = MutableStateFlow<PhoneNotificationToast?>(null)
    val activeNotification: StateFlow<PhoneNotificationToast?> = _activeNotification.asStateFlow()

    fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val pkg = sbn.packageName ?: return
        if (pkg == context.packageName) return

        val notif = sbn.notification ?: return
        val flags = notif.flags
        // Skip ongoing background services, group summaries, and foreground media/call alerts
        if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) return
        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val cat = notif.category
        if (cat == Notification.CATEGORY_CALL ||
            cat == Notification.CATEGORY_TRANSPORT ||
            cat == Notification.CATEGORY_SERVICE ||
            cat == Notification.CATEGORY_PROGRESS
        ) return

        val extras = notif.extras ?: return
        if (extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) return

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT))
            ?.toString()?.trim().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        val appLabel = resolveAppLabel(pkg)
        show(
            PhoneNotificationToast(
                key = sbn.key,
                appLabel = appLabel,
                title = title.ifBlank { appLabel },
                text = text,
                contentIntent = notif.contentIntent
            )
        )
    }

    fun triggerTestNotification() {
        show(
            PhoneNotificationToast(
                key = "test_notif_${System.currentTimeMillis()}",
                appLabel = "WhatsApp",
                title = "Rohan",
                text = "Reached Lavasa gate, waiting at chai tapri!"
            )
        )
    }

    fun openActive() {
        val cur = _activeNotification.value ?: return
        val pi = cur.contentIntent
        if (pi != null) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val opts = ActivityOptions.makeBasic().apply {
                        pendingIntentBackgroundActivityStartMode =
                            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    }
                    pi.send(context, 0, null, null, null, null, opts.toBundle())
                } else {
                    pi.send()
                }
            }
        }
        dismiss()
    }

    fun dismiss() {
        dismissJob?.cancel()
        _activeNotification.value = null
    }

    private fun show(toast: PhoneNotificationToast) {
        dismissJob?.cancel()
        _activeNotification.value = toast
        dismissJob = scope.launch {
            delay(DISPLAY_DURATION_MS)
            if (_activeNotification.value?.key == toast.key) {
                _activeNotification.value = null
            }
        }
    }

    private fun resolveAppLabel(pkg: String): String {
        appLabelCache[pkg]?.let { return it }
        val resolved = when {
            pkg.contains("whatsapp", true) -> "WhatsApp"
            pkg.contains("instagram", true) -> "Instagram"
            pkg.contains("telegram", true) -> "Telegram"
            pkg.contains("messaging", true) || pkg.contains("mms", true) -> "Messages"
            pkg.contains("gm", true) && pkg.contains("google", true) -> "Gmail"
            else -> runCatching {
                val pm = context.packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            }.getOrDefault("Notice")
        }
        if (appLabelCache.size < 128) appLabelCache[pkg] = resolved
        return resolved
    }

    companion object {
        private const val DISPLAY_DURATION_MS = 3_400L // ~3.4s (within requested 2.5–4s window)
    }
}
