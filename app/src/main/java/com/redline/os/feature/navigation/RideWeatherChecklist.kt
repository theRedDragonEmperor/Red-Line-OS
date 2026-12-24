package com.redline.os.feature.navigation

import java.util.Calendar
import java.util.Locale

data class RideChecklistTip(
    val badge: String,
    val tip: String
)

/**
 * Generates concise, weather- & time-aware pre-ride safety checklist hints when a ride starts.
 */
object RideWeatherChecklist {

    fun buildTip(weatherText: String, hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): RideChecklistTip? {
        val w = weatherText.lowercase(Locale.US)
        val tempC = Regex("""(-?\d+)\s*°""").find(w)?.groupValues?.get(1)?.toIntOrNull()

        return when {
            "thunder" in w || "storm" in w -> RideChecklistTip(
                badge = "STORM CHECKLIST",
                tip = "Rain gear, waterproof phone seal, avoid tree cover & keep safe following distance"
            )
            "rain" in w || "drizzle" in w || "shower" in w -> RideChecklistTip(
                badge = "RAIN CHECKLIST",
                tip = "Wear rain liner, clean visor, easy throttle & gentle progressive braking on wet tarmac"
            )
            "fog" in w || "mist" in w || "haze" in w -> RideChecklistTip(
                badge = "FOG CHECKLIST",
                tip = "Low beam / fog lamps ON, clear visor & reduce highway speed"
            )
            "wind" in w || "gust" in w -> RideChecklistTip(
                badge = "WIND CHECKLIST",
                tip = "Loose handlebar grip, brace for crosswinds near bridges & open stretches"
            )
            tempC != null && tempC >= 37 -> RideChecklistTip(
                badge = "HEAT CHECKLIST",
                tip = "Hydrate every 45 min, open jacket vents & take shaded breaks"
            )
            hourOfDay !in 6..18 -> RideChecklistTip(
                badge = "NIGHT CHECKLIST",
                tip = "Clean headlamp & visor, avoid tinted shield & watch unlit speed breakers"
            )
            else -> null
        }
    }
}
