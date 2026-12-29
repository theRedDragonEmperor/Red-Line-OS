package com.redline.os.feature.media

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/**
 * Automatic Hinglish/English lyrics translator & romanizer for the Horizon Blueprint OS player.
 *
 * - Indic scripts (Hindi/Marathi/Punjabi/Tamil/Telugu/Bengali/Gujarati/Kannada/Malayalam)
 *   are romanized directly into readable **Hinglish** (via `dt=rm` transliteration).
 * - Other foreign scripts (Japanese/Korean/Chinese/Arabic/Cyrillic/etc.) and non-English
 *   Latin lyrics (Spanish/French/German/etc.) are translated to clean English/Hinglish (`dt=t`).
 * - Batches up to 24 lines per request & caches results in memory per song so repeat plays
 *   are instant and work offline.
 */
object HinglishLyricsTranslator {

    private val cache = ConcurrentHashMap<String, List<String>>()

    fun containsIndicScript(text: String): Boolean = text.any { ch ->
        val code = ch.code
        code in 0x0900..0x0D7F // Devanagari, Bengali, Gurmukhi, Gujarati, Oriya, Tamil, Telugu, Kannada, Malayalam
    }

    fun containsNonLatinScript(text: String): Boolean = text.any { ch ->
        ch.isLetter() && ch.code > 0x024F
    }

    /**
     * Translates/romanizes [lines] in batches of 24. Returns the original lines immediately
     * if offline or on error so playback never stalls.
     */
    suspend fun toHinglish(
        cacheKey: String,
        lines: List<String>,
    ): List<String> = withContext(Dispatchers.IO) {
        if (lines.isEmpty()) return@withContext lines
        cache[cacheKey]?.let { if (it.size == lines.size) return@withContext it }

        val sample = lines.take(12).joinToString(" ")
        val preferRomanize = containsIndicScript(sample)

        val result = ArrayList<String>(lines.size)
        for (chunk in lines.chunked(24)) {
            val translatedChunk = runCatching {
                fetchBatch(chunk, preferRomanize = preferRomanize)
            }.getOrNull()
            if (translatedChunk != null && translatedChunk.size == chunk.size) {
                result.addAll(translatedChunk)
            } else {
                result.addAll(chunk)
            }
        }
        cache[cacheKey] = result
        result
    }

    /**
     * Pure-Kotlin parser for Google Translate `gtx` JSON payload (works on both Android & JVM tests).
     * Supports **all world languages**:
     * - Indic scripts (`preferRomanize = true`): prefers Hinglish romanization (`rm`), falls back to English (`t`).
     * - Any other language (`preferRomanize = false`): prefers English translation (`t`), falls back to `rm` if available.
     */
    internal fun parseGtxLines(
        jsonBody: String,
        expectedCount: Int,
        preferRomanize: Boolean,
    ): List<String>? {
        val sentences = parseJsonValue(jsonBody, intArrayOf(0)) as? List<*> ?: return null
        val firstBlock = sentences.firstOrNull() as? List<*> ?: return null

        val romanized = StringBuilder()
        val translated = StringBuilder()
        for (item in firstBlock) {
            val seg = item as? List<*> ?: continue
            val tPart = seg.getOrNull(0) as? String ?: ""
            val rPart = seg.getOrNull(3) as? String ?: ""
            translated.append(tPart)
            if (rPart.isNotBlank()) romanized.append(rPart)
        }

        val chosen = when {
            preferRomanize && romanized.isNotBlank() -> romanized.toString()
            translated.isNotBlank() -> translated.toString()
            romanized.isNotBlank() -> romanized.toString()
            else -> return null
        }
        val split = chosen.split("\n").map { it.trim() }
        return if (split.size == expectedCount) split else null
    }

    private fun parseJsonValue(s: String, idx: IntArray): Any? {
        skipWs(s, idx)
        if (idx[0] >= s.length) return null
        return when (s[idx[0]]) {
            '[' -> {
                idx[0]++
                val list = mutableListOf<Any?>()
                skipWs(s, idx)
                if (idx[0] < s.length && s[idx[0]] == ']') {
                    idx[0]++
                    return list
                }
                while (idx[0] < s.length) {
                    list.add(parseJsonValue(s, idx))
                    skipWs(s, idx)
                    if (idx[0] >= s.length) break
                    if (s[idx[0]] == ',') {
                        idx[0]++
                    } else if (s[idx[0]] == ']') {
                        idx[0]++
                        break
                    } else {
                        break
                    }
                }
                list
            }
            '"' -> parseJsonString(s, idx)
            'n' -> {
                if (s.startsWith("null", idx[0])) idx[0] += 4
                null
            }
            't' -> {
                if (s.startsWith("true", idx[0])) idx[0] += 4
                true
            }
            'f' -> {
                if (s.startsWith("false", idx[0])) idx[0] += 5
                false
            }
            else -> {
                val start = idx[0]
                while (idx[0] < s.length && s[idx[0]] !in ",]} \t\r\n") idx[0]++
                s.substring(start, idx[0])
            }
        }
    }

    private fun parseJsonString(s: String, idx: IntArray): String {
        idx[0]++ // skip opening quote
        val sb = StringBuilder()
        while (idx[0] < s.length) {
            val ch = s[idx[0]++]
            if (ch == '"') break
            if (ch == '\\' && idx[0] < s.length) {
                when (val esc = s[idx[0]++]) {
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    '"', '\\', '/' -> sb.append(esc)
                    'u' -> if (idx[0] + 4 <= s.length) {
                        val hex = s.substring(idx[0], idx[0] + 4)
                        idx[0] += 4
                        hex.toIntOrNull(16)?.let { sb.append(it.toChar()) }
                    }
                    else -> sb.append(esc)
                }
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun skipWs(s: String, idx: IntArray) {
        while (idx[0] < s.length && s[idx[0]].isWhitespace()) idx[0]++
    }

    private fun fetchBatch(chunk: List<String>, preferRomanize: Boolean): List<String>? {
        val joined = chunk.joinToString("\n")
        if (joined.isBlank()) return chunk

        val encoded = URLEncoder.encode(joined, "UTF-8")
        // Request both translation (t) and romanization (rm) for every language worldwide
        val urlStr = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=en&dt=t&dt=rm&q=$encoded"
        val body = httpGet(urlStr) ?: return null
        return parseGtxLines(body, chunk.size, preferRomanize)
    }

    private fun httpGet(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 7000
                setRequestProperty("User-Agent", "Mozilla/5.0 RedLineOS/0.1")
            }
            if (conn.responseCode != 200) return null
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn?.disconnect()
        }
    }
}
