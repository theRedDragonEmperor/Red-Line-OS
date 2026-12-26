package com.redline.os.feature.feedback

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.core.ui.theme.GlassTopReflection
import com.redline.os.core.ui.theme.LocalRedLineColors
import com.redline.os.core.ui.theme.LocalRedLineUiTokens
import com.redline.os.core.ui.theme.redLineGlassCard
import com.redline.os.core.ui.theme.redLineGlassChip
import com.redline.os.core.ui.theme.redLineGlassControl
import com.redline.os.core.ui.theme.redLineOverlayBackdrop
import kotlinx.coroutines.launch

@Composable
fun FeedbackDialog(
    feedbackRepo: FeedbackRepository,
    onClose: () -> Unit,
) {
    val c = LocalRedLineColors.current
    val ui = LocalRedLineUiTokens.current
    val scope = rememberCoroutineScope()

    var category by remember { mutableStateOf(FeedbackCategory.BUG) }
    var title by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 92.dp)
            .redLineOverlayBackdrop()
            .imePadding()
            .clickable(enabled = !submitting, onClick = onClose)
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .redLineGlassCard(cornerOverride = 26.dp)
                .clickable(enabled = false) {}
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassTopReflection()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .redLineGlassControl(active = true, accentColor = c.accent, cornerOverride = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("!", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Black)
                    }
                    Column {
                        Text("FEEDBACK", color = c.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp)
                        Text("Direct to RedLine OS repo", color = c.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                    }
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .redLineGlassControl(shapeOverride = CircleShape)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("✕", color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Black)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FeedbackCategory.entries.forEach { cat ->
                    val active = cat == category
                    val shortLabel = when (cat) {
                        FeedbackCategory.BUG -> "Bug"
                        FeedbackCategory.FEATURE -> "Idea"
                        FeedbackCategory.UI_FEEDBACK -> "UI"
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .redLineGlassChip(active = active)
                            .clickable { category = cat },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            shortLabel,
                            color = if (active) Color.White else c.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = c.textPrimary,
                unfocusedTextColor = c.textPrimary,
                focusedBorderColor = c.accent,
                unfocusedBorderColor = c.borderHairline.copy(alpha = 0.55f),
                focusedContainerColor = c.bgPanel.copy(alpha = 0.65f),
                unfocusedContainerColor = c.bgPanel.copy(alpha = 0.45f),
            )

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    statusMsg = null
                },
                singleLine = true,
                placeholder = { Text("Title", color = c.textSecondary, fontSize = 12.sp) },
                colors = fieldColors,
                shape = RoundedCornerShape(ui.controlCorner),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = details,
                onValueChange = { details = it },
                minLines = 2,
                maxLines = 3,
                placeholder = { Text("Message (optional)", color = c.textSecondary, fontSize = 12.sp) },
                colors = fieldColors,
                shape = RoundedCornerShape(ui.controlCorner),
                modifier = Modifier.fillMaxWidth(),
            )

            statusMsg?.let { msg ->
                Text(
                    msg,
                    color = if (statusIsError) c.danger else c.success,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            Button(
                onClick = {
                    if (submitting) return@Button
                    submitting = true
                    statusMsg = null
                    scope.launch {
                        val res = feedbackRepo.submitFeedback(category, title, details)
                        submitting = false
                        when (res) {
                            is FeedbackSubmitResult.CommittedToRepo -> {
                                statusIsError = false
                                statusMsg = res.message
                                title = ""
                                details = ""
                            }
                            is FeedbackSubmitResult.Error -> {
                                statusIsError = true
                                statusMsg = res.message
                            }
                        }
                    }
                },
                enabled = !submitting && title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth().height(46.dp),
            ) {
                Text(
                    if (submitting) "Sending..." else "Send",
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp,
                )
            }
        }
    }
}
