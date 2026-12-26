package com.redline.os.feature.navigation

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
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
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.core.database.RouteHistoryEntity
import com.redline.os.core.ui.theme.GlassTopReflection
import com.redline.os.core.ui.theme.LocalRedLineBrushes
import com.redline.os.core.ui.theme.LocalRedLineColors
import com.redline.os.core.ui.theme.redLineGlassChip
import com.redline.os.core.ui.theme.redLineInsetCard
import java.util.Locale

private enum class RouteHubTab(val label: String) {
    PLACES("Places"),
    LOOPS("Loops & Avoid"),
    RECENT("Recent"),
}

private data class QuickFindItem(val label: String, val query: String, val icon: ImageVector)

private val NEARBY_QUICK_FINDS = listOf(
    QuickFindItem("Fuel", "Fuel", Icons.Rounded.LocalGasStation),
    QuickFindItem("Food", "Restaurant", Icons.Rounded.Restaurant),
    QuickFindItem("Mechanic", "Motorcycle mechanic", Icons.Rounded.TwoWheeler),
    QuickFindItem("Hospital", "Hospital", Icons.Rounded.LocalHospital),
    QuickFindItem("Parking", "Parking", Icons.Rounded.LocalParking),
)

/**
 * Clean, zero-clutter Liquid Glass Route / GPX Planner:
 * - Slim header with inline GPS refresh pill + GPX + Free Ride + Close
 * - Search bar with Voice Mic & 1-tap Compare (Fastest vs Twisty vs Gravel)
 * - Segmented middle hub (Places | Loops & Avoid | Recent) — only 1 calm panel shown at a time
 * - Side-by-side multi-route comparison cards with distance, ETA & traffic delay color
 * - Generous bottom clearance above the persistent 2-Layer OS Taskbar
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RouteLauncherOverlay(
    originLabel: String,
    searchQuery: String,
    suggestions: List<PlaceSuggestion>,
    routeHistory: List<RouteHistoryEntity>,
    activeRoute: RouteResult? = null,
    routeCandidates: List<RouteResult> = emptyList(),
    savedPlaces: List<SavedPlace> = emptyList(),
    avoidOptions: RouteAvoidOptions = RouteAvoidOptions(),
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
    onSelectSavedPlace: (SavedPlace) -> Unit = {},
    onSavePlaceSlot: (SavedPlaceSlot) -> Unit = {},
    onQuickFind: (String) -> Unit = {},
    onGenerateLoop: (Int) -> Unit = {},
    onReverseRoute: () -> Unit = {},
    onToggleAvoidTolls: () -> Unit = {},
    onToggleAvoidHighways: () -> Unit = {},
    onToggleAvoidUnpaved: () -> Unit = {},
    onCompareRoutes: () -> Unit = {},
    onSelectComparedRoute: (RouteResult) -> Unit = {},
    onClearCandidates: () -> Unit = {},
    onStartRoute: () -> Unit,
    onImportGpx: (RouteResult) -> Unit,
    onGpxError: (String) -> Unit,
    onEndRoute: () -> Unit,
    onClose: () -> Unit,
) {
    val c = LocalRedLineColors.current
    val brushes = LocalRedLineBrushes.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var hubTab by remember { mutableStateOf(RouteHubTab.PLACES) }

    val imeVisible = WindowInsets.ime.getBottom(density) > 0

    DisposableEffect(Unit) {
        onDispose {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    val dismissKeyboard: () -> Unit = {
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    val gpxPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val fileName = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()?.substringBeforeLast('.') ?: "GPX Route"

        val parsed = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                GpxParser.parse(stream, fileName)
            }
        }.getOrNull()

        if (parsed != null) {
            dismissKeyboard()
            onImportGpx(parsed)
        } else {
            onGpxError("Could not parse GPX file.")
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrEmpty()) onQueryChange(spoken)
        }
    }

    val deepScrimAlpha = 0.89f + (0.04f * brushes.daylightProgress)

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = if (imeVisible) 0.dp else 92.dp)
            .windowInsetsPadding(WindowInsets.ime),
        color = Color.Transparent,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(c.bgCockpit.copy(alpha = deepScrimAlpha))
                .background(brushes.ambientBackdrop)
                .padding(horizontal = 18.dp, vertical = if (imeVisible) 10.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (imeVisible) 7.dp else 10.dp),
        ) {
            GlassTopReflection()

            // 1. Minimal Single-Row Header: Title + Inline GPS Pill + GPX / Free Ride / Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Route", color = c.textPrimary, fontSize = if (imeVisible) 16.sp else 19.sp, fontWeight = FontWeight.Black)
                    if (!imeVisible) {
                        Row(
                            modifier = Modifier
                                .height(30.dp)
                                .redLineGlassChip()
                                .clickable(onClick = onFetchGps)
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Rounded.MyLocation, contentDescription = "Refresh GPS", tint = Color(0xFF38BDF8), modifier = Modifier.size(13.dp))
                            Text(
                                originLabel.substringBefore("•").trim().ifBlank { "Live GPS" },
                                color = c.textPrimary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!imeVisible) {
                        Row(
                            modifier = Modifier
                                .height(32.dp)
                                .redLineGlassChip(accentColor = c.accent)
                                .clickable {
                                    dismissKeyboard()
                                    gpxPicker.launch(arrayOf("*/*"))
                                }
                                .padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = c.accent, modifier = Modifier.size(13.dp))
                            Text("GPX", color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        if (activeRoute != null) {
                            ActionPill("⇄ Return") {
                                dismissKeyboard()
                                onReverseRoute()
                            }
                            ActionPill("End") {
                                dismissKeyboard()
                                onEndRoute()
                            }
                        }
                    } else {
                        ActionPill("Hide Keys", dismissKeyboard)
                    }
                    ActionPill("✕") {
                        dismissKeyboard()
                        onClose()
                    }
                }
            }

            // 2. Clean Search Bar + Compare Action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { if (!typingLocked) onQueryChange(it) },
                    enabled = !typingLocked,
                    singleLine = true,
                    placeholder = { Text("Search place or Maps link...", color = c.textSecondary, fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(17.dp)) },
                    trailingIcon = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(end = 6.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Mic,
                                contentDescription = "Voice search",
                                tint = c.accent,
                                modifier = Modifier
                                    .size(19.dp)
                                    .clickable {
                                        dismissKeyboard()
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Say destination")
                                        }
                                        val ok = runCatching { voiceLauncher.launch(intent) }.isSuccess
                                        if (!ok) onGpxError("Voice search unavailable.")
                                    },
                            )
                            if (searchQuery.isNotEmpty()) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Clear",
                                    tint = c.textSecondary,
                                    modifier = Modifier.size(17.dp).clickable {
                                        onClearCandidates()
                                        onClearQuery()
                                    },
                                )
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = c.textPrimary,
                        unfocusedTextColor = c.textPrimary,
                        focusedBorderColor = c.accent,
                        unfocusedBorderColor = c.borderHairline.copy(alpha = 0.5f),
                        focusedContainerColor = c.bgPanel.copy(alpha = 0.62f),
                        unfocusedContainerColor = c.bgPanel.copy(alpha = 0.44f),
                    ),
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            dismissKeyboard()
                            if (searchQuery.isNotBlank()) onStartRoute()
                        },
                    ),
                    modifier = Modifier.weight(1f),
                )
                if (!imeVisible) {
                    Row(
                        modifier = Modifier
                            .height(50.dp)
                            .redLineGlassChip(accentColor = if (routeCandidates.isNotEmpty()) c.accent else null)
                            .clickable(enabled = !isRouting && searchQuery.isNotBlank()) {
                                dismissKeyboard()
                                onCompareRoutes()
                            }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.CompareArrows, contentDescription = "Compare routes", tint = if (searchQuery.isNotBlank()) c.accent else c.textSecondary, modifier = Modifier.size(16.dp))
                        Text("Compare", color = if (searchQuery.isNotBlank()) c.textPrimary else c.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 3. Calm Middle Zone: Suggestions / Compare Cards / Single Focused Tab Panel
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    routeError?.let { err ->
                        Text(
                            err,
                            color = c.danger,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.fillMaxWidth().redLineInsetCard(accentRim = c.danger).padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }

                    when {
                        // A) Search suggestions take full focus
                        suggestions.isNotEmpty() -> {
                            Column(modifier = Modifier.fillMaxWidth().redLineInsetCard()) {
                                suggestions.take(5).forEachIndexed { idx, s ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                dismissKeyboard()
                                                onSelectSuggestion(s)
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(Icons.Rounded.Place, contentDescription = null, tint = c.accent, modifier = Modifier.size(15.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(s.shortName, color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(s.displayLabel, color = c.textSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    if (idx < suggestions.take(5).lastIndex) {
                                        HorizontalDivider(color = c.borderHairline.copy(alpha = 0.3f), thickness = 0.6.dp)
                                    }
                                }
                            }
                        }

                        // B) Side-by-Side Multi-Route Comparison Cards
                        routeCandidates.isNotEmpty() && !imeVisible -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("SELECT ROUTE", color = c.textSecondary, fontSize = 9.5.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                                Text(
                                    "Clear",
                                    color = c.textSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable(onClick = onClearCandidates).padding(horizontal = 6.dp),
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                routeCandidates.forEach { rt ->
                                    val trafficTone = when {
                                        rt.trafficDelayMinutes > 10 -> c.danger
                                        rt.trafficDelayMinutes >= 3 -> c.warning
                                        else -> c.success
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .redLineInsetCard(accentRim = if (rt.profile == selectedProfile) c.accent else trafficTone)
                                            .clickable { onSelectComparedRoute(rt) }
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Text(rt.profile.label.uppercase(Locale.US), color = c.accent, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.9.sp)
                                        Text(
                                            String.format(Locale.US, "%d min", rt.durationMinutes),
                                            color = c.textPrimary,
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.Black,
                                            style = TextStyle(fontFeatureSettings = "tnum"),
                                        )
                                        Text(
                                            String.format(Locale.US, "%.1f km", rt.distanceKm),
                                            color = c.textSecondary,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            style = TextStyle(fontFeatureSettings = "tnum"),
                                        )
                                        Text(
                                            if (rt.trafficDelayMinutes >= 3) "+${rt.trafficDelayMinutes}m traffic" else "Clear flow",
                                            color = trafficTone,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }

                        // C) Single Focused Tabbed Panel (zero clutter!)
                        !imeVisible -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RouteHubTab.entries.forEach { tab ->
                                    val active = tab == hubTab
                                    Box(
                                        modifier = Modifier
                                            .height(30.dp)
                                            .redLineGlassChip(active = active)
                                            .clickable { hubTab = tab }
                                            .padding(horizontal = 14.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            tab.label,
                                            color = if (active) Color.White else c.textPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                activeRoute?.let { cur ->
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        String.format(Locale.US, "ACTIVE: %.1f km • %dm", cur.distanceKm, cur.durationMinutes),
                                        color = c.success,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                    )
                                }
                            }

                            AnimatedContent(
                                targetState = hubTab,
                                transitionSpec = { fadeIn(tween(170)) togetherWith fadeOut(tween(120)) },
                                label = "routeHubTabSwitch",
                            ) { activeTab ->
                                when (activeTab) {
                                    RouteHubTab.PLACES -> {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().redLineInsetCard().padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                SavedPlaceSlot.entries.forEach { slot ->
                                                    val saved = savedPlaces.firstOrNull { it.slot == slot }
                                                    val icon = when (slot) {
                                                        SavedPlaceSlot.HOME -> Icons.Rounded.Home
                                                        SavedPlaceSlot.WORK -> Icons.Rounded.Work
                                                        SavedPlaceSlot.GARAGE -> Icons.Rounded.TwoWheeler
                                                        SavedPlaceSlot.FAVORITE -> Icons.Rounded.Favorite
                                                    }
                                                    Row(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(38.dp)
                                                            .redLineGlassChip(active = saved != null)
                                                            .combinedClickable(
                                                                onClick = {
                                                                    dismissKeyboard()
                                                                    if (saved != null) onSelectSavedPlace(saved) else onSavePlaceSlot(slot)
                                                                },
                                                                onLongClick = { onSavePlaceSlot(slot) },
                                                            )
                                                            .padding(horizontal = 8.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.Center,
                                                    ) {
                                                        Icon(
                                                            if (saved != null) icon else Icons.Rounded.Add,
                                                            contentDescription = slot.label,
                                                            tint = if (saved != null) Color.White else c.textSecondary,
                                                            modifier = Modifier.size(14.dp),
                                                        )
                                                        Spacer(Modifier.width(5.dp))
                                                        Text(
                                                            slot.label,
                                                            color = if (saved != null) Color.White else c.textPrimary,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                        )
                                                    }
                                                }
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                            ) {
                                                NEARBY_QUICK_FINDS.forEach { item ->
                                                    Row(
                                                        modifier = Modifier
                                                            .height(32.dp)
                                                            .redLineGlassChip()
                                                            .clickable {
                                                                dismissKeyboard()
                                                                onQuickFind(item.query)
                                                            }
                                                            .padding(horizontal = 11.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                    ) {
                                                        Icon(item.icon, contentDescription = item.label, tint = c.accent, modifier = Modifier.size(13.dp))
                                                        Text(item.label, color = c.textPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    RouteHubTab.LOOPS -> {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().redLineInsetCard().padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text("LOOP", color = c.textSecondary, fontSize = 9.5.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp, modifier = Modifier.width(44.dp))
                                                listOf(30, 60, 100).forEach { km ->
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(34.dp)
                                                            .redLineGlassChip(accentColor = Color(0xFF38BDF8))
                                                            .clickable(enabled = !isRouting) {
                                                                dismissKeyboard()
                                                                onGenerateLoop(km)
                                                            },
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Text("$km km", color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, style = TextStyle(fontFeatureSettings = "tnum"))
                                                    }
                                                }
                                            }
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text("AVOID", color = c.textSecondary, fontSize = 9.5.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp, modifier = Modifier.width(44.dp))
                                                AvoidPill("Tolls", avoidOptions.avoidTolls, onToggleAvoidTolls, Modifier.weight(1f))
                                                AvoidPill("Highways", avoidOptions.avoidHighways, onToggleAvoidHighways, Modifier.weight(1f))
                                                AvoidPill("Unpaved", avoidOptions.avoidUnpaved, onToggleAvoidUnpaved, Modifier.weight(1f))
                                            }
                                        }
                                    }

                                    RouteHubTab.RECENT -> {
                                        if (routeHistory.isEmpty()) {
                                            Box(
                                                modifier = Modifier.fillMaxWidth().redLineInsetCard().padding(18.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text("No recent routes yet.", color = c.textSecondary, fontSize = 11.5.sp)
                                            }
                                        } else {
                                            Column(modifier = Modifier.fillMaxWidth().redLineInsetCard()) {
                                                routeHistory.take(4).forEachIndexed { idx, entry ->
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable {
                                                                dismissKeyboard()
                                                                onSelectHistory(entry)
                                                            }
                                                            .padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    ) {
                                                        Text("${entry.visitCount}×", color = c.accent, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                                        Text(entry.label, color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                                        Icon(
                                                            Icons.Rounded.Delete,
                                                            contentDescription = "Remove route",
                                                            tint = c.textSecondary,
                                                            modifier = Modifier.size(20.dp).clip(CircleShape).clickable { onDeleteHistory(entry.placeKey) }.padding(2.dp),
                                                        )
                                                    }
                                                    if (idx < routeHistory.take(4).lastIndex) {
                                                        HorizontalDivider(color = c.borderHairline.copy(alpha = 0.3f), thickness = 0.6.dp)
                                                    }
                                                }
                                                if (routeHistory.size > 1) {
                                                    HorizontalDivider(color = c.borderHairline.copy(alpha = 0.3f), thickness = 0.6.dp)
                                                    Text(
                                                        "Clear History",
                                                        color = c.danger,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier
                                                            .clickable(onClick = onClearHistory)
                                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                                    )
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

            // 4. Clean Bottom Action Bar: Profile Pills + START RIDE CTA
            AnimatedVisibility(
                visible = !imeVisible,
                enter = fadeIn(tween(180)) + expandVertically(tween(200, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(140, easing = FastOutSlowInEasing)),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RouteProfile.entries.forEach { prof ->
                            val active = prof == selectedProfile
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .redLineGlassChip(active = active)
                                    .clickable { onSelectProfile(prof) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(prof.label, color = if (active) Color.White else c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Button(
                        onClick = {
                            dismissKeyboard()
                            onStartRoute()
                        },
                        enabled = !isRouting && searchQuery.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.success,
                            contentColor = Color.Black,
                            disabledContainerColor = c.surfaceElevated,
                            disabledContentColor = c.textSecondary,
                        ),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.height(42.dp).width(164.dp),
                    ) {
                        if (isRouting) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), color = c.textPrimary, strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                            Text("Routing...", fontWeight = FontWeight.Black, fontSize = 12.sp)
                        } else {
                            Text("START RIDE →", fontWeight = FontWeight.Black, fontSize = 12.5.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AvoidPill(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalRedLineColors.current
    Box(
        modifier = modifier
            .height(34.dp)
            .redLineGlassChip(active = active)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (active) "✓ $label" else label,
            color = if (active) Color.White else c.textPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun ActionPill(label: String, onClick: () -> Unit) {
    val c = LocalRedLineColors.current
    Box(
        modifier = Modifier
            .height(32.dp)
            .redLineGlassChip()
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}
