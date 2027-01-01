package com.redline.os.feature.media

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.redline.os.core.model.MediaUiState
import java.util.Locale

private enum class HorizonTheaterTab { LYRICS, QUEUE }

/**
 * Full-screen Horizon Blueprint OS CAD Theater for Now Playing:
 * - Drafting grid canvas + corner caliper ticks + monospace revision strip
 * - Left pane: wireframe album frame with double-tap play/pause, swipe skip & swipe volume
 * - Right pane: switchable [ LYRICS ] (Hinglish-first) & [ QUEUE ] (full playlist)
 */
@Composable
internal fun HorizonExpandedNowPlaying(
    media: MediaUiState,
    lyrics: LyricsResult,
    localState: LocalPlayerState,
    accent: Color,
    isDaylight: Boolean,
    onCycleCrossfade: () -> Unit,
    onCycleSleepTimer: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSkipQueueItem: (Long) -> Unit,
    onAdjustVolume: (Boolean) -> Unit,
    onRequestLyrics: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val bg = if (isDaylight) Color(0xFFEAF0F7) else Color(0xFF0A111A)
    val panel = if (isDaylight) Color(0xFFF6F9FC) else Color(0xFF101926)
    val disc = if (isDaylight) Color(0xFFE2EBF6) else Color(0xFF0D1522)
    val ink = if (isDaylight) Color(0xFF0D1726) else Color(0xFFE6EEF7)
    val muted = ink.copy(alpha = 0.56f)
    val lineSoft = ink.copy(alpha = if (isDaylight) 0.24f else 0.28f)
    val lineDim = ink.copy(alpha = if (isDaylight) 0.08f else 0.09f)
    val amber = if (isDaylight) Color(0xFFB45309) else Color(0xFFF59E0B)
    val cyan = Color(0xFF38BDF8)

    val useLocal = localState.isPlaying || (localState.currentTrack != null && !media.isPlaying)
    val effTitle = if (useLocal) localState.currentTrack?.title ?: media.title else media.title
    val effArtist = if (useLocal) localState.currentTrack?.artist ?: media.artist else media.artist
    val effPlaying = if (useLocal) localState.isPlaying else media.isPlaying
    val effPosMs = if (useLocal) localState.positionMs else media.positionMs
    val effDurMs = (if (useLocal) localState.durationMs else media.durationMs).coerceAtLeast(0L)

    var rightTab by remember { mutableStateOf(HorizonTheaterTab.LYRICS) }
    var hasUriError by remember(media.artworkUri) { mutableStateOf(false) }
    var draggingSeek by remember { mutableStateOf(false) }
    var dragFrac by remember { mutableFloatStateOf(0f) }

    val lyricsListState = rememberLazyListState()
    val queueListState = rememberLazyListState()
    val outRoute = remember(media.packageName, media.isPlaying) { AudioOutputHelper.currentRoute(context) }

    val activeLyricIdx = remember(lyrics.syncedLines, effPosMs) {
        if (!lyrics.hasSynced) -1
        else lyrics.syncedLines.indexOfLast { it.timestampMs <= effPosMs + 250L }.coerceAtLeast(0)
    }
    var hinglishSynced by remember(effTitle, effArtist) { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(effTitle, effArtist, lyrics.syncedLines.size) {
        onRequestLyrics(false)
        if (lyrics.hasSynced) {
            hinglishSynced = HinglishLyricsTranslator.toHinglish(
                cacheKey = "${effTitle}|${effArtist}|theater",
                lines = lyrics.syncedLines.map { it.text },
            )
        }
    }
    LaunchedEffect(activeLyricIdx, rightTab) {
        if (rightTab == HorizonTheaterTab.LYRICS && activeLyricIdx >= 0 && lyrics.hasSynced) {
            lyricsListState.animateScrollToItem((activeLyricIdx - 2).coerceAtLeast(0))
        }
    }
    val activeQueueIdx = remember(media.queue) { media.queue.indexOfFirst { it.isCurrent } }
    LaunchedEffect(rightTab, activeQueueIdx) {
        if (rightTab == HorizonTheaterTab.QUEUE && activeQueueIdx > 1) {
            queueListState.scrollToItem((activeQueueIdx - 1).coerceAtLeast(0))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .pointerInput(Unit) {
                var accumY = 0f
                detectDragGestures(
                    onDragStart = { accumY = 0f },
                    onDrag = { _, drag ->
                        if (kotlin.math.abs(drag.y) > kotlin.math.abs(drag.x) * 1.4f) {
                            accumY += drag.y
                            if (accumY <= -46f) {
                                onAdjustVolume(true); accumY = 0f
                            } else if (accumY >= 46f) {
                                onAdjustVolume(false); accumY = 0f
                            }
                        }
                    },
                )
            },
    ) {
        // Drafting grid background + corner registration ticks
        Canvas(modifier = Modifier.matchParentSize()) {
            val step = 30.dp.toPx()
            var x = 0f
            while (x < size.width) {
                drawLine(lineDim, Offset(x, 0f), Offset(x, size.height), 1f)
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(lineDim, Offset(0f, y), Offset(size.width, y), 1f)
                y += step
            }
            val p = 12.dp.toPx()
            val arm = 18.dp.toPx()
            val t = 1.8.dp.toPx()
            drawLine(accent, Offset(p, p), Offset(p + arm, p), t)
            drawLine(accent, Offset(p, p), Offset(p, p + arm), t)
            drawLine(accent, Offset(size.width - p, p), Offset(size.width - p - arm, p), t)
            drawLine(accent, Offset(size.width - p, p), Offset(size.width - p, p + arm), t)
            drawLine(accent, Offset(p, size.height - p), Offset(p + arm, size.height - p), t)
            drawLine(accent, Offset(p, size.height - p), Offset(p, size.height - p - arm), t)
            drawLine(accent, Offset(size.width - p, size.height - p), Offset(size.width - p - arm, size.height - p), t)
            drawLine(accent, Offset(size.width - p, size.height - p), Offset(size.width - p, size.height - p - arm), t)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top Revision / Utility Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "HORIZON // NOW PLAYING",
                        color = amber,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.2.sp,
                    )
                    Text(
                        "[ ${if (useLocal) "LOCAL" else media.sourceLabel} ]",
                        color = if (effPlaying) Color(0xFF34D399) else muted,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                    )
                    HorizonTheaterChip(
                        label = if (outRoute.isBluetooth) "BT: ${outRoute.label.take(10)}" else "OUTPUT",
                        active = outRoute.isBluetooth,
                        accent = cyan,
                        ink = ink,
                        disc = disc,
                        line = lineSoft,
                    ) { AudioOutputHelper.openOutputSwitcher(context) }
                    HorizonTheaterChip(
                        label = if (localState.crossfadeSec > 0) "FADE ${localState.crossfadeSec}S" else "GAPLESS",
                        active = localState.crossfadeSec > 0,
                        accent = accent,
                        ink = ink,
                        disc = disc,
                        line = lineSoft,
                        onClick = onCycleCrossfade,
                    )
                    HorizonTheaterChip(
                        label = if (localState.sleepTimerMinutes > 0) "SLEEP ${localState.sleepTimerMinutes}M" else "SLEEP OFF",
                        active = localState.sleepTimerMinutes > 0,
                        accent = accent,
                        ink = ink,
                        disc = disc,
                        line = lineSoft,
                        onClick = onCycleSleepTimer,
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(disc)
                        .border(1.dp, lineSoft, RoundedCornerShape(6.dp))
                        .clickable(onClick = onClose)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = ink, modifier = Modifier.size(13.dp))
                    Text("CLOSE", color = ink, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black)
                }
            }

            // Main Split Console
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // LEFT: Wireframe Art Frame + Title + Hairline Scrub Bar + CAD Transport
                Column(
                    modifier = Modifier
                        .weight(0.43f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(10.dp))
                        .background(panel)
                        .border(1.dp, lineSoft, RoundedCornerShape(10.dp))
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f, matchHeightConstraintsFirst = true)
                            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { onPlayPause() }) }
                            .pointerInput(Unit) {
                                var totalDx = 0f
                                detectDragGestures(
                                    onDragStart = { totalDx = 0f },
                                    onDragEnd = {
                                        if (totalDx <= -60f) onNext()
                                        else if (totalDx >= 60f) onPrev()
                                    },
                                    onDrag = { _, d ->
                                        if (kotlin.math.abs(d.x) > kotlin.math.abs(d.y)) totalDx += d.x
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(lineSoft, radius = size.minDimension * 0.49f, style = Stroke(1.dp.toPx()))
                            drawCircle(lineDim, radius = size.minDimension * 0.44f, style = Stroke(1.dp.toPx()))
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize(0.78f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(disc)
                                .border(1.2.dp, accent.copy(alpha = 0.72f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            when {
                                media.artworkBitmap != null -> Image(
                                    bitmap = media.artworkBitmap.asImageBitmap(),
                                    contentDescription = effTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                !media.artworkUri.isNullOrBlank() && !hasUriError -> AsyncImage(
                                    model = media.artworkUri,
                                    contentDescription = effTitle,
                                    contentScale = ContentScale.Crop,
                                    onError = { hasUriError = true },
                                    modifier = Modifier.fillMaxSize(),
                                )
                                else -> Icon(Icons.Rounded.LibraryMusic, null, tint = accent, modifier = Modifier.size(48.dp))
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            effTitle.ifBlank { "NO TRACK" }.uppercase(Locale.US),
                            color = ink,
                            fontSize = 15.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, velocity = 34.dp),
                        )
                        Text(
                            effArtist.ifBlank { "UNKNOWN ARTIST" }.uppercase(Locale.US),
                            color = muted,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, velocity = 28.dp),
                        )
                    }

                    // Hairline GPU Scrub Bar
                    val frac = if (draggingSeek) dragFrac else if (effDurMs > 0L) (effPosMs.toFloat() / effDurMs).coerceIn(0f, 1f) else 0f
                    Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(16.dp)
                                .pointerInput(effDurMs) {
                                    if (effDurMs <= 0L) return@pointerInput
                                    detectTapGestures { off -> onSeekTo(((off.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f) * effDurMs).toLong()) }
                                }
                                .pointerInput(effDurMs) {
                                    if (effDurMs <= 0L) return@pointerInput
                                    detectHorizontalDragGestures(
                                        onDragStart = { off ->
                                            draggingSeek = true
                                            dragFrac = (off.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                        },
                                        onHorizontalDrag = { ch, _ ->
                                            ch.consume()
                                            dragFrac = (ch.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                        },
                                        onDragCancel = { draggingSeek = false },
                                        onDragEnd = {
                                            onSeekTo((dragFrac * effDurMs).toLong())
                                            draggingSeek = false
                                        },
                                    )
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(modifier = Modifier.fillMaxWidth().height(if (draggingSeek) 4.dp else 2.5.dp).background(lineDim)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            scaleX = frac.coerceIn(0f, 1f)
                                            transformOrigin = TransformOrigin(0f, 0.5f)
                                        }
                                        .background(if (draggingSeek) accent else ink),
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(formatTheaterMs(if (draggingSeek) (dragFrac * effDurMs).toLong() else effPosMs), color = if (draggingSeek) accent else muted, fontSize = 9.sp, fontFamily = FontFamily.Monospace, style = TextStyle(fontFeatureSettings = "tnum"))
                            Text(formatTheaterMs(effDurMs), color = muted, fontSize = 9.sp, fontFamily = FontFamily.Monospace, style = TextStyle(fontFeatureSettings = "tnum"))
                        }
                    }

                    // Square-Edged CAD Transport Controls
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(6.dp)).background(if (media.shuffleEnabled) accent.copy(alpha = 0.22f) else disc).border(1.dp, if (media.shuffleEnabled) accent else lineSoft, RoundedCornerShape(6.dp)).clickable(onClick = onToggleShuffle), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Shuffle, "Shuffle", tint = if (media.shuffleEnabled) accent else ink, modifier = Modifier.size(16.dp))
                        }
                        Box(modifier = Modifier.size(44.dp).clip(RoundedCornerShape(6.dp)).background(disc).border(1.dp, lineSoft, RoundedCornerShape(6.dp)).clickable(onClick = onPrev), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.SkipPrevious, "Previous", tint = ink, modifier = Modifier.size(22.dp))
                        }
                        Box(modifier = Modifier.size(52.dp).clip(RoundedCornerShape(6.dp)).background(accent.copy(alpha = 0.22f)).border(1.5.dp, accent, RoundedCornerShape(6.dp)).clickable(onClick = onPlayPause), contentAlignment = Alignment.Center) {
                            Icon(if (effPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pause", tint = ink, modifier = Modifier.size(26.dp))
                        }
                        Box(modifier = Modifier.size(44.dp).clip(RoundedCornerShape(6.dp)).background(disc).border(1.dp, lineSoft, RoundedCornerShape(6.dp)).clickable(onClick = onNext), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.SkipNext, "Next", tint = ink, modifier = Modifier.size(22.dp))
                        }
                        Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(6.dp)).background(if (media.repeatMode > 0) accent.copy(alpha = 0.22f) else disc).border(1.dp, if (media.repeatMode > 0) accent else lineSoft, RoundedCornerShape(6.dp)).clickable(onClick = onCycleRepeat), contentAlignment = Alignment.Center) {
                            Icon(if (media.repeatMode == 2) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, "Repeat", tint = if (media.repeatMode > 0) accent else ink, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                // RIGHT: [ LYRICS ] | [ QUEUE ] Blueprint Console
                Column(
                    modifier = Modifier
                        .weight(0.57f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(10.dp))
                        .background(panel)
                        .border(1.dp, lineSoft, RoundedCornerShape(10.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            HorizonTheaterChip(
                                label = "LYRICS",
                                active = rightTab == HorizonTheaterTab.LYRICS,
                                accent = accent,
                                ink = ink,
                                disc = disc,
                                line = lineSoft,
                            ) { rightTab = HorizonTheaterTab.LYRICS }
                            HorizonTheaterChip(
                                label = if (media.queue.isNotEmpty()) "QUEUE (${media.queue.size})" else "QUEUE",
                                active = rightTab == HorizonTheaterTab.QUEUE,
                                accent = amber,
                                ink = ink,
                                disc = disc,
                                line = lineSoft,
                            ) { rightTab = HorizonTheaterTab.QUEUE }
                        }
                        Text(
                            text = if (rightTab == HorizonTheaterTab.LYRICS) "HINGLISH SYNC" else media.queueTitle.ifBlank { "ACTIVE PLAYLIST" }.uppercase(Locale.US),
                            color = muted,
                            fontSize = 8.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(lineDim))

                    when (rightTab) {
                        HorizonTheaterTab.LYRICS -> {
                            when {
                                lyrics.hasSynced -> LazyColumn(
                                    state = lyricsListState,
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    itemsIndexed(lyrics.syncedLines, key = { i, l -> "ht_${i}_${l.timestampMs}" }) { i, line ->
                                        val isCur = i == activeLyricIdx
                                        val subText = hinglishSynced.getOrNull(i)?.takeIf { it.isNotBlank() && it != line.text }
                                            ?: line.hinglishText ?: line.translatedText
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(if (isCur) accent.copy(alpha = 0.14f) else Color.Transparent)
                                                .border(
                                                    width = if (isCur) 1.dp else 0.dp,
                                                    color = if (isCur) accent.copy(alpha = 0.72f) else Color.Transparent,
                                                    shape = RoundedCornerShape(6.dp),
                                                )
                                                .clickable { onSeekTo(line.timestampMs) }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = line.text,
                                                color = if (isCur) ink else muted,
                                                fontSize = if (isCur) 16.sp else 12.5.sp,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = if (isCur) FontWeight.Black else FontWeight.SemiBold,
                                            )
                                            if (!subText.isNullOrBlank()) {
                                                Text(
                                                    text = subText,
                                                    color = if (isCur) cyan else muted.copy(alpha = 0.75f),
                                                    fontSize = if (isCur) 11.5.sp else 10.sp,
                                                    fontStyle = FontStyle.Italic,
                                                )
                                            }
                                        }
                                    }
                                }
                                lyrics.hasPlain -> LazyColumn(
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    itemsIndexed(lyrics.plainLines, key = { i, _ -> "htp_$i" }) { _, line ->
                                        Text(line, color = ink, fontSize = 13.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium)
                                    }
                                }
                                else -> Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Text(
                                        if (lyrics.isLoading) "[ SYNCING LYRICS... ]" else "[ ${lyrics.error ?: "NO LYRICS FOUND"} ]",
                                        color = muted,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        HorizonTheaterTab.QUEUE -> {
                            if (media.queue.isEmpty()) {
                                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Text("[ ACTIVE PLAYER EXPOSED NO QUEUE ]", color = muted, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                LazyColumn(
                                    state = queueListState,
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    itemsIndexed(media.queue, key = { idx, q -> "htq_${q.id}_$idx" }) { idx, q ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(if (q.isCurrent) amber.copy(alpha = 0.18f) else disc)
                                                .border(0.8.dp, if (q.isCurrent) amber else lineSoft.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                                .clickable { onSkipQueueItem(q.id) }
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            if (q.isCurrent) {
                                                Icon(Icons.Rounded.PlayArrow, null, tint = amber, modifier = Modifier.size(14.dp))
                                            } else {
                                                Text("${idx + 1}", color = muted, fontSize = 9.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.widthIn(min = 20.dp))
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(q.title.uppercase(Locale.US), color = ink, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, fontWeight = if (q.isCurrent) FontWeight.Black else FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(q.subtitle, color = muted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    }
}

@Composable
private fun HorizonTheaterChip(
    label: String,
    active: Boolean,
    accent: Color,
    ink: Color,
    disc: Color,
    line: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(if (active) accent.copy(alpha = 0.20f) else disc)
            .border(1.dp, if (active) accent else line, RoundedCornerShape(5.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(label, color = if (active) accent else ink, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black)
    }
}

private fun formatTheaterMs(ms: Long): String {
    val sec = (ms / 1000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%d:%02d", sec / 60L, sec % 60L)
}
