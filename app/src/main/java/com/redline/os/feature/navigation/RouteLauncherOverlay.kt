package com.redline.os.feature.navigation

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.core.database.RouteHistoryEntity
import com.redline.os.core.ui.theme.LocalRedLineColors
import com.redline.os.core.ui.theme.redLineOverlayBackdrop

/**
 * Compact landscape Route / GPX Overlay with IME-adaptive layout:
 * - Keyboard closed: Origin bar + Search + Suggestions + aligned Profile/Start footer.
 * - Keyboard open: Collapses Origin & Footer automatically so Search + Suggestions
 *   always fit cleanly above the landscape soft keyboard with zero overlap or clipping.
 */
@Composable
fun RouteLauncherOverlay(
    originLabel: String,
    searchQuery: String,
    suggestions: List<PlaceSuggestion>,
    routeHistory: List<RouteHistoryEntity>,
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
    onStartRoute: () -> Unit,
    onImportGpx: (RouteResult) -> Unit,
    onGpxError: (String) -> Unit,
    onEndRoute: () -> Unit,
    onClose: () -> Unit
) {
    val c = LocalRedLineColors.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val scrollState = rememberScrollState()
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val imeVisible = imeBottomPx > 0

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
        contract = ActivityResultContracts.OpenDocument()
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
            onGpxError("Could not parse GPX file. Make sure it contains valid <trkpt> or <rtept> points.")
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrEmpty()) {
                onQueryChange(spoken)
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = if (imeVisible) 0.dp else 82.dp)
            .windowInsetsPadding(WindowInsets.ime),
        color = Color.Transparent
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .redLineOverlayBackdrop()
                .padding(horizontal = 16.dp, vertical = if (imeVisible) 8.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (imeVisible) 6.dp else 10.dp)
        ) {
            // Compact Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Route / GPX",
                        color = c.textPrimary,
                        fontSize = if (imeVisible) 15.sp else 18.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        "TOMTOM LIVE • VALHALLA • OSRM",
                        color = c.accent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.6.sp,
                        modifier = Modifier
                            .background(c.accent.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                            .border(1.dp, c.accent.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!imeVisible) {
                        Row(
                            modifier = Modifier
                                .height(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(c.surfaceElevated)
                                .border(1.dp, c.accent.copy(alpha = 0.65f), RoundedCornerShape(9.dp))
                                .clickable {
                                    dismissKeyboard()
                                    gpxPicker.launch(arrayOf("*/*"))
                                }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = c.accent, modifier = Modifier.size(14.dp))
                            Text("Import GPX", color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        ActionPill("Free Ride") {
                            dismissKeyboard()
                            onEndRoute()
                        }
                    } else {
                        ActionPill("Hide Keys", dismissKeyboard)
                    }
                    ActionPill("✕ Close") {
                        dismissKeyboard()
                        onClose()
                    }
                }
            }

            // Origin Bar (auto-collapses when landscape keyboard is open so suggestions fit!)
            AnimatedVisibility(
                visible = !imeVisible,
                enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) + expandVertically(tween(240, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(150, easing = FastOutSlowInEasing)) + shrinkVertically(tween(180, easing = FastOutSlowInEasing))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .background(c.surfaceCard, RoundedCornerShape(12.dp))
                        .border(1.dp, c.borderHairline, RoundedCornerShape(12.dp))
                        .padding(start = 12.dp, end = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.size(8.dp).background(Color(0xFF38BDF8), CircleShape))
                        Column {
                            Text("FROM", color = c.textSecondary, fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
                            Text(
                                originLabel,
                                color = c.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Button(
                        onClick = onFetchGps,
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Fetch GPS", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }

            // Destination Search Bar (always pinned cleanly at top)
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { if (!typingLocked) onQueryChange(it) },
                enabled = !typingLocked,
                singleLine = true,
                placeholder = { Text("Search place, lat,lng or Google Maps link...", color = c.textSecondary, fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(end = 6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Mic,
                            contentDescription = "Voice search",
                            tint = c.accent,
                            modifier = Modifier
                                .size(20.dp)
                                .clickable {
                                    dismissKeyboard()
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Say destination city or place")
                                    }
                                    val ok = runCatching { voiceLauncher.launch(intent) }.isSuccess
                                    if (!ok) onGpxError("Voice search unavailable on this device.")
                                }
                        )
                        if (searchQuery.isNotEmpty()) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Clear",
                                tint = c.textSecondary,
                                modifier = Modifier.size(18.dp).clickable(onClick = onClearQuery)
                            )
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = c.textPrimary,
                    unfocusedTextColor = c.textPrimary,
                    disabledTextColor = c.textSecondary,
                    focusedContainerColor = c.surfaceCard,
                    unfocusedContainerColor = c.surfaceCard,
                    focusedBorderColor = c.accent,
                    unfocusedBorderColor = c.borderHairline,
                    cursorColor = c.accent
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(
                    onGo = {
                        dismissKeyboard()
                        if (searchQuery.isNotBlank() && !isRouting) onStartRoute()
                    }
                ),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            // Scrollable Error + Suggestions slot (expands to fill all remaining room cleanly)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (typingLocked) {
                    Text(
                        "Typing locked while moving (>10 km/h) — stop bike to search.",
                        color = c.warning,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (!routeError.isNullOrBlank()) {
                    Text(
                        routeError,
                        color = c.danger,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(c.danger.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                            .border(1.dp, c.danger.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                if (suggestions.isNotEmpty()) {
                    val shownSuggestions = suggestions.take(5)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.surfaceCard)
                            .border(1.dp, c.borderHairline, RoundedCornerShape(12.dp))
                    ) {
                        shownSuggestions.forEachIndexed { idx, s ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        dismissKeyboard()
                                        onSelectSuggestion(s)
                                    }
                                    .padding(horizontal = 12.dp, vertical = if (imeVisible) 7.dp else 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                Icon(Icons.Rounded.Place, contentDescription = null, tint = c.accent, modifier = Modifier.size(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        s.shortName,
                                        color = c.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        s.displayLabel,
                                        color = c.textSecondary,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (idx < shownSuggestions.lastIndex) {
                                HorizontalDivider(color = c.borderHairline.copy(alpha = 0.5f), thickness = 0.6.dp)
                            }
                        }
                    }
                } else if (searchQuery.isBlank() && routeHistory.isNotEmpty()) {
                    val shownHistory = routeHistory.take(8)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.surfaceCard)
                            .border(1.dp, c.borderHairline, RoundedCornerShape(12.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Rounded.History, contentDescription = null, tint = c.accent, modifier = Modifier.size(14.dp))
                                Text(
                                    "FREQUENT & RECENT ROUTES",
                                    color = c.textSecondary,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.sp
                                )
                            }
                            Text(
                                "Clear",
                                color = c.danger,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onClearHistory)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        HorizontalDivider(color = c.borderHairline.copy(alpha = 0.6f), thickness = 0.7.dp)
                        shownHistory.forEachIndexed { idx, entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        dismissKeyboard()
                                        onSelectHistory(entry)
                                    }
                                    .padding(start = 12.dp, end = 8.dp, top = if (imeVisible) 6.dp else 8.dp, bottom = if (imeVisible) 6.dp else 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .background(c.accent.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                                        .border(1.dp, c.accent.copy(alpha = 0.42f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "${entry.visitCount}×",
                                        color = c.accent,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        entry.label,
                                        color = c.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        entry.displayAddress,
                                        color = c.textSecondary,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    entry.profileName,
                                    color = c.textSecondary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .background(c.surfaceElevated, RoundedCornerShape(5.dp))
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Remove route",
                                    tint = c.textSecondary,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .clickable { onDeleteHistory(entry.placeKey) }
                                        .padding(2.dp)
                                )
                            }
                            if (idx < shownHistory.lastIndex) {
                                HorizontalDivider(color = c.borderHairline.copy(alpha = 0.45f), thickness = 0.6.dp)
                            }
                        }
                    }
                }
            }

            // Aligned Footer Bar: Profile Selector (left) + START RIDE CTA (right)
            AnimatedVisibility(
                visible = !imeVisible,
                enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) + expandVertically(tween(240, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(150, easing = FastOutSlowInEasing)) + shrinkVertically(tween(180, easing = FastOutSlowInEasing))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RouteProfile.entries.forEach { prof ->
                            val active = prof == selectedProfile
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) c.accent else c.surfaceElevated)
                                    .border(1.dp, if (active) c.accent else c.borderHairline, RoundedCornerShape(10.dp))
                                    .clickable { onSelectProfile(prof) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    prof.label,
                                    color = if (active) Color.White else c.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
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
                            disabledContentColor = c.textSecondary
                        ),
                        shape = RoundedCornerShape(11.dp),
                        modifier = Modifier.height(44.dp).width(164.dp)
                    ) {
                        if (isRouting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                color = c.textPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Routing...", fontWeight = FontWeight.Black, fontSize = 12.sp)
                        } else {
                            Text("START RIDE →", fontWeight = FontWeight.Black, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionPill(label: String, onClick: () -> Unit) {
    val c = LocalRedLineColors.current
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(c.surfaceElevated)
            .border(1.dp, c.borderHairline, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}
