package com.redline.os.feature.cockpit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.font.FontFamily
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
import com.redline.os.core.model.LiveRideStats
import com.redline.os.feature.garage.FuelSpendSample
import com.redline.os.feature.garage.MonthlyStatsHelper
import com.redline.os.feature.garage.RideCardFormat
import com.redline.os.feature.garage.RideStatSample
import java.util.Locale

/**
 * Dedicated Horizon Blueprint OS Garage & Logs screen (distinct 2-column CAD dossier layout:
 * single-row telemetry strip on top, live stats/fuel/service on left, rides/docs/badges on right).
 * ZERO Liquid Glass taskbar underneath.
 */
@Composable
internal fun HorizonGarageScreen(
    isDaylight: Boolean,
    accentColor: Color,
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
    liveStats: LiveRideStats,
    isRideRecording: Boolean,
    onSelectBike: (Long) -> Unit,
    onMarkServiceDone: (ServiceItemEntity, Int) -> Unit,
    onLogFuel: (Float, Float) -> Unit,
    onToggleRideRecording: () -> Unit,
    onExportRideGpx: (RideEntity) -> Unit,
    onShareRideCard: (RideEntity, RideCardFormat) -> Unit,
    onDeleteRide: (RideEntity) -> Unit,
    onCalibrateLeanZero: () -> Unit,
    onClose: () -> Unit,
) {
    val pal = rememberHorizonPalette(isDaylight)
    val activeBike = bikes.firstOrNull { it.id == activeBikeId } ?: bikes.firstOrNull()
    val odoKm = if (activeBike != null) activeBike.odometerKm + coveredKm else coveredKm
    val lastFuelKml = fuelLogs.firstOrNull { it.computedKml != null }?.computedKml ?: activeBike?.avgKml
    val estRangeKm = if (activeBike != null && lastFuelKml != null) {
        (activeBike.tankCapacityL * 0.55f * lastFuelKml).toInt()
    } else null

    val monthStats = remember(rides, fuelLogs) {
        MonthlyStatsHelper.compute(
            rides = rides.map { RideStatSample(it.startedAt, it.distanceMeters, it.maxSpeedKmh) },
            fuelLogs = fuelLogs.map { FuelSpendSample(it.loggedAt, it.totalCost) },
        )
    }

    var rightTab by remember { mutableStateOf("RIDES") }
    var fuelLitersText by remember { mutableStateOf("") }
    var fuelCostText by remember { mutableStateOf("") }
    var confirmDeleteId by remember { mutableStateOf<Long?>(null) }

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
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Rounded.TwoWheeler, null, tint = accentColor, modifier = Modifier.size(18.dp))
            Text("GARAGE // LOGS", color = pal.ink, fontSize = 13.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, letterSpacing = 1.2.sp)
            bikes.take(3).forEach { bike ->
                val selected = bike.id == activeBike?.id
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) accentColor.copy(alpha = 0.18f) else pal.disc)
                        .border(1.dp, if (selected) accentColor else pal.lineSoft, RoundedCornerShape(6.dp))
                        .clickable { onSelectBike(bike.id) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(bike.name, color = if (selected) accentColor else pal.ink, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (isRideRecording) pal.danger else accentColor.copy(alpha = 0.2f))
                    .border(1.dp, if (isRideRecording) pal.danger else accentColor, RoundedCornerShape(7.dp))
                    .clickable(onClick = onToggleRideRecording)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    if (isRideRecording) "■ FINISH (GPX)" else "● START REC",
                    color = if (isRideRecording) Color.White else accentColor,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                )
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

        // Single-row CAD Telemetry Strip
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            HorizonKpiBox("ODOMETER", String.format(Locale.US, "%.0f km", odoKm), pal, pal.ink, Modifier.weight(1f))
            HorizonKpiBox("AVG KM/L", lastFuelKml?.let { String.format(Locale.US, "%.1f", it) } ?: "--", pal, accentColor, Modifier.weight(1f))
            HorizonKpiBox("EST RANGE", estRangeKm?.let { "$it km" } ?: "--", pal, pal.ok, Modifier.weight(1f))
            HorizonKpiBox("LEAN LIVE", String.format(Locale.US, "%.0f°", leanDeg), pal, pal.warn, Modifier.weight(1f))
            HorizonKpiBox("PLATE ICE", activeBike?.plate ?: "--", pal, pal.ink, Modifier.weight(1f))
        }

        // Main 2-column CAD Workspace
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // LEFT COLUMN: Live Rec + Monthly Matrix + Fuel Log + Service Bars + IMU/Park
            Column(
                modifier = Modifier
                    .weight(0.43f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(pal.panel)
                    .border(1.dp, pal.line.copy(alpha = 0.62f), RoundedCornerShape(10.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isRideRecording) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(7.dp))
                            .background(pal.danger.copy(alpha = 0.14f))
                            .border(1.dp, pal.danger.copy(alpha = 0.7f), RoundedCornerShape(7.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(Modifier.size(7.dp).background(pal.danger, CircleShape))
                            Text("REC", color = pal.danger, fontSize = 10.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                        }
                        Text("MAX ${liveStats.maxSpeedKmh.toInt()} • AVG ${liveStats.avgSpeedKmh.toInt()}", color = pal.ink, fontSize = 10.sp, fontWeight = FontWeight.Bold, style = HorizonTnum)
                    }
                }

                // This Month Matrix
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("THIS MONTH", color = pal.ink.copy(alpha = 0.55f), fontSize = 9.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, letterSpacing = 1.sp)
                    Text("${monthStats.streakDays}d STREAK", color = pal.ok, fontSize = 9.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorizonKpiBox("DIST", String.format(Locale.US, "%.1f", monthStats.totalKm), pal, pal.ink, Modifier.weight(1f))
                    HorizonKpiBox("RIDES", "${monthStats.rideCount}", pal, accentColor, Modifier.weight(1f))
                    HorizonKpiBox("FUEL ₹", "${monthStats.fuelSpendInr.toInt()}", pal, pal.warn, Modifier.weight(1f))
                }

                // Quick Fuel Log
                Text("QUICK FUEL LOG", color = pal.ink.copy(alpha = 0.55f), fontSize = 9.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, letterSpacing = 1.sp)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = fuelLitersText,
                        onValueChange = { fuelLitersText = it },
                        placeholder = { Text("L", color = pal.ink.copy(alpha = 0.4f), fontSize = 10.sp) },
                        singleLine = true,
                        textStyle = TextStyle(color = pal.ink, fontSize = 11.sp, fontFeatureSettings = "tnum"),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accentColor, unfocusedBorderColor = pal.lineSoft),
                        modifier = Modifier.weight(1f).height(46.dp),
                    )
                    OutlinedTextField(
                        value = fuelCostText,
                        onValueChange = { fuelCostText = it },
                        placeholder = { Text("₹", color = pal.ink.copy(alpha = 0.4f), fontSize = 10.sp) },
                        singleLine = true,
                        textStyle = TextStyle(color = pal.ink, fontSize = 11.sp, fontFeatureSettings = "tnum"),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accentColor, unfocusedBorderColor = pal.lineSoft),
                        modifier = Modifier.weight(1f).height(46.dp),
                    )
                    Box(
                        modifier = Modifier
                            .height(46.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(accentColor)
                            .clickable {
                                val l = fuelLitersText.toFloatOrNull()
                                val c = fuelCostText.toFloatOrNull()
                                if (l != null && c != null && l > 0f) {
                                    onLogFuel(l, c)
                                    fuelLitersText = ""
                                    fuelCostText = ""
                                }
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("LOG", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                    }
                }

                // Service items
                Text("SERVICE INTERVALS", color = pal.ink.copy(alpha = 0.55f), fontSize = 9.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, letterSpacing = 1.sp)
                services.take(3).forEach { s ->
                    val ratio = ((odoKm - s.lastDoneOdoKm) / s.intervalKm.coerceAtLeast(1)).toFloat().coerceIn(0f, 1f)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(pal.disc)
                            .border(1.dp, pal.lineDim, RoundedCornerShape(6.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(s.name, color = pal.ink, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "DONE",
                                color = accentColor,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.clickable { onMarkServiceDone(s, odoKm.toInt()) },
                            )
                        }
                        LinearProgressIndicator(
                            progress = { ratio },
                            color = if (ratio > 0.85f) pal.danger else accentColor,
                            trackColor = pal.lineDim,
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                        )
                    }
                }

                // IMU 0° Calibrate + Pins count
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(pal.disc)
                            .border(1.dp, pal.lineSoft, RoundedCornerShape(6.dp))
                            .clickable(onClick = onCalibrateLeanZero)
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("IMU 0° CAL", color = pal.ink, fontSize = 9.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(pal.disc)
                            .border(1.dp, pal.lineSoft, RoundedCornerShape(6.dp))
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("PINS: ${hazardCount + memoCount + (if (parkingPin != null) 1 else 0)}", color = pal.ink.copy(alpha = 0.78f), fontSize = 9.5.sp, fontWeight = FontWeight.Bold, style = HorizonTnum)
                    }
                }
            }

            // RIGHT COLUMN: Tabbed Dossier (RIDES | DOCS & ICE | BADGES)
            Column(
                modifier = Modifier
                    .weight(0.57f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(pal.panel)
                    .border(1.dp, pal.line.copy(alpha = 0.62f), RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("RIDES" to "RIDES (${rides.size})", "ICE" to "DOCS & ICE", "BADGES" to "BADGES (${badges.size})").forEach { (id, label) ->
                        val active = rightTab == id
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) accentColor.copy(alpha = 0.2f) else pal.disc)
                                .border(1.dp, if (active) accentColor else pal.lineSoft, RoundedCornerShape(6.dp))
                                .clickable { rightTab = id }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(label, color = if (active) accentColor else pal.ink, fontSize = 9.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                        }
                    }
                }

                when (rightTab) {
                    "RIDES" -> {
                        if (rides.isEmpty()) {
                            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text("NO RECORDED RIDES YET", color = pal.ink.copy(alpha = 0.5f), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                            }
                        } else {
                            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(rides, key = { it.id }) { r ->
                                    val armedDel = confirmDeleteId == r.id
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(pal.disc)
                                            .border(1.dp, pal.lineSoft, RoundedCornerShape(7.dp))
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(r.title, color = pal.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                String.format(Locale.US, "%.1f km • Max %d km/h", r.distanceMeters / 1000.0, r.maxSpeedKmh.toInt()),
                                                color = pal.ink.copy(alpha = 0.6f),
                                                fontSize = 9.5.sp,
                                                style = HorizonTnum,
                                            )
                                        }
                                        Text(
                                            "GPX",
                                            color = accentColor,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Black,
                                            fontFamily = FontFamily.Monospace,
                                            modifier = Modifier.clickable { onExportRideGpx(r) }.padding(horizontal = 4.dp),
                                        )
                                        val extra = LocalCockpitExtraActions.current
                                        Text(
                                            "PDF",
                                            color = pal.warn,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Black,
                                            fontFamily = FontFamily.Monospace,
                                            modifier = Modifier.clickable { extra.onExportRidePdf(r) }.padding(horizontal = 4.dp),
                                        )
                                        Text(
                                            "CARD",
                                            color = pal.ok,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Black,
                                            fontFamily = FontFamily.Monospace,
                                            modifier = Modifier.clickable { onShareRideCard(r, RideCardFormat.STORY_9_16) }.padding(horizontal = 4.dp),
                                        )
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = "Delete",
                                            tint = if (armedDel) pal.danger else pal.ink.copy(alpha = 0.55f),
                                            modifier = Modifier.size(16.dp).clickable {
                                                if (armedDel) {
                                                    onDeleteRide(r)
                                                    confirmDeleteId = null
                                                } else {
                                                    confirmDeleteId = r.id
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    "ICE" -> {
                        Column(
                            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(7.dp)).background(pal.danger.copy(alpha = 0.10f)).border(1.dp, pal.danger.copy(alpha = 0.5f), RoundedCornerShape(7.dp)).padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text("MEDICAL ICE CARD", color = pal.danger, fontSize = 9.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                                Text("${iceCard.riderName.ifBlank { "Unset" }} • Blood: ${iceCard.bloodGroup.ifBlank { "--" }}", color = pal.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text("Contact: ${iceCard.emergencyContactName.ifBlank { "--" }} (${iceCard.emergencyPhone.ifBlank { "--" }})", color = pal.ink.copy(alpha = 0.72f), fontSize = 9.5.sp)
                            }
                            documents.forEach { d ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(pal.disc).border(1.dp, pal.lineSoft, RoundedCornerShape(6.dp)).padding(horizontal = 10.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(d.docType, color = pal.ink, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                    Text(d.identifier.ifBlank { "VERIFIED" }, color = pal.ok, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                    }

                    else -> {
                        Column(
                            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            badges.forEach { b ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(pal.disc).border(1.dp, pal.lineSoft, RoundedCornerShape(6.dp)).padding(horizontal = 10.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(b.title, color = pal.ink, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                    Text("UNLOCKED", color = pal.ok, fontSize = 9.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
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
private fun HorizonKpiBox(
    label: String,
    value: String,
    palette: HorizonPalette,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(palette.panel)
            .border(1.dp, palette.line.copy(alpha = 0.58f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, color = palette.ink.copy(alpha = 0.52f), fontSize = 8.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, letterSpacing = 0.7.sp)
        Text(value, color = valueColor, fontSize = 13.sp, fontWeight = FontWeight.Black, style = HorizonTnum, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
