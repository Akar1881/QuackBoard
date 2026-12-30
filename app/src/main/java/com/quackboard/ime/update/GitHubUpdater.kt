package com.quackboard.ime.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

data class UpdateInfo(
    val tagName: String,
    val title: String,
    val assetName: String,
    val downloadUrl: String,
    val isPrerelease: Boolean,
    val sizeBytes: Long,
    val releaseNotes: String
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val info: UpdateInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

/**
 * Checks GitHub Releases (`Akar1881/QuackBoard`) for Stable or Beta APK updates,
 * downloads the APK with live progress, and launches Android's package installer.
 */
object GitHubUpdater {
    private const val REPO_RELEASES_API = "https://api.github.com/repos/Akar1881/QuackBoard/releases?per_page=10"
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun getInstalledVersionName(context: Context): String {
        return try {
            val pi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    android.content.pm.PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            pi.versionName ?: "1.0.0"
        } catch (_: Throwable) {
            "1.0.0"
        }
    }

    fun checkForUpdate(
        context: Context,
        includeBeta: Boolean,
        onResult: (UpdateCheckResult) -> Unit
    ) {
        val currentVersion = getInstalledVersionName(context)
        executor.execute {
            val result = try {
                val conn = (URL(REPO_RELEASES_API).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 12_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "QuackBoard-Android-Updater")
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    UpdateCheckResult.Error("GitHub returned HTTP $code")
                } else {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    conn.disconnect()
                    parseReleases(body, currentVersion, includeBeta)
                }
            } catch (t: Throwable) {
                UpdateCheckResult.Error(t.message ?: "Network error checking GitHub")
            }
            mainHandler.post { onResult(result) }
        }
    }

    private fun parseReleases(json: String, currentVersion: String, includeBeta: Boolean): UpdateCheckResult {
        val arr = JSONArray(json)
        var bestCandidate: UpdateInfo? = null

        for (i in 0 until arr.length()) {
            val rel = arr.optJSONObject(i) ?: continue
            if (rel.optBoolean("draft", false)) continue
            val isPre = rel.optBoolean("prerelease", false)
            if (!includeBeta && isPre) continue

            val assets = rel.optJSONArray("assets") ?: continue
            var apkName = ""
            var apkUrl = ""
            var apkSize = 0L
            for (j in 0 until assets.length()) {
                val a = assets.optJSONObject(j) ?: continue
                val name = a.optString("name", "")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkName = name
                    apkUrl = a.optString("browser_download_url", "")
                    apkSize = a.optLong("size", 0L)
                    break
                }
            }
            if (apkUrl.isEmpty()) continue

            val candidate = UpdateInfo(
                tagName = rel.optString("tag_name", ""),
                title = rel.optString("name", "").ifEmpty { rel.optString("tag_name", "Update") },
                assetName = apkName,
                downloadUrl = apkUrl,
                isPrerelease = isPre,
                sizeBytes = apkSize,
                releaseNotes = rel.optString("body", "").trim()
            )

            // Prefer matching channel first (beta release when includeBeta is true, stable otherwise)
            if (includeBeta && isPre) {
                bestCandidate = candidate
                break
            } else if (!isPre && bestCandidate == null) {
                bestCandidate = candidate
                if (!includeBeta) break
            }
        }

        val candidate = bestCandidate ?: return UpdateCheckResult.UpToDate(currentVersion)
        return if (isNewer(currentVersion, candidate)) {
            UpdateCheckResult.UpdateAvailable(candidate)
        } else {
            UpdateCheckResult.UpToDate(currentVersion)
        }
    }

    private fun isNewer(currentVersion: String, candidate: UpdateInfo): Boolean {
        if (candidate.isPrerelease) {
            // Compare 7-char commit SHA embedded in `QuackBoard-beta-<sha>.apk` vs installed `versionName`
            val shaRegex = Regex("beta-([0-9a-fA-F]{7,})")
            val remoteSha = shaRegex.find(candidate.assetName)?.groupValues?.getOrNull(1)
            if (!remoteSha.isNullOrEmpty()) {
                return !currentVersion.contains(remoteSha, ignoreCase = true)
            }
            return candidate.assetName != currentVersion
        }
        return compareSemVer(candidate.tagName.removePrefix("v"), currentVersion.substringBefore("-")) > 0
    }

    private fun compareSemVer(remote: String, local: String): Int {
        val r = remote.split(".").map { it.toIntOrNull() ?: 0 }
        val l = local.split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(r.size, l.size)
        for (i in 0 until maxLen) {
            val rv = r.getOrElse(i) { 0 }
            val lv = l.getOrElse(i) { 0 }
            if (rv != lv) return rv.compareTo(lv)
        }
        return 0
    }

    fun downloadAndInstall(
        context: Context,
        info: UpdateInfo,
        onProgress: (Int) -> Unit,
        onError: (String) -> Unit,
        onInstallLaunched: () -> Unit
    ) {
        val appContext = context.applicationContext
        executor.execute {
            try {
                val updatesDir = File(appContext.cacheDir, "updates").apply { mkdirs() }
                // Clean old cached APKs
                updatesDir.listFiles()?.forEach { it.delete() }
                val outFile = File(updatesDir, "QuackBoard-update.apk")

                val conn = (URL(info.downloadUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "QuackBoard-Android-Updater")
                }

                val totalBytes = conn.contentLengthLong.takeIf { it > 0 } ?: info.sizeBytes
                var downloaded = 0L
                var lastPct = -1

                conn.inputStream.use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            output.write(buf, 0, n)
                            downloaded += n
                            if (totalBytes > 0) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    mainHandler.post { onProgress(pct) }
                                }
                            }
                        }
                    }
                }
                conn.disconnect()

                mainHandler.post {
                    onProgress(100)
                    launchApkInstaller(appContext, outFile, onError, onInstallLaunched)
                }
            } catch (t: Throwable) {
                mainHandler.post { onError(t.message ?: "Download failed") }
            }
        }
    }

    private fun launchApkInstaller(
        context: Context,
        apkFile: File,
        onError: (String) -> Unit,
        onInstallLaunched: () -> Unit
    ) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(permIntent)
                onError("Allow 'Install unknown apps' for QuackBoard, then tap Install Update again.")
                return
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(installIntent)
            onInstallLaunched()
        } catch (t: Throwable) {
            onError(t.message ?: "Could not launch installer")
        }
    }
}
