package com.redline.os.feature.garage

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import com.redline.os.core.database.BikeProfileEntity
import com.redline.os.core.database.DocumentVaultEntity
import com.redline.os.core.database.FuelLogEntity
import com.redline.os.core.database.IceCardEntity
import com.redline.os.core.database.ParkingPinEntity
import com.redline.os.core.database.RideEntity
import com.redline.os.core.database.RiderBadgeEntity
import com.redline.os.core.database.ServiceItemEntity
import com.redline.os.core.database.TrackPointEntity
import com.redline.os.core.model.LiveRideStats
import com.redline.os.core.ui.theme.LocalRedLineColors
import com.redline.os.core.ui.theme.LocalRedLineUiTokens
import com.redline.os.core.ui.theme.redLineGlassCard
import com.redline.os.core.ui.theme.redLineGlassChip
import com.redline.os.core.ui.theme.redLineInsetCard
import com.redline.os.core.ui.theme.redLineOverlayBackdrop
import androidx.compose.runtime.LaunchedEffect
import java.util.Locale

/**
 * Full Room-backed Rides & Garage screen:
 * - Multi-bike switcher synced with active BikeProfileEntity (drives Crash SOS plate)
 * - Service progress bars & "Mark Done"
 * - Quick Fuel Log (auto km/L + expense)
 * - Recent Rides + .gpx export
 * - "Where Did I Park?" auto-pin
 * - Document Vault (RC / Insurance / PUC expiry alerts)
 * - Editable Medical ICE Card (used by CrashSosOverlay)
 * - Rider Badges & 1-tap IMU 0° calibration
 */
@Composable
fun GarageScreen(
    bikes: List<BikeProfileEntity>,
    activeBikeId: Long,
    services: List<ServiceItemEntity>,
    fuelLogs: List<FuelLogEntity>,
    rides: List<RideEntity>,
    badges: List<RiderBadgeEntity>,
    documents: List<DocumentVaultEntity>,
    parkingPin: ParkingPinEntity?,
    iceCard: IceCardEntity,
    hazardCount: Int,
    memoCount: Int,
    coveredKm: Double,
    leanDeg: Float,
    liveStats: LiveRideStats = LiveRideStats(),
    isRideRecording: Boolean,
    onSelectBike: (Long) -> Unit,
    onMarkServiceDone: (ServiceItemEntity, Int) -> Unit,
    onLogFuel: (Float, Float) -> Unit,
    onToggleRideRecording: () -> Unit,
    onExportRideGpx: (RideEntity) -> Unit,
    onShareRideCard: (RideEntity, RideCardFormat) -> Unit,
    onDeleteRide: (RideEntity) -> Unit = {},
    onSaveIceCard: (IceCardEntity) -> Unit,
    onCalibrateLeanZero: () -> Unit,
    onLoadRidePoints: suspend (Long) -> List<TrackPointEntity> = { emptyList() },
    onClose: () -> Unit
) {
    val c = LocalRedLineColors.current
    val activeBike = bikes.firstOrNull { it.id == activeBikeId } ?: bikes.firstOrNull()
    val hasBike = activeBike != null
    val odoKm = if (hasBike) activeBike.odometerKm + coveredKm else coveredKm
    val lastFuelKml = fuelLogs.firstOrNull { it.computedKml != null }?.computedKml ?: activeBike?.avgKml
    val estRangeKm = if (hasBike && lastFuelKml != null) {
        (activeBike.tankCapacityL * 0.55f * lastFuelKml).toInt()
    } else null

    var showIceEditor by remember { mutableStateOf(false) }
    var fuelLitersText by remember { mutableStateOf("") }
    var fuelCostText by remember { mutableStateOf("") }
    var expandedRideId by remember { mutableStateOf<Long?>(null) }
    var confirmDeleteRideId by remember { mutableStateOf<Long?>(null) }
    var selectedCardFormat by remember { mutableStateOf(RideCardFormat.STORY_9_16) }
    var expandedPoints by remember { mutableStateOf<List<TrackPointEntity>>(emptyList()) }

    LaunchedEffect(expandedRideId) {
        val id = expandedRideId
        expandedPoints = if (id != null) onLoadRidePoints(id) else emptyList()
    }

    Surface(
        modifier = Modifier.fillMaxSize().padding(bottom = 92.dp),
        color = Color.Transparent
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .redLineOverlayBackdrop()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            // Unified Glass Header + Multi-Bike Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.accent.copy(alpha = 0.22f))
                            .border(1.dp, c.accent.copy(alpha = 0.72f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.TwoWheeler,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text("GARAGE & LOGS", color = c.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp)
                    if (bikes.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .redLineGlassChip()
                                .padding(horizontal = 11.dp, vertical = 5.dp)
                        ) {
                            Text("No OBD / Bike Connected", color = c.textSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        bikes.forEach { b ->
                            val active = b.id == activeBike?.id
                            Box(
                                modifier = Modifier
                                    .redLineGlassChip(active = active)
                                    .clickable { onSelectBike(b.id) }
                                    .padding(horizontal = 11.dp, vertical = 5.dp)
                            ) {
                                Text(b.name, color = if (active) Color.White else c.textPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (isRideRecording) c.danger else c.success)
                            .clickable(onClick = onToggleRideRecording)
                            .padding(horizontal = 12.dp, vertical = 5.5.dp)
                    ) {
                        Text(
                            if (isRideRecording) "■ Finish Ride (GPX)" else "● Record Ride",
                            color = if (isRideRecording) Color.White else Color.Black,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .redLineGlassChip()
                        .clickable(onClick = onClose)
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text("✕ Cockpit", color = c.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Stats Grid (clean '—' until a bike / OBD-II dongle is connected)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(Modifier.weight(1f), "ODOMETER", if (hasBike) String.format(Locale.US, "%.1f km", odoKm) else "—", if (hasBike) c.textPrimary else c.textSecondary)
                    StatCard(Modifier.weight(1f), "AVG MILEAGE", if (lastFuelKml != null) String.format(Locale.US, "%.1f km/L", lastFuelKml) else "—", if (lastFuelKml != null) c.success else c.textSecondary)
                    StatCard(Modifier.weight(1f), "EST RANGE", if (estRangeKm != null) "$estRangeKm km" else "—", if (estRangeKm != null) c.success else c.textSecondary)
                    StatCard(
                        Modifier.weight(1f),
                        "TPMS F/R",
                        if (activeBike?.tpmsFrontPsi != null && activeBike.tpmsRearPsi != null) {
                            "${activeBike.tpmsFrontPsi.toInt()}/${activeBike.tpmsRearPsi.toInt()} PSI"
                        } else "—",
                        if (activeBike?.tpmsFrontPsi != null) Color(0xFF38BDF8) else c.textSecondary
                    )
                    StatCard(Modifier.weight(1f), "PLATE (ICE)", activeBike?.plate ?: "—", if (activeBike != null) c.warning else c.textSecondary)
                }

                // Live Ride Telemetry Recorder Bar (Session Timer, Max Speed, Avg Speed, Peak Lean)
                    val ui = LocalRedLineUiTokens.current
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .redLineInsetCard(ui.cardCorner)
                            .then(
                                if (isRideRecording) Modifier.border(ui.borderWidth, c.danger.copy(alpha = 0.72f), RoundedCornerShape(ui.cardCorner))
                                else Modifier
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val mins = liveStats.elapsedSec / 60L
                    val secs = liveStats.elapsedSec % 60L
                    val hrs = mins / 60L
                    val timeLabel = if (hrs > 0L) String.format(Locale.US, "%dh %02dm", hrs, mins % 60L)
                    else String.format(Locale.US, "%02d:%02d", mins, secs)
                    Column {
                        Text(if (isRideRecording) "● RECORDING" else "TRIP STATS", color = if (isRideRecording) c.danger else c.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        Text(timeLabel, color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Black)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("MAX SPD", color = c.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        Text("${liveStats.maxSpeedKmh.toInt()} km/h", color = c.accent, fontSize = 14.sp, fontWeight = FontWeight.Black)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("AVG SPD", color = c.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        Text("${liveStats.avgSpeedKmh.toInt()} km/h", color = c.success, fontSize = 14.sp, fontWeight = FontWeight.Black)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("PEAK LEAN", color = c.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        Text(String.format(Locale.US, "%.0f°", liveStats.maxLeanDeg), color = c.warning, fontSize = 14.sp, fontWeight = FontWeight.Black)
                    }
                }

                // Monthly Ride Stats Dashboard (total km, rides, streak, top speed, fuel spend)
                val monthly = remember(rides, fuelLogs) {
                    MonthlyStatsHelper.compute(
                        rides = rides.map { RideStatSample(it.startedAt, it.distanceMeters, it.maxSpeedKmh) },
                        fuelLogs = fuelLogs.map { FuelSpendSample(it.loggedAt, it.totalCost) },
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .redLineInsetCard(ui.cardCorner)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("THIS MONTH", color = c.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        Box(
                            modifier = Modifier
                                .redLineGlassChip(accentColor = if (monthly.streakDays > 0) c.success else null)
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = if (monthly.streakDays > 0) "${monthly.streakDays}d STREAK" else "START STREAK",
                                color = if (monthly.streakDays > 0) c.success else c.textSecondary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                    val tnumStyle = TextStyle(fontFeatureSettings = "tnum")
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("DISTANCE", color = c.textSecondary, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                            Text(String.format(Locale.US, "%.1f km", monthly.totalKm), color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Black, style = tnumStyle)
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("RIDES", color = c.textSecondary, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                            Text("${monthly.rideCount}", color = Color(0xFF38BDF8), fontSize = 14.sp, fontWeight = FontWeight.Black, style = tnumStyle)
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("TOP SPD", color = c.textSecondary, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                            Text("${monthly.topSpeedKmh.toInt()} km/h", color = c.accent, fontSize = 14.sp, fontWeight = FontWeight.Black, style = tnumStyle)
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text("FUEL SPEND", color = c.textSecondary, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                            Text(String.format(Locale.US, "₹%.0f", monthly.fuelSpendInr), color = c.warning, fontSize = 14.sp, fontWeight = FontWeight.Black, style = tnumStyle)
                        }
                    }
                }

                // Row 2: Service Tracker + IMU + Parking Pin
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(
                        modifier = Modifier
                            .weight(1.2f)
                            .redLineInsetCard()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("SERVICE TRACKER (ROOM)", color = c.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        if (services.isEmpty()) {
                            Text("No bike / OBD connected — service tracker is blank.", color = c.textSecondary, fontSize = 11.sp)
                        } else {
                            services.take(2).forEach { svc ->
                                val since = (odoKm.toInt() - svc.lastDoneOdoKm).coerceAtLeast(0)
                                val pct = (since.toFloat() / svc.intervalKm.coerceAtLeast(1)).coerceIn(0f, 1f)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${svc.name} • $since/${svc.intervalKm} km", color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Mark Done",
                                        color = c.accent,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable { onMarkServiceDone(svc, odoKm.toInt()) }
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { pct },
                                    color = if (pct > 0.75f) c.warning else c.success,
                                    trackColor = c.surfaceElevated,
                                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
                                )
                            }
                        }
                        if (badges.isNotEmpty()) {
                            Spacer(Modifier.height(2.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                badges.forEach { badge ->
                                    val unlocked = badge.unlockedAt != null
                                    Box(
                                        modifier = Modifier
                                            .background(if (unlocked) c.surfaceElevated else c.bgPanel, RoundedCornerShape(6.dp))
                                            .border(1.dp, if (unlocked) c.warning.copy(alpha = 0.6f) else c.borderHairline, RoundedCornerShape(6.dp))
                                            .padding(horizontal = 6.dp, vertical = 3.dp)
                                    ) {
                                        Text(badge.title, color = if (unlocked) c.textPrimary else c.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.8f)
                            .redLineInsetCard()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("IMU & SAVED PINS", color = c.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                            Text(String.format(Locale.US, "Live Lean: %.1f°", leanDeg), color = c.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Black)
                            Text("Hazards: $hazardCount  •  Memos: $memoCount", color = c.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            if (parkingPin != null) {
                                Text(
                                    String.format(Locale.US, "Parked: %.4f, %.4f", parkingPin.lat, parkingPin.lng),
                                    color = Color(0xFF38BDF8),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = onCalibrateLeanZero,
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().height(38.dp)
                        ) {
                            Text("Zero IMU 0°", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }

                // Row 3: Document Vault + Quick Fuel Log + ICE Card
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Document Vault
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .redLineInsetCard()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text("DOCUMENT VAULT (RC / INS / PUC)", color = c.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        if (documents.isEmpty()) {
                            Text("No documents added yet.", color = c.textSecondary, fontSize = 11.sp)
                        } else {
                            val now = System.currentTimeMillis()
                            documents.forEach { doc ->
                                val daysLeft = ((doc.expiryEpochMs - now) / 86_400_000L).toInt()
                                val expiringSoon = daysLeft <= 30
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${doc.docType}: ${doc.identifier}", color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        if (daysLeft < 0) "EXPIRED" else "${daysLeft}d left",
                                        color = if (expiringSoon) c.danger else c.success,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                        }
                    }

                    // Quick Fuel Log
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .redLineInsetCard()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("QUICK FUEL LOG", color = c.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            CompactField(Modifier.weight(1f), "Liters (L)", fuelLitersText) { fuelLitersText = it }
                            CompactField(Modifier.weight(1f), "Cost (₹)", fuelCostText) { fuelCostText = it }
                            Button(
                                onClick = {
                                    val l = fuelLitersText.toFloatOrNull() ?: return@Button
                                    val cost = fuelCostText.toFloatOrNull() ?: 0f
                                    onLogFuel(l, cost)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = c.success),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Log", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Black)
                            }
                        }
                        if (fuelLogs.isNotEmpty()) {
                            val latest = fuelLogs.first()
                            Text(
                                String.format(Locale.US, "Last: %.1fL • ₹%.0f%s", latest.liters, latest.totalCost, latest.computedKml?.let { " • %.1f km/L".format(it) } ?: ""),
                                color = c.textSecondary,
                                fontSize = 10.sp
                            )
                        }
                    }
                }

                // Row 4: Medical ICE Card + Finished Rides (.gpx export)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .redLineInsetCard()
                            .border(1.dp, c.danger.copy(alpha = 0.50f), RoundedCornerShape(LocalRedLineUiTokens.current.controlCorner))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("MEDICAL ICE CARD (SOS)", color = c.danger, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp)
                            Text(
                                if (showIceEditor) "Done" else "Edit",
                                color = c.accent,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier
                                    .redLineGlassChip(accentColor = c.accent)
                                    .clickable { showIceEditor = !showIceEditor }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        if (!showIceEditor) {
                            Text("${iceCard.riderName} • Blood ${iceCard.bloodGroup} • Allergies: ${iceCard.allergies}", color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text("ICE: ${iceCard.emergencyContactName} (${iceCard.emergencyPhone})", color = c.success, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            if (!com.redline.os.feature.safety.SosEmergencyDispatcher.isIceCardConfigured(iceCard)) {
                                Text(
                                    "⚠ Tap Edit to add a real emergency phone for 18s auto-SOS SMS",
                                    color = c.warning,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        } else {
                            var name by remember(iceCard) { mutableStateOf(iceCard.riderName) }
                            var blood by remember(iceCard) { mutableStateOf(iceCard.bloodGroup) }
                            var allergies by remember(iceCard) { mutableStateOf(iceCard.allergies) }
                            var cName by remember(iceCard) { mutableStateOf(iceCard.emergencyContactName) }
                            var phone by remember(iceCard) { mutableStateOf(iceCard.emergencyPhone) }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CompactField(Modifier.weight(1f), "Rider Name", name) { name = it }
                                CompactField(Modifier.width(72.dp), "Blood", blood) { blood = it }
                                CompactField(Modifier.weight(1f), "Allergies", allergies) { allergies = it }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                CompactField(Modifier.weight(0.9f), "Contact Name", cName) { cName = it }
                                CompactField(Modifier.weight(1.3f), "Phone(s) comma-sep", phone) { phone = it }
                                Button(
                                    onClick = {
                                        onSaveIceCard(
                                            iceCard.copy(
                                                riderName = name.trim().ifBlank { "Rider" },
                                                bloodGroup = blood.trim().ifBlank { "O+" },
                                                allergies = allergies.trim().ifBlank { "None" },
                                                emergencyContactName = cName.trim().ifBlank { "Emergency" },
                                                emergencyPhone = phone.trim().ifBlank { "112" },
                                            ),
                                        )
                                        showIceEditor = false
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.height(40.dp)
                                ) { Text("Save", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .redLineGlassCard()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("RECORDED RIDES (TAP FOR DEBRIEF)", color = c.textSecondary, fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                RideCardFormat.entries.forEach { fmt ->
                                    val active = selectedCardFormat == fmt
                                    Text(
                                        fmt.label,
                                        color = if (active) Color.White else c.textSecondary,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier
                                            .redLineGlassChip(active = active)
                                            .clickable { selectedCardFormat = fmt }
                                            .padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                        if (rides.isEmpty()) {
                            Text("Tap 'Record Ride' to log adaptive GPS tracks.", color = c.textSecondary, fontSize = 11.sp)
                        } else {
                            rides.take(15).forEach { r ->
                                val isExpanded = expandedRideId == r.id
                                val confirmingDel = confirmDeleteRideId == r.id
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { expandedRideId = if (isExpanded) null else r.id }
                                            .padding(vertical = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            String.format(Locale.US, "%s • %.1f km%s", r.title, r.distanceMeters / 1000.0, if (r.endedAt == null) " (LIVE)" else ""),
                                            color = if (r.endedAt == null) c.warning else if (isExpanded) c.accent else c.textPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            if (confirmingDel) {
                                                Text(
                                                    "Confirm Delete",
                                                    color = Color.White,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Black,
                                                    modifier = Modifier
                                                        .redLineGlassChip(active = true, accentColor = c.danger)
                                                        .clickable {
                                                            confirmDeleteRideId = null
                                                            if (expandedRideId == r.id) expandedRideId = null
                                                            onDeleteRide(r)
                                                        }
                                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                                Text(
                                                    "Cancel",
                                                    color = c.textPrimary,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .redLineGlassChip()
                                                        .clickable { confirmDeleteRideId = null }
                                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            } else {
                                                Text(
                                                    "Card",
                                                    color = c.success,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Black,
                                                    modifier = Modifier
                                                        .redLineGlassChip(accentColor = c.success)
                                                        .clickable { onShareRideCard(r, selectedCardFormat) }
                                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                                Text(
                                                    ".GPX",
                                                    color = c.accent,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Black,
                                                    modifier = Modifier
                                                        .redLineGlassChip(accentColor = c.accent)
                                                        .clickable { onExportRideGpx(r) }
                                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                                val extra = com.redline.os.feature.cockpit.LocalCockpitExtraActions.current
                                                Text(
                                                    "PDF",
                                                    color = c.warning,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Black,
                                                    modifier = Modifier
                                                        .redLineGlassChip(accentColor = c.warning)
                                                        .clickable { extra.onExportRidePdf(r) }
                                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                                Text(
                                                    "Delete",
                                                    color = c.danger,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Black,
                                                    modifier = Modifier
                                                        .redLineGlassChip(accentColor = c.danger)
                                                        .clickable { confirmDeleteRideId = r.id }
                                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (isExpanded) {
                                        RideRouteDebriefCard(points = expandedPoints)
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
private fun CompactField(modifier: Modifier, label: String, value: String, onValueChange: (String) -> Unit) {
    val c = LocalRedLineColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        label = { Text(label, fontSize = 9.sp, color = c.textSecondary) },
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = c.textPrimary,
            unfocusedTextColor = c.textPrimary,
            focusedBorderColor = c.accent,
            unfocusedBorderColor = c.borderHairline,
            focusedContainerColor = c.bgPanel,
            unfocusedContainerColor = c.bgPanel
        ),
        modifier = modifier
    )
}

@Composable
private fun StatCard(modifier: Modifier, label: String, value: String, valueColor: Color) {
    val c = LocalRedLineColors.current
    Column(
        modifier = modifier
            .redLineInsetCard()
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(label, color = c.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
        Text(value, color = valueColor, fontSize = 14.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
