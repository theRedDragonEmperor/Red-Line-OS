package com.redline.os.feature.media

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.redline.os.core.model.MediaUiState
import com.redline.os.core.model.UserPrefs
import com.redline.os.core.ui.theme.LocalRedLineColors
import com.redline.os.core.ui.theme.LocalRedLineUiTokens
import com.redline.os.core.ui.theme.redLineGlassCard
import com.redline.os.core.ui.theme.redLineGlassChip
import com.redline.os.core.ui.theme.redLineGlassControl
import com.redline.os.core.ui.theme.redLineInsetCard
import com.redline.os.core.ui.theme.redLineOverlayBackdrop
import kotlinx.coroutines.delay

/**
 * Fully functional Media Library dock screen:
 * - Real MediaStore local audio scanner (MP3 / FLAC / M4A / Downloads / Podcasts)
 * - Built-in Media3 ExoPlayer queue with Play/Pause, Prev/Next, ±10s skip & live search
 * - Installed music app quick-launcher pills (Spotify / YT Music / Mochy / others)
 * - Smart Mood (>70 km/h), Speed-Adaptive Volume (>80 / <5 km/h), and BT Auto-Resume controls
 */
@Composable
fun LibraryScreen(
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
    val c = LocalRedLineColors.current
    val ui = LocalRedLineUiTokens.current
    val context = LocalContext.current
    val audioPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var hasAudioPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPerm) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var tracks by remember { mutableStateOf<List<LocalAudioTrack>>(emptyList()) }
    var isScanning by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf(LibraryCategory.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var scanNonce by remember { mutableIntStateOf(0) }

    val musicApps = remember(context) { LocalAudioRepository.findInstalledMusicApps(context) }

    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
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

    val counts = remember(tracks) {
        mapOf(
            LibraryCategory.ALL to tracks.size,
            LibraryCategory.MUSIC to tracks.count { it.category == LibraryCategory.MUSIC },
            LibraryCategory.DOWNLOADS to tracks.count { it.category == LibraryCategory.DOWNLOADS },
            LibraryCategory.PODCASTS to tracks.count { it.category == LibraryCategory.PODCASTS },
        )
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

    val activeMood = if (speedKmh > 70f) "HIGHWAY (>70)" else "CITY (<70)"
    val localCurrent = localPlayer.currentTrack

    Surface(
        modifier = Modifier.fillMaxSize().padding(bottom = 92.dp),
        color = Color.Transparent,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .redLineOverlayBackdrop()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .redLineGlassControl(active = true, accentColor = c.accent, cornerOverride = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Text("MEDIA LIBRARY", color = c.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp)
                    Box(
                        modifier = Modifier
                            .redLineGlassChip()
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            if (prefs.smartMoodEnabled) "MOOD: $activeMood" else "MANUAL MOOD",
                            color = if (prefs.smartMoodEnabled && speedKmh > 70f) c.accent else c.textSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                    if (hasAudioPerm) {
                        Row(
                            modifier = Modifier
                                .redLineGlassChip()
                                .clickable { scanNonce++ }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Rescan", tint = c.textPrimary, modifier = Modifier.size(13.dp))
                            Text(if (isScanning) "Scanning..." else "${tracks.size} tracks", color = c.textPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .redLineGlassChip()
                        .clickable(onClick = onClose)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text("✕ Cockpit", color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Active Player Card (switches seamlessly to live Media3 Local Player when active!)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .redLineGlassCard()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .redLineGlassControl(
                                    active = localPlayer.isPlaying || media.isPlaying,
                                    accentColor = if (localPlayer.isPlaying || media.isPlaying) c.accent else null,
                                    cornerOverride = 12.dp,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (localPlayer.isPlaying || media.isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.Album,
                                contentDescription = null,
                                tint = if (localPlayer.isPlaying || media.isPlaying) Color.White else c.textSecondary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (localCurrent != null) "LOCAL • ${localCurrent.folderName.uppercase()}" else media.sourceLabel,
                                color = c.accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                            )
                            Text(
                                localCurrent?.title ?: media.title,
                                color = c.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                if (localCurrent != null) {
                                    "${localCurrent.artist} • ${LocalAudioRepository.formatDuration(localPlayer.positionMs)} / ${LocalAudioRepository.formatDuration(localPlayer.durationMs)}"
                                } else media.artist,
                                color = c.textSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                            )
                        }
                    }

                    if (localCurrent != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MiniLibIcon(Icons.Rounded.Replay10, "Back 10s") { onLocalSeekBy(-10_000L) }
                            MiniLibIcon(Icons.Rounded.SkipPrevious, "Prev", onLocalPrev)
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(c.accent)
                                    .clickable(onClick = onLocalTogglePlayPause),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    if (localPlayer.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "Play/Pause",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            MiniLibIcon(Icons.Rounded.SkipNext, "Next", onLocalNext)
                            MiniLibIcon(Icons.Rounded.Forward10, "Forward 10s") { onLocalSeekBy(10_000L) }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .redLineGlassChip(accentColor = c.accent)
                                .clickable(onClick = onOpenActiveApp)
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                        ) {
                            Text(
                                "Open App ↗",
                                color = c.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }

                // Installed Music App Quick Launchers
                if (musicApps.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("APPS:", color = c.textSecondary, fontSize = 9.5.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
                        musicApps.forEach { app ->
                            Row(
                                modifier = Modifier
                                    .redLineGlassChip()
                                    .clickable {
                                        val ok = LocalAudioRepository.launchMusicApp(context, app.packageName)
                                        if (!ok) onNotify("APP LAUNCH", "Could not open ${app.label}")
                                    }
                                    .padding(horizontal = 11.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = c.accent, modifier = Modifier.size(13.dp))
                                Text(app.label, color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Main Split: Left = 2x2 Categories + Live Track List | Right = Helmet Audio Intelligence
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.weight(1.25f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("LOCAL MEDIA3 FOLDERS (REAL DEVICE AUDIO)", color = c.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FolderTile(
                                modifier = Modifier.weight(1f),
                                category = LibraryCategory.ALL,
                                count = counts[LibraryCategory.ALL] ?: 0,
                                selected = selectedCategory == LibraryCategory.ALL,
                                icon = Icons.Rounded.LibraryMusic,
                                tint = c.accent,
                            ) { selectedCategory = LibraryCategory.ALL }
                            FolderTile(
                                modifier = Modifier.weight(1f),
                                category = LibraryCategory.MUSIC,
                                count = counts[LibraryCategory.MUSIC] ?: 0,
                                selected = selectedCategory == LibraryCategory.MUSIC,
                                icon = Icons.Rounded.GraphicEq,
                                tint = Color(0xFF38BDF8),
                            ) { selectedCategory = LibraryCategory.MUSIC }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FolderTile(
                                modifier = Modifier.weight(1f),
                                category = LibraryCategory.DOWNLOADS,
                                count = counts[LibraryCategory.DOWNLOADS] ?: 0,
                                selected = selectedCategory == LibraryCategory.DOWNLOADS,
                                icon = Icons.Rounded.Download,
                                tint = Color(0xFFA855F7),
                            ) { selectedCategory = LibraryCategory.DOWNLOADS }
                            FolderTile(
                                modifier = Modifier.weight(1f),
                                category = LibraryCategory.PODCASTS,
                                count = counts[LibraryCategory.PODCASTS] ?: 0,
                                selected = selectedCategory == LibraryCategory.PODCASTS,
                                icon = Icons.Rounded.Podcasts,
                                tint = c.warning,
                            ) { selectedCategory = LibraryCategory.PODCASTS }
                        }

                        if (!hasAudioPerm) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .redLineInsetCard()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    "Allow audio permission to scan & play your offline MP3 / FLAC / Podcast files.",
                                    color = c.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Button(
                                    onClick = { audioPermLauncher.launch(audioPerm) },
                                    colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                                    shape = RoundedCornerShape(ui.controlCorner * 0.7f),
                                ) {
                                    Text("Grant Audio Access", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    placeholder = { Text("Search tracks, artist or folder...", fontSize = 11.sp, color = c.textSecondary) },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(16.dp)) },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = c.textPrimary,
                                        unfocusedTextColor = c.textPrimary,
                                        focusedBorderColor = c.accent,
                                        unfocusedBorderColor = c.borderHairline,
                                        focusedContainerColor = c.bgPanel,
                                        unfocusedContainerColor = c.bgPanel,
                                    ),
                                    shape = RoundedCornerShape(ui.controlCorner * 0.7f),
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = {
                                        if (filteredTracks.isNotEmpty()) {
                                            onPlayLocalQueue(filteredTracks, 0)
                                            onNotify("MEDIA3 PLAYER", "Playing ${filteredTracks.size} tracks (${selectedCategory.label})")
                                        }
                                    },
                                    enabled = filteredTracks.isNotEmpty(),
                                    colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                                    shape = RoundedCornerShape(ui.controlCorner * 0.7f),
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play all", tint = Color.White, modifier = Modifier.size(16.dp))
                                    Text("Play All", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
                                }
                            }

                            if (filteredTracks.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .redLineInsetCard()
                                        .padding(14.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        if (isScanning) "Scanning device audio..."
                                        else if (tracks.isEmpty()) "No local audio files (≥10s) found on device."
                                        else "No matching tracks in ${selectedCategory.label}.",
                                        color = c.textSecondary,
                                        fontSize = 11.sp,
                                    )
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 120.dp, max = 230.dp)
                                        .redLineInsetCard()
                                        .padding(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    itemsIndexed(filteredTracks, key = { _, t -> t.id }) { idx, track ->
                                        val isNow = localCurrent?.id == track.id
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(ui.controlCorner * 0.55f))
                                                .background(if (isNow) c.accent.copy(alpha = 0.20f) else Color.Transparent)
                                                .clickable { onPlayLocalQueue(filteredTracks, idx) }
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                                        ) {
                                            Icon(
                                                if (isNow && localPlayer.isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.Album,
                                                contentDescription = null,
                                                tint = if (isNow) c.accent else c.textSecondary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    track.title,
                                                    color = if (isNow) c.accent else c.textPrimary,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = if (isNow) FontWeight.Black else FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    "${track.artist} • ${track.folderName}",
                                                    color = c.textSecondary,
                                                    fontSize = 9.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Text(
                                                LocalAudioRepository.formatDuration(track.durationMs),
                                                color = if (isNow) c.accent else c.textSecondary,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                style = TextStyle(fontFeatureSettings = "tnum"),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(0.75f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("HELMET AUDIO INTELLIGENCE", color = c.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        LibToggleRow("Smart Mood (>70 km/h)", "Auto Highway / City playlist cue", prefs.smartMoodEnabled, onToggleSmartMood)
                        LibToggleRow("Speed Volume (>80 / <5)", "Boost +15% • Traffic dip -30%", prefs.speedAdaptiveVolEnabled, onToggleSpeedAdaptiveVol)
                        LibToggleRow("BT Reconnect Resume", "Auto-play on helmet reconnect", prefs.btAutoResumeEnabled, onToggleBtAutoResume)
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniLibIcon(icon: ImageVector, desc: String, onClick: () -> Unit) {
    val c = LocalRedLineColors.current
    Box(
        modifier = Modifier
            .size(32.dp)
            .redLineGlassControl(shapeOverride = CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = desc, tint = c.textPrimary, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun FolderTile(
    modifier: Modifier,
    category: LibraryCategory,
    count: Int,
    selected: Boolean,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
) {
    val c = LocalRedLineColors.current
    val ui = LocalRedLineUiTokens.current
    Column(
        modifier = modifier
            .height(74.dp)
            .redLineInsetCard(accentRim = if (selected) c.accent else null)
            .then(
                if (selected) Modifier.border(1.4.dp, c.accent, RoundedCornerShape(ui.controlCorner))
                else Modifier,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = if (selected) c.accent else tint, modifier = Modifier.size(18.dp))
            Text(
                "$count",
                color = if (selected) c.accent else c.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
        Column {
            Text(category.label, color = c.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(category.subtitle, color = c.textSecondary, fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun LibToggleRow(title: String, subtitle: String, checked: Boolean, onToggle: () -> Unit) {
    val c = LocalRedLineColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .redLineInsetCard()
            .clickable(onClick = onToggle)
            .padding(horizontal = 13.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = c.textSecondary, fontSize = 9.5.sp)
        }
        Spacer(Modifier.size(6.dp))
        Switch(checked = checked, onCheckedChange = { onToggle() })
    }
}
