package com.redline.os.feature.cockpit

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraManager
import android.text.format.DateFormat
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Earbuds
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.core.model.ActiveTab
import com.redline.os.core.model.BtDeviceType
import com.redline.os.core.model.CockpitTelemetryState
import com.redline.os.core.model.TaskbarShortcut
import com.redline.os.core.model.UserPrefs
import com.redline.os.core.ui.theme.GlassTopReflection
import com.redline.os.core.ui.theme.LocalRedLineBrushes
import com.redline.os.core.ui.theme.LocalRedLineColors
import com.redline.os.core.ui.theme.LocalRedLineUiTokens
import com.redline.os.core.ui.theme.redLineGlassChip
import com.redline.os.core.ui.theme.redLineHudPill
import com.redline.os.feature.calls.IncomingCallState
import com.redline.os.feature.calls.PhoneNotificationToast
import com.redline.os.feature.telemetry.ObdSnapshot
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


@Composable
internal fun OsTaskbar(
    prefs: UserPrefs,
    telemetry: CockpitTelemetryState,
    obdSnapshot: ObdSnapshot,
    incomingCall: IncomingCallState?,
    activeNotification: PhoneNotificationToast?,
    isOverspeed: Boolean,
    isRideAutoPaused: Boolean,
    activeTab: ActiveTab,
    onSelectTab: (ActiveTab) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onAnswerCall: () -> Unit,
    onDeclineCall: () -> Unit,
    onOpenNotification: () -> Unit,
    onDismissNotification: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenDialer: () -> Unit,
    onToggleTorch: () -> Unit,
    onToggleDaylight: () -> Unit,
    onToggleRainLock: () -> Unit,
    onOpenOledHud: () -> Unit,
    onTriggerVoice: () -> Unit,
    onShareBeacon: () -> Unit,
    onDropHazard: () -> Unit,
    onFindFuel: () -> Unit,
    onToggleSettings: () -> Unit,
    onSwitchToHorizon: () -> Unit = {},
    onResetPeakLean: () -> Unit
) {
    val c = LocalRedLineColors.current
    val ui = LocalRedLineUiTokens.current
    val brushes = LocalRedLineBrushes.current
    val isCompactTaskbar = LocalConfiguration.current.screenWidthDp < 780
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(ui.cardCorner))
            .background(brushes.cardFill)
            .border(ui.borderWidth, brushes.cardBorder, RoundedCornerShape(ui.cardCorner))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Style-adaptive luminous top edge (white specular glass, neon cyan-magenta cyber, machined carbon hairline)
        GlassTopReflection()
        // Layer 1: Telemetry & Status Pill Chips (+ optional OBD-II chip) + Live Clock & Date
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TelemetryChip(
                    label = if (isOverspeed) "LIMIT" else "SPD",
                    value = "${telemetry.speedKmh.toInt()} km/h",
                    valueColor = if (isOverspeed) c.danger else c.textPrimary
                )
                if (isRideAutoPaused) {
                    TelemetryChip("RIDE", "PAUSED", c.warning)
                }
                if (telemetry.isRouteActive) {
                    val delayM = telemetry.trafficDelayMin
                    val etaColor = when {
                        delayM > 10 -> c.danger
                        delayM >= 3 -> c.warning
                        else -> c.success
                    }
                    val etaValue = if (delayM >= 3) "${telemetry.etaText} (+${delayM}m)" else telemetry.etaText
                    TelemetryChip("ETA", etaValue, etaColor)
                    TelemetryChip("LEFT", String.format(Locale.US, "%.1f km", telemetry.distLeftKm), c.textPrimary)
                } else {
                    val absLean = kotlin.math.abs(telemetry.leanDeg)
                    val leanChipColor = when {
                        absLean >= 30f -> c.danger
                        absLean >= 10f -> c.warning
                        else -> c.textPrimary
                    }
                    Box(modifier = Modifier.clickable(onClick = onResetPeakLean)) {
                        TelemetryChip("LEAN", "${absLean.toInt()}°", leanChipColor)
                    }
                }
                TelemetryChip("COV", String.format(Locale.US, "%.1f km", telemetry.coveredKm), c.textPrimary)
                TelemetryChip("ALT", "${telemetry.altitudeM} m", c.textPrimary)
                TelemetryChip("WTH", telemetry.weatherText, Color(0xFF38BDF8))
                if (prefs.obdSyncEnabled && obdSnapshot.connected) {
                    TelemetryChip("OBD", "G${obdSnapshot.gear} • ${obdSnapshot.rpm} • ${obdSnapshot.coolantTempC}°C", c.warning)
                }
            }
            Spacer(Modifier.width(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!telemetry.hasCellular) {
                    Text("OFFLINE", color = c.warning, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.4.sp)
                }
                Text(
                    if (telemetry.gpsLocked) "● GPS" else "● SEARCH",
                    color = if (telemetry.gpsLocked) c.success else c.warning,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    "${telemetry.batteryPct}%",
                    color = c.textSecondary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    softWrap = false
                )
                TaskbarClockChip()
            }
        }

        // Layer 2: Left-edge Brightness slider + Dock + Along-Route Stops + Quick Shortcuts
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                // Liquid Glass zero-permission Brightness slider aligned with DockTab height
                Row(
                    modifier = Modifier
                        .width(if (isCompactTaskbar) 96.dp else 124.dp)
                        .height(36.dp)
                        .redLineGlassChip()
                        .padding(horizontal = if (isCompactTaskbar) 8.dp else 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.BrightnessMedium, contentDescription = "Brightness", tint = c.warning, modifier = Modifier.size(14.dp))
                    TacticalSlider(
                        value = if (prefs.screenBrightness < 0f) 0.75f else prefs.screenBrightness,
                        accentColor = c.warning,
                        trackColor = c.bgPanel,
                        onValueChange = { onBrightnessChange(it.coerceIn(0.1f, 1.0f)) },
                        modifier = Modifier.weight(1f)
                    )
                }
                DockTab("Nav", Icons.Rounded.Navigation, activeTab == ActiveTab.NAV) { onSelectTab(ActiveTab.NAV) }
                DockTab("Library", Icons.Rounded.LibraryMusic, activeTab == ActiveTab.LIBRARY) { onSelectTab(ActiveTab.LIBRARY) }
                DockTab("Rides", Icons.Rounded.Timeline, activeTab == ActiveTab.RIDES) { onSelectTab(ActiveTab.RIDES) }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                val slotModeKey = when {
                    incomingCall != null -> "call_${incomingCall.key}"
                    activeNotification != null -> "notif_${activeNotification.key}"
                    else -> "chips"
                }
                AnimatedContent(
                    targetState = Triple(slotModeKey, incomingCall, activeNotification),
                    contentKey = { it.first },
                    transitionSpec = {
                        (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                            slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it / 2 } +
                            scaleIn(initialScale = 0.96f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))) togetherWith
                            (fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 3 })
                    },
                    label = "taskbarCenterSlot"
                ) { (_, call, notif) ->
                    when {
                        call != null -> {
                            TaskbarCallPopup(
                                call = call,
                                onAnswer = onAnswerCall,
                                onDecline = onDeclineCall
                            )
                        }
                        notif != null -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Keep live device temp chip visible beside the inline 3.4s notification toast
                                if (telemetry.deviceTempC > 0f) {
                                    DeviceTempMiniChip(telemetry.deviceTempC)
                                }
                                TaskbarNotificationToast(
                                    toast = notif,
                                    accent = c.accent,
                                    modifier = Modifier.weight(1f),
                                    onOpen = onOpenNotification,
                                    onDismiss = onDismissNotification
                                )
                            }
                        }
                        else -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (telemetry.deviceTempC > 0f) {
                                    DeviceTempMiniChip(telemetry.deviceTempC)
                                }

                                // Connected Bluetooth devices battery levels
                                telemetry.btDevices.forEach { dev ->
                                    key(dev.address) {
                                    val batColor = when {
                                        dev.batteryPct < 0 -> c.textSecondary
                                        dev.batteryPct <= 20 -> c.danger
                                        dev.batteryPct <= 40 -> c.warning
                                        else -> c.success
                                    }
                                    Row(
                                        modifier = Modifier
                                            .height(34.dp)
                                            .redLineGlassChip()
                                            .padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        val btIcon = when (dev.deviceType) {
                                            BtDeviceType.EARBUDS -> Icons.Rounded.Earbuds
                                            BtDeviceType.HEADPHONES -> Icons.Rounded.Headphones
                                            BtDeviceType.INTERCOM -> Icons.Rounded.TwoWheeler
                                            BtDeviceType.WATCH -> Icons.Rounded.Watch
                                            BtDeviceType.SPEAKER -> Icons.Rounded.Speaker
                                            BtDeviceType.CAR -> Icons.Rounded.DirectionsCar
                                            BtDeviceType.GENERIC -> Icons.Rounded.BluetoothConnected
                                        }
                                        Icon(btIcon, contentDescription = dev.name, tint = batColor, modifier = Modifier.size(13.dp))
                                        Text(
                                            dev.name.take(12),
                                            color = c.textPrimary,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            if (dev.batteryPct >= 0) "${dev.batteryPct}%" else "--%",
                                            color = batColor,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Black,
                                            style = TextStyle(fontFeatureSettings = "tnum")
                                        )
                                    }
                                    }
                                }

                                if (telemetry.isRouteActive) {
                                    TelemetryChip("FUEL", String.format(Locale.US, "%.1f km", telemetry.nextFuelKm), c.success)
                                    TelemetryChip("FOOD", String.format(Locale.US, "%.1f km", telemetry.nextHotelKm), c.warning)
                                }
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                prefs.taskbarShortcuts.forEach { shortcut ->
                    when (shortcut) {
                        TaskbarShortcut.DAYLIGHT -> MiniIconButton(
                            icon = if (prefs.isDaylight) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                            onClick = onToggleDaylight,
                        )
                        TaskbarShortcut.VOICE -> MiniIconButton(Icons.Rounded.Mic, onTriggerVoice)
                        TaskbarShortcut.BEACON -> MiniIconButton(Icons.Rounded.Share, onShareBeacon)
                        TaskbarShortcut.RAIN_LOCK -> MiniIconButton(Icons.Rounded.WaterDrop, onToggleRainLock)
                        TaskbarShortcut.CAMERA -> MiniIconButton(Icons.Rounded.CameraAlt, onOpenCamera)
                        TaskbarShortcut.DIALER -> MiniIconButton(Icons.Rounded.Phone, onOpenDialer)
                        TaskbarShortcut.TORCH -> MiniIconButton(Icons.Rounded.FlashlightOn, onToggleTorch)
                        TaskbarShortcut.OLED -> MiniIconButton(Icons.Rounded.BrightnessMedium, onOpenOledHud)
                        TaskbarShortcut.HAZARD -> MiniIconButton(Icons.Rounded.Warning, onDropHazard)
                        TaskbarShortcut.FUEL -> MiniIconButton(Icons.Rounded.LocalGasStation, onFindFuel)
                    }
                }
                MiniIconButton(Icons.Rounded.GridView, onSwitchToHorizon)
                MiniIconButton(Icons.Rounded.Settings, onToggleSettings)
            }
        }

    }
}

@Composable
private fun TaskbarClockChip() {
    val c = LocalRedLineColors.current
    val context = LocalContext.current
    var nowMs by remember { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis()) }

    // Align wakeups strictly to the next second boundary for smooth, zero-drift seconds
    LaunchedEffect(Unit) {
        while (true) {
            val current = System.currentTimeMillis()
            nowMs = current
            val msToNextSecond = (1_000L - (current % 1_000L)).coerceAtLeast(100L)
            kotlinx.coroutines.delay(msToNextSecond + 16L)
        }
    }

    // Immediately refresh on manual time, timezone, or date changes
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                nowMs = System.currentTimeMillis()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    val is24Hour = DateFormat.is24HourFormat(context)
    val timeFormatter = remember(is24Hour) {
        SimpleDateFormat(if (is24Hour) "HH:mm:ss" else "h:mm:ss a", Locale.US)
    }
    val dateFormatter = remember {
        SimpleDateFormat("EEE, dd MMM", Locale.US)
    }
    val secondBucket = nowMs / 1_000L
    val minuteBucket = nowMs / 60_000L
    val timeText = remember(secondBucket, timeFormatter) {
        timeFormatter.format(Date(nowMs))
    }
    val dateText = remember(minuteBucket, dateFormatter) {
        dateFormatter.format(Date(nowMs))
    }

    Row(
        modifier = Modifier
            .redLineGlassChip()
            .padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = timeText,
            color = c.textPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = "•",
            color = c.accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = dateText,
            color = c.textSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun DeviceTempMiniChip(tempC: Float) {
    val c = LocalRedLineColors.current
    val tempColor = when {
        tempC >= 42f -> c.danger
        tempC >= 38f -> c.warning
        else -> Color(0xFF38BDF8)
    }
    Row(
        modifier = Modifier
            .height(34.dp)
            .redLineGlassChip(accentColor = tempColor)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(Icons.Rounded.DeviceThermostat, contentDescription = "Device Temp", tint = tempColor, modifier = Modifier.size(14.dp))
        Text(
            String.format(Locale.US, "%.0f°C", tempC),
            color = tempColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
private fun TaskbarNotificationToast(
    toast: PhoneNotificationToast,
    accent: Color,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalRedLineColors.current
    Row(
        modifier = modifier
            .height(34.dp)
            .redLineHudPill(cornerOverride = 999.dp, borderAccent = Color(0xFF38BDF8))
            .clickable(onClick = onOpen)
            .padding(start = 10.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            Icons.Rounded.NotificationsActive,
            contentDescription = null,
            tint = Color(0xFF38BDF8),
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = toast.appLabel.uppercase(Locale.US),
            color = accent,
            fontSize = 8.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1
        )
        Text(
            text = toast.title,
            color = c.textPrimary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (toast.text.isNotBlank()) {
            Text(
                text = "• ${toast.text}",
                color = c.textSecondary,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        Icon(
            Icons.Rounded.Close,
            contentDescription = "Dismiss notification",
            tint = c.textSecondary,
            modifier = Modifier
                .size(14.dp)
                .clickable(onClick = onDismiss)
        )
    }
}

@Composable
private fun TaskbarCallPopup(
    call: IncomingCallState,
    onAnswer: () -> Unit,
    onDecline: () -> Unit
) {
    val c = LocalRedLineColors.current
    val accentTone = if (call.isOngoing) Color(0xFF38BDF8) else c.success
    val pulseTransition = rememberInfiniteTransition(label = "callPulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650, easing = LinearEasing), RepeatMode.Reverse),
        label = "callDotPulse"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .redLineHudPill(cornerOverride = 999.dp, borderAccent = accentTone)
            .padding(start = 10.dp, end = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f).padding(end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Phase-deferred pulse dot (Draw phase only — zero recomposition!)
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .graphicsLayer { alpha = pulseAlpha }
                    .background(accentTone, CircleShape)
            )
            Text(
                text = call.callerName,
                color = c.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (call.isOngoing) "ACTIVE" else call.sourceApp.uppercase(Locale.US),
                color = accentTone,
                fontSize = 8.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!call.isOngoing) {
                Row(
                    modifier = Modifier
                        .height(26.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(c.success)
                        .clickable(onClick = onAnswer)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(Icons.Rounded.Call, contentDescription = "Pick up", tint = Color.Black, modifier = Modifier.size(13.dp))
                    Text("Pick", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Black)
                }
            }
            Row(
                modifier = Modifier
                    .height(26.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(c.danger)
                    .clickable(onClick = onDecline)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(Icons.Rounded.CallEnd, contentDescription = if (call.isOngoing) "End call" else "Decline", tint = Color.White, modifier = Modifier.size(13.dp))
                Text(if (call.isOngoing) "End" else "Decline", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black)
            }
        }

    }
}

internal fun toggleTorch(context: Context, enable: Boolean): Boolean {
    return runCatching {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val camId = cm.cameraIdList.firstOrNull() ?: return false
        cm.setTorchMode(camId, enable)
        enable
    }.getOrDefault(false)
}

/**
 * Invisible rain-proof touch shield keeping speed, turn arrow & map fully readable
 * while absorbing stray raindrop taps. Hold the frosted pill for 1.1s to unlock.
 */
@Composable
internal fun RainLockOverlay(onUnlock: () -> Unit) {
    val c = LocalRedLineColors.current
    val scope = rememberCoroutineScope()
    val holdProgress = remember { androidx.compose.animation.core.Animatable(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.06f))
            .pointerInput(Unit) {
                detectTapGestures(onTap = { /* absorb stray raindrop taps */ })
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .padding(bottom = 104.dp)
                .width(248.dp)
                .height(48.dp)
                .redLineHudPill(cornerOverride = 999.dp, borderAccent = Color(0xFF38BDF8))
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            val job = scope.launch {
                                holdProgress.snapTo(0f)
                                holdProgress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(durationMillis = 1100, easing = LinearEasing),
                                )
                                if (holdProgress.value >= 0.99f) onUnlock()
                            }
                            try {
                                tryAwaitRelease()
                            } finally {
                                job.cancel()
                                scope.launch { holdProgress.animateTo(0f, tween(180)) }
                            }
                        }
                    )
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(holdProgress.value.coerceIn(0f, 1f))
                    .clip(CircleShape)
                    .background(Color(0xFF38BDF8).copy(alpha = 0.40f))
            )
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(16.dp))
                Text(
                    text = if (holdProgress.value > 0.05f) "KEEP HOLDING..." else "RAIN LOCK • HOLD TO UNLOCK",
                    color = c.textPrimary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.8.sp,
                )
            }
        }
    }
}
