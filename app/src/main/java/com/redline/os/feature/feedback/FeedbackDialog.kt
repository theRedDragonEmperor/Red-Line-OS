package com.redline.os.feature.feedback

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.core.ui.theme.LocalRedLineColors
import kotlinx.coroutines.launch

@Composable
fun FeedbackDialog(
    feedbackRepo: FeedbackRepository,
    onClose: () -> Unit
) {
    val c = LocalRedLineColors.current
    val scope = rememberCoroutineScope()
    var category by remember { mutableStateOf(FeedbackCategory.BUG) }
    var title by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    Surface(
        modifier = Modifier.fillMaxSize().padding(bottom = 86.dp),
        color = c.bgCockpit.copy(alpha = 0.96f)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Send Feedback / Report Bug", color = c.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Black)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.surfaceElevated)
                        .border(1.dp, c.borderHairline, RoundedCornerShape(8.dp))
                        .clickable(onClick = onClose)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("✕ Close", color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FeedbackCategory.entries.forEach { cat ->
                        val active = cat == category
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) c.accent else c.surfaceElevated)
                                .border(1.dp, if (active) c.accent else c.borderHairline, RoundedCornerShape(10.dp))
                                .clickable { category = cat },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(cat.label, color = if (active) Color.White else c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    placeholder = { Text("Short title (e.g. Map zoom glitch / Add drag timer)", color = c.textSecondary) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    minLines = 3,
                    maxLines = 4,
                    placeholder = { Text("Describe steps, query, or suggestion...", color = c.textSecondary) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                statusMsg?.let { msg ->
                    Text(msg, color = c.success, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(
                    onClick = {
                        if (submitting) return@Button
                        submitting = true
                        scope.launch {
                            val res = feedbackRepo.submitFeedback(category, title, details)
                            submitting = false
                            statusMsg = when (res) {
                                is FeedbackSubmitResult.CommittedToRepo -> res.message
                                is FeedbackSubmitResult.OpenedIssueFallback -> res.message
                                is FeedbackSubmitResult.Error -> res.message
                            }
                        }
                    },
                    enabled = !submitting && title.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(
                        if (submitting) "Sending..." else "Submit to Repo →",
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}
