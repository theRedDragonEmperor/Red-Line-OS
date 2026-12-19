package com.redline.os.feature.cockpit

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.core.ui.theme.LocalRedLineColors

/**
 * Phase 1 Permission Wizard with OEM Battery-Kill / Autostart deep links
 * tailored to Xiaomi (MIUI), OnePlus (OxygenOS), Samsung (OneUI), Vivo & Oppo.
 */
@Composable
fun PermissionWizardScreen(
    hasLocation: Boolean,
    hasNotificationAccess: Boolean,
    onRequestPermissions: () -> Unit,
    onContinueToCockpit: () -> Unit
) {
    val c = LocalRedLineColors.current
    val context = LocalContext.current
    val brand = Build.MANUFACTURER.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bgCockpit)
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text("REDLINE OS", color = c.accent, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            Spacer(Modifier.height(4.dp))
            Text("Cockpit Setup & Permissions", color = c.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(
                "Grant GPS, Bluetooth & Notification Access so background telemetry and Mochy/Spotify auto-detection stay alive mid-ride.",
                color = c.textSecondary,
                fontSize = 13.sp
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            WizardCard(
                modifier = Modifier.weight(1f),
                title = "GPS + BT + Audio",
                status = if (hasLocation) "READY" else "REQUIRED",
                ok = hasLocation,
                actionLabel = "Grant Permissions",
                onClick = onRequestPermissions
            )
            WizardCard(
                modifier = Modifier.weight(1f),
                title = "Media Bridge Access",
                status = if (hasNotificationAccess) "LINKED" else "ACTION",
                ok = hasNotificationAccess,
                actionLabel = "Notification Access",
                onClick = {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
            )
            WizardCard(
                modifier = Modifier.weight(1f),
                title = "Battery Survival ($brand)",
                status = "RECOMMENDED",
                ok = false,
                actionLabel = "Open Autostart / Battery",
                onClick = { openOemBatterySettings(context) }
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Button(
                onClick = onContinueToCockpit,
                colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(52.dp)
            ) {
                Text("Enter Cockpit HUD →", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun WizardCard(
    modifier: Modifier,
    title: String,
    status: String,
    ok: Boolean,
    actionLabel: String,
    onClick: () -> Unit
) {
    val c = LocalRedLineColors.current
    Column(
        modifier = modifier
            .background(c.surfaceCard, RoundedCornerShape(14.dp))
            .border(1.dp, if (ok) c.success else c.borderHairline, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(
                status,
                color = if (ok) c.success else c.warning,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black
            )
        }
        OutlinedButton(
            onClick = onClick,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) {
            Text(actionLabel, color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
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
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    )
    for (intent in candidates) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(intent) }.isSuccess) return
    }
}
