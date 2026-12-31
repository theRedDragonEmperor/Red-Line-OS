package com.redline.os.feature.cockpit

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.speech.RecognizerIntent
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.core.database.RouteHistoryEntity
import com.redline.os.feature.navigation.GpxParser
import com.redline.os.feature.navigation.PlaceSuggestion
import com.redline.os.feature.navigation.RouteAvoidOptions
import com.redline.os.feature.navigation.RouteProfile
import com.redline.os.feature.navigation.RouteResult
import com.redline.os.feature.navigation.SavedPlace
import com.redline.os.feature.navigation.SavedPlaceSlot
import java.util.Locale

private data class HorizonQuickFind(val label: String, val query: String, val icon: ImageVector)

private val HORIZON_QUICK_FINDS = listOf(
    HorizonQuickFind("FUEL", "Fuel", Icons.Rounded.LocalGasStation),
    HorizonQuickFind("FOOD", "Restaurant", Icons.Rounded.Restaurant),
    HorizonQuickFind("MECH", "Motorcycle mechanic", Icons.Rounded.TwoWheeler),
    HorizonQuickFind("HOSP", "Hospital", Icons.Rounded.LocalHospital),
    HorizonQuickFind("PARK", "Parking", Icons.Rounded.LocalParking),
)

/**
 * Dedicated Horizon Blueprint OS Route Planner (distinct 2-column CAD wireframe layout,
 * NO Liquid Glass taskbar underneath). All callbacks mirror RouteLauncherOverlay 1:1.
 */
@Composable
internal fun HorizonRouteLauncherScreen(
    isDaylight: Boolean,
    accentColor: Color,
    originLabel: String,
    searchQuery: String,
    suggestions: List<PlaceSuggestion>,
    routeHistory: List<RouteHistoryEntity>,
    activeRoute: RouteResult?,
    routeCandidates: List<RouteResult>,
    savedPlaces: List<SavedPlace>,
    avoidOptions: RouteAvoidOptions,
    selectedProfile: RouteProfile,
    typingLocked: Boolean,
    isRouting: Boolean,
    routeError: String?,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    onFetchGps: () -> Unit,
    onSelectProfile: (RouteProfile) -> Unit,
    onSelectSuggestion: (PlaceSuggestion) -> Unit,
    onSelectHistory: (RouteHistoryEntity) -> Unit,
    onDeleteHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onSelectSavedPlace: (SavedPlace) -> Unit,
    onSavePlaceSlot: (SavedPlaceSlot) -> Unit,
    onQuickFind: (String) -> Unit,
    onGenerateLoop: (Int) -> Unit,
    onReverseRoute: () -> Unit,
    onToggleAvoidTolls: () -> Unit,
    onToggleAvoidHighways: () -> Unit,
    onToggleAvoidUnpaved: () -> Unit,
    onCompareRoutes: () -> Unit,
    onSelectComparedRoute: (RouteResult) -> Unit,
    onClearCandidates: () -> Unit,
    onStartRoute: () -> Unit,
    onImportGpx: (RouteResult) -> Unit,
    onGpxError: (String) -> Unit,
    onEndRoute: () -> Unit,
    onClose: () -> Unit,
) {
    val pal = rememberHorizonPalette(isDaylight)
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var rightTab by remember { mutableStateOf("BRIEF") }

    val gpxLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val name = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (c.moveToFirst() && idx >= 0) c.getString(idx) else null
            } ?: "Route.gpx"
            val stream = context.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Could not open GPX file")
            stream.use { GpxParser.parse(it, name) }
        }.onSuccess { parsed ->
            if (parsed != null) onImportGpx(parsed) else onGpxError("No route points found in GPX")
        }.onFailure { err ->
            onGpxError(err.message ?: "Invalid GPX file")
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) onQueryChange(spoken)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.bg.copy(alpha = 0.97f))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Header bar (CAD schematic title + origin chip + GPX + Close)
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
            Text(
                "NAV // ROUTE PLANNER",
                color = pal.ink,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.2.sp,
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(pal.disc)
                    .border(1.dp, pal.lineSoft, RoundedCornerShape(6.dp))
                    .clickable(onClick = onFetchGps)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.MyLocation, null, tint = accentColor, modifier = Modifier.size(13.dp))
                    Text(originLabel.ifBlank { "GPS LOCK" }, color = pal.ink, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            Spacer(Modifier.weight(1f))
            HorizonCadPillButton(
                label = "GPX",
                icon = Icons.Rounded.UploadFile,
                palette = pal,
                accent = accentColor,
                active = false,
                onClick = { gpxLauncher.launch(arrayOf("*/*")) },
            )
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

        // Search Command Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { if (!typingLocked) onQueryChange(it) },
                enabled = !typingLocked,
                placeholder = {
                    Text(
                        if (typingLocked) "INPUT LOCKED (>10 km/h) — USE VOICE" else "ENTER DESTINATION OR MAPS LINK...",
                        color = pal.ink.copy(alpha = 0.45f),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = accentColor, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (searchQuery.isNotEmpty()) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Clear",
                                tint = pal.ink.copy(alpha = 0.6f),
                                modifier = Modifier.size(18.dp).clickable(onClick = onClearQuery),
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Icon(
                            Icons.Rounded.Mic,
                            contentDescription = "Voice search",
                            tint = accentColor,
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .size(19.dp)
                                .clickable {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak destination")
                                    }
                                    runCatching { voiceLauncher.launch(intent) }
                                },
                        )
                    }
                },
                singleLine = true,
                textStyle = TextStyle(color = pal.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    keyboardController?.hide()
                    focusManager.clearFocus()
                    if (suggestions.isNotEmpty()) {
                        onSelectSuggestion(suggestions.first())
                    } else if (searchQuery.isNotBlank()) {
                        onStartRoute()
                    }
                }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = pal.lineSoft,
                    focusedContainerColor = pal.panel,
                    unfocusedContainerColor = pal.panel,
                    cursorColor = accentColor,
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f).height(50.dp),
            )
            HorizonCadPillButton(
                label = "COMPARE",
                icon = Icons.AutoMirrored.Rounded.CompareArrows,
                palette = pal,
                accent = accentColor,
                active = routeCandidates.isNotEmpty(),
                onClick = onCompareRoutes,
            )
        }

        // Main 2-column CAD Workspace
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // LEFT COLUMN: Waypoint Slots + Quick-Find + Scenic Loops + Avoid Flags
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
                Text("WAYPOINT SLOTS", color = pal.ink.copy(alpha = 0.55f), fontSize = 9.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, letterSpacing = 1.sp)
                val slotRows = SavedPlaceSlot.entries.chunked(2)
                slotRows.forEach { rowSlots ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowSlots.forEach { slot ->
                            val saved = savedPlaces.firstOrNull { it.slot == slot }
                            val icon = when (slot) {
                                SavedPlaceSlot.HOME -> Icons.Rounded.Home
                                SavedPlaceSlot.WORK -> Icons.Rounded.Work
                                SavedPlaceSlot.GARAGE -> Icons.Rounded.TwoWheeler
                                SavedPlaceSlot.FAVORITE -> Icons.Rounded.Favorite
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (saved != null) accentColor.copy(alpha = 0.14f) else pal.disc)
                                    .border(1.dp, if (saved != null) accentColor.copy(alpha = 0.65f) else pal.lineSoft, RoundedCornerShape(7.dp))
                                    .clickable {
                                        if (saved != null) onSelectSavedPlace(saved) else onSavePlaceSlot(slot)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Icon(icon, null, tint = if (saved != null) accentColor else pal.ink.copy(alpha = 0.5f), modifier = Modifier.size(13.dp))
                                    Text(
                                        saved?.label ?: "+ ${slot.label.uppercase()}",
                                        color = pal.ink,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                Text("NEARBY SCAN", color = pal.ink.copy(alpha = 0.55f), fontSize = 9.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, letterSpacing = 1.sp)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    HORIZON_QUICK_FINDS.forEach { q ->
                        HorizonCadPillButton(
                            label = q.label,
                            icon = q.icon,
                            palette = pal,
                            accent = accentColor,
                            active = false,
                            onClick = { onQuickFind(q.query) },
                        )
                    }
                }

                Text("SCENIC LOOPS", color = pal.ink.copy(alpha = 0.55f), fontSize = 9.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, letterSpacing = 1.sp)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15, 30, 60).forEach { km ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(7.dp))
                                .background(pal.disc)
                                .border(1.dp, pal.lineSoft, RoundedCornerShape(7.dp))
                                .clickable { onGenerateLoop(km) }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("$km KM", color = pal.ink, fontSize = 10.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                        }
                    }
                }

                Text("AVOID FLAGS", color = pal.ink.copy(alpha = 0.55f), fontSize = 9.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, letterSpacing = 1.sp)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorizonFlagChip("TOLLS", avoidOptions.avoidTolls, pal, accentColor, Modifier.weight(1f), onToggleAvoidTolls)
                    HorizonFlagChip("HWY", avoidOptions.avoidHighways, pal, accentColor, Modifier.weight(1f), onToggleAvoidHighways)
                    HorizonFlagChip("DIRT", avoidOptions.avoidUnpaved, pal, accentColor, Modifier.weight(1f), onToggleAvoidUnpaved)
                }
            }

            // RIGHT COLUMN: Live Suggestions / Route Brief / Compare / History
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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("BRIEF" to "BRIEF", "RECENT" to "RECENT (${routeHistory.size})").forEach { (id, label) ->
                        val active = rightTab == id && suggestions.isEmpty()
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) accentColor.copy(alpha = 0.2f) else pal.disc)
                                .border(1.dp, if (active) accentColor else pal.lineSoft, RoundedCornerShape(6.dp))
                                .clickable { rightTab = id }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(label, color = if (active) accentColor else pal.ink, fontSize = 9.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    if (isRouting) {
                        CircularProgressIndicator(color = accentColor, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    }
                    if (routeCandidates.isNotEmpty()) {
                        Text(
                            "CLEAR",
                            color = pal.danger,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.clickable(onClick = onClearCandidates).padding(4.dp),
                        )
                    } else if (rightTab == "RECENT" && routeHistory.isNotEmpty()) {
                        Text(
                            "WIPE ALL",
                            color = pal.danger,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.clickable(onClick = onClearHistory).padding(4.dp),
                        )
                    }
                }

                if (!routeError.isNullOrBlank()) {
                    Text(
                        "ERR // $routeError",
                        color = pal.danger,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(pal.danger.copy(alpha = 0.12f))
                            .border(1.dp, pal.danger.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                            .padding(8.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    when {
                        suggestions.isNotEmpty() -> {
                            suggestions.forEach { s ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(pal.disc)
                                        .border(1.dp, pal.lineSoft, RoundedCornerShape(7.dp))
                                        .clickable {
                                            keyboardController?.hide()
                                            focusManager.clearFocus()
                                            onSelectSuggestion(s)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Rounded.Place, null, tint = accentColor, modifier = Modifier.size(16.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(s.shortName, color = pal.ink, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (s.displayLabel.isNotBlank()) {
                                            Text(s.displayLabel, color = pal.ink.copy(alpha = 0.6f), fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    Text("SET →", color = accentColor, fontSize = 9.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }

                        routeCandidates.isNotEmpty() -> {
                            routeCandidates.forEach { cand ->
                                val selected = activeRoute?.profile == cand.profile
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) accentColor.copy(alpha = 0.16f) else pal.disc)
                                        .border(1.dp, if (selected) accentColor else pal.lineSoft, RoundedCornerShape(8.dp))
                                        .clickable { onSelectComparedRoute(cand) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(cand.profile.name, color = if (selected) accentColor else pal.ink, fontSize = 11.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                                        Text(cand.destinationLabel, color = pal.ink.copy(alpha = 0.65f), fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(String.format(Locale.US, "%.1f km", cand.distanceKm), color = pal.ink, fontSize = 12.sp, fontWeight = FontWeight.Black, style = HorizonTnum)
                                        Text("${cand.durationMinutes} min", color = pal.ok, fontSize = 10.sp, fontWeight = FontWeight.Bold, style = HorizonTnum)
                                    }
                                }
                            }
                        }

                        rightTab == "BRIEF" -> {
                            if (activeRoute != null) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(accentColor.copy(alpha = 0.10f))
                                        .border(1.dp, accentColor.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text("ACTIVE VECTOR", color = accentColor, fontSize = 9.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, letterSpacing = 1.sp)
                                    Text(activeRoute.destinationLabel, color = pal.ink, fontSize = 14.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                        Text(String.format(Locale.US, "DIST %.1f km", activeRoute.distanceKm), color = pal.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, style = HorizonTnum)
                                        Text("ETA ${activeRoute.durationMinutes} min", color = pal.ok, fontSize = 11.sp, fontWeight = FontWeight.Bold, style = HorizonTnum)
                                        Text(activeRoute.profile.name, color = pal.warn, fontSize = 11.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                                    }
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(pal.disc)
                                        .border(1.dp, pal.lineDim, RoundedCornerShape(8.dp))
                                        .padding(18.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        "NO VECTOR LOCKED\nSearch a place, pick a saved slot, or load a GPX file.",
                                        color = pal.ink.copy(alpha = 0.55f),
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                }
                            }
                        }

                        else -> {
                            if (routeHistory.isEmpty()) {
                                Text("NO RECENT ROUTES", color = pal.ink.copy(alpha = 0.5f), fontSize = 11.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(12.dp))
                            } else {
                                routeHistory.take(12).forEach { h ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(pal.disc)
                                            .border(1.dp, pal.lineSoft, RoundedCornerShape(7.dp))
                                            .clickable { onSelectHistory(h) }
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(h.label, color = pal.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${h.profileName} • ${h.displayAddress}", color = pal.ink.copy(alpha = 0.55f), fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = "Delete",
                                            tint = pal.danger.copy(alpha = 0.85f),
                                            modifier = Modifier.size(16.dp).clickable { onDeleteHistory(h.placeKey) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Horizon Action Dock (Profile selector + Reverse/End + START RIDE)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(pal.panel)
                .border(1.dp, pal.line.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RouteProfile.entries.forEach { prof ->
                val active = selectedProfile == prof
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (active) accentColor.copy(alpha = 0.22f) else pal.disc)
                        .border(1.dp, if (active) accentColor else pal.lineSoft, RoundedCornerShape(7.dp))
                        .clickable { onSelectProfile(prof) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(prof.name, color = if (active) accentColor else pal.ink, fontSize = 11.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                }
            }
            if (activeRoute != null) {
                Box(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(pal.disc)
                        .border(1.dp, pal.lineSoft, RoundedCornerShape(7.dp))
                        .clickable(onClick = onReverseRoute)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = "Reverse", tint = pal.ink, modifier = Modifier.size(18.dp))
                }
                Box(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(pal.danger.copy(alpha = 0.16f))
                        .border(1.dp, pal.danger.copy(alpha = 0.7f), RoundedCornerShape(7.dp))
                        .clickable(onClick = onEndRoute)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("END", color = pal.danger, fontSize = 10.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                }
            }
            Box(
                modifier = Modifier
                    .weight(1.25f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(accentColor)
                    .clickable(onClick = onStartRoute),
                contentAlignment = Alignment.Center,
            ) {
                Text("START RIDE →", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, letterSpacing = 0.8.sp)
            }
        }
    }
}

@Composable
private fun HorizonCadPillButton(
    label: String,
    icon: ImageVector,
    palette: HorizonPalette,
    accent: Color,
    active: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (active) accent.copy(alpha = 0.2f) else palette.disc)
            .border(1.dp, if (active) accent else palette.lineSoft, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, null, tint = if (active) accent else palette.ink, modifier = Modifier.size(13.dp))
        Text(label, color = if (active) accent else palette.ink, fontSize = 9.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun HorizonFlagChip(
    label: String,
    checked: Boolean,
    palette: HorizonPalette,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (checked) accent.copy(alpha = 0.22f) else palette.disc)
            .border(1.dp, if (checked) accent else palette.lineSoft, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (checked) accent else palette.ink.copy(alpha = 0.72f), fontSize = 9.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
    }
}
