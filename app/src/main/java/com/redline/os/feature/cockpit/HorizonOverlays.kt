package com.redline.os.feature.cockpit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.core.database.BikeProfileEntity
import com.redline.os.core.database.FuelLogEntity
import com.redline.os.core.database.RideEntity
import com.redline.os.core.model.CockpitTelemetryState
import com.redline.os.core.model.LiveRideStats
import com.redline.os.core.model.MediaUiState
import com.redline.os.core.model.UserPrefs
import com.redline.os.feature.garage.FuelSpendSample
import com.redline.os.feature.garage.MonthlyStatsHelper
import com.redline.os.feature.garage.RideStatSample
import com.redline.os.feature.media.LocalAudioRepository
import com.redline.os.feature.media.LocalPlayerState
import com.redline.os.feature.navigation.RouteWeatherAlert
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Full Wireframe Blueprint Garage & Rides drawer so riders stay inside Horizon OS.
 */
@Composable
internal fun HorizonGarageOverlay(
    activeBike: BikeProfileEntity?,
    rides: List<RideEntity>,
    fuelLogs: List<FuelLogEntity>,
    liveStats: LiveRideStats,
    coveredKm: Double,
    isRideRecording: Boolean,
    palette: HorizonPalette,
    onToggleRideRecording: () -> Unit,
    onExportRideGpx: (RideEntity) -> Unit,
    onDeleteRide: (RideEntity) -> Unit,
    onOpenFullGarage: () -> Unit,
    onClose: () -> Unit,
) {
    val monthly = remember(rides, fuelLogs) {
        MonthlyStatsHelper.compute(
            rides = rides.map { RideStatSample(it.startedAt, it.distanceMeters, it.maxSpeedKmh) },
            fuelLogs = fuelLogs.map { FuelSpendSample(it.loggedAt, it.totalCost) },
        )
    }
    var pendingDeleteId by remember { mutableStateOf<Long?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg.copy(alpha = 0.94f))
            .clickable(enabled = false) {}
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.panel)
                .border(1.2.dp, palette.line.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).border(1.dp, palette.line, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.TwoWheeler, null, tint = palette.ink, modifier = Modifier.size(16.dp))
                    }
                    Text("HORIZON OS // GARAGE & RIDES", color = palette.ink, fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    HorizonWireChip(if (isRideRecording) "■ Finish Ride" else "● Record Ride", isRideRecording, palette, onToggleRideRecording)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    HorizonWireChip("Full Garage →", false, palette) { onClose(); onOpenFullGarage() }
                    Box(
                        modifier = Modifier.size(30.dp).clip(CircleShape).border(1.dp, palette.lineSoft, CircleShape).clickable(onClick = onClose),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Close, "Close", tint = palette.ink, modifier = Modifier.size(15.dp)) }
                }
            }

            // Monthly & Trip Summary Row
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HorizonMetricTile("ODOMETER", if (activeBike != null) String.format(Locale.US, "%.0f km", activeBike.odometerKm + coveredKm) else "—", palette, Modifier.weight(1f))
                HorizonMetricTile("THIS MONTH", String.format(Locale.US, "%.1f km • %d rides", monthly.totalKm, monthly.rideCount), palette, Modifier.weight(1f))
                HorizonMetricTile("STREAK", if (monthly.streakDays > 0) "${monthly.streakDays}d active" else "Start today", palette, Modifier.weight(1f))
                HorizonMetricTile("LIVE MAX / AVG", "${liveStats.maxSpeedKmh.toInt()} / ${liveStats.avgSpeedKmh.toInt()} km/h", palette, Modifier.weight(1f))
            }

            Text("RECENT RECORDED RIDES (${rides.size})", color = palette.ink.copy(alpha = 0.62f), fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 0.9.sp)
            Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (rides.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                        Text("No rides recorded yet — tap Record Ride above.", color = palette.ink.copy(alpha = 0.60f), fontSize = 11.sp)
                    }
                } else {
                    val fmt = remember { SimpleDateFormat("dd MMM • HH:mm", Locale.US) }
                    rides.take(20).forEach { ride ->
                        val distKm = ride.distanceMeters / 1000.0
                        val confirming = pendingDeleteId == ride.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .border(0.9.dp, palette.lineDim, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ride.title, color = palette.ink, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    String.format(Locale.US, "%s  •  %.1f km  •  Max %.0f km/h", fmt.format(Date(ride.startedAt)), distKm, ride.maxSpeedKmh),
                                    color = palette.ink.copy(alpha = 0.65f), fontSize = 9.5.sp, style = HorizonTnum,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).border(0.8.dp, palette.lineSoft, RoundedCornerShape(6.dp)).clickable { onExportRideGpx(ride) }.padding(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Share, null, tint = palette.ink, modifier = Modifier.size(12.dp))
                                        Text("GPX", color = palette.ink, fontSize = 9.sp, fontWeight = FontWeight.Black)
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .border(0.8.dp, palette.danger.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
                                        .clickable {
                                            if (confirming) { onDeleteRide(ride); pendingDeleteId = null }
                                            else pendingDeleteId = ride.id
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Delete, null, tint = palette.danger, modifier = Modifier.size(12.dp))
                                        if (confirming) Text("Confirm?", color = palette.danger, fontSize = 9.sp, fontWeight = FontWeight.Black)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full Wireframe Blueprint Media Library drawer so riders stay inside Horizon OS.
 */
@Composable
internal fun HorizonLibraryOverlay(
    media: MediaUiState,
    localPlayer: LocalPlayerState,
    prefs: UserPrefs,
    palette: HorizonPalette,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onToggleSmartMood: () -> Unit,
    onToggleSpeedAdaptiveVol: () -> Unit,
    onToggleBtAutoResume: () -> Unit,
    onOpenFullLibrary: () -> Unit,
    onNotify: (String, String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val musicApps = remember(context) { LocalAudioRepository.findInstalledMusicApps(context) }
    val useLocal = localPlayer.isPlaying || (localPlayer.currentTrack != null && !media.isPlaying)
    val effTitle = if (useLocal) localPlayer.currentTrack?.title ?: media.title else media.title
    val effArtist = if (useLocal) localPlayer.currentTrack?.artist ?: media.artist else media.artist
    val effPlaying = if (useLocal) localPlayer.isPlaying else media.isPlaying

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg.copy(alpha = 0.94f))
            .clickable(enabled = false) {}
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.panel)
                .border(1.2.dp, palette.line.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).border(1.dp, palette.line, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.LibraryMusic, null, tint = palette.ink, modifier = Modifier.size(16.dp))
                    }
                    Text("HORIZON OS // MEDIA DECK", color = palette.ink, fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    HorizonWireChip("Local Folders →", false, palette) { onClose(); onOpenFullLibrary() }
                    Box(
                        modifier = Modifier.size(30.dp).clip(CircleShape).border(1.dp, palette.lineSoft, CircleShape).clickable(onClick = onClose),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Close, "Close", tint = palette.ink, modifier = Modifier.size(15.dp)) }
                }
            }

            // Now Playing Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, palette.line.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(if (useLocal) "LOCAL MEDIA3" else media.sourceLabel.uppercase(Locale.US), color = palette.ok, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
                    Text(effTitle.ifBlank { "No Track Playing" }, color = palette.ink, fontSize = 15.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(effArtist, color = palette.ink.copy(alpha = 0.68f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.SkipPrevious, "Prev", tint = palette.ink, modifier = Modifier.size(28.dp).clickable(onClick = onPrev))
                    Box(modifier = Modifier.size(42.dp).clip(CircleShape).border(1.2.dp, palette.ink, CircleShape).clickable(onClick = onPlayPause), contentAlignment = Alignment.Center) {
                        Icon(if (effPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pause", tint = palette.ink, modifier = Modifier.size(24.dp))
                    }
                    Icon(Icons.Rounded.SkipNext, "Next", tint = palette.ink, modifier = Modifier.size(28.dp).clickable(onClick = onNext))
                }
            }

            // Installed Music Apps Quick Launch
            if (musicApps.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("INSTALLED MUSIC APPS", color = palette.ink.copy(alpha = 0.62f), fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 0.9.sp)
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        musicApps.forEach { app ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .border(0.9.dp, palette.lineSoft, RoundedCornerShape(999.dp))
                                    .clickable {
                                        if (!LocalAudioRepository.launchMusicApp(context, app.packageName)) {
                                            onNotify("APP LAUNCH", "Could not open ${app.label}")
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(Icons.Rounded.MusicNote, null, tint = palette.ink, modifier = Modifier.size(13.dp))
                                Text(app.label, color = palette.ink, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Smart Helmet Audio Toggles
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("HELMET AUDIO INTELLIGENCE", color = palette.ink.copy(alpha = 0.62f), fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 0.9.sp)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizonWireChip("Smart Mood: ${if (prefs.smartMoodEnabled) "ON" else "OFF"}", prefs.smartMoodEnabled, palette, onToggleSmartMood)
                    HorizonWireChip("Speed Vol: ${if (prefs.speedAdaptiveVolEnabled) "ON" else "OFF"}", prefs.speedAdaptiveVolEnabled, palette, onToggleSpeedAdaptiveVol)
                    HorizonWireChip("BT Auto-Resume: ${if (prefs.btAutoResumeEnabled) "ON" else "OFF"}", prefs.btAutoResumeEnabled, palette, onToggleBtAutoResume)
                }
            }
        }
    }
}

/**
 * Compact Blueprint Weather & Route Corridor Popover anchored under Horizon's Top Bar.
 */
@Composable
internal fun HorizonWeatherPopover(
    telemetry: CockpitTelemetryState,
    routeWeatherAlert: RouteWeatherAlert?,
    palette: HorizonPalette,
    onDismissAlert: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(248.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.panel.copy(alpha = 0.96f))
            .border(1.1.dp, palette.line.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Cloud, null, tint = palette.ink, modifier = Modifier.size(14.dp))
                Text("WEATHER & ALTITUDE", color = palette.ink, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
            }
            Icon(Icons.Rounded.Close, "Close", tint = palette.ink, modifier = Modifier.size(14.dp).clickable(onClick = onClose))
        }
        Text("Live: ${telemetry.weatherText}  •  Alt ${telemetry.altitudeM} m", color = palette.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, style = HorizonTnum)
        if (routeWeatherAlert != null) {
            Box(modifier = Modifier.fillMaxWidth().height(0.8.dp).background(palette.lineDim))
            Text(routeWeatherAlert.title, color = palette.warn, fontSize = 10.sp, fontWeight = FontWeight.Black)
            Text(routeWeatherAlert.detail, color = palette.ink.copy(alpha = 0.82f), fontSize = 9.5.sp)
            HorizonWireChip("Dismiss Warning", false, palette, onDismissAlert)
        } else {
            Text("No severe weather hazards detected ahead.", color = palette.ok, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun HorizonMetricTile(label: String, value: String, palette: HorizonPalette, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .border(0.9.dp, palette.lineDim, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, color = palette.ink.copy(alpha = 0.58f), fontSize = 8.5.sp, fontWeight = FontWeight.Black, letterSpacing = 0.7.sp)
        Text(value, color = palette.ink, fontSize = 12.sp, fontWeight = FontWeight.Black, style = HorizonTnum, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
