package com.redline.os.feature.calls

import android.Manifest
import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.app.Person
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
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
    val isSimCall: Boolean = false,
    val answerIntent: PendingIntent? = null,
    val declineIntent: PendingIntent? = null
)

/**
 * Unified Call Bridge for SIM/PSTN & VoIP (WhatsApp / Telegram / Dialer) calls:
 * - Reads Android 12+ Notification.CallStyle extras FIRST (EXTRA_ANSWER_INTENT,
 *   EXTRA_DECLINE_INTENT, EXTRA_HANG_UP_INTENT) where Google/Nothing Dialer & WhatsApp
 *   store their real call action PendingIntents, then scans notification.actions as fallback.
 * - Sends PendingIntents with Android 14+ BAL-allowed ActivityOptions so clicks aren't dropped.
 * - Always falls back to TelecomManager.acceptRingingCall() / endCall() for SIM calls.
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

        // 1) Primary source on Android 12+ (API 31+): Notification.CallStyle extras!
        var answerIntent: PendingIntent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            extractPendingIntent(extras, Notification.EXTRA_ANSWER_INTENT)
        } else null
        var declineIntent: PendingIntent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            extractPendingIntent(extras, Notification.EXTRA_DECLINE_INTENT)
                ?: extractPendingIntent(extras, Notification.EXTRA_HANG_UP_INTENT)
        } else null

        // 2) Secondary fallback: scan notification.actions labels (legacy / localized / VoIP)
        val actions = notif.actions.orEmpty()
        for (action in actions) {
            val label = action.title?.toString()?.lowercase().orEmpty()
            val intent = action.actionIntent ?: continue
            when {
                answerIntent == null && (
                    label.contains("answer") ||
                        label.contains("accept") ||
                        label.contains("pick") ||
                        label.contains("receive") ||
                        label.contains("join") ||
                        label.contains("talk")
                    ) -> answerIntent = intent

                declineIntent == null && (
                    label.contains("decline") ||
                        label.contains("reject") ||
                        label.contains("hang") ||
                        label.contains("end") ||
                        label.contains("dismiss") ||
                        label.contains("cancel") ||
                        label.contains("cut") ||
                        label.contains("drop")
                    ) -> declineIntent = intent
            }
        }

        // 3) Last-resort positional fallback when dialer sends 2 unnamed/icon-only actions
        if (answerIntent == null && declineIntent == null && actions.size == 2) {
            declineIntent = actions[0].actionIntent
            answerIntent = actions[1].actionIntent
        }

        val callType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            extras.getInt(Notification.EXTRA_CALL_TYPE, -1)
        } else -1

        val isOngoing = when {
            callType == 2 -> true  // CallStyle.CALL_TYPE_ONGOING
            callType == 1 -> false // CallStyle.CALL_TYPE_INCOMING
            answerIntent == null && declineIntent != null -> true
            else -> ((notif.flags and Notification.FLAG_ONGOING_EVENT) != 0 && answerIntent == null)
        }

        val hasCallAction = answerIntent != null || declineIntent != null
        val isSimCall = isPhonePackage(sbn.packageName)
        if (!hasCallAction && !isOngoing && !isSimCall) return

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

        if (com.redline.os.BuildConfig.DEBUG) {
            Log.d(
                TAG,
                "Call posted pkg=${sbn.packageName} ongoing=$isOngoing " +
                    "hasAns=${answerIntent != null} hasDec=${declineIntent != null} sim=$isSimCall"
            )
        }

        _incomingCall.value = IncomingCallState(
            key = sbn.key,
            callerName = callerName,
            sourceApp = sourceApp,
            isOngoing = isOngoing,
            isSimulated = false,
            isSimCall = isSimCall,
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
            if (com.redline.os.BuildConfig.DEBUG) Log.d(TAG, "Call removed")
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

        // For SIM calls, try TelecomManager directly if PendingIntent fails or is missing
        val intentOk = sendPendingIntentSafely(current.answerIntent, "answer")
        val telecomOk = if (!intentOk || current.isSimCall) tryAcceptViaTelecom() else false
        if (com.redline.os.BuildConfig.DEBUG) Log.d(TAG, "answerCall intentOk=$intentOk telecomOk=$telecomOk")

        if (intentOk || telecomOk) {
            _incomingCall.value = current.copy(isOngoing = true)
        }
    }

    fun declineOrEndCall() {
        val current = _incomingCall.value ?: return
        if (current.isSimulated) {
            _incomingCall.value = null
            ttsEngine.playPinClearChime()
            return
        }

        val intentOk = sendPendingIntentSafely(current.declineIntent, "decline")
        val telecomOk = if (!intentOk || current.isSimCall) tryEndViaTelecom() else false
        if (com.redline.os.BuildConfig.DEBUG) Log.d(TAG, "declineOrEndCall intentOk=$intentOk telecomOk=$telecomOk")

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

    private fun sendPendingIntentSafely(pi: PendingIntent?, label: String): Boolean {
        if (pi == null) return false
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val opts = ActivityOptions.makeBasic().apply {
                    pendingIntentBackgroundActivityStartMode =
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                }
                pi.send(context, 0, null, null, null, null, opts.toBundle())
            } else {
                pi.send()
            }
            true
        } catch (t: Throwable) {
            Log.w(TAG, "$label PendingIntent send with BAL opts failed: ${t.message}, retrying plain send")
            runCatching { pi.send(); true }.getOrElse {
                Log.w(TAG, "$label plain PendingIntent send failed: ${it.message}")
                false
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun extractPendingIntent(extras: Bundle, key: String): PendingIntent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { extras.getParcelable(key, PendingIntent::class.java) }.getOrNull()
        } else {
            runCatching { extras.getParcelable(key) as? PendingIntent }.getOrNull()
        }

    @Suppress("DEPRECATION")
    private fun tryAcceptViaTelecom(): Boolean {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ANSWER_PHONE_CALLS) != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "ANSWER_PHONE_CALLS not granted")
            return false
        }
        return try {
            val tm = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            tm?.acceptRingingCall()
            tm != null
        } catch (se: SecurityException) {
            Log.w(TAG, "acceptRingingCall denied: ${se.message}")
            false
        } catch (t: Throwable) {
            Log.w(TAG, "acceptRingingCall failed: ${t.message}")
            false
        }
    }

    @Suppress("DEPRECATION")
    private fun tryEndViaTelecom(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ANSWER_PHONE_CALLS) != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "ANSWER_PHONE_CALLS not granted")
            return false
        }
        return try {
            val tm = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            tm?.endCall() ?: false
        } catch (se: SecurityException) {
            Log.w(TAG, "endCall denied: ${se.message}")
            false
        } catch (t: Throwable) {
            Log.w(TAG, "endCall failed: ${t.message}")
            false
        }
    }

    private fun isPhonePackage(pkg: String): Boolean {
        val low = pkg.lowercase()
        return low.contains("dialer") || low.contains("telecom") || low.contains("incallui") || low.contains("phone")
    }

    private fun resolveAppLabel(pkg: String): String = when {
        pkg.contains("whatsapp", ignoreCase = true) -> "WhatsApp"
        pkg.contains("telegram", ignoreCase = true) -> "Telegram"
        isPhonePackage(pkg) -> "Phone"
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
