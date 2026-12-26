package com.vazhehchin.game.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Official release manifest schema served from GitHub (version.json).
 */
data class AppUpdateManifest(
    val versionName: String,
    val versionCode: Int,
    val minSupportedVersionCode: Int,
    val mandatory: Boolean,
    val downloadUrl: String,
    val sha256: String,
    val releaseDate: String,
    val changelog: List<String>,
)

sealed class UpdateCheckResult {
    data object Idle : UpdateCheckResult()
    data object Checking : UpdateCheckResult()
    data class UpToDate(val currentVersionName: String, val currentVersionCode: Int) : UpdateCheckResult()
    data class UpdateAvailable(
        val manifest: AppUpdateManifest,
        val isMandatory: Boolean,
    ) : UpdateCheckResult()
    data object Offline : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

sealed class UpdateDownloadState {
    data object Idle : UpdateDownloadState()
    data class Downloading(val percent: Int) : UpdateDownloadState()
    data class ReadyToInstall(val apkFile: File) : UpdateDownloadState()
    data class Failed(val reason: String) : UpdateDownloadState()
}

/**
 * Safe, offline-first app update checker and verifier.
 * - Never blocks app startup when offline.
 * - Validates HTTPS URL, SHA-256 integrity, packageName, and versionCode before requesting install.
 * - Always delegates installation to Android's standard user-confirmation package installer (no silent installs).
 */
object AppUpdateManager {

    // Official release manifest source. Replace OWNER/REPO if your GitHub slug differs.
    const val DEFAULT_MANIFEST_URL = "https://raw.githubusercontent.com/abaszadhesohil/vazhehchin/main/version.json"
    private const val TIMEOUT_MS = 4500
    private const val DOWNLOAD_TIMEOUT_MS = 20_000
    private const val MAX_APK_BYTES = 150L * 1024L * 1024L

    fun isValidSha256(hex: String): Boolean {
        val clean = hex.trim().lowercase()
        return clean.length == 64 && clean.all { it in '0'..'9' || it in 'a'..'f' }
    }

    fun currentVersionCode(): Int = BuildConfig.VERSION_CODE
    fun currentVersionName(): String = BuildConfig.VERSION_NAME

    fun parseManifest(jsonText: String): AppUpdateManifest? = runCatching {
        val obj = JSONObject(jsonText)
        val versionName = obj.getString("versionName").trim()
        val versionCode = obj.getInt("versionCode")
        val minSupported = obj.optInt("minSupportedVersionCode", 1)
        val mandatory = obj.optBoolean("mandatory", false)
        val downloadUrl = obj.getString("downloadUrl").trim()
        val sha256 = obj.optString("sha256", "").trim().lowercase()
        val releaseDate = obj.optString("releaseDate", "").trim()
        val changelogArr = obj.optJSONArray("changelog")
        val changes = buildList {
            if (changelogArr != null) {
                for (i in 0 until changelogArr.length()) {
                    val line = changelogArr.optString(i).trim()
                    if (line.isNotEmpty()) add(line)
                }
            }
        }
        if (versionName.isEmpty() || versionCode <= 0 || !isSafeHttpsUrl(downloadUrl)) {
            return null
        }
        AppUpdateManifest(
            versionName = versionName,
            versionCode = versionCode,
            minSupportedVersionCode = minSupported.coerceAtLeast(1),
            mandatory = mandatory,
            downloadUrl = downloadUrl,
            sha256 = sha256,
            releaseDate = releaseDate,
            changelog = changes,
        )
    }.getOrNull()

    fun evaluateManifest(
        manifest: AppUpdateManifest,
        installedVersionCode: Int,
        installedVersionName: String,
    ): UpdateCheckResult {
        if (manifest.versionCode > installedVersionCode) {
            val forced = manifest.mandatory || installedVersionCode < manifest.minSupportedVersionCode
            return UpdateCheckResult.UpdateAvailable(manifest, isMandatory = forced)
        }
        return UpdateCheckResult.UpToDate(installedVersionName, installedVersionCode)
    }

    fun isSafeHttpsUrl(url: String): Boolean {
        return url.startsWith("https://", ignoreCase = true) && !url.contains(" ")
    }

    fun isOnline(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun checkForUpdates(
        context: Context,
        manifestUrl: String = DEFAULT_MANIFEST_URL,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        if (!isOnline(context)) return@withContext UpdateCheckResult.Offline
        if (!isSafeHttpsUrl(manifestUrl)) {
            return@withContext UpdateCheckResult.Error("نشانی منبع رسمی نسخه نامعتبر است.")
        }
        runCatching {
            val conn = (URL(manifestUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    return@withContext UpdateCheckResult.Error("پاسخ سرور نسخه دریافت نشد (کد $code).")
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val manifest = parseManifest(body)
                    ?: return@withContext UpdateCheckResult.Error("ساختار اطلاعات نسخه جدید معتبر نیست.")
                evaluateManifest(
                    manifest = manifest,
                    installedVersionCode = currentVersionCode(),
                    installedVersionName = currentVersionName(),
                )
            } finally {
                conn.disconnect()
            }
        }.getOrElse {
            UpdateCheckResult.Error("امکان بررسی نسخه جدید در این لحظه وجود ندارد.")
        }
    }

    /**
     * Downloads APK to app-private cache, verifies SHA-256 (when provided),
     * and checks archive packageName + versionCode compatibility before returning.
     */
    suspend fun downloadAndVerifyApk(
        context: Context,
        manifest: AppUpdateManifest,
        onProgress: (Int) -> Unit,
    ): UpdateDownloadState = withContext(Dispatchers.IO) {
        if (!isOnline(context)) {
            return@withContext UpdateDownloadState.Failed("اتصال اینترنت برقرار نیست.")
        }
        if (!isSafeHttpsUrl(manifest.downloadUrl)) {
            return@withContext UpdateDownloadState.Failed("نشانی دانلود رسمی امن (HTTPS) نیست.")
        }
        if (!isValidSha256(manifest.sha256)) {
            return@withContext UpdateDownloadState.Failed("کد تأیید امنیت فایل (SHA-256) در مانیفست ثبت نشده یا نامعتبر است.")
        }
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val target = File(dir, "vazhehchin-v${manifest.versionCode}.apk")
        val tmp = File(dir, "vazhehchin-v${manifest.versionCode}.tmp")
        if (tmp.exists()) tmp.delete()

        runCatching {
            val conn = (URL(manifest.downloadUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = DOWNLOAD_TIMEOUT_MS
                readTimeout = DOWNLOAD_TIMEOUT_MS
                instanceFollowRedirects = true
            }
            try {
                if (conn.responseCode !in 200..299) {
                    return@withContext UpdateDownloadState.Failed("دریافت فایل APK ناموفق بود (کد ${conn.responseCode}).")
                }
                if (!isSafeHttpsUrl(conn.url.toString())) {
                    return@withContext UpdateDownloadState.Failed("تغییر مسیر دانلود ناامن شناسایی شد و لغو گردید.")
                }
                val totalBytes = conn.contentLengthLong.coerceAtLeast(0L)
                if (totalBytes > MAX_APK_BYTES) {
                    return@withContext UpdateDownloadState.Failed("حجم فایل دریافتی خارج از محدوده مجاز است.")
                }
                var copied = 0L
                val digest = MessageDigest.getInstance("SHA-256")
                conn.inputStream.use { input ->
                    FileOutputStream(tmp).use { output ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            copied += n
                            if (copied > MAX_APK_BYTES) {
                                tmp.delete()
                                return@withContext UpdateDownloadState.Failed("حجم فایل دریافتی از سقف مجاز فراتر رفت.")
                            }
                            output.write(buf, 0, n)
                            digest.update(buf, 0, n)
                            if (totalBytes > 0L) {
                                onProgress(((copied * 100L) / totalBytes).toInt().coerceIn(0, 100))
                            }
                        }
                    }
                }
                val computedSha = digest.digest().joinToString("") { "%02x".format(it) }
                if (!computedSha.equals(manifest.sha256.trim(), ignoreCase = true)) {
                    tmp.delete()
                    return@withContext UpdateDownloadState.Failed("کنترل امنیت فایل (SHA-256) ناموفق بود؛ فایل حذف شد.")
                }
                val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.packageManager.getPackageArchiveInfo(
                        tmp.absolutePath,
                        PackageManager.PackageInfoFlags.of(0L),
                    )
                } else {
                    @Suppress("DEPRECATION")
                    context.packageManager.getPackageArchiveInfo(tmp.absolutePath, 0)
                }
                if (pkgInfo == null || pkgInfo.packageName != context.packageName) {
                    tmp.delete()
                    return@withContext UpdateDownloadState.Failed("فایل دریافتی با شناسه بازی واژه‌چین سازگار نیست.")
                }
                val downloadedCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    pkgInfo.longVersionCode.toInt()
                } else {
                    @Suppress("DEPRECATION")
                    pkgInfo.versionCode
                }
                if (downloadedCode <= currentVersionCode()) {
                    tmp.delete()
                    return@withContext UpdateDownloadState.Failed("نسخه فایل دریافتی جدیدتر از نسخه فعلی نیست.")
                }
                if (target.exists()) target.delete()
                if (!tmp.renameTo(target)) {
                    tmp.copyTo(target, overwrite = true)
                    tmp.delete()
                }
                UpdateDownloadState.ReadyToInstall(target)
            } finally {
                conn.disconnect()
            }
        }.getOrElse {
            if (tmp.exists()) tmp.delete()
            UpdateDownloadState.Failed("خطا در دانلود یا بررسی فایل آپدیت.")
        }
    }

    /**
     * Launches Android's standard user-confirmed installer using FileProvider (respects OS permissions).
     */
    fun launchInstallIntent(context: Context, apkFile: File): Boolean = runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    /**
     * Safe fallback: opens the official HTTPS release URL in the device browser/downloader.
     */
    fun openOfficialDownloadPage(context: Context, url: String): Boolean {
        if (!isSafeHttpsUrl(url)) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
