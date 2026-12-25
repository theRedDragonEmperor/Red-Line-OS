package com.redline.os.core.util

import java.util.Locale

sealed interface VoiceAction {
    data object NextTrack : VoiceAction
    data object PrevTrack : VoiceAction
    data object PlayMedia : VoiceAction
    data object PauseMedia : VoiceAction
    data object FindFuel : VoiceAction
    data object MuteNav : VoiceAction
    data object UnmuteNav : VoiceAction
    data object MarkHazard : VoiceAction
    data object EnableDaylight : VoiceAction
    data object EnableDarkMode : VoiceAction
    data object ShareBeacon : VoiceAction
    data object ReadEta : VoiceAction
    data object EndRide : VoiceAction
    data object OpenOled : VoiceAction
    data class NavigateTo(val query: String) : VoiceAction
    data class Unknown(val raw: String) : VoiceAction
}

/**
 * Lightweight zero-API-key hands-free voice command parser for helmet BT mics.
 * Supports concise English & common Indian rider phrases ("petrol pump", "gaana badlo", etc.).
 */
object VoiceCommandParser {

    private val NAV_PREFIXES = listOf(
        "navigate to ",
        "go to ",
        "route to ",
        "directions to ",
        "take me to ",
        "ride to ",
    )

    fun parse(rawText: String): VoiceAction {
        val cleaned = rawText.trim().lowercase(Locale.US).replace(Regex("""\s+"""), " ")
        if (cleaned.isEmpty()) return VoiceAction.Unknown(rawText)

        for (prefix in NAV_PREFIXES) {
            if (cleaned.startsWith(prefix)) {
                val dest = rawText.trim().drop(prefix.length).trim()
                if (dest.isNotBlank()) return VoiceAction.NavigateTo(dest)
            }
        }

        return when {
            "unmute" in cleaned || "voice on" in cleaned -> VoiceAction.UnmuteNav
            "mute" in cleaned || "quiet" in cleaned || "chup" in cleaned -> VoiceAction.MuteNav
            "next" in cleaned || "skip" in cleaned || "agla" in cleaned || "badlo" in cleaned -> VoiceAction.NextTrack
            "previous" in cleaned || "prev" in cleaned || "back track" in cleaned || "pichla" in cleaned -> VoiceAction.PrevTrack
            "pause" in cleaned || "stop music" in cleaned || "rok" in cleaned -> VoiceAction.PauseMedia
            "play" in cleaned || "resume" in cleaned || "chalu" in cleaned -> VoiceAction.PlayMedia
            "fuel" in cleaned || "petrol" in cleaned || "gas" in cleaned || "pump" in cleaned -> VoiceAction.FindFuel
            "hazard" in cleaned || "pothole" in cleaned || "danger" in cleaned || "mark" in cleaned -> VoiceAction.MarkHazard
            "daylight" in cleaned || "light mode" in cleaned || "sun mode" in cleaned -> VoiceAction.EnableDaylight
            "dark mode" in cleaned || "night mode" in cleaned -> VoiceAction.EnableDarkMode
            "beacon" in cleaned || "share location" in cleaned || "send location" in cleaned || "live location" in cleaned -> VoiceAction.ShareBeacon
            "eta" in cleaned || "how far" in cleaned || "kitna time" in cleaned || "kitni door" in cleaned -> VoiceAction.ReadEta
            "end ride" in cleaned || "stop route" in cleaned || "cancel route" in cleaned -> VoiceAction.EndRide
            "oled" in cleaned || "minimal" in cleaned -> VoiceAction.OpenOled
            else -> VoiceAction.Unknown(rawText.trim())
        }
    }
}
