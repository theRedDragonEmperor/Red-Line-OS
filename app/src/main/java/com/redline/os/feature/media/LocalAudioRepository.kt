package com.redline.os.feature.media

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

enum class LibraryCategory(val label: String, val subtitle: String) {
    ALL("All Audio", "Device MP3 / FLAC"),
    MUSIC("Music", "Albums & Songs"),
    DOWNLOADS("Downloads", "Offline & Saved"),
    PODCASTS("Podcasts", "±15s Skip Ready"),
}

data class LocalAudioTrack(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val folderName: String,
    val durationMs: Long,
    val category: LibraryCategory,
)

data class InstalledMusicApp(
    val packageName: String,
    val label: String,
)

/**
 * Real MediaStore audio scanner + installed music app discovery.
 * Zero mock songs — surfaces actual playable local audio files & installed players on device.
 */
object LocalAudioRepository {

    private val PODCAST_REGEX = Regex("""(podcast|episode|voice|memo|lecture|audiobook|talk|rec)""", RegexOption.IGNORE_CASE)
    private val KNOWN_MUSIC_PACKAGES = listOf(
        "com.spotify.music" to "Spotify",
        "com.google.android.apps.youtube.music" to "YT Music",
        "com.mochy.mochymusic" to "Mochy",
        "com.apple.android.music" to "Apple Music",
        "com.amazon.mp3" to "Amazon Music",
        "com.jio.media.jiobeats" to "JioSaavn",
    )

    suspend fun scanTracks(context: Context): List<LocalAudioTrack> = withContext(Dispatchers.IO) {
        val result = mutableListOf<LocalAudioTrack>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.IS_MUSIC,
            MediaStore.Audio.Media.IS_PODCAST,
        )
        val selection = "${MediaStore.Audio.Media.DURATION} >= 10000"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val isMusicCol = cursor.getColumnIndex(MediaStore.Audio.Media.IS_MUSIC)
                val isPodCol = cursor.getColumnIndex(MediaStore.Audio.Media.IS_PODCAST)

                var count = 0
                while (cursor.moveToNext() && count < 400) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Track $id"
                    val rawArtist = cursor.getString(artistCol).orEmpty()
                    val artist = if (rawArtist.isBlank() || rawArtist == "<unknown>") "Local Audio" else rawArtist
                    val album = cursor.getString(albumCol).orEmpty()
                    val durMs = cursor.getLong(durCol).coerceAtLeast(0L)
                    val path = if (dataCol >= 0) cursor.getString(dataCol).orEmpty() else ""
                    val folder = path.substringBeforeLast('/', "").substringAfterLast('/', "Music").ifBlank { "Music" }
                    val isMusic = isMusicCol >= 0 && cursor.getInt(isMusicCol) != 0
                    val isPodFlag = isPodCol >= 0 && cursor.getInt(isPodCol) != 0
                    val lowerPath = "$path $album $title".lowercase(Locale.US)

                    val cat = when {
                        isPodFlag || PODCAST_REGEX.containsMatchIn(lowerPath) || durMs >= 12 * 60_000L -> LibraryCategory.PODCASTS
                        "download" in lowerPath || "whatsapp" in lowerPath || "telegram" in lowerPath -> LibraryCategory.DOWNLOADS
                        isMusic -> LibraryCategory.MUSIC
                        else -> LibraryCategory.ALL
                    }

                    val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                    result.add(
                        LocalAudioTrack(
                            id = id,
                            uri = uri,
                            title = title,
                            artist = artist,
                            album = album,
                            folderName = folder,
                            durationMs = durMs,
                            category = cat,
                        ),
                    )
                    count++
                }
            }
        }
        result
    }

    fun findInstalledMusicApps(context: Context): List<InstalledMusicApp> {
        val pm = context.packageManager
        val found = linkedMapOf<String, InstalledMusicApp>()
        for ((pkg, label) in KNOWN_MUSIC_PACKAGES) {
            if (runCatching { pm.getLaunchIntentForPackage(pkg) }.getOrNull() != null) {
                found[pkg] = InstalledMusicApp(pkg, label)
            }
        }
        runCatching {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC)
            val resolved = pm.queryIntentActivities(intent, 0)
            for (info in resolved) {
                val pkg = info.activityInfo?.packageName ?: continue
                if (pkg == context.packageName || found.containsKey(pkg)) continue
                val lbl = info.loadLabel(pm).toString().takeIf { it.isNotBlank() } ?: pkg.substringAfterLast('.')
                found[pkg] = InstalledMusicApp(pkg, lbl)
            }
        }
        return found.values.take(6).toList()
    }

    fun launchMusicApp(context: Context, packageName: String): Boolean {
        val intent = runCatching { context.packageManager.getLaunchIntentForPackage(packageName) }.getOrNull()
            ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent); true }.getOrDefault(false)
    }

    fun formatDuration(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return String.format(Locale.US, "%d:%02d", mins, secs)
    }
}
