package com.redline.os.feature.media

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.core.ui.theme.LocalRedLineColors
import com.redline.os.core.ui.theme.redLineHudPill

/**
 * Compact adaptive floating mini-player pill displayed when browsing overlays
 * (Settings / Garage / Route / Library) so playback stays 1-tap away.
 */
@Composable
fun FloatingMiniPlayerPill(
    title: String,
    artist: String,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    isHorizonStyle: Boolean,
    accent: Color,
    onPlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onOpenOutput: () -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
    horizonBg: Color = Color(0xFF0E161F),
    horizonInk: Color = Color(0xFFE6EEF7),
    horizonLine: Color = Color(0xFFE6EEF7).copy(alpha = 0.55f),
) {
    val c = LocalRedLineColors.current
    val frac = if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val fg = if (isHorizonStyle) horizonInk else c.textPrimary
    val sub = if (isHorizonStyle) horizonInk.copy(alpha = 0.62f) else c.textSecondary
    val shape = RoundedCornerShape(if (isHorizonStyle) 10.dp else 999.dp)

    val containerMod = if (isHorizonStyle) {
        modifier
            .widthIn(min = 256.dp, max = 360.dp)
            .clip(shape)
            .background(horizonBg.copy(alpha = 0.94f))
            .border(1.dp, horizonLine, shape)
    } else {
        modifier
            .widthIn(min = 256.dp, max = 360.dp)
            .redLineHudPill(cornerOverride = 999.dp, borderAccent = accent)
    }

    Column(
        modifier = containerMod
            .clickable(onClick = onExpand)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(13.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isHorizonStyle) title.uppercase() else title,
                    color = fg,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = if (isHorizonStyle) FontFamily.Monospace else null,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (artist.isNotBlank()) {
                    Text(
                        text = artist,
                        color = sub,
                        fontSize = 8.5.sp,
                        fontFamily = if (isHorizonStyle) FontFamily.Monospace else null,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                Icons.Rounded.BluetoothAudio,
                contentDescription = "Audio output",
                tint = sub,
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenOutput),
            )
            Icon(
                Icons.Rounded.SkipPrevious,
                contentDescription = "Prev",
                tint = fg,
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onPrev),
            )
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(accent)
                    .clickable(onClick = onPlayPause),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = Color.White,
                    modifier = Modifier.size(15.dp),
                )
            }
            Icon(
                Icons.Rounded.SkipNext,
                contentDescription = "Next",
                tint = fg,
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onNext),
            )
        }
        if (durationMs > 0L) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .clip(CircleShape)
                    .background(fg.copy(alpha = 0.14f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(frac)
                        .clip(CircleShape)
                        .background(accent),
                )
            }
        }
    }
}
