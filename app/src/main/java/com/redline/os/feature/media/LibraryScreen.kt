package com.redline.os.feature.media

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.core.model.MediaUiState
import com.redline.os.core.model.UserPrefs
import com.redline.os.core.ui.theme.LocalRedLineColors

/**
 * Full Library dock screen:
 * - Auto-detected active player status (Mochy / Spotify / YT Music / Podcasts)
 * - 2x2 local Media3 FLAC/MP3 folder tiles
 * - Smart Mood (>70 km/h), Speed-Adaptive Volume (>80 / <5 km/h), and BT Auto-Resume controls
 */
@Composable
fun LibraryScreen(
    media: MediaUiState,
    prefs: UserPrefs,
    speedKmh: Float,
    onOpenActiveApp: () -> Unit,
    onToggleSmartMood: () -> Unit,
    onToggleSpeedAdaptiveVol: () -> Unit,
    onToggleBtAutoResume: () -> Unit,
    onSelectFolder: (String) -> Unit,
    onClose: () -> Unit
) {
    val c = LocalRedLineColors.current
    val activeMood = if (speedKmh > 70f) "HIGHWAY (>70)" else "CITY (<70)"

    Surface(
        modifier = Modifier.fillMaxSize().padding(bottom = 86.dp),
        color = c.bgCockpit.copy(alpha = 0.98f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("MEDIA LIBRARY", color = c.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Black)
                    Box(
                        modifier = Modifier
                            .background(c.surfaceElevated, RoundedCornerShape(8.dp))
                            .border(1.dp, c.borderHairline, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            if (prefs.smartMoodEnabled) "MOOD: $activeMood" else "MANUAL MOOD",
                            color = if (prefs.smartMoodEnabled && speedKmh > 70f) c.accent else c.textSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.surfaceElevated)
                        .border(1.dp, c.borderHairline, RoundedCornerShape(8.dp))
                        .clickable(onClick = onClose)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("✕ Back to Cockpit", color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Auto-Detected Player Card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.surfaceCard, RoundedCornerShape(14.dp))
                        .border(1.dp, if (media.isPlaying) c.success.copy(alpha = 0.6f) else c.borderHairline, RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenActiveApp)
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(if (media.isPlaying) c.success else c.textSecondary, CircleShape)
                        )
                        Column {
                            Text(media.sourceLabel, color = c.accent, fontSize = 10.sp, fontWeight = FontWeight.Black)
                            Text(media.title, color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(media.artist, color = c.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Text("Open App ↗", color = c.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                // 2x2 Local Media3 FLAC/MP3 Folder Tiles + Audio Intelligence Controls
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.weight(1.1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("LOCAL MEDIA3 FOLDERS (FLAC / MP3)", color = c.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FolderTile(Modifier.weight(1f), "Highway Mix", "FLAC • High BPM", Icons.Rounded.GraphicEq, c.accent) { onSelectFolder("Highway Mix") }
                            FolderTile(Modifier.weight(1f), "City Cruise", "MP3 • Lo-Fi / Chill", Icons.Rounded.DirectionsCar, Color(0xFF38BDF8)) { onSelectFolder("City Cruise") }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FolderTile(Modifier.weight(1f), "Night Run", "FLAC • Synthwave", Icons.Rounded.Album, Color(0xFFA855F7)) { onSelectFolder("Night Run") }
                            FolderTile(Modifier.weight(1f), "Podcasts", "±15s Skip Ready", Icons.Rounded.Podcasts, c.warning) { onSelectFolder("Podcasts") }
                        }
                    }

                    Column(modifier = Modifier.weight(0.9f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
private fun FolderTile(
    modifier: Modifier,
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    val c = LocalRedLineColors.current
    Column(
        modifier = modifier
            .height(82.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(c.surfaceCard)
            .border(1.dp, c.borderHairline, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Column {
            Text(title, color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(subtitle, color = c.textSecondary, fontSize = 9.sp, maxLines = 1)
        }
    }
}

@Composable
private fun LibToggleRow(title: String, subtitle: String, checked: Boolean, onToggle: () -> Unit) {
    val c = LocalRedLineColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.surfaceCard, RoundedCornerShape(10.dp))
            .border(1.dp, c.borderHairline, RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = c.textSecondary, fontSize = 9.sp)
        }
        Spacer(Modifier.size(6.dp))
        Switch(checked = checked, onCheckedChange = { onToggle() })
    }
}
