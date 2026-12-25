package com.chadgeist.frontieractivities.network

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseUpdateInfo(
    val tagName: String,
    val versionClean: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val htmlUrl: String,
    val isNewer: Boolean,
    val watchApkDownloadUrl: String = "",
)

object AppUpdater {

    const val DEFAULT_REPO = "geisty3-design/frontier-activities-hub"
    private const val PREFS_NAME = "frontier_activities_ota_prefs"

    fun isAutoCheckEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean("auto_check_updates", true)

    fun setAutoCheckEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("auto_check_updates", enabled)
            .apply()
    }

    fun isAutoDownloadEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean("auto_download_install", true)

    fun setAutoDownloadEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("auto_download_install", enabled)
            .apply()
    }

    fun getSavedRepo(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("github_repo", DEFAULT_REPO)
            ?.ifBlank { DEFAULT_REPO }
            ?: DEFAULT_REPO

    fun setSavedRepo(context: Context, repoSlug: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("github_repo", repoSlug.trim().ifBlank { DEFAULT_REPO })
            .apply()
    }

    fun getPendingBackgroundTag(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("pending_bg_tag", "")
            .orEmpty()

    fun setPendingBackgroundTag(context: Context, tagName: String?) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("pending_bg_tag", tagName ?: "")
            .apply()
    }

    private fun apkFileForTag(context: Context, tagName: String): File {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val safeTag = tagName.trim().ifBlank { "latest" }.replace(Regex("[^A-Za-z0-9._-]+"), "_")
        return File(updatesDir, "FrontierActivitiesHub-$safeTag-pixel10.apk")
    }

    fun getCachedApkForTag(context: Context, tagName: String): File? {
        val candidate = apkFileForTag(context, tagName)
        return if (candidate.exists() && candidate.length() > 1_000_000L) candidate else null
    }

    fun checkLatestRelease(
        repoSlug: String = DEFAULT_REPO,
        currentVersion: String,
    ): Result<ReleaseUpdateInfo> = runCatching {
        val cleanedRepo = repoSlug.trim().removePrefix("https://github.com/").trim('/')
        require(cleanedRepo.contains("/") && cleanedRepo.split("/").size == 2) {
            "Set your GitHub repo in 'owner/repo' format."
        }

        val apiUrl = "https://api.github.com/repos/$cleanedRepo/releases/latest"
        val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "FrontierActivitiesHub-Android/$currentVersion")
        }
        val body = try {
            if (conn.responseCode == 404) {
                throw IllegalStateException("No published GitHub Release found yet for $cleanedRepo.")
            }
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("GitHub API returned HTTP ${conn.responseCode}.")
            }
            BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
        } finally {
            conn.disconnect()
        }

        val json = JSONObject(body)
        val tagName = json.optString("tag_name", "v1.0.0")
        val remoteVer = tagName.removePrefix("v").removePrefix("V").trim()
        val notes = json.optString("body", "").take(420)
        val htmlUrl = json.optString("html_url", "https://github.com/$cleanedRepo/releases")

        var apkUrl = ""
        var watchApkUrl = ""
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                if (!name.endsWith(".apk", ignoreCase = true)) continue
                val dl = asset.optString("browser_download_url", "")
                val isWatchAsset = name.contains("watch", ignoreCase = true) || name.contains("wear", ignoreCase = true)
                if (isWatchAsset) {
                    if (watchApkUrl.isBlank()) watchApkUrl = dl
                } else {
                    if (apkUrl.isBlank() || name.contains("pixel10", ignoreCase = true)) {
                        apkUrl = dl
                    }
                }
            }
        }

        ReleaseUpdateInfo(
            tagName = tagName,
            versionClean = remoteVer,
            releaseNotes = notes,
            apkDownloadUrl = apkUrl,
            htmlUrl = htmlUrl,
            isNewer = isRemoteVersionNewer(remoteVer, currentVersion),
            watchApkDownloadUrl = watchApkUrl,
        )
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

    fun downloadApkToCache(
        context: Context,
        downloadUrl: String,
        tagName: String = "latest",
        onProgress: (Int) -> Unit,
    ): Result<File> = runCatching {
        require(downloadUrl.isNotBlank()) { "Release does not contain an .apk asset." }
        getCachedApkForTag(context, tagName)?.let { cached ->
            onProgress(100)
            return@runCatching cached
        }

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val targetFile = apkFileForTag(context, tagName)
        // Clean up older staged APKs before downloading
        updatesDir.listFiles()?.forEach { f ->
            if (f != targetFile && f.name.endsWith(".apk", ignoreCase = true)) {
                runCatching { f.delete() }
            }
        }

        val tempFile = File(updatesDir, "${targetFile.name}.part")
        val conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 10000
            readTimeout = 20000
            setRequestProperty("User-Agent", "FrontierActivitiesHub-Updater")
        }
        try {
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("APK download failed with HTTP ${conn.responseCode}.")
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
        } finally {
            conn.disconnect()
            if (tempFile.exists()) runCatching { tempFile.delete() }
        }
        targetFile
    }

    fun promptInstallApk(context: Context, apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(permIntent)
            return
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
    }
}
