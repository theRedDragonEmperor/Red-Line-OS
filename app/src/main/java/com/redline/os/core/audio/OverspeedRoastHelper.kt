package com.redline.os.core.audio

/**
 * Playful Hyderabadi / Hinglish / Sarcastic overspeed voice-roast line picker.
 * Uses non-repeating cycling so consecutive alerts always stay fresh & hilarious
 * without relying on extreme/hateful profanity.
 */
object OverspeedRoastHelper {

    enum class RoastMode(val label: String) {
        ALL("All Mix"),
        SAVAGE("Savage"),
        SPICY("Spicy"),
        FUNNY("Funny");

        companion object {
            fun fromName(raw: String): RoastMode =
                entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ALL
        }
    }

    val SAVAGE_LINES: List<String> = listOf(
        "Oye hawa mein ud raha kya? Speed kam kar!",
        "Brake maar re, ghar jaana hai ya news mein?",
        "Challan katega bhai, slow down!",
        "Bhaag mat re, road apna private track nahi hai!",
        "Limit dikh rahi hai kya? Halka chala bhai!",
    )

    val SPICY_LINES: List<String> = listOf(
        "Arre pagal, throttle chhod!",
        "MotoGP track nahi hai ye, brake maar!",
        "Speed limit tod raha hai, dimaag thanda rakh!",
        "Bhai bike chala raha hai ya rocket? Slow down!",
    )

    val FUNNY_LINES: List<String> = listOf(
        "Congratulations, you are now a flying missile. Slow down.",
        "Yamraj on standby. Drop the speed!",
        "Physics called — it wants its grip back. Brake!",
        "Challan loading in 3, 2, 1. Slow down!",
    )

    const val CLEAN_SAFETY_LINE = "Warning. Overspeeding. Reduce speed immediately."

    private var lastIndexByMode = HashMap<RoastMode, Int>()

    fun linesForMode(mode: RoastMode): List<String> = when (mode) {
        RoastMode.SAVAGE -> SAVAGE_LINES
        RoastMode.SPICY -> SPICY_LINES
        RoastMode.FUNNY -> FUNNY_LINES
        RoastMode.ALL -> SAVAGE_LINES + SPICY_LINES + FUNNY_LINES
    }

    @Synchronized
    fun nextLine(roastEnabled: Boolean, modeRaw: String): String {
        if (!roastEnabled) return CLEAN_SAFETY_LINE
        val mode = RoastMode.fromName(modeRaw)
        val pool = linesForMode(mode)
        if (pool.isEmpty()) return CLEAN_SAFETY_LINE
        val nextIdx = ((lastIndexByMode[mode] ?: -1) + 1) % pool.size
        lastIndexByMode[mode] = nextIdx
        return pool[nextIdx]
    }
}
