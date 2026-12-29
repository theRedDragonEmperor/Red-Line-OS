package com.redline.os.feature.cockpit

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.redline.os.core.model.MediaUiState
import com.redline.os.core.model.UserPrefs
import com.redline.os.feature.media.LibraryCategory
import com.redline.os.feature.media.LocalAudioRepository
import com.redline.os.feature.media.LocalAudioTrack
import com.redline.os.feature.media.LocalPlayerState
import kotlinx.coroutines.delay

/**
 * Dedicated Horizon Blueprint OS Audio Deck & Media Library (distinct 2-column CAD layout:
 * wireframe turntable monitor + helmet intelligence on left, searchable Media3 queue on right).
 * ZERO Liquid Glass taskbar underneath.
 */
@Composable
internal fun HorizonLibraryScreen(
    isDaylight: Boolean,
    accentColor: Color,
    media: MediaUiState,
    localPlayer: LocalPlayerState,
    prefs: UserPrefs,
    speedKmh: Float,
    onOpenActiveApp: () -> Unit,
    onPlayLocalQueue: (List<LocalAudioTrack>, Int) -> Unit,
    onLocalTogglePlayPause: () -> Unit,
    onLocalNext: () -> Unit,
    onLocalPrev: () -> Unit,
    onLocalSeekBy: (Long) -> Unit,
    onToggleSmartMood: () -> Unit,
    onToggleSpeedAdaptiveVol: () -> Unit,
    onToggleBtAutoResume: () -> Unit,
    onNotify: (String, String) -> Unit,
    onClose: () -> Unit,
) {
    val pal = rememberHorizonPalette(isDaylight)
    val context = LocalContext.current
    val audioPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var hasAudioPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, audioPerm) == PackageManager.PERMISSION_GRANTED)
    }
    var tracks by remember { mutableStateOf<List<LocalAudioTrack>>(emptyList()) }
    var isScanning by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf(LibraryCategory.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var scanNonce by remember { mutableIntStateOf(0) }

    val musicApps = remember(context) { LocalAudioRepository.findInstalledMusicApps(context) }

    val audioPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasAudioPerm = granted
        if (granted) scanNonce++
    }

    LaunchedEffect(hasAudioPerm, scanNonce) {
        if (!hasAudioPerm) return@LaunchedEffect
        isScanning = true
        tracks = LocalAudioRepository.scanTracks(context)
        delay(80)
        isScanning = false
    }

    val filteredTracks = remember(tracks, selectedCategory, searchQuery) {
        val q = searchQuery.trim().lowercase()
        tracks.filter { t ->
            val catOk = selectedCategory == LibraryCategory.ALL || t.category == selectedCategory
            val qOk = q.isEmpty() ||
                t.title.lowercase().contains(q) ||
                t.artist.lowercase().contains(q) ||
                t.folderName.lowercase().contains(q)
            catOk && qOk
        }
    }

    val activeTitle = localPlayer.currentTrack?.title ?: media.title.ifBlank { "NO TRACK PLAYING" }
    val activeArtist = localPlayer.currentTrack?.artist ?: media.artist.ifBlank { "SPOTIFY / YT / LOCAL" }
    val isPlaying = if (localPlayer.currentTrack != null) localPlayer.isPlaying else media.isPlaying
    val moodTag = if (speedKmh > 70f) "HIGHWAY (>70)" else "CITY (<70)"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.bg.copy(alpha = 0.97f))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(pal.panel)
                .border(1.dp, pal.line.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("AUDIO // DECK", color = pal.ink, fontSize = 13.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, letterSpacing = 1.2.sp)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(pal.disc)
                    .border(1.dp, pal.lineSoft, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text("${tracks.size} TRACKS", color = accentColor, fontSize = 9.5.sp, fontWeight = FontWeight.Black, style = HorizonTnum)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(pal.disc)
                    .border(1.dp, pal.lineSoft, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(if (prefs.smartMoodEnabled) moodTag else "MANUAL MOOD", color = pal.ink.copy(alpha = 0.8f), fontSize = 9.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(accentColor.copy(alpha = 0.16f))
                    .border(1.dp, accentColor.copy(alpha = 0.65f), RoundedCornerShape(7.dp))
                    .clickable(onClick = onOpenActiveApp)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text("OPEN APP ↗", color = accentColor, fontSize = 9.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(pal.disc)
                    .border(1.dp, pal.lineSoft, RoundedCornerShape(8.dp))
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = pal.ink, modifier = Modifier.size(17.dp))
            }
        }

        // Main 2-column CAD Audio Workspace
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // LEFT COLUMN: Wireframe Turntable Monitor + App Launchers + Helmet Audio Switches
            Column(
                modifier = Modifier
                    .weight(0.39f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(pal.panel)
                    .border(1.dp, pal.line.copy(alpha = 0.62f), RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Wireframe Deck Monitor
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(140.dp)) {
                        drawCircle(pal.lineSoft, radius = size.minDimension * 0.48f, style = Stroke(1.2.dp.toPx()))
                        drawCircle(if (isPlaying) accentColor else pal.lineDim, radius = size.minDimension * 0.38f, style = Stroke(1.5.dp.toPx()))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 12.dp)) {
                        Icon(
                            if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote,
                            null,
                            tint = if (isPlaying) accentColor else pal.ink.copy(alpha = 0.55f),
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(activeTitle, color = pal.ink, fontSize = 13.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(activeArtist, color = pal.ink.copy(alpha = 0.62f), fontSize = 9.5.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                // Transport Controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(pal.disc)
                        .border(1.dp, pal.lineSoft, RoundedCornerShape(8.dp))
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Replay10, "Back 10s", tint = pal.ink, modifier = Modifier.size(20.dp).clickable { onLocalSeekBy(-10_000L) })
                    Icon(Icons.Rounded.SkipPrevious, "Previous", tint = pal.ink, modifier = Modifier.size(24.dp).clickable(onClick = onLocalPrev))
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(accentColor)
                            .clickable(onClick = onLocalTogglePlayPause),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pause", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    Icon(Icons.Rounded.SkipNext, "Next", tint = pal.ink, modifier = Modifier.size(24.dp).clickable(onClick = onLocalNext))
                    Icon(Icons.Rounded.Forward10, "Forward 10s", tint = pal.ink, modifier = Modifier.size(20.dp).clickable { onLocalSeekBy(10_000L) })
                }

                // Installed apps row
                if (musicApps.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        musicApps.forEach { app ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(pal.disc)
                                    .border(1.dp, pal.lineSoft, RoundedCornerShape(6.dp))
                                    .clickable {
                                        val ok = LocalAudioRepository.launchMusicApp(context, app.packageName)
                                        if (!ok) onNotify("APP", "Unable to launch ${app.label}")
                                    }
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                            ) {
                                Text(app.label, color = pal.ink, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Helmet Audio Intelligence switches
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    HorizonAudioToggleRow("SMART MOOD (>70)", prefs.smartMoodEnabled, pal, accentColor, onToggleSmartMood)
                    HorizonAudioToggleRow("SPEED-ADAPTIVE VOL", prefs.speedAdaptiveVolEnabled, pal, accentColor, onToggleSpeedAdaptiveVol)
                    HorizonAudioToggleRow("BT AUTO-RESUME", prefs.btAutoResumeEnabled, pal, accentColor, onToggleBtAutoResume)
                }
            }

            // RIGHT COLUMN: Search + Category Filter + Media3 Local Track Queue
            Column(
                modifier = Modifier
                    .weight(0.61f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(pal.panel)
                    .border(1.dp, pal.line.copy(alpha = 0.62f), RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("FILTER LOCAL TRACKS...", color = pal.ink.copy(alpha = 0.45f), fontSize = 10.sp, fontFamily = FontFamily.Monospace) },
                        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = accentColor, modifier = Modifier.size(16.dp)) },
                        singleLine = true,
                        textStyle = TextStyle(color = pal.ink, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            unfocusedBorderColor = pal.lineSoft,
                            focusedContainerColor = pal.disc,
                            unfocusedContainerColor = pal.disc,
                        ),
                        shape = RoundedCornerShape(7.dp),
                        modifier = Modifier.weight(1f).height(46.dp),
                    )
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(pal.disc)
                            .border(1.dp, pal.lineSoft, RoundedCornerShape(7.dp))
                            .clickable {
                                if (!hasAudioPerm) audioPermLauncher.launch(audioPerm) else scanNonce++
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Refresh, "Rescan", tint = pal.ink, modifier = Modifier.size(18.dp))
                    }
                }

                // Category tabs
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LibraryCategory.entries.forEach { cat ->
                        val active = selectedCategory == cat
                        val count = tracks.count { cat == LibraryCategory.ALL || it.category == cat }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) accentColor.copy(alpha = 0.2f) else pal.disc)
                                .border(1.dp, if (active) accentColor else pal.lineSoft, RoundedCornerShape(6.dp))
                                .clickable { selectedCategory = cat }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("${cat.name} ($count)", color = if (active) accentColor else pal.ink, fontSize = 9.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, maxLines = 1)
                        }
                    }
                }

                when {
                    !hasAudioPerm -> {
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(pal.disc).border(1.dp, pal.lineSoft, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("AUDIO STORAGE PERMISSION REQUIRED", color = pal.ink, fontSize = 11.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(accentColor)
                                        .clickable { audioPermLauncher.launch(audioPerm) }
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                ) {
                                    Text("GRANT & SCAN", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                    }

                    isScanning -> {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("SCANNING MEDIASTORE...", color = accentColor, fontSize = 11.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                        }
                    }

                    filteredTracks.isEmpty() -> {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("NO TRACKS MATCH FILTER", color = pal.ink.copy(alpha = 0.5f), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            itemsIndexed(filteredTracks, key = { _, t -> t.id }) { idx, track ->
                                val isCur = localPlayer.currentTrack?.id == track.id
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (isCur) accentColor.copy(alpha = 0.16f) else pal.disc)
                                        .border(1.dp, if (isCur) accentColor else pal.lineDim, RoundedCornerShape(7.dp))
                                        .clickable { onPlayLocalQueue(filteredTracks, idx) }
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        String.format(java.util.Locale.US, "%02d", idx + 1),
                                        color = if (isCur) accentColor else pal.ink.copy(alpha = 0.4f),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        style = HorizonTnum,
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(track.title, color = pal.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${track.artist} • ${track.folderName}", color = pal.ink.copy(alpha = 0.55f), fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text(
                                        formatTrackDuration(track.durationMs),
                                        color = pal.ink.copy(alpha = 0.65f),
                                        fontSize = 9.5.sp,
                                        style = HorizonTnum,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HorizonAudioToggleRow(
    label: String,
    enabled: Boolean,
    palette: HorizonPalette,
    accent: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(palette.disc)
            .border(1.dp, if (enabled) accent.copy(alpha = 0.65f) else palette.lineSoft, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = palette.ink, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        Text(if (enabled) "ON" else "OFF", color = if (enabled) accent else palette.ink.copy(alpha = 0.45f), fontSize = 9.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
    }
}

private fun formatTrackDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(java.util.Locale.US, "%d:%02d", min, sec)
}
