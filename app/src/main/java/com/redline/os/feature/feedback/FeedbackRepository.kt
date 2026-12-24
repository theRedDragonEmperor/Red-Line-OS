package com.redline.os.feature.feedback

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Base64
import com.redline.os.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

enum class FeedbackCategory(val label: String, val sectionHeader: String) {
    BUG("Bug Report", "## 2. Bug Reports & Glitches"),
    FEATURE("Feature Request", "## 4. Feature Suggestions & Future Ideas"),
    UI_FEEDBACK("UI / Audio Feedback", "## 3. UI, Ergonomics & Audio Feedback")
}

sealed class FeedbackSubmitResult {
    data class CommittedToRepo(val message: String) : FeedbackSubmitResult()
    data class OpenedIssueFallback(val message: String) : FeedbackSubmitResult()
    data class Error(val message: String) : FeedbackSubmitResult()
}

/**
 * Submits in-app Bug Reports, Feature Requests & UI Feedback directly into
 * FEEDBACK_AND_SUGGESTIONS.md on GitHub when FEEDBACK_ENDPOINT_URL or
 * GITHUB_FEEDBACK_TOKEN is provided via git-ignored local.properties.
 * Otherwise opens a pre-filled GitHub Issue (zero-token safe fallback for public APKs).
 */
@Singleton
class FeedbackRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    suspend fun submitFeedback(
        category: FeedbackCategory,
        title: String,
        details: String
    ): FeedbackSubmitResult = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim()
        val cleanDetails = details.trim()
        if (cleanTitle.isBlank()) return@withContext FeedbackSubmitResult.Error("Please enter a short title")

        val device = "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})"
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val entry = buildMarkdownEntry(category, cleanTitle, cleanDetails, device, dateStr)

        // 1. Preferred: Serverless proxy endpoint (Cloudflare Worker / Vercel)
        val endpoint = BuildConfig.FEEDBACK_ENDPOINT_URL
        if (endpoint.isNotBlank()) {
            val ok = postToProxy(endpoint, category.label, cleanTitle, entry)
            if (ok) return@withContext FeedbackSubmitResult.CommittedToRepo("Saved to FEEDBACK_AND_SUGGESTIONS.md ✓")
        }

        // 2. Personal build: Direct GitHub Contents API using git-ignored token
        val token = BuildConfig.GITHUB_FEEDBACK_TOKEN
        if (token.isNotBlank()) {
            val ok = appendToGitHubFile(token, category, entry, cleanTitle)
            if (ok) return@withContext FeedbackSubmitResult.CommittedToRepo("Committed to FEEDBACK_AND_SUGGESTIONS.md ✓")
        }

        // 3. Public APK safe fallback: Pre-filled GitHub Issue
        openGitHubIssue(category, cleanTitle, cleanDetails, device)
        FeedbackSubmitResult.OpenedIssueFallback("Opened pre-filled GitHub Issue ✓")
    }

    private fun buildMarkdownEntry(
        category: FeedbackCategory,
        title: String,
        details: String,
        device: String,
        dateStr: String
    ): String {
        val userId = "rider-${Build.MODEL.filter { it.isLetterOrDigit() }.takeLast(4).lowercase()}"
        val safeTitle = title.replace("|", "/").replace("\n", " ")
        val safeDetails = details.ifBlank { "-" }.replace("|", "/").replace("\n", " ")
        return if (category == FeedbackCategory.UI_FEEDBACK) {
            "| `$userId` | `UI / Audio` | $safeTitle | $safeDetails | `$device • ${BuildConfig.VERSION_NAME}` | `$dateStr` | `New` |"
        } else {
            "| `$userId` | $safeTitle | $safeDetails | `$device • ${BuildConfig.VERSION_NAME}` | `$dateStr` | `New` |"
        }
    }

    private fun postToProxy(endpoint: String, category: String, title: String, markdown: String): Boolean =
        runCatching {
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 6000
                readTimeout = 8000
                setRequestProperty("Content-Type", "application/json")
            }
            val payload = JSONObject()
                .put("category", category)
                .put("title", title)
                .put("markdown", markdown)
                .toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            conn.disconnect()
            code in 200..299
        }.getOrDefault(false)

    private fun appendToGitHubFile(
        token: String,
        category: FeedbackCategory,
        entry: String,
        title: String
    ): Boolean = runCatching {
        val getConn = (URL(CONTENTS_API).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000
            readTimeout = 8000
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "RedLineOS-Android")
        }
        val body = getConn.inputStream.bufferedReader().use { it.readText() }
        getConn.disconnect()
        val json = JSONObject(body)
        val sha = json.getString("sha")
        val rawB64 = json.getString("content").replace("\n", "").replace("\r", "")
        val currentMd = String(Base64.decode(rawB64, Base64.DEFAULT), Charsets.UTF_8)

        val updatedMd = if (currentMd.contains(category.sectionHeader)) {
            val secIdx = currentMd.indexOf(category.sectionHeader)
            val sepIdx = currentMd.indexOf("| :--- |", secIdx)
            val lineEnd = if (sepIdx != -1) currentMd.indexOf('\n', sepIdx) else -1
            if (lineEnd != -1) {
                currentMd.substring(0, lineEnd + 1) + entry + "\n" + currentMd.substring(lineEnd + 1)
            } else {
                currentMd.replaceFirst(category.sectionHeader, "${category.sectionHeader}\n$entry")
            }
        } else {
            "$currentMd\n$entry"
        }

        val putConn = (URL(CONTENTS_API).openConnection() as HttpURLConnection).apply {
            requestMethod = "PUT"
            doOutput = true
            connectTimeout = 6000
            readTimeout = 8000
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("User-Agent", "RedLineOS-Android")
        }
        val putPayload = JSONObject()
            .put("message", "feedback(${category.label.lowercase()}): $title")
            .put("content", Base64.encodeToString(updatedMd.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
            .put("sha", sha)
            .toString()
        putConn.outputStream.use { it.write(putPayload.toByteArray(Charsets.UTF_8)) }
        val code = putConn.responseCode
        putConn.disconnect()
        code in 200..299
    }.getOrDefault(false)

    private fun openGitHubIssue(category: FeedbackCategory, title: String, details: String, device: String) {
        val issueTitle = URLEncoder.encode("[${category.label}] $title", "UTF-8")
        val issueBody = URLEncoder.encode(
            "**Category:** ${category.label}\n**Device:** $device\n\n**Details:**\n$details",
            "UTF-8"
        )
        val url = "https://github.com/theRedDragonEmperor/Red-Line-OS/issues/new?title=$issueTitle&body=$issueBody"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    companion object {
        private const val CONTENTS_API =
            "https://api.github.com/repos/theRedDragonEmperor/Red-Line-OS/contents/FEEDBACK_AND_SUGGESTIONS.md"
    }
}
