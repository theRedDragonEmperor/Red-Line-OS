package com.redline.os.feature.media

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class LyricLine(
    val timestampMs: Long,
    val text: String,
    val translatedText: String? = null,
    val hinglishText: String? = null
)

data class LyricsResult(
    val trackKey: String,
    val syncedLines: List<LyricLine> = emptyList(),
    val plainLines: List<String> = emptyList(),
    val plainTranslations: List<String> = emptyList(),
    val plainHinglish: List<String> = emptyList(),
    val detectedLang: String? = null,
    val isTranslating: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null
) {
    val hasSynced: Boolean get() = syncedLines.isNotEmpty()
    val hasPlain: Boolean get() = plainLines.isNotEmpty()
    val isEmpty: Boolean get() = !hasSynced && !hasPlain
    val hasTranslations: Boolean
        get() = syncedLines.any { !it.translatedText.isNullOrBlank() } ||
            plainTranslations.any { it.isNotBlank() }
    val hasHinglish: Boolean
        get() = syncedLines.any { !it.hinglishText.isNullOrBlank() } ||
            plainHinglish.any { it.isNotBlank() }
}

/**
 * Fetches real time-synced LRC lyrics from LRCLIB (free, zero API key required)
 * and automatically translates non-English lyrics into English using fast chunked
 * batch requests with in-memory caching.
 */
@Singleton
class LyricsRepository @Inject constructor() {

    private val cache = mutableMapOf<String, LyricsResult>()
    private val lrcRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?](.*)""")
    private val noiseTagRegex = Regex(
        """\s*[(\[](?:feat\.?|ft\.?|remix|remaster(?:ed)?|official|video|audio|lyrics|version|live|slowed|reverb|edit)[^)\]]*[)\]]""",
        RegexOption.IGNORE_CASE
    )

    suspend fun fetchLyrics(
        title: String,
        artist: String,
        durationMs: Long
    ): LyricsResult = withContext(Dispatchers.IO) {
        val rawTitle = title.trim()
        val rawArtist = artist.trim()
        val key = "${rawTitle.lowercase()}|${rawArtist.lowercase()}"
        if (rawTitle.isBlank() || rawTitle.equals("No Track Playing", ignoreCase = true)) {
            return@withContext LyricsResult(trackKey = key, error = "Play a song to view lyrics.")
        }
        cache[key]?.let { return@withContext it }

        val durationSec = (durationMs / 1000L).takeIf { it > 0L }
        val cleanTitle = noiseTagRegex.replace(rawTitle, "").trim().ifBlank { rawTitle }
        val primaryArtist = rawArtist.split(",", "&", "feat.", "ft.")
            .firstOrNull()?.trim().orEmpty().ifBlank { rawArtist }

        val result = runCatching {
            fetchExact(rawTitle, primaryArtist, durationSec)
                ?: fetchExact(cleanTitle, primaryArtist, durationSec)
                ?: fetchSearch("$cleanTitle $primaryArtist")
                ?: fetchSearch(cleanTitle)
        }.getOrNull()

        val finalResult = if (result != null && !result.isEmpty) {
            result.copy(trackKey = key)
        } else {
            LyricsResult(trackKey = key, error = "No lyrics found for \"$cleanTitle\"")
        }

        if (!finalResult.isEmpty) {
            cache[key] = finalResult
        }
        finalResult
    }

    /**
     * Translates a fetched LyricsResult to English in fast batched chunks (newline-delimited).
     * Never discards translations on mixed-language songs just because the first chunk detects as "en".
     */
    suspend fun translateToEnglish(lyrics: LyricsResult): LyricsResult = withContext(Dispatchers.IO) {
        if (lyrics.isEmpty) return@withContext lyrics
        if (lyrics.hasTranslations) return@withContext lyrics

        val lines = if (lyrics.hasSynced) lyrics.syncedLines.map { it.text } else lyrics.plainLines
        if (lines.isEmpty()) return@withContext lyrics

        val (detected, translatedList) = batchTranslate(lines, targetLang = "en", wantRomanized = false)
        val langCode = detected?.lowercase(Locale.US)?.take(2) ?: lyrics.detectedLang

        val updated = if (translatedList.all { it.isBlank() }) {
            lyrics.copy(detectedLang = langCode ?: "en", isTranslating = false)
        } else if (lyrics.hasSynced) {
            val merged = lyrics.syncedLines.mapIndexed { idx, line ->
                val tr = translatedList.getOrNull(idx)?.trim()
                val useful = !tr.isNullOrBlank() && !tr.equals(line.text.trim(), ignoreCase = true)
                line.copy(translatedText = if (useful) tr else null)
            }
            lyrics.copy(syncedLines = merged, detectedLang = langCode, isTranslating = false)
        } else {
            val mergedPlain = lyrics.plainLines.mapIndexed { idx, orig ->
                val tr = translatedList.getOrNull(idx)?.trim().orEmpty()
                if (tr.equals(orig.trim(), ignoreCase = true)) "" else tr
            }
            lyrics.copy(plainTranslations = mergedPlain, detectedLang = langCode, isTranslating = false)
        }

        if (lyrics.trackKey.isNotBlank() && !updated.isEmpty) {
            cache[lyrics.trackKey] = updated
        }
        updated
    }

    /**
     * Translates lyrics into readable **Hinglish** (Romanized Hindi):
     * requests Google Translate `tl=hi&dt=t&dt=rm` and falls back to built-in Devanagari->Latin transliteration.
     */
    suspend fun translateToHinglish(lyrics: LyricsResult): LyricsResult = withContext(Dispatchers.IO) {
        if (lyrics.isEmpty) return@withContext lyrics
        if (lyrics.hasHinglish) return@withContext lyrics

        val lines = if (lyrics.hasSynced) lyrics.syncedLines.map { it.text } else lyrics.plainLines
        if (lines.isEmpty()) return@withContext lyrics

        val (detected, hinglishList) = batchTranslate(lines, targetLang = "hi", wantRomanized = true)
        val langCode = detected?.lowercase(Locale.US)?.take(2) ?: lyrics.detectedLang

        val updated = if (hinglishList.all { it.isBlank() }) {
            lyrics.copy(detectedLang = langCode, isTranslating = false)
        } else if (lyrics.hasSynced) {
            val merged = lyrics.syncedLines.mapIndexed { idx, line ->
                val tr = hinglishList.getOrNull(idx)?.trim()
                val useful = !tr.isNullOrBlank() && !tr.equals(line.text.trim(), ignoreCase = true)
                line.copy(hinglishText = if (useful) tr else null)
            }
            lyrics.copy(syncedLines = merged, detectedLang = langCode, isTranslating = false)
        } else {
            val mergedPlain = lyrics.plainLines.mapIndexed { idx, orig ->
                val tr = hinglishList.getOrNull(idx)?.trim().orEmpty()
                if (tr.equals(orig.trim(), ignoreCase = true)) "" else tr
            }
            lyrics.copy(plainHinglish = mergedPlain, detectedLang = langCode, isTranslating = false)
        }

        if (lyrics.trackKey.isNotBlank() && !updated.isEmpty) {
            cache[lyrics.trackKey] = updated
        }
        updated
    }

    private fun batchTranslate(
        lines: List<String>,
        targetLang: String,
        wantRomanized: Boolean
    ): Pair<String?, List<String>> {
        val output = MutableList(lines.size) { "" }
        var detectedLang: String? = null
        val chunkSize = 14
        var start = 0

        while (start < lines.size) {
            val end = (start + chunkSize).coerceAtMost(lines.size)
            val slice = lines.subList(start, end)
            val joined = slice.joinToString("\n")
            val enc = URLEncoder.encode(joined, "UTF-8")
            val dtFlags = if (wantRomanized) "dt=t&dt=rm" else "dt=t"
            val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=$targetLang&$dtFlags&q=$enc"
            val body = httpGet(url)
            var parsedOk = false
            if (body != null) {
                runCatching {
                    val root = JSONArray(body)
                    if (detectedLang == null) {
                        val lang = root.optString(2, "")
                        if (lang.isNotBlank() && lang != "null") detectedLang = lang
                    }
                    val segments = root.optJSONArray(0)
                    val sb = StringBuilder()
                    var romanizedFromApi: String? = null
                    if (segments != null) {
                        for (i in 0 until segments.length()) {
                            val seg = segments.optJSONArray(i) ?: continue
                            val translatedPart = seg.optString(0, "")
                            if (translatedPart.isNotEmpty() && translatedPart != "null") {
                                sb.append(translatedPart)
                            } else if (wantRomanized) {
                                val rm = seg.optString(2, "")
                                if (rm.isNotBlank() && rm != "null") {
                                    romanizedFromApi = (romanizedFromApi.orEmpty() + rm)
                                }
                            }
                        }
                    }
                    val rawResult = if (wantRomanized && !romanizedFromApi.isNullOrBlank()) {
                        romanizedFromApi
                    } else if (wantRomanized) {
                        devanagariToHinglish(sb.toString())
                    } else {
                        sb.toString()
                    }
                    val translatedLines = rawResult.split("\n")
                    for (i in slice.indices) {
                        val v = translatedLines.getOrNull(i)?.trim().orEmpty()
                        if (v.isNotEmpty()) output[start + i] = v
                    }
                    parsedOk = translatedLines.any { it.isNotBlank() }
                }
            }

            // Fallback to free MyMemory API if Google Translate returned empty or rate-limited
            if (!parsedOk && !wantRomanized) {
                runCatching {
                    val mmUrl = "https://api.mymemory.translated.net/get?q=$enc&langpair=autodetect|$targetLang"
                    val mmBody = httpGet(mmUrl)
                    if (mmBody != null) {
                        val text = JSONObject(mmBody).optJSONObject("responseData")?.optString("translatedText", "").orEmpty()
                        val parts = text.split("\n")
                        for (i in slice.indices) {
                            output[start + i] = parts.getOrNull(i)?.trim().orEmpty()
                        }
                    }
                }
            }
            start = end
        }
        return detectedLang to output
    }

    /** Clean offline Devanagari -> Hinglish (Roman Hindi) transliterator fallback. */
    private fun devanagariToHinglish(input: String): String {
        val sb = StringBuilder(input.length * 2)
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            val next = input.getOrNull(i + 1)
            val cons = DEV_CONSONANTS[ch]
            if (cons != null) {
                val matra = next?.let { DEV_MATRAS[it] }
                when {
                    next == '\u094D' -> { // halant (suppress inherent 'a')
                        sb.append(cons)
                        i += 2
                        continue
                    }
                    matra != null -> {
                        sb.append(cons).append(matra)
                        i += 2
                        continue
                    }
                    next == null || next.isWhitespace() || next in ",.!?;:-()[]\"'" -> {
                        sb.append(cons)
                    }
                    else -> {
                        sb.append(cons).append('a')
                    }
                }
            } else {
                sb.append(DEV_VOWELS[ch] ?: ch.toString())
            }
            i++
        }
        return sb.toString()
            .replace(Regex(" {2,}"), " ")
            .replace("nं", "n")
    }

    private val DEV_VOWELS = mapOf(
        'अ' to "a", 'आ' to "aa", 'इ' to "i", 'ई' to "ee", 'उ' to "u", 'ऊ' to "oo",
        'ऋ' to "ri", 'ए' to "e", 'ऐ' to "ai", 'ओ' to "o", 'औ' to "au",
        'ं' to "n", 'ँ' to "n", 'ः' to "h", '।' to ".", '॥' to "."
    )

    private val DEV_MATRAS = mapOf(
        'ा' to "aa", 'ि' to "i", 'ी' to "ee", 'ु' to "u", 'ू' to "oo",
        'ृ' to "ri", 'े' to "e", 'ै' to "ai", 'ो' to "o", 'ौ' to "au"
    )

    private val DEV_CONSONANTS = mapOf(
        'क' to "k", 'ख' to "kh", 'ग' to "g", 'घ' to "gh", 'ङ' to "ng",
        'च' to "ch", 'छ' to "chh", 'ज' to "j", 'झ' to "jh", 'ञ' to "ny",
        'ट' to "t", 'ठ' to "th", 'ड' to "d", 'ढ' to "dh", 'ण' to "n",
        'त' to "t", 'थ' to "th", 'द' to "d", 'ध' to "dh", 'न' to "n",
        'प' to "p", 'फ' to "ph", 'ब' to "b", 'भ' to "bh", 'म' to "m",
        'य' to "y", 'र' to "r", 'ल' to "l", 'व' to "v",
        'श' to "sh", 'ष' to "sh", 'स' to "s", 'ह' to "h",
        'क़' to "q", 'ख़' to "kh", 'ग़' to "gh", 'ज़' to "z", 'ड़' to "r", 'ढ़' to "rh", 'फ़' to "f"
    )

    private fun fetchExact(title: String, artist: String, durationSec: Long?): LyricsResult? {
        if (title.isBlank() || artist.isBlank()) return null
        val tEnc = URLEncoder.encode(title, "UTF-8")
        val aEnc = URLEncoder.encode(artist, "UTF-8")
        val durParam = if (durationSec != null) "&duration=$durationSec" else ""
        val url = "https://lrclib.net/api/get?track_name=$tEnc&artist_name=$aEnc$durParam"
        val body = httpGet(url) ?: return null
        return parseJsonObject(JSONObject(body))
    }

    private fun fetchSearch(query: String): LyricsResult? {
        if (query.isBlank()) return null
        val qEnc = URLEncoder.encode(query, "UTF-8")
        val url = "https://lrclib.net/api/search?q=$qEnc"
        val body = httpGet(url) ?: return null
        val arr = JSONArray(body)
        for (i in 0 until arr.length().coerceAtMost(6)) {
            val obj = arr.optJSONObject(i) ?: continue
            val parsed = parseJsonObject(obj)
            if (parsed.hasSynced) return parsed
        }
        for (i in 0 until arr.length().coerceAtMost(6)) {
            val obj = arr.optJSONObject(i) ?: continue
            val parsed = parseJsonObject(obj)
            if (parsed.hasPlain) return parsed
        }
        return null
    }

    private fun parseJsonObject(obj: JSONObject): LyricsResult {
        val syncedRaw = obj.optString("syncedLyrics", "").takeIf { it != "null" && it.isNotBlank() }
        val plainRaw = obj.optString("plainLyrics", "").takeIf { it != "null" && it.isNotBlank() }
        val synced = if (syncedRaw != null) parseLrc(syncedRaw) else emptyList()
        val plain = if (plainRaw != null) {
            plainRaw.lines().map { it.trim() }.filter { it.isNotEmpty() }
        } else emptyList()
        return LyricsResult(trackKey = "", syncedLines = synced, plainLines = plain)
    }

    private fun parseLrc(raw: String): List<LyricLine> {
        val list = mutableListOf<LyricLine>()
        for (line in raw.lines()) {
            val match = lrcRegex.matchEntire(line.trim()) ?: continue
            val min = match.groupValues[1].toLongOrNull() ?: continue
            val sec = match.groupValues[2].toLongOrNull() ?: continue
            val fracStr = match.groupValues[3]
            val fracMs = when (fracStr.length) {
                0 -> 0L
                1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                else -> fracStr.take(3).toLongOrNull() ?: 0L
            }
            val text = match.groupValues[4].trim()
            if (text.isNotEmpty()) {
                list += LyricLine(timestampMs = min * 60_000L + sec * 1_000L + fracMs, text = text)
            }
        }
        return list.sortedBy { it.timestampMs }
    }

    private fun httpGet(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 7000
                setRequestProperty("User-Agent", "RedLineOS/0.1 (Android Motorsport Cockpit)")
            }
            if (conn.responseCode != 200) return null
            conn.inputStream.bufferedReader().use { it.readText() }
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
