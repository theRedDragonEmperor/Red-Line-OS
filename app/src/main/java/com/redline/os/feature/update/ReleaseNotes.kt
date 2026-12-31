package com.redline.os.feature.update

import com.redline.os.BuildConfig

data class WhatsNewEntry(
    val tagLabel: String,
    val title: String,
    val highlights: List<String> = emptyList(),
)

data class WhatsNewInfo(
    val versionLabel: String,
    val title: String,
    val highlights: List<String>,
    val entries: List<WhatsNewEntry> = emptyList(),
) {
    /** True ONLY when 2 or more distinct updates were installed since the last launch. */
    val isMultiUpdate: Boolean get() = entries.size >= 2
}

/**
 * Single source of truth for the one-time "What's New" popup shown after installing an update.
 * Keep this concise (3–5 short bullets) and update it with every release.
 */
object ReleaseNotes {
    const val CURRENT_TITLE = "What's New in RedLine OS"

    val CURRENT_HIGHLIGHTS: List<String> = listOf(
        "App-wide Horizon Blueprint styling across every window, tab, card, dialog & SOS.",
        "Clean grid-free Horizon map + sharp adaptive alert pills replacing diagonal hatching.",
        "Pure-black Horizon OLED Schematic mode with wireframe gauge, lean arc & turn CAD card.",
        "Smooth cinematic depth morph, blueprint scanline sweep & TextureView MapLibre blending.",
        "Dedicated 5-tab Blueprint Settings, Horizon Garage/Library & offline route cache manager.",
    )

    /** Unique key per installed build so the popup appears exactly once after every update. */
    fun currentReleaseKey(): String {
        val sha = BuildConfig.BUILD_GIT_SHA.trim().take(7)
        val suffix = sha.ifEmpty { "vc${BuildConfig.VERSION_CODE}" }
        return "${BuildConfig.VERSION_NAME}+$suffix"
    }

    /** Formats a short display version label (e.g. "v0.1.0-alpha • 04c472c"). */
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

    /**
     * Converts raw `(sha, title, notes)` update records into grouped entries (newest first).
     * Filters out `[skip ci]` / `feedback(` noise and deduplicates by 7-char tag.
     * Returns an EMPTY list when fewer than 2 distinct real updates exist so single-update
     * popups stay ultra-compact.
     */
    fun buildMultiUpdateEntries(
        rawUpdates: List<WhatsNewEntry>,
        maxEntries: Int = 5,
    ): List<WhatsNewEntry> {
        val seenTags = HashSet<String>()
        val filtered = ArrayList<WhatsNewEntry>()
        for (u in rawUpdates) {
            val cleanTitle = u.title.lineSequence().firstOrNull().orEmpty()
                .replace("[skip ci]", "", ignoreCase = true)
                .trim()
            if (cleanTitle.isEmpty()) continue
            val lower = cleanTitle.lowercase()
            if (u.title.contains("[skip ci]", ignoreCase = true)) continue
            if (lower.startsWith("feedback(") || lower.startsWith("merge ")) continue
            val tagKey = u.tagLabel.trim().lowercase().take(7).ifBlank { cleanTitle.take(24).lowercase() }
            if (!seenTags.add(tagKey)) continue
            filtered.add(
                WhatsNewEntry(
                    tagLabel = u.tagLabel.trim().take(12).ifBlank { "update" },
                    title = if (cleanTitle.length > 140) cleanTitle.take(140).substringBeforeLast(' ').ifBlank { cleanTitle.take(140) } else cleanTitle,
                    highlights = u.highlights.take(3),
                )
            )
            if (filtered.size >= maxEntries) break
        }
        return if (filtered.size >= 2) filtered else emptyList()
    }

    /** Pure-Kotlin codec for pending downloaded update history (no `org.json` dependency). */
    fun encodePendingHistory(entries: List<WhatsNewEntry>): String =
        entries.take(6).joinToString("\n") { e ->
            val safeTag = e.tagLabel.replace('\t', ' ').replace('\n', ' ')
            val safeTitle = e.title.replace('\t', ' ').replace('\n', ' ')
            val safeBullets = e.highlights.take(3).joinToString("||") {
                it.replace('\t', ' ').replace('\n', ' ').replace("||", " ")
            }
            "$safeTag\t$safeTitle\t$safeBullets"
        }

    fun decodePendingHistory(raw: String): List<WhatsNewEntry> {
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence()
            .map { it.split('\t') }
            .filter { it.size >= 2 && it[1].isNotBlank() }
            .map { cols ->
                val bullets = cols.getOrNull(2).orEmpty()
                    .split("||")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                WhatsNewEntry(
                    tagLabel = cols[0].trim(),
                    title = cols[1].trim(),
                    highlights = bullets,
                )
            }
            .toList()
    }
}
