package com.chadgeist.frontieractivities.wear.ota

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.provider.Settings
import com.chadgeist.frontieractivities.wear.WatchStoreAndSync
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class WatchReleaseInfo(
    val tagName: String,
    val versionClean: String,
    val releaseNotes: String,
    val watchApkDownloadUrl: String,
    val isNewer: Boolean,
)

/**
 * Built-in Pixel Watch 4 OTA Auto-Updater supporting both:
 *  1) Standalone on-watch GitHub Releases Wi-Fi / LTE check & download, and
 *  2) Offline Bluetooth APK streaming relayed from the paired Pixel phone (ChannelClient),
 * installing via Wear OS's native PackageInstaller.Session API.
 */
object WatchOtaUpdater {

    const val DEFAULT_REPO = "geisty3-design/frontier-activities-hub"
    const val PATH_WATCH_OTA_META = "/frontier/ota_meta"
    const val PATH_WATCH_OTA_APK = "/frontier/ota_watch_apk"
    private const val PREFS_NAME = "frontier_watch4_ota_prefs"

    fun isAutoCheckEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean("auto_check_watch_ota", true)

    fun setAutoCheckEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("auto_check_watch_ota", enabled)
            .apply()
    }

    fun isAutoPromptInstallEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean("auto_prompt_watch_install", true)

    fun setAutoPromptInstallEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("auto_prompt_watch_install", enabled)
            .apply()
    }

    fun getPendingStagedTag(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("staged_watch_tag", "")
            .orEmpty()

    fun setPendingStagedTag(context: Context, tagName: String?) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("staged_watch_tag", tagName.orEmpty())
            .apply()
    }

    fun stagedWatchApkFile(context: Context): File {
        val dir = File(context.cacheDir, "watch_ota").apply { mkdirs() }
        return File(dir, "FrontierActivitiesHub-pixelwatch4-staged.apk")
    }

    fun getReadyStagedApk(context: Context): File? {
        val file = stagedWatchApkFile(context)
        return if (file.exists() && file.length() > 1_000_000L) file else null
    }

    fun isRemoteVersionNewer(remote: String, current: String): Boolean {
        val rParts = remote.removePrefix("v").removePrefix("V").split(".", "-").mapNotNull { it.toIntOrNull() }
        val cParts = current.removePrefix("v").removePrefix("V").split(".", "-").mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    /**
     * Parses GitHub's `/releases/latest` payload and strictly selects the Wear OS / Pixel Watch 4
     * `.apk` asset (never accidentally selecting the phone `pixel10.apk`).
     */
    fun parseWatchReleaseFromGithubJson(body: String, currentVersion: String): WatchReleaseInfo {
        val json = JSONObject(body)
        val tagName = json.optString("tag_name", "v1.0.0")
        val remoteVer = tagName.removePrefix("v").removePrefix("V").trim()
        val notes = json.optString("body", "").take(240)

        var watchApkUrl = ""
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                if (!name.endsWith(".apk", ignoreCase = true)) continue
                val isWatchAsset = name.contains("watch", ignoreCase = true) || name.contains("wear", ignoreCase = true)
                if (isWatchAsset) {
                    watchApkUrl = asset.optString("browser_download_url", "")
                    if (name.contains("pixelwatch4", ignoreCase = true)) break
                }
            }
        }

        return WatchReleaseInfo(
            tagName = tagName,
            versionClean = remoteVer,
            releaseNotes = notes,
            watchApkDownloadUrl = watchApkUrl,
            isNewer = isRemoteVersionNewer(remoteVer, currentVersion),
        )
    }

    fun checkLatestWatchRelease(
        repoSlug: String = DEFAULT_REPO,
        currentVersion: String,
    ): Result<WatchReleaseInfo> = runCatching {
        val cleanedRepo = repoSlug.trim().removePrefix("https://github.com/").trim('/')
        val apiUrl = "https://api.github.com/repos/$cleanedRepo/releases/latest"
        val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "FrontierActivitiesHub-WearOS/$currentVersion")
        }
        val body = try {
            if (conn.responseCode !in 200..299) {
                error("GitHub HTTP ${conn.responseCode}")
            }
            BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
        } finally {
            conn.disconnect()
        }
        parseWatchReleaseFromGithubJson(body, currentVersion)
    }

    fun downloadWatchApkToCache(
        context: Context,
        downloadUrl: String,
        tagName: String,
        onProgress: (Int) -> Unit,
    ): Result<File> = runCatching {
        require(downloadUrl.isNotBlank()) { "No Pixel Watch 4 APK attached to release $tagName." }
        val targetFile = stagedWatchApkFile(context)
        if (getPendingStagedTag(context) == tagName && targetFile.exists() && targetFile.length() > 1_000_000L) {
            onProgress(100)
            return@runCatching targetFile
        }

        val tempFile = File(targetFile.parentFile, "${targetFile.name}.part")
        val conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 12_000
            readTimeout = 25_000
            setRequestProperty("User-Agent", "FrontierActivitiesHub-WearOS-Updater")
        }
        try {
            if (conn.responseCode !in 200..299) {
                error("Download HTTP ${conn.responseCode}")
            }
            val total = conn.contentLengthLong
            var downloaded = 0L
            conn.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (total > 0L) {
                            onProgress(((downloaded * 100L) / total).toInt().coerceIn(0, 100))
                        }
                    }
                }
            }
            if (targetFile.exists()) targetFile.delete()
            tempFile.renameTo(targetFile)
            setPendingStagedTag(context, tagName)
        } finally {
            conn.disconnect()
            if (tempFile.exists()) runCatching { tempFile.delete() }
        }
        targetFile
    }

    fun canInstallPackages(context: Context): Boolean =
        runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)

    fun openUnknownSourcesSettings(context: Context) {
        val pkgUri = Uri.parse("package:${context.packageName}")
        val candidates = listOf(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, pkgUri),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri),
            Intent(Settings.ACTION_SETTINGS),
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(intent) }.isSuccess) return
        }
    }

    /**
     * Streams the signed Wear OS APK into Android's native PackageInstaller.Session and triggers
     * the Wear OS wrist update confirmation prompt via WatchInstallStatusReceiver.
     */
    fun commitApkViaPackageInstaller(context: Context, apkFile: File): Result<Unit> = runCatching {
        require(apkFile.exists() && apkFile.length() > 100_000L) { "Staged watch APK is missing or incomplete." }
        if (!canInstallPackages(context)) {
            openUnknownSourcesSettings(context)
            WatchStoreAndSync.notifyWatchUi(context, "Allow 'Install unknown apps' then tap Install")
            return@runCatching
        }

        val packageInstaller = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apkFile.length())
        }
        val sessionId = packageInstaller.createSession(params)
        packageInstaller.openSession(sessionId).use { session ->
            FileInputStream(apkFile).use { input ->
                session.openWrite("frontier_watch4_ota.apk", 0L, apkFile.length()).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                    }
                    session.fsync(output)
                }
            }

            // Explicit broadcast intent satisfies Android 14+ (API 34/35) FLAG_MUTABLE security rule
            val callbackIntent = Intent(context, WatchInstallStatusReceiver::class.java).apply {
                setPackage(context.packageName)
                putExtra("session_id", sessionId)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                sessionId,
                callbackIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            session.commit(pendingIntent.intentSender)
        }
    }
}
