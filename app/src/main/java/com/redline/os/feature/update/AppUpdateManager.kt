package com.redline.os.feature.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import androidx.core.net.toUri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import com.redline.os.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import java.util.Base64
import javax.net.ssl.HttpsURLConnection
import java.time.Instant
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class AppUpdateInfo(
    val tagName: String,
    val title: String,
    val notes: String,
    val fingerprint: String,
    val downloadUrl: String,
    val sizeBytes: Long
) {
    val sizeLabel: String
        get() = if (sizeBytes > 0L) {
            String.format(Locale.US, "%.1f MB", sizeBytes / (1024.0 * 1024.0))
        } else "APK"
}

sealed class UpdateUiState {
    data object Idle : UpdateUiState()
    data object Checking : UpdateUiState()
    data class UpToDate(val currentLabel: String) : UpdateUiState()
    data class Available(val info: AppUpdateInfo) : UpdateUiState()
    data class Downloading(val progressPct: Int, val info: AppUpdateInfo) : UpdateUiState()
    data class ReadyToInstall(val apkFile: File, val info: AppUpdateInfo, val needsPermission: Boolean = false) : UpdateUiState()
    data class SignatureMismatch(
        val apkFile: File,
        val info: AppUpdateInfo,
        val installedKeyShort: String,
        val downloadedKeyShort: String
    ) : UpdateUiState()
    data class Error(val message: String, val silent: Boolean = false) : UpdateUiState()
}

/**
 * In-app Auto-Update Manager tailored to the rolling GitHub Releases workflow
 * (.github/workflows/release-apk.yml pushes prerelease tag `latest` with RedLineOS-debug.apk).
 *
 * Uses `/releases/tags/latest` (NOT `/releases/latest`, which ignores prereleases on GitHub!)
 * and compares asset `updated_at` + release `name` + `size` so every pushed commit triggers
 * a clean update popup on the rider's device.
 */
@Singleton
class AppUpdateManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs = context.getSharedPreferences("redline_updates", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    suspend fun checkForUpdates(silent: Boolean = false) = withContext(Dispatchers.IO) {
        syncPendingInstallStatus()
        if (!silent) _state.value = UpdateUiState.Checking
        runCatching {
            val json = fetchLatestTagReleaseJson() ?: fetchFirstReleaseFromList()
                ?: throw IllegalStateException("No GitHub release found yet.")

            val tag = json.optString("tag_name", "latest")
            val title = json.optString("name", "RedLine OS Update").ifBlank { "RedLine OS Update" }
            val bodyNotes = json.optString("body", "").trim()
            val assets = json.optJSONArray("assets")
            var apkUrl = ""
            var apkSize = 0L
            var assetUpdatedAt = json.optString("published_at", "")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.optJSONObject(i) ?: continue
                    val name = a.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = a.optString("browser_download_url", "")
                        apkSize = a.optLong("size", 0L)
                        assetUpdatedAt = a.optString("updated_at", assetUpdatedAt)
                        break
                    }
                }
            }
            if (apkUrl.isBlank()) {
                _state.value = UpdateUiState.Error("No APK attached to latest GitHub release.", silent = silent)
                return@runCatching
            }

            // Fingerprint combines asset updated_at + commit title + size so rolling tag pushes are always detected
            val fingerprint = "$assetUpdatedAt|$title|$apkSize"
            val info = AppUpdateInfo(
                tagName = tag,
                title = title,
                notes = bodyNotes,
                fingerprint = fingerprint,
                downloadUrl = apkUrl,
                sizeBytes = apkSize
            )

            // Accurate up-to-date check against the ACTUALLY installed APK (works for local, USB, GitHub & in-app installs!)
            val localSha = BuildConfig.BUILD_GIT_SHA.trim()
            val remoteSha = extractCommitSha(title, bodyNotes)
            val isSameCommit = localSha.length >= 7 && remoteSha.length >= 7 && (
                localSha.startsWith(remoteSha, ignoreCase = true) ||
                    remoteSha.startsWith(localSha, ignoreCase = true)
                )

            val remoteAssetMs = parseIsoUtcMillis(assetUpdatedAt)
            val remoteCommitMs = extractCommitTimeMs(bodyNotes)
            val localCommitMs = BuildConfig.BUILD_COMMIT_TIME_MS
            val isInstalledNewerOrSame = when {
                remoteCommitMs > 0L && localCommitMs > 0L -> remoteCommitMs <= localCommitMs
                remoteAssetMs > 0L && localCommitMs > 0L -> remoteAssetMs <= localCommitMs
                else -> false
            }

            val lastInstalled = prefs.getString(KEY_LAST_INSTALLED_FP, "").orEmpty()
            val isAlreadyUpToDate = isSameCommit || isInstalledNewerOrSame || fingerprint == lastInstalled

            if (isAlreadyUpToDate) {
                if (lastInstalled != fingerprint) {
                    prefs.edit()
                        .putString(KEY_LAST_INSTALLED_FP, fingerprint)
                        .remove(KEY_PENDING_FP)
                        .remove(KEY_PENDING_UPDATE_TIME)
                        .apply()
                }
                _state.value = if (silent) UpdateUiState.Idle else UpdateUiState.UpToDate(title)
            } else {
                _state.value = UpdateUiState.Available(info)
            }
        }.onFailure { err ->
            Log.w(TAG, "Update check failed: ${err.message}")
            _state.value = if (silent) {
                UpdateUiState.Idle
            } else {
                UpdateUiState.Error(err.message ?: "Network error checking updates", silent = false)
            }
        }
    }

    suspend fun downloadAndInstall(info: AppUpdateInfo) = withContext(Dispatchers.IO) {
        _state.value = UpdateUiState.Downloading(0, info)
        runCatching {
            requireTrustedHttpsUrl(info.downloadUrl, "update APK")
            val outDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(outDir, "RedLineOS-update.apk")
            if (outFile.canonicalFile.parentFile != outDir.canonicalFile) {
                throw SecurityException("Invalid update destination path.")
            }
            if (outFile.exists()) outFile.delete()

            val conn = (URL(info.downloadUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 45000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "RedLineOS-Android")
            }
            try {
                if (conn.responseCode !in 200..299) {
                    throw IllegalStateException("Download failed (HTTP ${conn.responseCode})")
                }
                // Verify final destination URL after any HTTPS redirects stayed on trusted GitHub hosts
                requireTrustedHttpsUrl(conn.url.toString(), "redirected update APK")
                verifyPinnedCertificate(conn, "update APK")

                val declaredLength = conn.contentLengthLong
                if (declaredLength > MAX_APK_BYTES) {
                    throw SecurityException("Update APK exceeds maximum allowed size.")
                }

                val total = declaredLength.takeIf { it > 0 } ?: info.sizeBytes
                var downloaded = 0L
                conn.inputStream.use { input ->
                    outFile.outputStream().use { output ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buf)
                            if (read == -1) break
                            downloaded += read
                            if (downloaded > MAX_APK_BYTES) {
                                throw SecurityException("Update download exceeded safe size limit.")
                            }
                            output.write(buf, 0, read)
                            if (total > 0) {
                                val pct = ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                                _state.value = UpdateUiState.Downloading(pct, info)
                            }
                        }
                    }
                }
            } catch (t: Throwable) {
                runCatching { outFile.delete() }
                throw t
            } finally {
                conn.disconnect()
            }

            val canInstall = context.packageManager.canRequestPackageInstalls()
            if (!canInstall) {
                _state.value = UpdateUiState.ReadyToInstall(outFile, info, needsPermission = true)
                withContext(Dispatchers.Main) { openInstallPermissionSettings() }
                return@runCatching
            }

            // Pre-flight check: verify package name, versionCode (no downgrade), and signing cert match
            when (val check = verifyApkCompatibility(outFile)) {
                is ApkCheck.SignatureConflict -> {
                    Log.w(TAG, "APK signature conflict: installed=${check.installedShort}, downloaded=${check.downloadedShort}")
                    _state.value = UpdateUiState.SignatureMismatch(
                        apkFile = outFile,
                        info = info,
                        installedKeyShort = check.installedShort,
                        downloadedKeyShort = check.downloadedShort
                    )
                    return@runCatching
                }
                is ApkCheck.Invalid -> {
                    runCatching { outFile.delete() }
                    _state.value = UpdateUiState.Error(check.reason, silent = false)
                    return@runCatching
                }
                ApkCheck.Compatible -> Unit
            }

            // Record pending install + append to history so back-to-back updates merge cleanly
            val entryTag = extractCommitSha(info.title, info.notes).take(7).ifBlank { info.tagName }
            val existingHistory = ReleaseNotes.decodePendingHistory(
                prefs.getString(KEY_PENDING_UPDATE_HISTORY, "").orEmpty()
            )
            val newEntry = WhatsNewEntry(
                tagLabel = entryTag,
                title = info.title,
                highlights = ReleaseNotes.extractShortBullets(info.notes, maxItems = 3),
            )
            val mergedHistory = (listOf(newEntry) + existingHistory)
                .distinctBy { "${it.tagLabel.lowercase(Locale.US)}|${it.title.lowercase(Locale.US)}" }
                .take(6)

            prefs.edit()
                .putString(KEY_PENDING_FP, info.fingerprint)
                .putString(KEY_PENDING_TITLE, info.title)
                .putString(KEY_PENDING_NOTES, info.notes)
                .putString(KEY_PENDING_UPDATE_HISTORY, ReleaseNotes.encodePendingHistory(mergedHistory))
                .putLong(KEY_PENDING_UPDATE_TIME, currentInstalledLastUpdateTime())
                .apply()

            _state.value = UpdateUiState.ReadyToInstall(outFile, info, needsPermission = false)
            withContext(Dispatchers.Main) { installApk(outFile) }
        }.onFailure { err ->
            Log.w(TAG, "Download failed: ${err.message}")
            _state.value = UpdateUiState.Error(err.message ?: "Download failed", silent = false)
        }
    }

    fun installApk(apkFile: File): Boolean {
        if (!context.packageManager.canRequestPackageInstalls()) {
            openInstallPermissionSettings()
            return false
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(installIntent); true }.getOrDefault(false)
    }

    fun dismiss() {
        _state.value = UpdateUiState.Idle
    }

    private fun openInstallPermissionSettings() {
        val settingsIntent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            "package:${context.packageName}".toUri()
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(settingsIntent) }
    }

    private fun fetchLatestTagReleaseJson(): JSONObject? {
        requireTrustedHttpsUrl(ROLLING_TAG_API, "GitHub release API")
        val conn = (URL(ROLLING_TAG_API).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000
            readTimeout = 8000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "RedLineOS-Android")
        }
        return try {
            if (conn.responseCode !in 200..299) null
            else {
                requireTrustedHttpsUrl(conn.url.toString(), "redirected GitHub release API")
                verifyPinnedCertificate(conn, "GitHub release API")
                JSONObject(readBoundedText(conn))
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun requireTrustedHttpsUrl(rawUrl: String, label: String) {
        val uri = runCatching { URI(rawUrl) }.getOrNull()
            ?: throw SecurityException("Invalid $label URL.")
        if (!"https".equals(uri.scheme, ignoreCase = true)) {
            throw SecurityException("Blocked non-HTTPS $label URL.")
        }
        val host = uri.host?.lowercase(Locale.US).orEmpty()
        if (host !in TRUSTED_UPDATE_HOSTS) {
            throw SecurityException("Untrusted $label host: $host")
        }
    }

    private fun readBoundedText(conn: HttpURLConnection): String {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8 * 1024)
        conn.inputStream.use { input ->
            while (true) {
                val n = input.read(buf)
                if (n == -1) break
                if (out.size() + n > MAX_JSON_BYTES) {
                    throw SecurityException("Update metadata exceeded safe size limit.")
                }
                out.write(buf, 0, n)
            }
        }
        return out.toString(Charsets.UTF_8.name())
    }

    /**
     * Certificate pinning against GitHub's verified Root & Intermediate CAs (Sectigo E36/E46 +
     * ISRG Root X1/YR/YR2) so routine leaf renewals stay seamless while rogue CAs/MITM proxies
     * are immediately rejected.
     */
    private fun verifyPinnedCertificate(conn: HttpURLConnection, label: String) {
        val https = conn as? HttpsURLConnection
            ?: throw SecurityException("Blocked non-HTTPS connection for $label.")
        val certs = runCatching { https.serverCertificates }.getOrNull().orEmpty()
        if (certs.isEmpty()) {
            throw SecurityException("Missing TLS certificate chain for $label.")
        }
        val md = MessageDigest.getInstance("SHA-256")
        val matched = certs.any { cert ->
            val digest = md.digest(cert.encoded)
            val b64 = Base64.getEncoder().encodeToString(digest)
            md.reset()
            b64 in PINNED_GITHUB_CA_SHA256
        }
        if (!matched) {
            throw SecurityException("TLS certificate pin mismatch for $label (possible MITM).")
        }
    }

    private fun fetchFirstReleaseFromList(): JSONObject? {
        requireTrustedHttpsUrl(RELEASES_LIST_API, "GitHub releases list API")
        val conn = (URL(RELEASES_LIST_API).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000
            readTimeout = 8000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "RedLineOS-Android")
        }
        return try {
            if (conn.responseCode !in 200..299) null
            else {
                requireTrustedHttpsUrl(conn.url.toString(), "redirected GitHub releases list API")
                verifyPinnedCertificate(conn, "GitHub releases list API")
                JSONArray(readBoundedText(conn)).optJSONObject(0)
            }
        } finally {
            conn.disconnect()
        }
    }

    private sealed class ApkCheck {
        data object Compatible : ApkCheck()
        data class SignatureConflict(val installedShort: String, val downloadedShort: String) : ApkCheck()
        data class Invalid(val reason: String) : ApkCheck()
    }

    private fun syncPendingInstallStatus() {
        val pendingFp = prefs.getString(KEY_PENDING_FP, "").orEmpty()
        if (pendingFp.isBlank()) return
        val beforeTime = prefs.getLong(KEY_PENDING_UPDATE_TIME, 0L)
        val nowTime = currentInstalledLastUpdateTime()
        if (nowTime > beforeTime && beforeTime > 0L) {
            prefs.edit()
                .putString(KEY_LAST_INSTALLED_FP, pendingFp)
                .remove(KEY_PENDING_FP)
                .remove(KEY_PENDING_UPDATE_TIME)
                .apply()
        }
    }

    /** Returns a one-time concise overview if this installed build has not been shown yet. */
    fun getPendingWhatsNewOrNull(): WhatsNewInfo? {
        syncPendingInstallStatus()
        val key = ReleaseNotes.currentReleaseKey()
        val lastSeen = prefs.getString(KEY_LAST_SEEN_RELEASE_KEY, "").orEmpty()
        if (lastSeen == key) return null

        val savedNotes = prefs.getString(KEY_PENDING_NOTES, "").orEmpty()
        val remoteBullets = ReleaseNotes.extractShortBullets(savedNotes)
        val highlights = remoteBullets.ifEmpty { ReleaseNotes.CURRENT_HIGHLIGHTS }
        val localHistory = ReleaseNotes.decodePendingHistory(
            prefs.getString(KEY_PENDING_UPDATE_HISTORY, "").orEmpty()
        )
        val multiEntries = ReleaseNotes.buildMultiUpdateEntries(localHistory)
        val title = if (multiEntries.size >= 2) {
            "${multiEntries.size} Updates Installed"
        } else {
            ReleaseNotes.CURRENT_TITLE
        }
        return WhatsNewInfo(
            versionLabel = ReleaseNotes.currentVersionLabel(),
            title = title,
            highlights = highlights,
            entries = multiEntries,
        )
    }

    /**
     * Checks GitHub Compare API between the previously seen installed SHA and current build SHA.
     * ONLY upgrades the popup to grouped multi-update mode when 2+ distinct app updates occurred.
     */
    suspend fun loadCombinedWhatsNew(base: WhatsNewInfo): WhatsNewInfo = withContext(Dispatchers.IO) {
        val prevSha = prefs.getString(KEY_LAST_SEEN_SHA, "").orEmpty().trim()
        val currSha = BuildConfig.BUILD_GIT_SHA.trim()
        if (prevSha.length < 7 || currSha.length < 7 ||
            prevSha.startsWith(currSha, ignoreCase = true) ||
            currSha.startsWith(prevSha, ignoreCase = true)
        ) {
            return@withContext base
        }

        val remoteEntries = runCatching { fetchCompareCommits(prevSha, currSha) }.getOrDefault(emptyList())
        val localEntries = ReleaseNotes.decodePendingHistory(
            prefs.getString(KEY_PENDING_UPDATE_HISTORY, "").orEmpty()
        )
        val combined = ReleaseNotes.buildMultiUpdateEntries(remoteEntries + localEntries)
        if (combined.size >= 2) {
            base.copy(
                title = "${combined.size} Updates Installed",
                entries = combined,
            )
        } else {
            base
        }
    }

    private fun fetchCompareCommits(prevSha: String, currSha: String): List<WhatsNewEntry> {
        val urlStr = "$COMPARE_API_PREFIX$prevSha...$currSha"
        requireTrustedHttpsUrl(urlStr, "GitHub compare API")
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5500
            readTimeout = 7000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "RedLineOS-Android")
        }
        return try {
            if (conn.responseCode !in 200..299) return emptyList()
            requireTrustedHttpsUrl(conn.url.toString(), "redirected GitHub compare API")
            verifyPinnedCertificate(conn, "GitHub compare API")
            val arr = JSONObject(readBoundedText(conn)).optJSONArray("commits") ?: return emptyList()
            buildList {
                // Reverse so newest update appears at the top
                for (i in arr.length() - 1 downTo 0) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val sha = obj.optString("sha").take(7)
                    val msg = obj.optJSONObject("commit")?.optString("message").orEmpty()
                    val firstLine = msg.lineSequence().firstOrNull().orEmpty().trim()
                    if (firstLine.isBlank()) continue
                    val bullets = ReleaseNotes.extractShortBullets(msg, maxItems = 2)
                    add(WhatsNewEntry(tagLabel = sha, title = firstLine, highlights = bullets))
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    fun markWhatsNewSeen() {
        prefs.edit()
            .putString(KEY_LAST_SEEN_RELEASE_KEY, ReleaseNotes.currentReleaseKey())
            .putString(KEY_LAST_SEEN_SHA, BuildConfig.BUILD_GIT_SHA.trim())
            .remove(KEY_PENDING_TITLE)
            .remove(KEY_PENDING_NOTES)
            .remove(KEY_PENDING_UPDATE_HISTORY)
            .apply()
    }

    private fun currentInstalledLastUpdateTime(): Long = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
    }.getOrDefault(0L)

    @Suppress("DEPRECATION")
    private fun verifyApkCompatibility(apkFile: File): ApkCheck {
        if (!apkFile.exists() || apkFile.length() == 0L) {
            return ApkCheck.Invalid("Downloaded APK is empty or missing.")
        }
        val pm = context.packageManager
        val sigFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val archiveInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, sigFlag)
            ?: return ApkCheck.Invalid("Downloaded APK is corrupted or unreadable.")
        if (archiveInfo.packageName != context.packageName) {
            return ApkCheck.Invalid("Package mismatch (${archiveInfo.packageName}).")
        }
        val installedInfo = runCatching { pm.getPackageInfo(context.packageName, sigFlag) }.getOrNull()
            ?: return ApkCheck.Compatible

        val installedVer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            installedInfo.longVersionCode
        } else {
            installedInfo.versionCode.toLong()
        }
        val archiveVer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archiveInfo.longVersionCode
        } else {
            archiveInfo.versionCode.toLong()
        }
        if (archiveVer < installedVer) {
            return ApkCheck.Invalid("Update version ($archiveVer) is older than installed ($installedVer).")
        }

        val installedSigs = extractSigningSha256(installedInfo)
        val archiveSigs = extractSigningSha256(archiveInfo)
        if (installedSigs.isNotEmpty() && archiveSigs.isNotEmpty() && installedSigs.intersect(archiveSigs).isEmpty()) {
            val instShort = installedSigs.first().take(8)
            val archShort = archiveSigs.first().take(8)
            return ApkCheck.SignatureConflict(instShort, archShort)
        }
        return ApkCheck.Compatible
    }

    @Suppress("DEPRECATION")
    private fun extractSigningSha256(pkgInfo: PackageInfo): Set<String> {
        val rawSigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = pkgInfo.signingInfo ?: return emptySet()
            if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners
            else signingInfo.signingCertificateHistory
        } else {
            pkgInfo.signatures
        } ?: return emptySet()

        val md = MessageDigest.getInstance("SHA-256")
        return rawSigs.mapNotNull { sig ->
            runCatching {
                md.reset()
                md.digest(sig.toByteArray()).joinToString("") { "%02X".format(it) }
            }.getOrNull()
        }.toSet()
    }

    private fun extractCommitSha(title: String, body: String): String {
        val full = FULL_SHA_REGEX.find(title)?.groupValues?.get(1)
            ?: FULL_SHA_REGEX.find(body)?.groupValues?.get(1)
        if (!full.isNullOrBlank()) return full
        return PARENS_SHORT_SHA_REGEX.find(title)?.groupValues?.get(1).orEmpty()
    }

    private fun extractCommitTimeMs(body: String): Long {
        val sec = COMMIT_TS_REGEX.find(body)?.groupValues?.get(1)?.toLongOrNull() ?: return 0L
        return sec * 1000L
    }

    private fun parseIsoUtcMillis(iso: String): Long {
        if (iso.isBlank()) return 0L
        return runCatching { Instant.parse(iso.trim()).toEpochMilli() }.getOrDefault(0L)
    }

    companion object {
        private const val TAG = "RedLineUpdate"
        private const val ROLLING_TAG_API =
            "https://api.github.com/repos/theRedDragonEmperor/Red-Line-OS/releases/tags/latest"
        private const val RELEASES_LIST_API =
            "https://api.github.com/repos/theRedDragonEmperor/Red-Line-OS/releases?per_page=1"
        private const val COMPARE_API_PREFIX =
            "https://api.github.com/repos/theRedDragonEmperor/Red-Line-OS/compare/"
        private const val KEY_LAST_INSTALLED_FP = "last_installed_fingerprint"
        private const val KEY_PENDING_FP = "pending_install_fingerprint"
        private const val KEY_PENDING_TITLE = "pending_install_title"
        private const val KEY_PENDING_NOTES = "pending_install_notes"
        private const val KEY_PENDING_UPDATE_HISTORY = "pending_install_update_history"
        private const val KEY_PENDING_UPDATE_TIME = "pending_install_update_time"
        private const val KEY_LAST_SEEN_RELEASE_KEY = "last_seen_release_key"
        private const val KEY_LAST_SEEN_SHA = "last_seen_git_sha"
        private const val MAX_APK_BYTES = 200L * 1024L * 1024L // 200 MB hard cap
        private const val MAX_JSON_BYTES = 2 * 1024 * 1024 // 2 MB metadata cap
        private val TRUSTED_UPDATE_HOSTS = setOf(
            "api.github.com",
            "github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com"
        )
        // Verified live CA DER SHA-256 pins (Sectigo E36/E46 + Let's Encrypt RSA YR2/YR/X1 + ECDSA YE2/YE/X2)
        private val PINNED_GITHUB_CA_SHA256 = setOf(
            "hz8LqA46wiJlbf0EFYzBXCkn1C1dBfAd7kpH60OpFt8=", // Sectigo Public Server Auth CA DV E36 (exp 2036)
            "yQ8m8PsbQBiyIidRm1yitT4spbO+XPGO/hvvRzgMU4M=", // Sectigo Public Server Auth Root E46 (exp 2046)
            "I4uFoAmcZblwR31XJPGh1HXOUFjP/k76hzOJm9uGPEc=", // Let's Encrypt YR2 (RSA, exp 2028)
            "ByY50LFA1b/64WrZw/bMYIYEBiH1HuYabUaokVwHz3Y=", // ISRG Root YR (RSA, exp 2032)
            "lrzsBiZJdvN0YHeazyjFp8/oo8Cq4RqP/O4FwL3fCMY=", // ISRG Root X1 (RSA, exp 2035)
            "l2WN6MaN+pis4eUCimPVShqukRs+IUcQdsaFDNCMurQ=", // Let's Encrypt YE2 (ECDSA, exp 2028)
            "D8CQHMorrp6f27AtUNAvEJT3s2ZyCGmRueiXYm3EhfA=", // ISRG Root YE (ECDSA, exp 2032)
            "aXKbjhWobvwXelevtxcd/GSt0owvyozxUH40RTzLFHA="  // ISRG Root X2 (ECDSA, exp 2040)
        )
        private val FULL_SHA_REGEX = Regex("""\b([0-9a-fA-F]{40})\b""")
        private val PARENS_SHORT_SHA_REGEX = Regex("""\(([0-9a-fA-F]{7,39})\)""")
        private val COMMIT_TS_REGEX = Regex("""commit_ts:(\d{9,12})""")
    }
}
