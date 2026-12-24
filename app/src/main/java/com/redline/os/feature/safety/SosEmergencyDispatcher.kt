package com.redline.os.feature.safety

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.redline.os.core.database.IceCardEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SosDispatchResult(
    val sentDirectCount: Int,
    val openedComposer: Boolean,
    val contactsReached: List<String>,
    val summary: String,
)

/**
 * Handles Crash SOS emergency contact validation, pinpoint GPS message composition,
 * direct multipart SMS dispatch (when SEND_SMS is granted), and safe SMS composer fallback.
 */
object SosEmergencyDispatcher {

    private const val TAG = "RedLineSOS"
    private val SPLIT_REGEX = Regex("[,;\\n]+")
    private val CLEAN_PHONE_REGEX = Regex("[^0-9+]")

    /** Returns sanitized emergency phone numbers (excluding empty strings). */
    fun parseEmergencyContacts(raw: String): List<String> =
        raw.split(SPLIT_REGEX)
            .asSequence()
            .map { it.replace(CLEAN_PHONE_REGEX, "").trim() }
            .filter { it.length >= 3 }
            .distinct()
            .toList()

    /** True once the rider has configured a real emergency phone number (beyond default "112"). */
    fun isIceCardConfigured(card: IceCardEntity): Boolean {
        val contacts = parseEmergencyContacts(card.emergencyPhone)
        return contacts.any { it != "112" && it.length >= 7 }
    }

    /** Formats a rich emergency SMS containing pinpoint Google Maps link & medical ICE details. */
    fun buildSosMessage(
        card: IceCardEntity,
        bikePlate: String,
        impactG: Float,
        lat: Double,
        lng: Double,
        gpsLocked: Boolean,
        timestampMs: Long = System.currentTimeMillis(),
    ): String {
        val timeText = SimpleDateFormat("HH:mm, dd MMM", Locale.US).format(Date(timestampMs))
        val hasCoords = gpsLocked || (lat != 0.0 || lng != 0.0)
        val coordLine = if (hasCoords) {
            val latS = String.format(Locale.US, "%.6f", lat)
            val lngS = String.format(Locale.US, "%.6f", lng)
            "Location: $latS, $lngS\nMap: https://maps.google.com/?q=$latS,$lngS"
        } else {
            "Location: GPS lock unavailable (last known unavailable)"
        }
        val rider = card.riderName.ifBlank { "Rider" }
        val blood = card.bloodGroup.ifBlank { "Unknown" }
        val allergies = card.allergies.ifBlank { "None" }
        val plate = bikePlate.ifBlank { "--" }
        return buildString {
            append("REDLINE OS CRASH SOS!\n")
            append("Possible crash (${String.format(Locale.US, "%.1f", impactG)}G) at $timeText.\n")
            append("$coordLine\n")
            append("Rider: $rider | Blood: $blood\n")
            append("Allergies: $allergies | Bike: $plate")
        }
    }

    /**
     * Dispatches pinpoint SOS SMS to every configured emergency contact:
     * - If `SEND_SMS` permission is granted: sends multipart SMS silently via `SmsManager`.
     * - Otherwise (or if direct send fails): opens the pre-filled SMS composer as a safe fallback.
     */
    fun dispatchSos(
        context: Context,
        card: IceCardEntity,
        bikePlate: String,
        impactG: Float,
        lat: Double,
        lng: Double,
        gpsLocked: Boolean,
    ): SosDispatchResult {
        val contacts = parseEmergencyContacts(card.emergencyPhone)
        val recipients = contacts.filter { it != "112" && it.length >= 7 }.ifEmpty { contacts }
        if (recipients.isEmpty()) {
            return SosDispatchResult(
                sentDirectCount = 0,
                openedComposer = false,
                contactsReached = emptyList(),
                summary = "No emergency contact saved — call 112",
            )
        }

        val message = buildSosMessage(card, bikePlate, impactG, lat, lng, gpsLocked)
        val hasSmsPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS,
        ) == PackageManager.PERMISSION_GRANTED

        if (hasSmsPerm) {
            val sentTo = mutableListOf<String>()
            val smsManager: SmsManager? = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getSystemService(SmsManager::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    SmsManager.getDefault()
                }
            }.getOrNull()

            if (smsManager != null) {
                for (num in recipients) {
                    val ok = runCatching {
                        val parts = smsManager.divideMessage(message)
                        if (parts.size > 1) {
                            smsManager.sendMultipartTextMessage(num, null, parts, null, null)
                        } else {
                            smsManager.sendTextMessage(num, null, message, null, null)
                        }
                        true
                    }.onFailure {
                        Log.w(TAG, "Direct SMS failed for contact: ${it.message}")
                    }.getOrDefault(false)
                    if (ok) sentTo.add(num)
                }
            }

            if (sentTo.isNotEmpty()) {
                return SosDispatchResult(
                    sentDirectCount = sentTo.size,
                    openedComposer = false,
                    contactsReached = sentTo,
                    summary = "SOS SMS sent to ${sentTo.size} contact${if (sentTo.size > 1) "s" else ""}",
                )
            }
        }

        // Safe fallback: open pre-filled SMS composer targeting all recipients
        val opened = runCatching {
            val joined = recipients.joinToString(";")
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$joined")).apply {
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)

        return SosDispatchResult(
            sentDirectCount = 0,
            openedComposer = opened,
            contactsReached = recipients,
            summary = if (opened) "SMS opened — tap Send" else "Grant SEND_SMS in Settings",
        )
    }
}
