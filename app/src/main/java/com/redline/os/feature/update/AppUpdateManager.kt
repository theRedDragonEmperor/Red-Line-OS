package com.redline.os.feature.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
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
import java.net.URL
import java.security.MessageDigest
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
            val outDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(outDir, "RedLineOS-update.apk")
            if (outFile.exists()) outFile.delete()

            val conn = (URL(info.downloadUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 45000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "RedLineOS-Android")
            }
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("Download failed (HTTP ${conn.responseCode})")
            }

            val total = conn.contentLengthLong.takeIf { it > 0 } ?: info.sizeBytes
            var downloaded = 0L
            conn.inputStream.use { input ->
                outFile.outputStream().use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read == -1) break
                        output.write(buf, 0, read)
                        downloaded += read
                        if (total > 0) {
                            val pct = ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                            _state.value = UpdateUiState.Downloading(pct, info)
                        }
                    }
                }
            }
            conn.disconnect()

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
                    _state.value = UpdateUiState.Error(check.reason, silent = false)
                    return@runCatching
                }
                ApkCheck.Compatible -> Unit
            }

            // Record pending install only; it is promoted to installed after PackageInfo.lastUpdateTime advances
            prefs.edit()
                .putString(KEY_PENDING_FP, info.fingerprint)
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
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(settingsIntent) }
    }

    private fun fetchLatestTagReleaseJson(): JSONObject? {
        val conn = (URL(ROLLING_TAG_API).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000
            readTimeout = 8000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "RedLineOS-Android")
        }
        return try {
            if (conn.responseCode !in 200..299) null
            else JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        } finally {
            conn.disconnect()
        }
    }

    private fun fetchFirstReleaseFromList(): JSONObject? {
        val conn = (URL(RELEASES_LIST_API).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000
            readTimeout = 8000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "RedLineOS-Android")
        }
        return try {
            if (conn.responseCode !in 200..299) null
            else JSONArray(conn.inputStream.bufferedReader().use { it.readText() }).optJSONObject(0)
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
        private const val KEY_LAST_INSTALLED_FP = "last_installed_fingerprint"
        private const val KEY_PENDING_FP = "pending_install_fingerprint"
        private const val KEY_PENDING_UPDATE_TIME = "pending_install_update_time"
        private val FULL_SHA_REGEX = Regex("""\b([0-9a-fA-F]{40})\b""")
        private val PARENS_SHORT_SHA_REGEX = Regex("""\(([0-9a-fA-F]{7,39})\)""")
        private val COMMIT_TS_REGEX = Regex("""commit_ts:(\d{9,12})""")
    }
}
