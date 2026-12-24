package com.redline.os.feature.watch

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.core.model.CockpitTelemetryState
import com.redline.os.core.model.MediaUiState
import com.redline.os.core.model.UserPrefs
import com.redline.os.core.ui.theme.LocalRedLineColors
import java.util.Locale

private enum class WatchPreviewKind { WEAR_OS, APPLE_WATCH }

/**
 * Clean, uncluttered dedicated Smartwatch tab inside Settings:
 * - Left: Interactive live preview (WearOS Round / Apple Watch Ultra Square)
 * - Right: Connection & BLE Advertising toggle + Watch Display Options + Step-by-Step Setup Guide
 */
@Composable
fun WatchSettingsTab(
    prefs: UserPrefs,
    telemetry: CockpitTelemetryState,
    media: MediaUiState,
    watchState: WatchBridgeState,
    onToggleBleAdvertise: () -> Unit,
    onToggleShowSpeed: () -> Unit,
    onToggleShowTurn: () -> Unit,
    onToggleOverspeedVibe: () -> Unit,
    onToggleShowEta: () -> Unit,
    onToggleShowMedia: () -> Unit,
    onToggleShowSos: () -> Unit,
    onTestBuzz: () -> Unit,
    onTestSosSync: () -> Unit
) {
    val c = LocalRedLineColors.current
    var previewKind by remember { mutableStateOf(WatchPreviewKind.WEAR_OS) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        // LEFT COLUMN: Live Watch UI Preview Card
        Column(
            modifier = Modifier
                .width(236.dp)
                .background(c.surfaceCard, RoundedCornerShape(14.dp))
                .border(1.dp, c.borderHairline, RoundedCornerShape(14.dp))
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "LIVE PREVIEW",
                    color = c.textSecondary,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.surfaceElevated)
                        .border(1.dp, c.borderHairline, RoundedCornerShape(8.dp))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    WatchKindChip("WearOS", previewKind == WatchPreviewKind.WEAR_OS) {
                        previewKind = WatchPreviewKind.WEAR_OS
                    }
                    WatchKindChip("Ultra", previewKind == WatchPreviewKind.APPLE_WATCH) {
                        previewKind = WatchPreviewKind.APPLE_WATCH
                    }
                }
            }

            AnimatedContent(
                targetState = previewKind,
                transitionSpec = {
                    (fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                        scaleIn(initialScale = 0.94f, animationSpec = tween(200))) togetherWith
                        (fadeOut(tween(140)) + scaleOut(targetScale = 0.94f))
                },
                label = "watchPreviewSwitch"
            ) { kind ->
                when (kind) {
                    WatchPreviewKind.WEAR_OS -> WearOsRoundPreview(prefs, telemetry, media)
                    WatchPreviewKind.APPLE_WATCH -> AppleWatchSquarePreview(prefs, telemetry, media)
                }
            }

            val statusColor = when {
                watchState.appleWatchConnected || watchState.wearOsConnected -> c.success
                watchState.advertisingActive -> c.accent
                watchState.gattServerActive -> Color(0xFFF59E0B)
                else -> c.textSecondary
            }
            val statusLabel = when {
                watchState.connectedDeviceName.isNotBlank() -> "Connected • ${watchState.connectedDeviceName}"
                watchState.appleWatchConnected -> "Apple Watch Connected"
                watchState.wearOsConnected -> "WearOS Connected"
                watchState.advertisingActive -> "Broadcasting (Pair Ready)"
                watchState.gattServerActive -> "GATT Ready • Standby"
                else -> "Bluetooth Idle"
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(c.surfaceElevated)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Text(
                    statusLabel,
                    color = c.textPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            watchState.lastError?.let { err ->
                Text(
                    err,
                    color = Color(0xFFF59E0B),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // RIGHT COLUMN: Controls, Display Toggles & Setup Guide
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Connectivity & Test Bench
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.surfaceCard, RoundedCornerShape(14.dp))
                    .border(1.dp, c.borderHairline, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "CONNECTIVITY & SYNC",
                    color = c.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.1.sp
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.surfaceElevated)
                        .border(1.dp, if (prefs.watchBleAdvertise) c.accent.copy(alpha = 0.65f) else c.borderHairline, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.BluetoothSearching,
                            contentDescription = null,
                            tint = if (prefs.watchBleAdvertise) c.accent else c.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text("BLE Advertise (Pair Watch)", color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "Broadcasts encrypted GATT service 0000AB00",
                                color = c.textSecondary,
                                fontSize = 9.5.sp
                            )
                        }
                    }
                    Switch(checked = prefs.watchBleAdvertise, onCheckedChange = { onToggleBleAdvertise() })
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WatchActionPill(
                        icon = Icons.Rounded.Vibration,
                        label = "Test Haptic Buzz",
                        accent = c.accent,
                        modifier = Modifier.weight(1f),
                        onClick = onTestBuzz
                    )
                    WatchActionPill(
                        icon = Icons.Rounded.Warning,
                        label = "Test SOS Sync",
                        accent = Color(0xFFEF4444),
                        modifier = Modifier.weight(1f),
                        onClick = onTestSosSync
                    )
                }
            }

            // 2. Display Options (live-updates preview on left!)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.surfaceCard, RoundedCornerShape(14.dp))
                    .border(1.dp, c.borderHairline, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "WATCH DISPLAY OPTIONS",
                    color = c.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.1.sp
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WatchMiniToggle("Speed & Limit", prefs.watchShowSpeed, Modifier.weight(1f), onToggleShowSpeed)
                    WatchMiniToggle("Turn Arrow & Dist", prefs.watchShowTurn, Modifier.weight(1f), onToggleShowTurn)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WatchMiniToggle("ETA & Dist Left", prefs.watchShowEta, Modifier.weight(1f), onToggleShowEta)
                    WatchMiniToggle("Now Playing", prefs.watchShowMedia, Modifier.weight(1f), onToggleShowMedia)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WatchMiniToggle("Overspeed Buzz", prefs.watchOverspeedVibe, Modifier.weight(1f), onToggleOverspeedVibe)
                    WatchMiniToggle("Crash SOS Sync", prefs.watchShowSos, Modifier.weight(1f), onToggleShowSos)
                }
            }

            // 3. Compact Step-by-Step How to Connect Guide
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.surfaceCard, RoundedCornerShape(14.dp))
                    .border(1.dp, c.borderHairline, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "HOW TO CONNECT",
                    color = c.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.1.sp
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ConnectGuideCard(
                        title = "Apple Watch Ultra",
                        steps = "1. Turn ON BLE Advertise above\n" +
                            "2. Keep Bluetooth paired & bonded (encrypted link)\n" +
                            "3. Connect companion app to Service 0000AB00\n" +
                            "4. Subscribe to AB01 (HUD), AB02 (SOS), AB03 (Media)",
                        accent = Color(0xFFF59E0B),
                        modifier = Modifier.weight(1f)
                    )
                    ConnectGuideCard(
                        title = "WearOS Watch",
                        steps = "1. Pair watch with this phone in WearOS / BT settings\n" +
                            "2. Turn ON BLE Advertise (or sync via MessageClient v2)\n" +
                            "3. Grant Nearby Devices permission when prompted\n" +
                            "4. Tap Test Haptic Buzz to confirm live wrist sync",
                        accent = Color(0xFF38BDF8),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun WearOsRoundPreview(
    prefs: UserPrefs,
    telemetry: CockpitTelemetryState,
    media: MediaUiState
) {
    val c = LocalRedLineColors.current
    val isOver = prefs.overspeedLimitKmh > 0 && telemetry.speedKmh > prefs.overspeedLimitKmh
    Box(
        modifier = Modifier
            .size(188.dp)
            .clip(CircleShape)
            .background(Color.Black)
            .border(
                width = 4.dp,
                color = if (isOver) Color(0xFFEF4444) else Color(0xFF2B2E36),
                shape = CircleShape
            )
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        WatchFaceContent(prefs, telemetry, media, isOver, c.accent, c.success, compact = true)
    }
}

@Composable
private fun AppleWatchSquarePreview(
    prefs: UserPrefs,
    telemetry: CockpitTelemetryState,
    media: MediaUiState
) {
    val c = LocalRedLineColors.current
    val isOver = prefs.overspeedLimitKmh > 0 && telemetry.speedKmh > prefs.overspeedLimitKmh
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .width(172.dp)
                .height(188.dp)
                .clip(RoundedCornerShape(34.dp))
                .background(Color.Black)
                .border(
                    width = 4.dp,
                    color = if (isOver) Color(0xFFEF4444) else Color(0xFF3A3D45),
                    shape = RoundedCornerShape(34.dp)
                )
                .padding(horizontal = 14.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            WatchFaceContent(prefs, telemetry, media, isOver, c.accent, c.success, compact = false)
        }
        // Subtle Digital Crown accent for Apple Watch Ultra silhouette
        Column(
            modifier = Modifier.padding(start = 2.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(22.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xFFEA580C))
            )
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF3A3D45))
            )
        }
    }
}

@Composable
private fun WatchFaceContent(
    prefs: UserPrefs,
    telemetry: CockpitTelemetryState,
    media: MediaUiState,
    isOver: Boolean,
    accent: Color,
    success: Color,
    compact: Boolean
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp)
    ) {
        if (prefs.watchShowTurn) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    Icons.Rounded.Navigation,
                    contentDescription = null,
                    tint = if (telemetry.isRouteActive) accent else Color(0xFF71717A),
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = if (telemetry.isRouteActive) telemetry.nextTurnText else "Free Ride",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (prefs.watchShowSpeed) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = telemetry.speedKmh.toInt().toString(),
                        color = if (isOver) Color(0xFFEF4444) else Color.White,
                        fontSize = if (compact) 38.sp else 42.sp,
                        fontWeight = FontWeight.Black,
                        lineHeight = 38.sp,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                    Text(
                        text = "KM/H",
                        color = if (isOver) Color(0xFFEF4444) else accent,
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.6.sp
                    )
                }
                if (prefs.overspeedLimitKmh > 0) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .border(2.dp, if (isOver) Color(0xFFEF4444) else Color(0xFFE4E4E7), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            prefs.overspeedLimitKmh.toString(),
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                }
            }
        }

        if (prefs.watchShowEta) {
            Text(
                text = if (telemetry.isRouteActive) {
                    String.format(Locale.US, "%s • %.1f km", telemetry.etaText, telemetry.distLeftKm)
                } else "ETA -- • 0.0 km",
                color = Color(0xFFA1A1AA),
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1
            )
        }

        if (prefs.watchShowMedia) {
            Row(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF14151B))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = accent, modifier = Modifier.size(10.dp))
                Text(
                    media.title.ifBlank { "No Track" },
                    color = Color.White,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(10.dp)
                )
                Icon(Icons.Rounded.SkipNext, contentDescription = null, tint = Color(0xFFA1A1AA), modifier = Modifier.size(10.dp))
            }
        }

        if (prefs.watchShowSos) {
            Text(
                "SOS READY",
                color = success,
                fontSize = 7.5.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(success.copy(alpha = 0.14f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun WatchKindChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = LocalRedLineColors.current
    Text(
        text = label,
        color = if (selected) Color.White else c.textSecondary,
        fontSize = 9.sp,
        fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) c.accent else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 3.dp)
    )
}

@Composable
private fun WatchMiniToggle(
    label: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit
) {
    val c = LocalRedLineColors.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(c.surfaceElevated)
            .border(1.dp, if (checked) c.accent.copy(alpha = 0.45f) else c.borderHairline, RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Switch(checked = checked, onCheckedChange = { onToggle() })
    }
}

@Composable
private fun WatchActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = LocalRedLineColors.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(c.surfaceElevated)
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

@Composable
private fun ConnectGuideCard(
    title: String,
    steps: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val c = LocalRedLineColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(c.surfaceElevated)
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, color = accent, fontSize = 11.sp, fontWeight = FontWeight.Black)
        Text(steps, color = c.textSecondary, fontSize = 9.5.sp, lineHeight = 14.sp)
    }
}
