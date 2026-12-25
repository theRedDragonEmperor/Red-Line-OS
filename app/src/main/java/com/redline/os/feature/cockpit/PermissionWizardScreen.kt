package com.redline.os.feature.cockpit

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.core.database.IceCardEntity
import com.redline.os.core.ui.theme.LocalRedLineColors
import com.redline.os.core.ui.theme.LocalRedLineUiTokens
import com.redline.os.core.ui.theme.redLineInsetCard
import com.redline.os.core.ui.theme.redLineOverlayBackdrop
import com.redline.os.feature.safety.SosEmergencyDispatcher

private val BLOOD_GROUPS = listOf("O+", "O-", "A+", "A-", "B+", "B-", "AB+", "AB-")

/**
 * First-time Cockpit Setup Wizard:
 * 1. Core Permissions (GPS + BT + Audio + SEND_SMS for Crash SOS + Notification Access + Battery Survival)
 * 2. Mandatory-prompted Emergency Contact & Medical ICE setup (skippable if user wants to preview first)
 */
@Composable
fun PermissionWizardScreen(
    hasLocation: Boolean,
    hasSmsPermission: Boolean,
    hasNotificationAccess: Boolean,
    iceCard: IceCardEntity,
    onRequestPermissions: () -> Unit,
    onSaveIceCard: (IceCardEntity) -> Unit,
    onContinueToCockpit: () -> Unit,
) {
    val c = LocalRedLineColors.current
    val ui = LocalRedLineUiTokens.current
    val context = LocalContext.current
    val brand = Build.MANUFACTURER.orEmpty()

    val existingPhones = remember(iceCard.emergencyPhone) {
        SosEmergencyDispatcher.parseEmergencyContacts(iceCard.emergencyPhone)
            .filter { it != "112" }
    }
    var riderName by remember(iceCard) { mutableStateOf(if (iceCard.riderName == "Rider") "" else iceCard.riderName) }
    var bloodGroup by remember(iceCard) { mutableStateOf(iceCard.bloodGroup.ifBlank { "O+" }) }
    var allergies by remember(iceCard) { mutableStateOf(if (iceCard.allergies == "None") "" else iceCard.allergies) }
    var contactName by remember(iceCard) {
        mutableStateOf(if (iceCard.emergencyContactName == "Emergency") "" else iceCard.emergencyContactName)
    }
    var primaryPhone by remember(iceCard) { mutableStateOf(existingPhones.getOrNull(0).orEmpty()) }
    var secondaryPhone by remember(iceCard) { mutableStateOf(existingPhones.getOrNull(1).orEmpty()) }
    var iceError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .redLineOverlayBackdrop()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("REDLINE OS", color = c.accent, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            Text("First-Time Cockpit & Emergency SOS Setup", color = c.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Black)
            Text(
                "Grant permissions & add your emergency contacts so Crash SOS can auto-send your pinpoint GPS location 18s after an impact.",
                color = c.textSecondary,
                fontSize = 12.sp,
            )
        }

        // Row 1: Permissions Cards
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WizardCard(
                modifier = Modifier.weight(1f),
                title = "GPS • BT • Audio • SMS",
                status = if (hasLocation && hasSmsPermission) "READY" else if (hasLocation) "NO SMS" else "REQUIRED",
                ok = hasLocation && hasSmsPermission,
                actionLabel = "Grant Permissions",
                onClick = onRequestPermissions,
            )
            WizardCard(
                modifier = Modifier.weight(1f),
                title = "Media Bridge Access",
                status = if (hasNotificationAccess) "LINKED" else "ACTION",
                ok = hasNotificationAccess,
                actionLabel = "Notification Access",
                onClick = {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                },
            )
            WizardCard(
                modifier = Modifier.weight(1f),
                title = "Battery Survival ($brand)",
                status = "RECOMMENDED",
                ok = false,
                actionLabel = "Open Autostart / Battery",
                onClick = { openOemBatterySettings(context) },
            )
        }

        // Row 2: First-Time Emergency Contact & Medical ICE Card Setup
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .redLineInsetCard(ui.cardCorner)
                .border(
                    width = ui.borderWidth,
                    color = if (SosEmergencyDispatcher.isIceCardConfigured(iceCard)) c.success.copy(alpha = 0.7f) else c.danger.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(ui.cardCorner),
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "EMERGENCY CONTACT & MEDICAL ICE (CRASH SOS)",
                    color = c.danger,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                )
                Text(
                    if (SosEmergencyDispatcher.isIceCardConfigured(iceCard)) "SAVED" else "REQUIRED FOR AUTO-SOS",
                    color = if (SosEmergencyDispatcher.isIceCardConfigured(iceCard)) c.success else c.warning,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Black,
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WizardField(
                    modifier = Modifier.weight(1f),
                    label = "Your Name",
                    value = riderName,
                    onValueChange = { riderName = it },
                )
                WizardField(
                    modifier = Modifier.weight(1f),
                    label = "Emergency Contact Name",
                    value = contactName,
                    onValueChange = { contactName = it },
                )
                WizardField(
                    modifier = Modifier.weight(1f),
                    label = "Allergies / Medical Notes",
                    value = allergies,
                    onValueChange = { allergies = it },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WizardField(
                    modifier = Modifier.weight(1.1f),
                    label = "Primary ICE Phone *",
                    value = primaryPhone,
                    keyboardType = KeyboardType.Phone,
                    onValueChange = {
                        primaryPhone = it
                        iceError = null
                    },
                )
                WizardField(
                    modifier = Modifier.weight(1.1f),
                    label = "Secondary Phone (Optional)",
                    value = secondaryPhone,
                    keyboardType = KeyboardType.Phone,
                    onValueChange = { secondaryPhone = it },
                )
                Row(
                    modifier = Modifier
                        .weight(1.3f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BLOOD_GROUPS.forEach { bg ->
                        val active = bloodGroup == bg
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) c.danger else c.bgPanel)
                                .border(1.dp, if (active) c.danger else c.borderHairline, RoundedCornerShape(8.dp))
                                .clickable { bloodGroup = bg }
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                        ) {
                            Text(
                                bg,
                                color = if (active) Color.White else c.textPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                }
            }

            if (iceError != null) {
                Text(iceError!!, color = c.danger, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Bottom Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onContinueToCockpit) {
                Text("Skip for now (set later in Garage)", color = c.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = {
                    val cleanedPrimary = SosEmergencyDispatcher.parseEmergencyContacts(primaryPhone).firstOrNull().orEmpty()
                    val cleanedSecondary = SosEmergencyDispatcher.parseEmergencyContacts(secondaryPhone).firstOrNull().orEmpty()
                    if (cleanedPrimary.length < 7) {
                        iceError = "Please enter a valid primary emergency phone (at least 7 digits), or tap Skip for now."
                        return@Button
                    }
                    val combinedPhones = listOf(cleanedPrimary, cleanedSecondary)
                        .filter { it.length >= 7 }
                        .distinct()
                        .joinToString(", ")
                    onSaveIceCard(
                        iceCard.copy(
                            id = 1,
                            riderName = riderName.trim().ifBlank { "Rider" },
                            bloodGroup = bloodGroup.ifBlank { "O+" },
                            allergies = allergies.trim().ifBlank { "None" },
                            emergencyContactName = contactName.trim().ifBlank { "Emergency Contact" },
                            emergencyPhone = combinedPhones,
                        ),
                    )
                    onContinueToCockpit()
                },
                colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.height(48.dp),
            ) {
                Text("Save SOS Contact & Enter Cockpit →", color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun WizardField(
    modifier: Modifier,
    label: String,
    value: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    onValueChange: (String) -> Unit,
) {
    val c = LocalRedLineColors.current
    val ui = LocalRedLineUiTokens.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        label = { Text(label, fontSize = 9.5.sp, color = c.textSecondary, maxLines = 1) },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = c.textPrimary,
            unfocusedTextColor = c.textPrimary,
            focusedBorderColor = c.accent,
            unfocusedBorderColor = c.borderHairline.copy(alpha = 0.55f),
            focusedContainerColor = c.bgPanel.copy(alpha = 0.65f),
            unfocusedContainerColor = c.bgPanel.copy(alpha = 0.45f),
        ),
        shape = RoundedCornerShape(ui.controlCorner),
        modifier = modifier,
    )
}

@Composable
private fun WizardCard(
    modifier: Modifier,
    title: String,
    status: String,
    ok: Boolean,
    actionLabel: String,
    onClick: () -> Unit,
) {
    val c = LocalRedLineColors.current
    val ui = LocalRedLineUiTokens.current
    Column(
        modifier = modifier
            .redLineInsetCard(cornerOverride = ui.cardCorner, accentRim = if (ok) c.success else null)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, color = c.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            Text(
                status,
                color = if (ok) c.success else c.warning,
                fontSize = 9.sp,
                fontWeight = FontWeight.Black,
            )
        }
        OutlinedButton(
            onClick = onClick,
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier.fillMaxWidth().height(42.dp),
        ) {
            Text(actionLabel, color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

private fun openOemBatterySettings(context: Context) {
    val pkg = context.packageName
    val candidates = listOf(
        Intent().setClassName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
        Intent().setClassName("com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"),
        Intent().setClassName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
        Intent().setClassName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$pkg")),
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
    )
    for (intent in candidates) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(intent) }.isSuccess) return
    }
}
