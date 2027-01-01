package com.redline.os.feature.cockpit

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.media.AudioManager
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.palette.graphics.Palette
import coil.compose.AsyncImage
import com.redline.os.core.model.LyricsAnimationStyle
import com.redline.os.core.model.LyricsFontSize
import com.redline.os.core.model.MediaUiState
import com.redline.os.core.model.UserPrefs
import com.redline.os.core.util.DevicePerfProfile
import com.redline.os.core.ui.theme.GlassTopReflection
import com.redline.os.core.ui.theme.LocalRedLineBrushes
import com.redline.os.core.ui.theme.LocalRedLineColors
import com.redline.os.core.ui.theme.LocalRedLineUiTokens
import com.redline.os.core.ui.theme.redLineGlassChip
import com.redline.os.core.ui.theme.redLineHudPill
import com.redline.os.feature.media.ReactiveVisualizerHalo
import com.redline.os.feature.media.LyricsResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale


internal enum class MediaDeckView { ART, LYRICS, QUEUE }

@Composable
internal fun MediaDeckPanel(
    modifier: Modifier,
    media: MediaUiState,
    lyrics: LyricsResult,
    prefs: UserPrefs,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSkipQueueItem: (Long) -> Unit,
    onRequestLyrics: (Boolean) -> Unit,
    onOpenApp: () -> Unit,
    onExpand: () -> Unit = {},
    onGlowColor: (Color) -> Unit = {},
) {
    val c = LocalRedLineColors.current
    val context = LocalContext.current
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    fun readVolumePercent(): Int {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        return ((cur * 100f) / max).toInt().coerceIn(0, 100)
    }
    var volumePercent by remember { mutableIntStateOf(readVolumePercent()) }

    DisposableEffect(context, audioManager) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                volumePercent = readVolumePercent()
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter("android.media.VOLUME_CHANGED_ACTION"),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    var hasUriError by remember(media.artworkUri) { mutableStateOf(false) }
    var artGlow by remember { mutableStateOf(c.accent) }
    var deckView by remember { mutableStateOf(MediaDeckView.ART) }
    var draggingSeek by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    // Fetch live mirrored lyrics whenever Lyrics view is active or track changes
    LaunchedEffect(deckView, media.title, media.artist) {
        if (deckView == MediaDeckView.LYRICS) {
            onRequestLyrics(false)
        }
    }

    LaunchedEffect(media.artworkBitmap, c.accent) {
        val bmp = media.artworkBitmap
        if (bmp == null) {
            artGlow = c.accent
            return@LaunchedEffect
        }
        artGlow = withContext(Dispatchers.Default) {
            runCatching {
                val safeBmp = if (bmp.config == Bitmap.Config.HARDWARE) {
                    bmp.copy(Bitmap.Config.ARGB_8888, false)
                } else bmp
                // Downscale to 48x48 first -> 10x faster Palette extraction & minimal RAM churn
                val tiny = Bitmap.createScaledBitmap(safeBmp, 48, 48, true)
                val palette = Palette.from(tiny).maximumColorCount(8).generate()
                val rgb = palette.getLightVibrantColor(
                    palette.getVibrantColor(palette.getDominantColor(c.accent.toArgb()))
                )
                if (tiny !== safeBmp && tiny !== bmp) tiny.recycle()
                if (safeBmp !== bmp) safeBmp.recycle()
                ensureNeonContrast(Color(rgb), c.accent)
            }.getOrDefault(c.accent)
        }
    }

    val smoothGlow by animateColorAsState(
        targetValue = artGlow,
        animationSpec = tween(550, easing = FastOutSlowInEasing),
        label = "paletteGlow"
    )
    val smoothVolFrac by animateFloatAsState(
        targetValue = volumePercent / 100f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium),
        label = "volFill"
    )
    val showArt = media.artworkBitmap != null || (!media.artworkUri.isNullOrBlank() && !hasUriError)
    val rawProgress = if (media.durationMs > 0L) (media.positionMs.toFloat() / media.durationMs).coerceIn(0f, 1f) else 0f
    val smoothProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "seekSmooth"
    )
    val ui = LocalRedLineUiTokens.current
    val deckBackdrop = remember(showArt, smoothGlow, c.bgPanel, c.surfaceCard, c.secondaryGlow) {
        Brush.verticalGradient(
            colors = if (showArt) {
                listOf(
                    smoothGlow.copy(alpha = 0.22f),
                    c.bgPanel.copy(alpha = 0.88f),
                    c.surfaceCard.copy(alpha = 0.62f),
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.11f),
                    c.bgPanel.copy(alpha = 0.86f),
                    c.secondaryGlow.copy(alpha = 0.10f),
                )
            }
        )
    }

    var gestureBadge by remember { mutableStateOf<String?>(null) }
    var gestureNonce by remember { mutableIntStateOf(0) }
    LaunchedEffect(gestureNonce) {
        if (gestureBadge != null) {
            kotlinx.coroutines.delay(900L)
            gestureBadge = null
        }
    }
    fun showGestureHint(text: String) {
        gestureBadge = text
        gestureNonce++
    }

    val shellShape = RoundedCornerShape(ui.cardCorner)
    Box(
        modifier = modifier
            .padding(
                start = if (prefs.isMapRightFlipped) 10.dp else 6.dp,
                end = if (prefs.isMapRightFlipped) 6.dp else 10.dp,
                top = 8.dp,
                bottom = 8.dp,
            )
            .clip(shellShape)
            .background(deckBackdrop)
            .border(ui.borderWidth, LocalRedLineBrushes.current.cardBorder, shellShape)
            .pointerInput(media.isPlaying) {
                var accumY = 0f
                detectDragGestures(
                    onDragStart = { accumY = 0f },
                    onDrag = { _, dragAmount ->
                        if (kotlin.math.abs(dragAmount.y) > kotlin.math.abs(dragAmount.x) * 1.4f) {
                            accumY += dragAmount.y
                            if (accumY <= -42f) {
                                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0)
                                volumePercent = readVolumePercent()
                                showGestureHint("VOL $volumePercent%")
                                accumY = 0f
                            } else if (accumY >= 42f) {
                                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0)
                                volumePercent = readVolumePercent()
                                showGestureHint("VOL $volumePercent%")
                                accumY = 0f
                            }
                        }
                    }
                )
            }
    ) {
        // Soft ambient radial glow matching album art or accent (idle = subtle static tint)
        Canvas(modifier = Modifier.matchParentSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        smoothGlow.copy(alpha = if (showArt || media.isPlaying) 0.24f else 0.10f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.30f, size.height * 0.42f),
                    radius = size.maxDimension * 0.78f,
                )
            )
        }

        // Top specular glass reflection pinned cleanly inside the rounded shell
        Box(
            modifier = Modifier.matchParentSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            GlassTopReflection()
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Liquid Glass Top Bar: Source Pill | Mode Icons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .height(26.dp)
                        .redLineHudPill(cornerOverride = 999.dp)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(if (media.isPlaying) Color(0xFF22C55E) else Color(0xFFF59E0B), CircleShape)
                    )
                    Text(
                        media.sourceLabel,
                        color = c.textPrimary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                        maxLines = 1
                    )
                }

            Row(
                modifier = Modifier
                    .height(28.dp)
                    .redLineHudPill(cornerOverride = 999.dp)
                    .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DeckModeIcon(
                    icon = Icons.Rounded.Subtitles,
                    desc = "Lyrics",
                    active = deckView == MediaDeckView.LYRICS,
                    accent = c.accent,
                    onClick = {
                        deckView = if (deckView == MediaDeckView.LYRICS) MediaDeckView.ART else MediaDeckView.LYRICS
                    }
                )
                DeckModeIcon(
                    icon = Icons.Rounded.Shuffle,
                    desc = "Shuffle",
                    active = media.shuffleEnabled,
                    accent = c.accent,
                    onClick = onToggleShuffle
                )
                DeckModeIcon(
                    icon = if (media.repeatMode == 2) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    desc = "Repeat",
                    active = media.repeatMode > 0,
                    accent = c.accent,
                    onClick = onCycleRepeat
                )
                DeckModeIcon(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    desc = "Queue",
                    active = deckView == MediaDeckView.QUEUE,
                    accent = c.accent,
                    onClick = {
                        deckView = if (deckView == MediaDeckView.QUEUE) MediaDeckView.ART else MediaDeckView.QUEUE
                    }
                )
                val outRoute = remember(media.packageName, media.isPlaying) {
                    com.redline.os.feature.media.AudioOutputHelper.currentRoute(context)
                }
                DeckModeIcon(
                    icon = Icons.Rounded.BluetoothAudio,
                    desc = "Output: ${outRoute.label}",
                    active = outRoute.isBluetooth,
                    accent = Color(0xFF38BDF8),
                    onClick = { com.redline.os.feature.media.AudioOutputHelper.openOutputSwitcher(context) }
                )
                DeckModeIcon(
                    icon = Icons.Rounded.OpenInFull,
                    desc = "Expand",
                    active = false,
                    accent = c.accent,
                    onClick = onExpand
                )
                Text(
                    "↗",
                    color = c.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenApp)
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }

        // Smooth 3-Mode Hero Stage: ART | SYNCED LYRICS | QUEUE
        AnimatedContent(
            targetState = deckView,
            transitionSpec = {
                (fadeIn(tween(260, easing = FastOutSlowInEasing)) + scaleIn(initialScale = 0.94f, animationSpec = tween(260))) togetherWith
                    (fadeOut(tween(170)) + scaleOut(targetScale = 0.96f, animationSpec = tween(170)))
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
            label = "mediaDeckStage"
        ) { mode ->
            when (mode) {
                MediaDeckView.LYRICS -> {
                    SyncedLyricsStage(
                        media = media,
                        lyrics = lyrics,
                        prefs = prefs,
                        accent = smoothGlow,
                        onSeekTo = onSeekTo,
                        onRetry = { onRequestLyrics(true) }
                    )
                }
                MediaDeckView.QUEUE -> {
                    val queueListState = rememberLazyListState()
                    val activeQueueIdx = remember(media.queue) {
                        media.queue.indexOfFirst { it.isCurrent }
                    }
                    LaunchedEffect(deckView, activeQueueIdx) {
                        if (activeQueueIdx > 1) {
                            queueListState.scrollToItem((activeQueueIdx - 1).coerceAtLeast(0))
                        }
                    }
                    val headerText = remember(media.queueTitle, media.queue.size) {
                        val titlePart = media.queueTitle.takeIf { it.isNotBlank() }?.uppercase() ?: "UP NEXT"
                        if (media.queue.isEmpty()) titlePart else "$titlePart • ${media.queue.size}"
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 6.dp)
                            .background(c.bgCockpit.copy(alpha = 0.52f), RoundedCornerShape(16.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                headerText,
                                color = c.textSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (activeQueueIdx >= 0) {
                                Text(
                                    "${activeQueueIdx + 1}/${media.queue.size}",
                                    color = c.accent,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (media.queue.isEmpty()) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("Active player did not expose a queue.", color = c.textSecondary, fontSize = 11.sp)
                                Text(
                                    "Open App ↗",
                                    color = c.accent,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = onOpenApp)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        } else {
                            LazyColumn(
                                state = queueListState,
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                itemsIndexed(
                                    items = media.queue,
                                    key = { idx, q -> "${q.id}_$idx" }
                                ) { idx, q ->
                                    val rowBg = if (q.isCurrent) c.accent.copy(alpha = 0.22f)
                                        else c.surfaceElevated.copy(alpha = 0.72f)
                                    val rowBorder = if (q.isCurrent) c.accent.copy(alpha = 0.65f)
                                        else Color.Transparent
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(rowBg)
                                            .border(1.dp, rowBorder, RoundedCornerShape(9.dp))
                                            .clickable {
                                                onSkipQueueItem(q.id)
                                                deckView = MediaDeckView.ART
                                            }
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (q.isCurrent) {
                                            Icon(
                                                Icons.Rounded.PlayArrow,
                                                contentDescription = "Playing",
                                                tint = c.accent,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        } else {
                                            Text(
                                                "${idx + 1}",
                                                color = c.textSecondary.copy(alpha = 0.75f),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.widthIn(min = 18.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                q.title,
                                                color = if (q.isCurrent) c.textPrimary else c.textPrimary.copy(alpha = 0.92f),
                                                fontSize = 12.sp,
                                                fontWeight = if (q.isCurrent) FontWeight.ExtraBold else FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                q.subtitle,
                                                color = c.textSecondary,
                                                fontSize = 10.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                item(key = "queue_footer") {
                                    Text(
                                        "All ${media.queue.size} tracks exposed by player",
                                        color = c.textSecondary.copy(alpha = 0.65f),
                                        fontSize = 9.5.sp,
                                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp, start = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                MediaDeckView.ART -> {
                    // Cyber MotoGP Telemetry Stage: Chamfered Art + Live VU Equalizer + Angular Volume
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 6.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Reactive Visualizer Halo + Frosted Album Art Container with Gesture Controls
                            LaunchedEffect(smoothGlow) { onGlowColor(smoothGlow) }
                            Box(
                                modifier = Modifier
                                    .then(
                                        if (showArt) Modifier.fillMaxHeight(0.96f)
                                        else Modifier.fillMaxHeight(0.82f)
                                    )
                                    .aspectRatio(1f, matchHeightConstraintsFirst = true),
                                contentAlignment = Alignment.Center,
                            ) {
                                ReactiveVisualizerHalo(
                                    isPlaying = media.isPlaying,
                                    accent = smoothGlow,
                                    modifier = Modifier.fillMaxSize(),
                                    barCount = 24,
                                )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize(if (showArt) 0.80f else 0.82f)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(
                                        if (showArt) c.bgPanel
                                        else c.surfaceElevated.copy(alpha = 0.56f)
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = c.borderHairline.copy(alpha = if (showArt) 0.34f else 0.24f),
                                        shape = RoundedCornerShape(20.dp)
                                    )
                                    .pointerInput(Unit) {
                                        detectTapGestures(
                                            onTap = { deckView = MediaDeckView.LYRICS },
                                            onDoubleTap = {
                                                onPlayPause()
                                                showGestureHint(if (media.isPlaying) "PAUSED" else "PLAYING")
                                            },
                                            onLongPress = {
                                                deckView = MediaDeckView.LYRICS
                                                showGestureHint("LYRICS")
                                            }
                                        )
                                    }
                                    .pointerInput(Unit) {
                                        var totalDx = 0f
                                        detectDragGestures(
                                            onDragStart = { totalDx = 0f },
                                            onDragEnd = {
                                                if (totalDx <= -70f) {
                                                    onNext()
                                                    showGestureHint("NEXT ⏭")
                                                } else if (totalDx >= 70f) {
                                                    onPrev()
                                                    showGestureHint("⏮ PREV")
                                                }
                                            },
                                            onDrag = { _, dragAmount ->
                                                if (kotlin.math.abs(dragAmount.x) > kotlin.math.abs(dragAmount.y)) {
                                                    totalDx += dragAmount.x
                                                }
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                AnimatedContent(
                                    targetState = media,
                                    contentKey = { it.title + it.artist },
                                    transitionSpec = {
                                        (fadeIn(tween(240)) + scaleIn(initialScale = 0.94f, animationSpec = tween(240))) togetherWith
                                            fadeOut(tween(150))
                                    },
                                    label = "cyberArtCrossfade"
                                ) { targetMedia ->
                                    when {
                                        targetMedia.artworkBitmap != null -> {
                                            Image(
                                                bitmap = targetMedia.artworkBitmap.asImageBitmap(),
                                                contentDescription = "${targetMedia.title} album art",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        !targetMedia.artworkUri.isNullOrBlank() && !hasUriError -> {
                                            AsyncImage(
                                                model = targetMedia.artworkUri,
                                                contentDescription = "${targetMedia.title} album art",
                                                contentScale = ContentScale.Crop,
                                                onError = { hasUriError = true },
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        else -> {
                                            // Sleek idle vinyl disc emblem instead of harsh flat red icon
                                            Box(
                                                modifier = Modifier
                                                    .size(74.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        Brush.radialGradient(
                                                            listOf(
                                                                smoothGlow.copy(alpha = 0.26f),
                                                                c.surfaceElevated.copy(alpha = 0.36f),
                                                            )
                                                        )
                                                    )
                                                    .border(1.dp, c.borderHairline.copy(alpha = 0.32f), CircleShape),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(50.dp)
                                                        .border(0.8.dp, smoothGlow.copy(alpha = 0.32f), CircleShape),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.LibraryMusic,
                                                        contentDescription = null,
                                                        tint = smoothGlow.copy(alpha = 0.90f),
                                                        modifier = Modifier.size(26.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            }

                            // Right Column: Status + EQ + Scrolling Title/Artist + Minimalist Volume Slider
                            Column(
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        if (media.isPlaying) "NOW PLAYING" else "IDLE • PAUSED",
                                        color = if (media.isPlaying) smoothGlow else c.textSecondary,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 1.3.sp
                                    )
                                    CyberEqualizerBars(isPlaying = media.isPlaying, accent = smoothGlow)
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        media.title,
                                        color = c.textPrimary,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1,
                                        modifier = Modifier.basicMarquee(
                                            iterations = Int.MAX_VALUE,
                                            repeatDelayMillis = 1200,
                                            initialDelayMillis = 900,
                                            velocity = 34.dp,
                                        ),
                                    )
                                    Text(
                                        media.artist,
                                        color = c.textSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        modifier = Modifier.basicMarquee(
                                            iterations = Int.MAX_VALUE,
                                            repeatDelayMillis = 1400,
                                            initialDelayMillis = 1100,
                                            velocity = 30.dp,
                                        ),
                                    )
                                }

                                // Minimalist Thin Glass Volume Slider (no bulky - / + pill)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (volumePercent == 0) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = "Volume",
                                        tint = if (volumePercent == 0) c.textSecondary else smoothGlow.copy(alpha = 0.90f),
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable {
                                                val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                                val target = if (volumePercent > 0) 0 else (max * 0.6f).toInt().coerceAtLeast(1)
                                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                                                volumePercent = readVolumePercent()
                                            }
                                    )
                                    TacticalSlider(
                                        value = smoothVolFrac.coerceIn(0f, 1f),
                                        accentColor = smoothGlow,
                                        trackColor = c.textPrimary.copy(alpha = 0.16f),
                                        onValueChange = { frac ->
                                            val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                            val target = (frac * max).toInt().coerceIn(0, max)
                                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                                            volumePercent = ((target * 100f) / max).toInt().coerceIn(0, 100)
                                        },
                                        onValueChangeFinished = {},
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        "$volumePercent%",
                                        color = c.textSecondary,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Black,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sleek Tactical Draggable Seek Bar + Tabular Timestamps
        if (media.durationMs > 0L) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    formatMs(if (draggingSeek) (dragFraction * media.durationMs).toLong() else media.positionMs),
                    color = c.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                TacticalSlider(
                    value = if (draggingSeek) dragFraction else smoothProgress,
                    accentColor = if (showArt) smoothGlow else c.accent,
                    trackColor = c.textPrimary.copy(alpha = 0.14f),
                    onValueChange = {
                        draggingSeek = true
                        dragFraction = it
                    },
                    onValueChangeFinished = {
                        onSeekTo((dragFraction * media.durationMs).toLong())
                        draggingSeek = false
                    },
                    modifier = Modifier.weight(1f)
                )
                Text(
                    formatMs(media.durationMs),
                    color = c.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Seamless Frosted Glass Transport Dock (no harsh red outer box!)
        val playTint = if (showArt) smoothGlow else c.accent
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .redLineHudPill(cornerOverride = 22.dp)
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TransportButton(
                modifier = Modifier.weight(1f).height(46.dp),
                icon = Icons.Rounded.SkipPrevious,
                label = if (media.isPodcast) "-15s" else null,
                bg = c.textPrimary.copy(alpha = 0.08f),
                tint = c.textPrimary,
                isPrimary = false,
                onClick = { if (media.isPodcast) onSeekBy(-15_000L) else onPrev() }
            )
            TransportButton(
                modifier = Modifier.weight(1.35f).height(48.dp),
                icon = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                label = null,
                bg = playTint.copy(alpha = 0.80f),
                tint = Color.White,
                isPrimary = true,
                onClick = onPlayPause
            )
            TransportButton(
                modifier = Modifier.weight(1f).height(46.dp),
                icon = Icons.Rounded.SkipNext,
                label = if (media.isPodcast) "+15s" else null,
                bg = c.textPrimary.copy(alpha = 0.08f),
                tint = c.textPrimary,
                isPrimary = false,
                onClick = { if (media.isPodcast) onSeekBy(15_000L) else onNext() }
            )
        }
        }

        // Transient floating gesture feedback badge (NEXT / PREV / PLAY / VOL %)
        AnimatedVisibility(
            visible = gestureBadge != null,
            enter = fadeIn(tween(150, easing = FastOutSlowInEasing)) + scaleIn(
                initialScale = 0.82f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh)
            ),
            exit = fadeOut(tween(200, easing = FastOutSlowInEasing)) + scaleOut(targetScale = 0.90f, animationSpec = tween(200)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Text(
                text = gestureBadge.orEmpty(),
                color = c.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.4.sp,
                modifier = Modifier
                    .redLineHudPill(cornerOverride = 999.dp, borderAccent = smoothGlow)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

/** Animated 7-bar MotoGP VU Equalizer — allocates zero infinite frame animations while paused! */
@Composable
private fun CyberEqualizerBars(isPlaying: Boolean, accent: Color) {
    val c = LocalRedLineColors.current
    Row(
        modifier = Modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isPlaying) {
            repeat(7) { idx ->
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .fillMaxHeight(0.22f)
                        .background(if (idx % 2 == 0) accent.copy(alpha = 0.65f) else c.textPrimary.copy(alpha = 0.40f))
                )
            }
        } else {
            val inf = rememberInfiniteTransition(label = "cyberEq")
            val freqs = listOf(420, 560, 380, 620, 490, 540, 410)
            freqs.forEachIndexed { idx, dur ->
                val anim by inf.animateFloat(
                    initialValue = 0.22f,
                    targetValue = 1.0f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = dur, delayMillis = idx * 45, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "eqBar$idx"
                )
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .fillMaxHeight(anim)
                        .background(if (idx % 2 == 0) accent else c.textPrimary.copy(alpha = 0.72f))
                )
            }
        }
    }
}

@Composable
private fun DeckModeIcon(
    icon: ImageVector,
    desc: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val c = LocalRedLineColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.84f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "deckIconScale"
    )
    val tint by animateColorAsState(
        targetValue = if (active) accent else c.textSecondary,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "deckIconTint"
    )
    Box(
        modifier = Modifier
            .size(24.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(if (active) accent.copy(alpha = 0.22f) else Color.Transparent)
            .border(
                width = if (active) 1.dp else 0.dp,
                color = if (active) accent.copy(alpha = 0.65f) else Color.Transparent,
                shape = CircleShape,
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(15.dp))
    }
}

@Composable
private fun SyncedLyricsStage(
    media: MediaUiState,
    lyrics: LyricsResult,
    prefs: UserPrefs,
    accent: Color,
    onSeekTo: (Long) -> Unit,
    onRetry: () -> Unit
) {
    val c = LocalRedLineColors.current
    val listState = rememberLazyListState()
    var userBrowsing by remember { mutableStateOf(false) }

    val activeIdx = remember(lyrics.syncedLines, media.positionMs) {
        if (!lyrics.hasSynced) -1
        else {
            val pos = media.positionMs + 250L
            lyrics.syncedLines.indexOfLast { it.timestampMs <= pos }.coerceAtLeast(0)
        }
    }

    // Detect manual scrolling so the rider can preview ahead/behind without fighting auto-scroll
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            userBrowsing = true
        }
    }
    LaunchedEffect(userBrowsing, listState.isScrollInProgress) {
        if (userBrowsing && !listState.isScrollInProgress) {
            kotlinx.coroutines.delay(5_500L)
            userBrowsing = false
            if (activeIdx >= 0 && lyrics.hasSynced) {
                listState.animateScrollToItem((activeIdx - 1).coerceAtLeast(0))
            }
        }
    }
    LaunchedEffect(activeIdx) {
        if (!userBrowsing && activeIdx >= 0 && lyrics.hasSynced) {
            listState.animateScrollToItem((activeIdx - 1).coerceAtLeast(0))
        }
    }

    var translationMode by remember { mutableIntStateOf(1) } // 0 = OFF, 1 = EN, 2 = HINGLISH
    val snapBackScope = rememberCoroutineScope()

    val brushes = LocalRedLineBrushes.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(c.bgPanel.copy(alpha = if (brushes.isDaylight) 0.86f else 0.62f))
            .border(1.dp, c.borderHairline.copy(alpha = if (brushes.isDaylight) 0.56f else 0.18f), RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
        // Slim Lyrics Header: Detected Language Badge + OFF / EN / HINGLISH Cycle Chip
        if (!lyrics.isLoading && !lyrics.isEmpty) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val modeLabel = when (translationMode) {
                    1 -> "EN"
                    2 -> "HINGLISH"
                    else -> "OFF"
                }
                val badgeText = when {
                    lyrics.isTranslating -> "TRANSLATING..."
                    translationMode == 2 && lyrics.hasHinglish -> "HINGLISH"
                    translationMode == 1 && lyrics.hasTranslations && !lyrics.detectedLang.isNullOrBlank() ->
                        "${lyrics.detectedLang.uppercase(Locale.US)} → EN"
                    lyrics.hasSynced -> "SYNCED LYRICS"
                    else -> "LYRICS"
                }
                Text(
                    text = badgeText,
                    color = if (lyrics.isTranslating || translationMode > 0) accent else c.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.2.sp
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (translationMode > 0) accent.copy(alpha = if (brushes.isDaylight) 0.16f else 0.26f) else c.surfaceElevated.copy(alpha = 0.56f))
                        .border(
                            1.dp,
                            if (translationMode > 0) accent.copy(alpha = 0.78f) else c.borderHairline.copy(alpha = 0.42f),
                            RoundedCornerShape(999.dp)
                        )
                        .clickable { translationMode = (translationMode + 1) % 3 }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.Translate,
                        contentDescription = "Cycle translation mode",
                        tint = if (translationMode > 0) accent else c.textSecondary,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        modeLabel,
                        color = if (translationMode > 0) { if (brushes.isDaylight) accent else Color.White } else c.textSecondary,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                lyrics.isLoading -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("SYNCING LYRICS", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(media.title, color = c.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                lyrics.hasSynced -> {
                    // Hoist per-list computations outside itemsIndexed for zero per-line allocation churn
                    val ctx = LocalContext.current
                    val perf = remember(ctx) { DevicePerfProfile.of(ctx) }
                    val animStyle = prefs.lyricsAnimationStyle
                    val activeFontSp = prefs.lyricsFontSize.activeSp.sp
                    val inactiveFontSp = prefs.lyricsFontSize.inactiveSp.sp
                    val trActiveSp = prefs.lyricsFontSize.translationSp.sp
                    val trInactiveSp = (prefs.lyricsFontSize.translationSp - 1f).coerceAtLeast(9.5f).sp
                    val activeLineH = (prefs.lyricsFontSize.activeSp + 4.5f).sp
                    val inactiveLineH = (prefs.lyricsFontSize.inactiveSp + 4f).sp
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(11.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        itemsIndexed(
                            items = lyrics.syncedLines,
                            key = { idx, line -> "${idx}_${line.timestampMs}" }
                        ) { idx, line ->
                            val isActive = idx == activeIdx
                            val distance = kotlin.math.abs(idx - activeIdx)
                            val targetAlpha = when {
                                isActive -> 1f
                                animStyle == LyricsAnimationStyle.MINIMAL_FADE -> 0.48f
                                !prefs.lyricsBlurDepth -> 0.62f
                                distance == 1 -> 0.58f
                                distance == 2 -> 0.30f
                                else -> 0.16f
                            }
                            val blurDp = when {
                                isActive || animStyle == LyricsAnimationStyle.MINIMAL_FADE || !prefs.lyricsBlurDepth || !perf.allowLyricsBlur -> 0.dp
                                animStyle == LyricsAnimationStyle.FLOAT_GLIDE -> when (distance) {
                                    1 -> 1.2.dp
                                    2 -> 2.4.dp
                                    else -> 3.6.dp
                                }
                                distance == 1 -> 0.6.dp
                                distance == 2 -> 1.8.dp
                                else -> 3.dp
                            }
                            val animAlpha by animateFloatAsState(
                                targetValue = targetAlpha,
                                animationSpec = tween(if (animStyle == LyricsAnimationStyle.MINIMAL_FADE) 420 else 320, easing = FastOutSlowInEasing),
                                label = "lyricAlpha"
                            )
                            val targetScale = when {
                                !prefs.lyricsScaleGlow || animStyle == LyricsAnimationStyle.MINIMAL_FADE -> 1f
                                isActive && animStyle == LyricsAnimationStyle.KINETIC_POP -> 1.09f
                                isActive && animStyle == LyricsAnimationStyle.KARAOKE_WIPE -> 1.04f
                                isActive && animStyle == LyricsAnimationStyle.FLOAT_GLIDE -> 1.02f
                                isActive -> 1.06f
                                else -> 0.96f
                            }
                            val animScale by animateFloatAsState(
                                targetValue = targetScale,
                                animationSpec = spring(
                                    dampingRatio = 0.58f,
                                    stiffness = 360f
                                ),
                                label = "lyricScale"
                            )
                            val targetOffsetY = when {
                                animStyle == LyricsAnimationStyle.MINIMAL_FADE -> 0f
                                animStyle == LyricsAnimationStyle.FLOAT_GLIDE -> if (isActive) 0f else if (idx > activeIdx) 14f else -10f
                                !prefs.lyricsSpringSlide -> 0f
                                isActive -> 0f
                                idx > activeIdx -> 6f
                                else -> -4f
                            }
                            val animOffsetY by animateFloatAsState(
                                targetValue = targetOffsetY,
                                animationSpec = spring(
                                    dampingRatio = 0.68f,
                                    stiffness = if (animStyle == LyricsAnimationStyle.FLOAT_GLIDE) 260f else 360f
                                ),
                                label = "lyricSlide"
                            )
                            val targetOffsetX = when (animStyle) {
                                LyricsAnimationStyle.KINETIC_POP -> if (isActive) 0f else if (idx > activeIdx) 12f else -6f
                                else -> 0f
                            }
                            val animOffsetX by animateFloatAsState(
                                targetValue = targetOffsetX,
                                animationSpec = spring(
                                    dampingRatio = 0.58f,
                                    stiffness = 360f
                                ),
                                label = "lyricBounceX"
                            )

                            val animTiltX by animateFloatAsState(
                                targetValue = when {
                                    animStyle == LyricsAnimationStyle.TILT_3D -> if (isActive) 0f else if (idx > activeIdx) -24f else 18f
                                    animStyle == LyricsAnimationStyle.MINIMAL_FADE || !prefs.lyricsTiltFlip -> 0f
                                    isActive -> 0f
                                    idx > activeIdx -> -18f
                                    else -> 14f
                                },
                                animationSpec = spring(dampingRatio = 0.70f, stiffness = 300f),
                                label = "lyricTiltX"
                            )
                            val beatAlpha = if (isActive && prefs.lyricsBeatGlow && media.isPlaying) {
                                val beatInf = rememberInfiniteTransition(label = "lyricBeatGlow")
                                val bp by beatInf.animateFloat(
                                    initialValue = 0.08f,
                                    targetValue = 0.28f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(durationMillis = 620, easing = FastOutSlowInEasing),
                                        repeatMode = RepeatMode.Reverse
                                    ),
                                    label = "lyricBeatAlpha"
                                )
                                bp
                            } else if (isActive && prefs.lyricsScaleGlow) 0.14f else 0f

                            // Compute smooth word-by-word wipe & typewriter reveal progress for active line
                            val nextTs = lyrics.syncedLines.getOrNull(idx + 1)?.timestampMs ?: (line.timestampMs + 3500L)
                            val lineSpan = (nextTs - line.timestampMs).coerceAtLeast(800L)
                            val activeProgress = if (isActive) {
                                ((media.positionMs - line.timestampMs).toFloat() / lineSpan).coerceIn(0f, 1f)
                            } else 1f
                            val useWipe = animStyle == LyricsAnimationStyle.KARAOKE_WIPE || (animStyle != LyricsAnimationStyle.MINIMAL_FADE && prefs.lyricsWipeFill)
                            val useTypewriter = animStyle == LyricsAnimationStyle.TYPEWRITER || (animStyle != LyricsAnimationStyle.MINIMAL_FADE && prefs.lyricsTypewriter)
                            val lineWipe = if (isActive && useWipe) activeProgress else 1f
                            val shownLineText = if (isActive && useTypewriter && line.text.isNotEmpty()) {
                                val chars = (line.text.length * (activeProgress * 1.18f).coerceIn(0.08f, 1f))
                                    .toInt().coerceIn(1, line.text.length)
                                line.text.substring(0, chars)
                            } else line.text

                            val translated = when (translationMode) {
                                1 -> line.translatedText
                                2 -> line.hinglishText ?: line.translatedText
                                else -> null
                            }
                            Row(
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
                                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                                    }
                                    .then(if (blurDp > 0.dp) Modifier.blur(blurDp) else Modifier)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (beatAlpha > 0f) accent.copy(alpha = beatAlpha) else Color.Transparent)
                                    .clickable {
                                        userBrowsing = false
                                        onSeekTo(line.timestampMs)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.5.dp)
                                        .height(if (isActive) { if (!translated.isNullOrBlank()) 42.dp else 28.dp } else 0.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(accent)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Box {
                                        Text(
                                            text = shownLineText,
                                            color = if (isActive) {
                                                if (prefs.lyricsWipeFill) c.textPrimary.copy(alpha = 0.42f) else c.textPrimary
                                            } else c.textPrimary.copy(alpha = 0.78f),
                                            fontSize = if (isActive) activeFontSp else inactiveFontSp,
                                            fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            lineHeight = if (isActive) activeLineH else inactiveLineH,
                                            style = if (isActive) {
                                                TextStyle(
                                                    shadow = androidx.compose.ui.graphics.Shadow(
                                                        color = accent.copy(alpha = if (brushes.isDaylight) 0.28f else 0.68f),
                                                        offset = androidx.compose.ui.geometry.Offset(0f, 0f),
                                                        blurRadius = 14f,
                                                    )
                                                )
                                            } else TextStyle.Default,
                                        )
                                        if (isActive && prefs.lyricsWipeFill) {
                                            Text(
                                                text = shownLineText,
                                                color = c.textPrimary,
                                                fontSize = activeFontSp,
                                                fontWeight = FontWeight.ExtraBold,
                                                lineHeight = activeLineH,
                                                modifier = Modifier.drawWithContent {
                                                    clipRect(right = size.width * lineWipe) {
                                                        this@drawWithContent.drawContent()
                                                    }
                                                }
                                            )
                                        }
                                    }
                                    if (!translated.isNullOrBlank()) {
                                        Text(
                                            text = translated,
                                            color = if (isActive) { if (brushes.isDaylight) c.secondaryGlow else Color(0xFFBAE6FD) } else c.textSecondary,
                                            fontSize = if (isActive) trActiveSp else trInactiveSp,
                                            fontStyle = FontStyle.Italic,
                                            fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                                            lineHeight = (prefs.lyricsFontSize.translationSp + 3.5f).sp
                                        )
                                    }
                                    // Sleek live progress hairline sweeping directly beneath the active lyric line
                                    if (isActive) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .fillMaxWidth(0.72f)
                                                .height(2.dp)
                                                .clip(CircleShape)
                                                .background(c.textSecondary.copy(alpha = 0.24f)),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxHeight()
                                                    .fillMaxWidth(activeProgress.coerceIn(0f, 1f))
                                                    .clip(CircleShape)
                                                    .background(
                                                        Brush.horizontalGradient(
                                                            listOf(accent, c.textPrimary)
                                                        )
                                                    ),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                lyrics.hasPlain -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        itemsIndexed(
                            items = lyrics.plainLines,
                            key = { idx, _ -> "p_$idx" }
                        ) { idx, line ->
                            val tr = when (translationMode) {
                                1 -> lyrics.plainTranslations.getOrNull(idx)
                                2 -> lyrics.plainHinglish.getOrNull(idx)?.takeIf { it.isNotBlank() }
                                    ?: lyrics.plainTranslations.getOrNull(idx)
                                else -> null
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(line, color = c.textPrimary.copy(alpha = 0.92f), fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
                                if (!tr.isNullOrBlank()) {
                                    Text(tr, color = if (brushes.isDaylight) c.secondaryGlow else Color(0xFFBAE6FD).copy(alpha = 0.85f), fontSize = 12.sp, fontStyle = FontStyle.Italic, lineHeight = 16.sp)
                                }
                            }
                        }
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(c.textPrimary.copy(alpha = 0.08f))
                                .border(0.9.dp, c.borderHairline.copy(alpha = 0.48f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
                        }
                        Text(
                            lyrics.error ?: "No synced lyrics available",
                            color = c.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Retry",
                            color = accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(accent.copy(alpha = 0.14f))
                                .clickable(onClick = onRetry)
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }
            // Lightweight top & bottom edge-fade masks (zero offscreen GPU compositing!)
            if (lyrics.hasSynced || lyrics.hasPlain) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(20.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.44f), Color.Transparent)
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(24.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.48f))
                            )
                        )
                )
            }
            // Floating "Sync Back" pill whenever rider manually scrolls away from the active line
            androidx.compose.animation.AnimatedVisibility(
                visible = userBrowsing && lyrics.hasSynced && activeIdx >= 0,
                enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.9f),
                exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.9f),
                modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 6.dp, end = 4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .redLineGlassChip(active = true, accentColor = accent)
                        .clickable {
                            userBrowsing = false
                            snapBackScope.launch {
                                listState.animateScrollToItem((activeIdx - 1).coerceAtLeast(0))
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text("↻ Sync Back", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                }
            }
        }
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", m, s)
}

@Composable
private fun TransportButton(
    modifier: Modifier,
    icon: ImageVector,
    label: String?,
    bg: Color,
    tint: Color,
    isPrimary: Boolean = false,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "transportPress"
    )
    val btnShape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .clip(btnShape)
            .background(
                if (isPrimary) {
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.24f),
                            bg,
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.14f),
                            bg,
                        )
                    )
                }
            )
            .border(
                width = if (isPrimary) 1.2.dp else 0.9.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (isPrimary) 0.56f else 0.24f),
                        Color.White.copy(alpha = if (isPrimary) 0.18f else 0.08f),
                    )
                ),
                shape = btnShape,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (label != null) {
            Text(label, color = tint, fontWeight = FontWeight.Black, fontSize = 15.sp)
        } else {
            AnimatedContent(
                targetState = icon,
                transitionSpec = {
                    (fadeIn(tween(160, easing = FastOutSlowInEasing)) + scaleIn(
                        initialScale = 0.72f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                    )) togetherWith (fadeOut(tween(110, easing = FastOutSlowInEasing)) + scaleOut(
                        targetScale = 0.76f,
                        animationSpec = tween(110)
                    ))
                },
                label = "transportIcon"
            ) { ic ->
                Icon(ic, contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
            }
        }

    }
}

/** Lifts dark Palette colors so text, volume bar & Play button always glow clearly on stealth #07080B decks. */
private fun ensureNeonContrast(raw: Color, fallback: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(raw.toArgb(), hsv)
    if (hsv[1] < 0.12f && hsv[2] < 0.45f) return fallback
    if (hsv[2] < 0.72f) hsv[2] = 0.86f
    if (hsv[1] < 0.35f) hsv[1] = 0.58f
    return Color(android.graphics.Color.HSVToColor(hsv))
}
