package com.redline.os.feature.media

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.redline.os.core.model.LyricsAnimationStyle
import com.redline.os.core.model.MediaUiState
import com.redline.os.core.ui.theme.GlassTopReflection
import com.redline.os.core.ui.theme.LocalRedLineColors
import com.redline.os.core.ui.theme.redLineGlassCard
import com.redline.os.core.ui.theme.redLineGlassChip
import com.redline.os.core.ui.theme.redLineGlassControl
import com.redline.os.core.ui.theme.redLineHudPill
import com.redline.os.feature.cockpit.TacticalSlider
import java.util.Calendar
import java.util.Locale

/**
 * Full-screen Liquid Glass Expanded Now Playing Theater:
 * - Left pane: large album art inside live ReactiveVisualizerHalo + full gestures + transport
 * - Right pane: spacious live synced lyrics with smooth top/bottom gradient edge fades
 * - Top bar: source pill, Color Sync toggle, Crossfade, Sleep Timer, Gesture Guide `?`, and Close
 */
@Composable
fun ExpandedNowPlayingOverlay(
    media: MediaUiState,
    lyrics: LyricsResult,
    localState: LocalPlayerState,
    glowAccent: Color,
    artColorSyncEnabled: Boolean,
    animationStyle: LyricsAnimationStyle = LyricsAnimationStyle.KINETIC_POP,
    onToggleArtColorSync: () -> Unit,
    onCycleCrossfade: () -> Unit,
    onCycleSleepTimer: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onAdjustVolume: (Boolean) -> Unit,
    onRequestLyrics: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val c = LocalRedLineColors.current
    val effectiveAccent = if (artColorSyncEnabled) glowAccent else c.accent
    var showGestureGuide by remember { mutableStateOf(false) }
    var draggingSeek by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var hasUriError by remember(media.artworkUri) { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val snapBackScope = rememberCoroutineScope()
    var userBrowsing by remember { mutableStateOf(false) }
    var syncOffsetSteps by remember(media.title, media.artist) { mutableIntStateOf(0) } // 1 step = 500ms
    var translationMode by remember { mutableIntStateOf(1) } // 0 = OFF, 1 = EN, 2 = HINGLISH
    var trBoostEnabled by remember { mutableStateOf(false) }
    val effectivePosMs = (media.positionMs + syncOffsetSteps * 500L).coerceAtLeast(0L)
    val isNightDim = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) !in 6..17 }

    val activeIdx = remember(lyrics.syncedLines, effectivePosMs) {
        if (!lyrics.hasSynced) -1
        else {
            val pos = effectivePosMs + 250L
            lyrics.syncedLines.indexOfLast { it.timestampMs <= pos }.coerceAtLeast(0)
        }
    }
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) userBrowsing = true
    }
    LaunchedEffect(userBrowsing, listState.isScrollInProgress) {
        if (userBrowsing && !listState.isScrollInProgress) {
            delay(5_500L)
            userBrowsing = false
            if (activeIdx >= 0 && lyrics.hasSynced) {
                listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
            }
        }
    }
    LaunchedEffect(activeIdx) {
        if (!userBrowsing && activeIdx >= 0 && lyrics.hasSynced) {
            listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
        }
    }
    LaunchedEffect(media.title, media.artist) {
        onRequestLyrics(false)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bgCockpit.copy(alpha = 0.94f))
            .pointerInput(Unit) {
                var accumY = 0f
                detectDragGestures(
                    onDragStart = { accumY = 0f },
                    onDrag = { _, dragAmount ->
                        if (kotlin.math.abs(dragAmount.y) > kotlin.math.abs(dragAmount.x) * 1.4f) {
                            accumY += dragAmount.y
                            if (accumY <= -48f) {
                                onAdjustVolume(true)
                                accumY = 0f
                            } else if (accumY >= 48f) {
                                onAdjustVolume(false)
                                accumY = 0f
                            }
                        }
                    },
                )
            },
    ) {
        // Ambient radial album-art color wash
        Canvas(modifier = Modifier.matchParentSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(effectiveAccent.copy(alpha = 0.30f), Color.Transparent),
                    center = Offset(size.width * 0.28f, size.height * 0.48f),
                    radius = size.maxDimension * 0.72f,
                )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top Utility Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier.redLineHudPill(cornerOverride = 999.dp).padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(if (media.isPlaying) c.success else c.warning, CircleShape),
                        )
                        Text(media.sourceLabel, color = c.textPrimary, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    }

                    // Color Sync toggle
                    Row(
                        modifier = Modifier
                            .redLineGlassChip(active = artColorSyncEnabled, accentColor = glowAccent)
                            .clickable(onClick = onToggleArtColorSync)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = if (artColorSyncEnabled) Color.White else c.textSecondary, modifier = Modifier.size(13.dp))
                        Text("Color Sync", color = if (artColorSyncEnabled) Color.White else c.textPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }

                    // Crossfade chip (local Media3)
                    Box(
                        modifier = Modifier
                            .redLineGlassChip(active = localState.crossfadeSec > 0, accentColor = effectiveAccent)
                            .clickable(onClick = onCycleCrossfade)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = if (localState.crossfadeSec > 0) "Fade ${localState.crossfadeSec}s" else "Gapless",
                            color = if (localState.crossfadeSec > 0) Color.White else c.textPrimary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    // Sleep Timer chip
                    Box(
                        modifier = Modifier
                            .redLineGlassChip(active = localState.sleepTimerMinutes > 0, accentColor = effectiveAccent)
                            .clickable(onClick = onCycleSleepTimer)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = if (localState.sleepTimerMinutes > 0) "Sleep ${localState.sleepTimerMinutes}m" else "Sleep OFF",
                            color = if (localState.sleepTimerMinutes > 0) Color.White else c.textPrimary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .redLineGlassChip(active = showGestureGuide, accentColor = effectiveAccent)
                            .clickable { showGestureGuide = !showGestureGuide }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text("? Gestures", color = if (showGestureGuide) Color.White else c.textPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        modifier = Modifier
                            .redLineGlassChip()
                            .clickable(onClick = onClose)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = c.textPrimary, modifier = Modifier.size(14.dp))
                        Text("Close", color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Main Two-Pane Theater
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Left Pane: Visualizer + Art + Track + Seek + Controls
                Column(
                    modifier = Modifier.weight(0.46f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f, matchHeightConstraintsFirst = true)
                            .pointerInput(Unit) {
                                detectTapGestures(onDoubleTap = { onPlayPause() })
                            }
                            .pointerInput(Unit) {
                                var totalDx = 0f
                                detectDragGestures(
                                    onDragStart = { totalDx = 0f },
                                    onDragEnd = {
                                        if (totalDx <= -70f) onNext()
                                        else if (totalDx >= 70f) onPrev()
                                    },
                                    onDrag = { _, dragAmount ->
                                        if (kotlin.math.abs(dragAmount.x) > kotlin.math.abs(dragAmount.y)) totalDx += dragAmount.x
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        ReactiveVisualizerHalo(
                            isPlaying = media.isPlaying,
                            accent = effectiveAccent,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize(0.76f)
                                .clip(RoundedCornerShape(24.dp))
                                .background(c.bgPanel)
                                .border(1.2.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(24.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            when {
                                media.artworkBitmap != null -> Image(
                                    bitmap = media.artworkBitmap.asImageBitmap(),
                                    contentDescription = media.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                !media.artworkUri.isNullOrBlank() && !hasUriError -> AsyncImage(
                                    model = media.artworkUri,
                                    contentDescription = media.title,
                                    contentScale = ContentScale.Crop,
                                    onError = { hasUriError = true },
                                    modifier = Modifier.fillMaxSize(),
                                )
                                else -> Icon(
                                    Icons.Rounded.LibraryMusic,
                                    contentDescription = null,
                                    tint = effectiveAccent,
                                    modifier = Modifier.size(56.dp),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = media.title,
                            color = c.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, repeatDelayMillis = 1200, velocity = 34.dp),
                        )
                        Text(
                            text = media.artist,
                            color = c.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, repeatDelayMillis = 1400, velocity = 30.dp),
                        )
                    }

                    if (media.durationMs > 0L) {
                        val frac = (media.positionMs.toFloat() / media.durationMs).coerceIn(0f, 1f)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                formatNowMs(if (draggingSeek) (dragFraction * media.durationMs).toLong() else media.positionMs),
                                color = c.textSecondary,
                                fontSize = 10.sp,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                            )
                            TacticalSlider(
                                value = if (draggingSeek) dragFraction else frac,
                                accentColor = effectiveAccent,
                                trackColor = Color.White.copy(alpha = 0.16f),
                                onValueChange = {
                                    draggingSeek = true
                                    dragFraction = it
                                },
                                onValueChangeFinished = {
                                    onSeekTo((dragFraction * media.durationMs).toLong())
                                    draggingSeek = false
                                },
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                formatNowMs(media.durationMs),
                                color = c.textSecondary,
                                fontSize = 10.sp,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.size(38.dp).redLineGlassControl(active = media.shuffleEnabled, accentColor = effectiveAccent, shapeOverride = CircleShape).clickable(onClick = onToggleShuffle),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.Shuffle, null, tint = if (media.shuffleEnabled) Color.White else c.textPrimary, modifier = Modifier.size(18.dp)) }
                        Box(
                            modifier = Modifier.size(48.dp).redLineGlassControl(shapeOverride = CircleShape).clickable(onClick = onPrev),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.SkipPrevious, null, tint = c.textPrimary, modifier = Modifier.size(24.dp)) }
                        Box(
                            modifier = Modifier.size(58.dp).redLineGlassControl(active = true, accentColor = effectiveAccent, shapeOverride = CircleShape).clickable(onClick = onPlayPause),
                            contentAlignment = Alignment.Center,
                        ) { Icon(if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(28.dp)) }
                        Box(
                            modifier = Modifier.size(48.dp).redLineGlassControl(shapeOverride = CircleShape).clickable(onClick = onNext),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.SkipNext, null, tint = c.textPrimary, modifier = Modifier.size(24.dp)) }
                        Box(
                            modifier = Modifier.size(38.dp).redLineGlassControl(active = media.repeatMode > 0, accentColor = effectiveAccent, shapeOverride = CircleShape).clickable(onClick = onCycleRepeat),
                            contentAlignment = Alignment.Center,
                        ) { Icon(if (media.repeatMode == 2) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, null, tint = if (media.repeatMode > 0) Color.White else c.textPrimary, modifier = Modifier.size(18.dp)) }
                    }
                }

                // Right Pane: Large Live Lyrics with Ambient Wash, Offset, Auto-Dim, Kinetic Pop & Tr+
                val ambientWashAlpha = if (media.isPlaying) {
                    val washInf = rememberInfiniteTransition(label = "expLyricsWash")
                    val wa by washInf.animateFloat(
                        initialValue = 0.14f,
                        targetValue = 0.27f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 1280, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse,
                        ),
                        label = "expWashAlpha",
                    )
                    wa
                } else 0.08f
                Box(
                    modifier = Modifier
                        .weight(0.54f)
                        .fillMaxHeight()
                        .redLineGlassCard(cornerOverride = 22.dp),
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    effectiveAccent.copy(alpha = ambientWashAlpha),
                                    effectiveAccent.copy(alpha = ambientWashAlpha * 0.3f),
                                    Color.Transparent,
                                ),
                                center = Offset(size.width * 0.22f, size.height * 0.24f),
                                radius = size.maxDimension * 0.9f,
                            )
                        )
                    }
                    Box(modifier = Modifier.matchParentSize(), contentAlignment = Alignment.TopCenter) { GlassTopReflection() }
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (!lyrics.isLoading && !lyrics.isEmpty) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val modeLabel = when (translationMode) {
                                    1 -> "EN"
                                    2 -> "HINGLISH"
                                    else -> "OFF"
                                }
                                Text(
                                    text = if (lyrics.hasSynced) "SYNCED LYRICS" else "LYRICS",
                                    color = effectiveAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.2.sp,
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (lyrics.hasSynced) {
                                        val offsetLabel = if (syncOffsetSteps == 0) "0.0s"
                                        else String.format(Locale.US, "%+.1fs", syncOffsetSteps * 0.5f)
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(if (syncOffsetSteps != 0) effectiveAccent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f))
                                                .border(
                                                    1.dp,
                                                    if (syncOffsetSteps != 0) effectiveAccent.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.18f),
                                                    RoundedCornerShape(999.dp),
                                                ),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                "−",
                                                color = c.textPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Black,
                                                modifier = Modifier
                                                    .clickable { syncOffsetSteps = (syncOffsetSteps - 1).coerceAtLeast(-10) }
                                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                            Text(
                                                offsetLabel,
                                                color = if (syncOffsetSteps != 0) effectiveAccent else c.textSecondary,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .clickable { syncOffsetSteps = 0 }
                                                    .padding(horizontal = 2.dp, vertical = 3.dp),
                                            )
                                            Text(
                                                "+",
                                                color = c.textPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Black,
                                                modifier = Modifier
                                                    .clickable { syncOffsetSteps = (syncOffsetSteps + 1).coerceAtMost(10) }
                                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                    if (translationMode > 0) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(if (trBoostEnabled) effectiveAccent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.09f))
                                                .border(
                                                    1.dp,
                                                    if (trBoostEnabled) effectiveAccent.copy(alpha = 0.80f) else Color.White.copy(alpha = 0.20f),
                                                    RoundedCornerShape(999.dp),
                                                )
                                                .clickable { trBoostEnabled = !trBoostEnabled }
                                                .padding(horizontal = 8.dp, vertical = 3.5.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text("Tr+", color = if (trBoostEnabled) Color.White else c.textSecondary, fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                                        }
                                    }
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(if (translationMode > 0) effectiveAccent.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.12f))
                                            .border(
                                                1.dp,
                                                if (translationMode > 0) effectiveAccent.copy(alpha = 0.78f) else Color.White.copy(alpha = 0.24f),
                                                RoundedCornerShape(999.dp),
                                            )
                                            .clickable { translationMode = (translationMode + 1) % 3 }
                                            .padding(horizontal = 9.dp, vertical = 3.5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Icon(Icons.Rounded.Translate, null, tint = if (translationMode > 0) effectiveAccent else c.textSecondary, modifier = Modifier.size(11.dp))
                                        Text(modeLabel, color = if (translationMode > 0) Color.White else c.textSecondary, fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                                    }
                                }
                            }
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when {
                                lyrics.hasSynced -> {
                                    LazyColumn(
                                        state = listState,
                                        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        itemsIndexed(lyrics.syncedLines, key = { idx, l -> "exp_${idx}_${l.timestampMs}" }) { idx, line ->
                                            val isCur = idx == activeIdx
                                            val dist = kotlin.math.abs(idx - activeIdx)
                                            val targetAlpha = when {
                                                isCur -> 1f
                                                dist == 1 -> if (isNightDim) 0.42f else 0.56f
                                                dist == 2 -> if (isNightDim) 0.20f else 0.32f
                                                else -> if (isNightDim) 0.10f else 0.18f
                                            }
                                            val animAlpha by animateFloatAsState(
                                                targetValue = targetAlpha,
                                                animationSpec = tween(if (animationStyle == LyricsAnimationStyle.MINIMAL_FADE) 420 else 300, easing = FastOutSlowInEasing),
                                                label = "expAlpha",
                                            )
                                            val animScale by animateFloatAsState(
                                                targetValue = when {
                                                    animationStyle == LyricsAnimationStyle.MINIMAL_FADE -> 1f
                                                    isCur && animationStyle == LyricsAnimationStyle.KINETIC_POP -> 1.05f
                                                    isCur -> 1.02f
                                                    else -> 0.96f
                                                },
                                                animationSpec = spring(dampingRatio = 0.58f, stiffness = 360f),
                                                label = "expScale",
                                            )
                                            val animOffsetX by animateFloatAsState(
                                                targetValue = if (animationStyle == LyricsAnimationStyle.KINETIC_POP && !isCur) {
                                                    if (idx > activeIdx) 12f else -6f
                                                } else 0f,
                                                animationSpec = spring(dampingRatio = 0.58f, stiffness = 360f),
                                                label = "expBounceX",
                                            )
                                            val animOffsetY by animateFloatAsState(
                                                targetValue = if (animationStyle == LyricsAnimationStyle.FLOAT_GLIDE && !isCur) {
                                                    if (idx > activeIdx) 14f else -10f
                                                } else 0f,
                                                animationSpec = spring(dampingRatio = 0.68f, stiffness = 260f),
                                                label = "expGlideY",
                                            )
                                            val animTiltX by animateFloatAsState(
                                                targetValue = if (animationStyle == LyricsAnimationStyle.TILT_3D && !isCur) {
                                                    if (idx > activeIdx) -24f else 18f
                                                } else 0f,
                                                animationSpec = spring(dampingRatio = 0.70f, stiffness = 300f),
                                                label = "expTiltX",
                                            )
                                            val nextTs = lyrics.syncedLines.getOrNull(idx + 1)?.timestampMs ?: (line.timestampMs + 3500L)
                                            val lineSpan = (nextTs - line.timestampMs).coerceAtLeast(800L)
                                            val lineProg = if (isCur) {
                                                ((effectivePosMs - line.timestampMs).toFloat() / lineSpan).coerceIn(0f, 1f)
                                            } else 0f
                                            val shownLineText = if (isCur && animationStyle == LyricsAnimationStyle.TYPEWRITER && line.text.isNotEmpty()) {
                                                val chars = (line.text.length * (lineProg * 1.18f).coerceIn(0.08f, 1f))
                                                    .toInt().coerceIn(1, line.text.length)
                                                line.text.substring(0, chars)
                                            } else line.text
                                            val translated = when (translationMode) {
                                                1 -> line.translatedText
                                                2 -> line.hinglishText ?: line.translatedText
                                                else -> null
                                            }
                                            val trBoost = if (trBoostEnabled) 3f else 0f
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .graphicsLayer {
                                                        alpha = animAlpha
                                                        scaleX = animScale
                                                        scaleY = animScale
                                                        translationX = animOffsetX
                                                        translationY = animOffsetY
                                                        rotationX = animTiltX
                                                        cameraDistance = 12f * density
                                                        transformOrigin = TransformOrigin(0f, 0.5f)
                                                    }
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        userBrowsing = false
                                                        onSeekTo(line.timestampMs)
                                                    }
                                                    .padding(vertical = 3.dp),
                                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                            ) {
                                                Text(
                                                    text = shownLineText,
                                                    color = if (isCur) Color.White else c.textSecondary,
                                                    fontSize = if (isCur) 21.sp else 15.sp,
                                                    fontWeight = if (isCur) FontWeight.Black else FontWeight.SemiBold,
                                                    lineHeight = if (isCur) 26.sp else 20.sp,
                                                    style = if (isCur) {
                                                        TextStyle(
                                                            shadow = androidx.compose.ui.graphics.Shadow(
                                                                color = effectiveAccent.copy(alpha = 0.72f),
                                                                offset = Offset(0f, 0f),
                                                                blurRadius = 18f,
                                                            )
                                                        )
                                                    } else TextStyle.Default,
                                                )
                                                if (!translated.isNullOrBlank()) {
                                                    Text(
                                                        text = translated,
                                                        color = if (isCur) Color(0xFFBAE6FD) else c.textSecondary,
                                                        fontSize = ((if (isCur) 13.5f else 11.5f) + trBoost).sp,
                                                        fontStyle = FontStyle.Italic,
                                                        fontWeight = if (isCur) FontWeight.Medium else FontWeight.Normal,
                                                        lineHeight = ((if (isCur) 17.5f else 15.5f) + trBoost).sp,
                                                    )
                                                }
                                                if (isCur) {
                                                    Box(
                                                        modifier = Modifier
                                                            .padding(top = 2.dp)
                                                            .fillMaxWidth(0.68f)
                                                            .height(2.5.dp)
                                                            .clip(CircleShape)
                                                            .background(Color.White.copy(alpha = 0.16f)),
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxHeight()
                                                                .fillMaxWidth(lineProg)
                                                                .clip(CircleShape)
                                                                .background(
                                                                    Brush.horizontalGradient(
                                                                        listOf(effectiveAccent.copy(alpha = 0.72f), Color.White)
                                                                    )
                                                                ),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .fillMaxWidth()
                                            .height(24.dp)
                                            .background(Brush.verticalGradient(listOf(c.bgPanel.copy(alpha = 0.85f), Color.Transparent))),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .height(34.dp)
                                            .background(Brush.verticalGradient(listOf(Color.Transparent, c.bgPanel.copy(alpha = 0.85f)))),
                                    )
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = userBrowsing && activeIdx >= 0,
                                        enter = fadeIn(),
                                        exit = fadeOut(),
                                        modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 14.dp, end = 16.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .redLineGlassChip(active = true, accentColor = effectiveAccent)
                                                .clickable {
                                                    userBrowsing = false
                                                    snapBackScope.launch {
                                                        listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
                                                    }
                                                }
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                        ) {
                                            Text("↻ Sync Back", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Black)
                                        }
                                    }
                                }
                                lyrics.hasPlain -> {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        itemsIndexed(lyrics.plainLines, key = { idx, _ -> "exp_p_$idx" }) { idx, line ->
                                            val tr = when (translationMode) {
                                                1 -> lyrics.plainTranslations.getOrNull(idx)
                                                2 -> lyrics.plainHinglish.getOrNull(idx)?.takeIf { it.isNotBlank() }
                                                    ?: lyrics.plainTranslations.getOrNull(idx)
                                                else -> null
                                            }
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(line, color = c.textPrimary, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
                                                if (!tr.isNullOrBlank()) {
                                                    val plainTrSp = if (trBoostEnabled) 15.sp else 12.5.sp
                                                    val plainTrLh = if (trBoostEnabled) 20.sp else 16.5.sp
                                                    Text(tr, color = Color(0xFFBAE6FD).copy(alpha = 0.85f), fontSize = plainTrSp, fontStyle = FontStyle.Italic, lineHeight = plainTrLh)
                                                }
                                            }
                                        }
                                    }
                                }
                                else -> {
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(24.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = effectiveAccent.copy(alpha = 0.85f), modifier = Modifier.size(34.dp))
                                        Text(
                                            text = if (lyrics.isLoading) "Syncing live lyrics..." else (lyrics.error ?: "No lyrics available for this track"),
                                            color = c.textSecondary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Compact Gesture Guide Overlay
        AnimatedVisibility(
            visible = showGestureGuide,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 56.dp, end = 22.dp),
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 260.dp)
                    .redLineGlassCard(cornerOverride = 18.dp, accentRim = effectiveAccent)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("GESTURE CONTROLS", color = effectiveAccent, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                Text("• Swipe Art Left / Right → Next / Prev", color = c.textPrimary, fontSize = 11.sp)
                Text("• Double-Tap Art → Play / Pause", color = c.textPrimary, fontSize = 11.sp)
                Text("• Swipe Screen Up / Down → Volume", color = c.textPrimary, fontSize = 11.sp)
                Text("• Tap Any Lyric Line → Seek Directly", color = c.textPrimary, fontSize = 11.sp)
            }
        }
    }
}

private fun formatNowMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%d:%02d", totalSec / 60L, totalSec % 60L)
}
