package com.redline.os.feature.feedback

import android.os.Build
import android.util.Base64
import com.redline.os.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

enum class FeedbackCategory(val label: String, val sectionHeader: String) {
    BUG("Bug Report", "## Bugs"),
    FEATURE("Feature Request", "## Ideas"),
    UI_FEEDBACK("UI / Audio Feedback", "## UI Feedback"),
}

sealed class FeedbackSubmitResult {
    data class CommittedToRepo(val message: String) : FeedbackSubmitResult()
    data class Error(val message: String) : FeedbackSubmitResult()
}

/**
 * Submits in-app Bug Reports, Feature Requests & UI Feedback DIRECTLY into
 * FEEDBACK_AND_SUGGESTIONS.md's respective table (## Bugs / ## Ideas / ## UI Feedback).
 * Never opens a browser or GitHub Issue template.
 *
 * 1. Public APKs: POSTs directly to the Cloudflare Worker (`FEEDBACK_ENDPOINT_URL`),
 *    which commits to GitHub server-side (no GitHub account or APK token needed).
 * 2. Personal local builds: optional direct GitHub Contents API via git-ignored `GITHUB_FEEDBACK_TOKEN`.
 */
@Singleton
class FeedbackRepository @Inject constructor() {
    suspend fun submitFeedback(
        category: FeedbackCategory,
        title: String,
        details: String,
    ): FeedbackSubmitResult = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim()
        val cleanDetails = details.trim()
        if (cleanTitle.isBlank()) {
            return@withContext FeedbackSubmitResult.Error("Please enter a short title")
        }

        val device = "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})"
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val entry = buildMarkdownEntry(category, cleanTitle, cleanDetails, device, dateStr)

        // 1. Preferred: Serverless Worker proxy (commits directly to FEEDBACK_AND_SUGGESTIONS.md)
        val endpoint = BuildConfig.FEEDBACK_ENDPOINT_URL
        if (endpoint.isNotBlank()) {
            val ok = postToProxy(endpoint, category.label, cleanTitle, entry)
            return@withContext if (ok) {
                FeedbackSubmitResult.CommittedToRepo("Saved directly to FEEDBACK_AND_SUGGESTIONS.md ✓")
            } else {
                FeedbackSubmitResult.Error("Could not reach feedback server — check internet & try again")
            }
        }

        // 2. Personal local build: direct GitHub Contents API (git-ignored token)
        val token = BuildConfig.GITHUB_FEEDBACK_TOKEN
        if (token.isNotBlank()) {
            val ok = appendToGitHubFile(token, category, entry, cleanTitle)
            return@withContext if (ok) {
                FeedbackSubmitResult.CommittedToRepo("Committed directly to FEEDBACK_AND_SUGGESTIONS.md ✓")
            } else {
                FeedbackSubmitResult.Error("GitHub commit failed — check token & internet")
            }
        }

        // No browser/issue template fallback — clearly report missing proxy URL
        FeedbackSubmitResult.Error(
            "Direct repo sync not active yet — deploy cloudflare/feedback-worker.js & set FEEDBACK_ENDPOINT_URL",
        )
    }

    private fun buildMarkdownEntry(
        category: FeedbackCategory,
        title: String,
        details: String,
        device: String,
        dateStr: String,
    ): String {
        val safeTitle = title.replace("|", "/").replace("\n", " ")
        val shortMsg = details.ifBlank { "-" }.replace("|", "/").replace("\n", " ")
        val shortType = when (category) {
            FeedbackCategory.BUG -> "Bug"
            FeedbackCategory.FEATURE -> "Idea"
            FeedbackCategory.UI_FEEDBACK -> "UI"
        }
        return "| $dateStr | $shortType | $safeTitle | $shortMsg ($device) | New |"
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
        title: String,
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

    companion object {
        private const val CONTENTS_API =
            "https://api.github.com/repos/theRedDragonEmperor/Red-Line-OS/contents/FEEDBACK_AND_SUGGESTIONS.md"
    }
}
