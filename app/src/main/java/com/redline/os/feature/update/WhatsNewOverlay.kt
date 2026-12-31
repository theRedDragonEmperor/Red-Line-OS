package com.redline.os.feature.update

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.core.ui.theme.GlassTopReflection
import com.redline.os.core.ui.theme.LocalRedLineColors
import com.redline.os.core.ui.theme.redLineGlassCard
import com.redline.os.core.ui.theme.redLineGlassChip
import com.redline.os.core.ui.theme.redLineGlassControl
import com.redline.os.core.ui.theme.redLineInsetCard

/**
 * Compact one-time Liquid Glass overview popup shown once after installing an update.
 * Uses a weighted scrollable body so the header and bottom "Got It" button ALWAYS
 * stay completely visible on short landscape phones, foldables, and tablets.
 */
@Composable
fun WhatsNewOverlay(
    info: WhatsNewInfo,
    onDismiss: () -> Unit,
) {
    val c = LocalRedLineColors.current
    val scrollState = rememberScrollState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.66f))
            .clickable(onClick = onDismiss)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = if (info.isMultiUpdate) 580.dp else 490.dp)
                .fillMaxWidth()
                .redLineGlassCard(cornerOverride = 22.dp, accentRim = c.accent)
                .clickable(enabled = false) {},
        ) {
            Box(
                modifier = Modifier.matchParentSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                GlassTopReflection()
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Pinned Header (never clipped)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .redLineGlassControl(active = true, accentColor = c.accent, cornerOverride = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = info.title,
                                color = c.textPrimary,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (info.isMultiUpdate) {
                                    "Combined summary of all updates since last launch"
                                } else {
                                    "Update installed • Quick overview"
                                },
                                color = c.textSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .redLineGlassChip(accentColor = c.accent)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = if (info.isMultiUpdate) "${info.entries.size} UPDATES" else info.versionLabel,
                            color = c.accent,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }

                // Crisp top divider separating pinned header from scrollable items
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(c.borderHairline.copy(alpha = 0.55f)),
                )

                // Weighted Scrollable Body — shrinks smoothly on short screens so footer button is NEVER squished
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(12.dp))
                        .verticalScroll(scrollState)
                        .padding(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    if (info.isMultiUpdate) {
                        info.entries.forEachIndexed { idx, entry ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .redLineInsetCard(
                                        cornerOverride = 12.dp,
                                        accentRim = if (idx == 0) c.accent.copy(alpha = 0.55f) else null,
                                    )
                                    .padding(horizontal = 11.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .redLineGlassChip(active = idx == 0, accentColor = c.accent)
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = entry.tagLabel,
                                            color = if (idx == 0) Color.White else c.textPrimary,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Black,
                                            maxLines = 1,
                                        )
                                    }
                                    Text(
                                        text = entry.title,
                                        color = c.textPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        lineHeight = 15.sp,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                entry.highlights.forEach { bullet ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 5.dp)
                                                .size(4.5.dp)
                                                .background(c.accent, CircleShape),
                                        )
                                        Text(
                                            text = bullet,
                                            color = c.textSecondary,
                                            fontSize = 10.sp,
                                            lineHeight = 13.5.sp,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        info.highlights.forEach { bullet ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier.padding(vertical = 2.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 5.dp)
                                        .size(6.5.dp)
                                        .background(c.accent, CircleShape),
                                )
                                Text(
                                    text = bullet,
                                    color = c.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    lineHeight = 16.sp,
                                )
                            }
                        }
                    }
                }

                // Bottom divider + subtle scroll hint when more updates lie below
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(1.dp)
                            .background(c.borderHairline.copy(alpha = 0.55f)),
                    )
                    if (scrollState.canScrollForward) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(
                                Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = c.textSecondary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "Scroll for more",
                                color = c.textSecondary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(1.dp)
                                .background(c.borderHairline.copy(alpha = 0.55f)),
                        )
                    }
                }

                // Pinned Full-Height Footer Button (ALWAYS visible & crisp!)
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp),
                ) {
                    Text(
                        text = "Got It",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.6.sp,
                    )
                }
            }
        }
    }
}
