package com.redline.os.feature.update

import com.redline.os.BuildConfig

data class WhatsNewInfo(
    val versionLabel: String,
    val title: String,
    val highlights: List<String>,
)

/**
 * Single source of truth for the one-time "What's New" popup shown after installing an update.
 * Keep this concise (3–5 short bullets) and update it with every release.
 */
object ReleaseNotes {
    const val CURRENT_TITLE = "What's New in RedLine OS"

    val CURRENT_HIGHLIGHTS: List<String> = listOf(
        "Auto speed limits from live OSM roads & city zones with voice alerts.",
        "Floating top-center glass alerts & scrolling turn-pill marquee text.",
        "Sharper India location search + 15-min live OSM cache.",
        "Refined boot screen, deeper frosted Library & Garage windows.",
        "Natural female voice for helmet announcements.",
    )

    /** Unique key per installed build so the popup appears exactly once after every update. */
    fun currentReleaseKey(): String {
        val sha = BuildConfig.BUILD_GIT_SHA.trim().take(7)
        val suffix = if (sha.isNotEmpty()) sha else "vc${BuildConfig.VERSION_CODE}"
        return "${BuildConfig.VERSION_NAME}+$suffix"
    }

    /** Formats a short display version label (e.g. "v0.1.0-alpha • 3b0626c"). */
    fun currentVersionLabel(): String {
        val sha = BuildConfig.BUILD_GIT_SHA.trim().take(7)
        return if (sha.isNotEmpty()) "v${BuildConfig.VERSION_NAME} • $sha"
        else "v${BuildConfig.VERSION_NAME}"
    }

    /** Parses up to 4 concise bullet lines from raw GitHub release notes (pure Kotlin, JVM-testable). */
    fun extractShortBullets(rawNotes: String, maxItems: Int = 4): List<String> {
        if (rawNotes.isBlank()) return emptyList()
        return rawNotes
            .lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("-") || it.startsWith("*") || it.startsWith("•") }
            .map { it.removePrefix("-").removePrefix("*").removePrefix("•").trim() }
            .filter { line ->
                line.length in 6..120 &&
                    !line.contains("commit_ts:", ignoreCase = true) &&
                    !line.contains("sha256", ignoreCase = true)
            }
            .take(maxItems)
            .toList()
    }
}
