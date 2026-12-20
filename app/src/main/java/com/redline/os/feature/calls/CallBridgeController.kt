package com.redline.os.feature.calls

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.app.Person
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.service.notification.StatusBarNotification
import android.telecom.TelecomManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.redline.os.core.audio.TtsEngine
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class IncomingCallState(
    val key: String,
    val callerName: String,
    val sourceApp: String,
    val isOngoing: Boolean = false,
    val isSimulated: Boolean = false,
    val answerIntent: PendingIntent? = null,
    val declineIntent: PendingIntent? = null
)

/**
 * Unified Call Bridge for SIM/PSTN & VoIP (WhatsApp / Telegram / Dialer) calls:
 * - Parses CATEGORY_CALL / CallStyle notifications from RedLineNotificationListener
 *   to extract Caller Name + real Pick Up / Decline PendingIntent actions.
 * - Falls back to TelecomManager.acceptRingingCall() / endCall() when ANSWER_PHONE_CALLS is granted.
 * - Includes a simulated Test Call trigger for instant UI/SFX verification.
 */
@Singleton
class CallBridgeController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ttsEngine: TtsEngine
) {
    private val _incomingCall = MutableStateFlow<IncomingCallState?>(null)
    val incomingCall: StateFlow<IncomingCallState?> = _incomingCall.asStateFlow()

    fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val notif = sbn.notification ?: return
        val extras = notif.extras ?: return

        val template = extras.getString(Notification.EXTRA_TEMPLATE).orEmpty()
        val isCall = notif.category == Notification.CATEGORY_CALL ||
            template.contains("CallStyle", ignoreCase = true)
        if (!isCall) return

        val actions = notif.actions.orEmpty()
        var answerIntent: PendingIntent? = null
        var declineIntent: PendingIntent? = null

        for (action in actions) {
            val label = action.title?.toString()?.lowercase().orEmpty()
            when {
                answerIntent == null && (
                    label.contains("answer") ||
                        label.contains("accept") ||
                        label.contains("pick")
                    ) -> answerIntent = action.actionIntent

                declineIntent == null && (
                    label.contains("decline") ||
                        label.contains("reject") ||
                        label.contains("hang") ||
                        label.contains("end") ||
                        label.contains("dismiss")
                    ) -> declineIntent = action.actionIntent
            }
        }

        // Ignore pure missed-call summaries that have neither answer nor decline actions
        val hasCallAction = answerIntent != null || declineIntent != null
        val isOngoing = (answerIntent == null && declineIntent != null) ||
            ((notif.flags and Notification.FLAG_ONGOING_EVENT) != 0 && answerIntent == null)
        if (!hasCallAction && !isOngoing) return

        val personName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            @Suppress("DEPRECATION")
            (extras.getParcelable(Notification.EXTRA_CALL_PERSON) as? Person)?.name?.toString()
        } else null

        val callerName = personName?.takeIf { it.isNotBlank() }
            ?: extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.takeIf { it.isNotBlank() }
            ?: "Incoming Call"

        val sourceApp = resolveAppLabel(sbn.packageName)
        val previous = _incomingCall.value
        val isNewRinging = !isOngoing && previous?.key != sbn.key

        _incomingCall.value = IncomingCallState(
            key = sbn.key,
            callerName = callerName,
            sourceApp = sourceApp,
            isOngoing = isOngoing,
            isSimulated = false,
            answerIntent = answerIntent,
            declineIntent = declineIntent
        )

        if (isNewRinging) {
            ttsEngine.playIncomingCallChime()
        }
    }

    fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn ?: return
        val current = _incomingCall.value ?: return
        if (!current.isSimulated && current.key == sbn.key) {
            _incomingCall.value = null
        }
    }

    fun answerCall() {
        val current = _incomingCall.value ?: return
        if (current.isSimulated) {
            _incomingCall.value = current.copy(isOngoing = true)
            ttsEngine.playPinDropChime()
            return
        }

        val intentSent = runCatching {
            current.answerIntent?.send()
            current.answerIntent != null
        }.getOrDefault(false)

        if (!intentSent) {
            tryAcceptViaTelecom()
        }
        _incomingCall.value = current.copy(isOngoing = true)
    }

    fun declineOrEndCall() {
        val current = _incomingCall.value ?: return
        if (current.isSimulated) {
            _incomingCall.value = null
            ttsEngine.playPinClearChime()
            return
        }

        val intentSent = runCatching {
            current.declineIntent?.send()
            current.declineIntent != null
        }.getOrDefault(false)

        if (!intentSent) {
            tryEndViaTelecom()
        }
        _incomingCall.value = null
    }

    fun triggerTestCall() {
        _incomingCall.value = IncomingCallState(
            key = "simulated_${System.currentTimeMillis()}",
            callerName = "Rohan",
            sourceApp = "Call",
            isOngoing = false,
            isSimulated = true
        )
        ttsEngine.playIncomingCallChime()
    }

    @Suppress("DEPRECATION")
    private fun tryAcceptViaTelecom() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ANSWER_PHONE_CALLS) != PackageManager.PERMISSION_GRANTED) {
            return
        }
        try {
            val tm = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            tm?.acceptRingingCall()
        } catch (se: SecurityException) {
            Log.w(TAG, "acceptRingingCall denied: ${se.message}")
        } catch (t: Throwable) {
            Log.w(TAG, "acceptRingingCall failed: ${t.message}")
        }
    }

    @Suppress("DEPRECATION")
    private fun tryEndViaTelecom() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ANSWER_PHONE_CALLS) != PackageManager.PERMISSION_GRANTED) {
            return
        }
        try {
            val tm = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            tm?.endCall()
        } catch (se: SecurityException) {
            Log.w(TAG, "endCall denied: ${se.message}")
        } catch (t: Throwable) {
            Log.w(TAG, "endCall failed: ${t.message}")
        }
    }

    private fun resolveAppLabel(pkg: String): String = when {
        pkg.contains("whatsapp") -> "WhatsApp"
        pkg.contains("telegram") -> "Telegram"
        pkg.contains("dialer") || pkg.contains("telecom") || pkg.contains("phone") -> "Phone"
        else -> runCatching {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(info).toString()
        }.getOrDefault("Call")
    }

    companion object {
        private const val TAG = "RedLineCalls"
    }
}
