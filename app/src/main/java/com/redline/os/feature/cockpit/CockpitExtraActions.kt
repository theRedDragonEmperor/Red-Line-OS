package com.redline.os.feature.cockpit

import androidx.compose.runtime.staticCompositionLocalOf
import com.redline.os.core.database.RideEntity

/**
 * Lightweight CompositionLocal carrying map FX toggles, Horizon lyrics FX persistence,
 * and PDF ride report export — avoids threading extra lambdas through deep Compose hierarchies
 * and keeps [CockpitScreenHost] well below the JVM 64 KB method bytecode limit.
 */
data class CockpitExtraActions(
    val onSetMapHeadingCone: (Boolean) -> Unit = {},
    val onSetMapRangeRings: (Boolean) -> Unit = {},
    val onSetMapLeanHorizon: (Boolean) -> Unit = {},
    val onSetMapCompassRose: (Boolean) -> Unit = {},
    val onSelectHorizonLyricsFxMode: (String) -> Unit = {},
    val onSetOverspeedRoastEnabled: (Boolean) -> Unit = {},
    val onSelectOverspeedRoastMode: (String) -> Unit = {},
    val onExportRidePdf: (RideEntity) -> Unit = {},
)

val LocalCockpitExtraActions = staticCompositionLocalOf { CockpitExtraActions() }
val LocalOverspeedRoastLine = staticCompositionLocalOf { "" }
