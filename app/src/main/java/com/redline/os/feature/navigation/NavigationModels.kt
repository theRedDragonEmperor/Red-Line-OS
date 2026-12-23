package com.redline.os.feature.navigation

enum class RouteProfile(val label: String) {
    TWISTY("Twisty"),
    FASTEST("Fastest"),
    GRAVEL("Gravel")
}

data class GeoPoint(val lat: Double, val lng: Double)

data class TurnStep(
    val instruction: String,
    val distanceMeters: Double,
    val maneuverType: String,
    val modifier: String,
    val maneuverPoint: GeoPoint? = null
)

data class RouteResult(
    val destinationLabel: String,
    val coordinates: List<GeoPoint>,
    val distanceKm: Double,
    val durationMinutes: Int,
    val steps: List<TurnStep>,
    val profile: RouteProfile
)

data class PlaceSuggestion(
    val displayLabel: String,
    val shortName: String,
    val point: GeoPoint
)

data class WeatherSnapshot(
    val tempC: Int,
    val condition: String,
    val windKmh: Int
) {
    fun toPillText(): String = "$tempC°C • $condition"
}
