package com.example.updates

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.security.DeviceSignatureHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

sealed interface InAppDownloadStatus {
    data object Idle : InAppDownloadStatus

    data class Downloading(
        val version: String,
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val progressPercent: Int
    ) : InAppDownloadStatus

    data class Downloaded(
        val version: String,
        val apkFile: File
    ) : InAppDownloadStatus

    data class Error(
        val version: String,
        val message: String
    ) : InAppDownloadStatus
}

object InAppUpdateDownloader {

    private val _downloadStatusFlow = MutableStateFlow<InAppDownloadStatus>(InAppDownloadStatus.Idle)
    val downloadStatusFlow: StateFlow<InAppDownloadStatus> = _downloadStatusFlow.asStateFlow()

    private var activeDownloadJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO)

    fun getUpdatesDir(context: Context): File {
        val dir = File(context.cacheDir, "updates")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun getDownloadedApk(context: Context, version: String): File? {
        val updatesDir = getUpdatesDir(context)
        val apkFile = File(updatesDir, "ramadan-quiz-$version.apk")
        if (apkFile.exists() && apkFile.length() > 0 && isValidMatchingApk(context, apkFile)) {
            return apkFile
        }
        return null
    }

    private fun isValidMatchingApk(context: Context, apkFile: File): Boolean {
        val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageArchiveInfo(
                apkFile.absolutePath,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)
        }
        if (packageInfo == null || packageInfo.packageName != context.packageName) {
            return false
        }
        val expectedCert = DeviceSignatureHelper.readAppSigningSha256(context)
        val archiveCert = DeviceSignatureHelper.readApkArchiveSigningSha256(context, apkFile.absolutePath)
        return expectedCert.isNotBlank() && expectedCert.equals(archiveCert, ignoreCase = true)
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(context: Context): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    fun installApk(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists() || apkFile.length() <= 0) return false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            openInstallPermissionSettings(context)
            return false
        }

        return try {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )

            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            true
        } catch (e: Exception) {
            _downloadStatusFlow.value = InAppDownloadStatus.Error(
                version = "",
                message = "تعذر بدء تثبيت الحزمة: ${e.localizedMessage ?: "خطأ غير معروف"}"
            )
            false
        }
    }

    fun cancelDownload() {
        activeDownloadJob?.cancel()
        activeDownloadJob = null
        _downloadStatusFlow.value = InAppDownloadStatus.Idle
    }

    fun startDownload(context: Context, release: AvailableReleaseUpdate) {
        val appContext = context.applicationContext

        // Check if already downloaded
        val existing = getDownloadedApk(appContext, release.version)
        if (existing != null) {
            _downloadStatusFlow.value = InAppDownloadStatus.Downloaded(release.version, existing)
            return
        }

        val directUrl = release.apkUrl.ifBlank { release.downloadUrl }
        if (directUrl.isBlank() || !directUrl.startsWith("https://")) {
            _downloadStatusFlow.value = InAppDownloadStatus.Error(
                release.version,
                "رابط تحميل التحديث غير متوفر في مستودع GitHub."
            )
            return
        }

        activeDownloadJob?.cancel()
        activeDownloadJob = scope.launch {
            _downloadStatusFlow.value = InAppDownloadStatus.Downloading(
                version = release.version,
                bytesDownloaded = 0L,
                totalBytes = release.apkSizeBytes,
                progressPercent = 0
            )

            try {
                cleanOldApks(appContext, release.version)
                val updatesDir = getUpdatesDir(appContext)
                val tempFile = File(updatesDir, "ramadan-quiz-${release.version}.apk.part")
                val targetFile = File(updatesDir, "ramadan-quiz-${release.version}.apk")

                if (tempFile.exists()) tempFile.delete()

                downloadWithRedirects(
                    downloadUrl = directUrl,
                    destinationFile = tempFile,
                    expectedSize = release.apkSizeBytes,
                    onProgress = { downloaded, total, percent ->
                        _downloadStatusFlow.value = InAppDownloadStatus.Downloading(
                            version = release.version,
                            bytesDownloaded = downloaded,
                            totalBytes = total,
                            progressPercent = percent
                        )
                    }
                )

                if (tempFile.exists() && tempFile.length() > 0) {
                    if (targetFile.exists()) targetFile.delete()
                    if (!tempFile.renameTo(targetFile)) {
                        throw IOException("فشل نقل ملف التحديث إلى مساره النهائي.")
                    }

                    if (!isValidMatchingApk(appContext, targetFile)) {
                        targetFile.delete()
                        throw IOException("حزمة التحديث المحملة غير صالحة أو لا تطابق التوقيع الرسمي للتطبيق.")
                    }

                    _downloadStatusFlow.value = InAppDownloadStatus.Downloaded(release.version, targetFile)
                } else {
                    throw IOException("فشل استلام بيانات التحديث من الخادم.")
                }
            } catch (ce: CancellationException) {
                // Cancelled by user
                _downloadStatusFlow.value = InAppDownloadStatus.Idle
                throw ce
            } catch (e: Exception) {
                _downloadStatusFlow.value = InAppDownloadStatus.Error(
                    version = release.version,
                    message = e.localizedMessage ?: "حدث خطأ أثناء تحميل التحديث. تحقق من الاتصال وحاول ثانية."
                )
            }
        }
    }

    private fun cleanOldApks(context: Context, currentVersion: String) {
        try {
            val updatesDir = getUpdatesDir(context)
            val files = updatesDir.listFiles() ?: return
            for (file in files) {
                if (file.name != "ramadan-quiz-$currentVersion.apk") {
                    file.delete()
                }
            }
        } catch (_: Exception) {
            // Ignore cleanup failures
        }
    }

    private suspend fun downloadWithRedirects(
        downloadUrl: String,
        destinationFile: File,
        expectedSize: Long,
        onProgress: (Long, Long, Int) -> Unit
    ) = withContext(Dispatchers.IO) {
        var currentUrl = downloadUrl
        var redirects = 0
        val maxRedirects = 6
        var connection: HttpURLConnection? = null

        try {
            while (true) {
                val urlObj = URL(currentUrl)
                if (!urlObj.protocol.equals("https", ignoreCase = true)) {
                    throw IOException("يلزم أن يكون رابط التحديث عبر اتصال مشفر HTTPS.")
                }
                val conn = (urlObj.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "RamadanQuiz-InAppUpdater")
                    setRequestProperty("Accept", "application/octet-stream, application/vnd.android.package-archive, */*")
                    setRequestProperty("Accept-Encoding", "identity")
                }
                connection = conn

                val code = conn.responseCode
                if (code == HttpURLConnection.HTTP_MOVED_TEMP ||
                    code == HttpURLConnection.HTTP_MOVED_PERM ||
                    code == HttpURLConnection.HTTP_SEE_OTHER ||
                    code == 307 || code == 308
                ) {
                    if (redirects >= maxRedirects) {
                        conn.disconnect()
                        throw IOException("تجاوز رابط التحديث الحد الأقصى لإعادة التوجيه.")
                    }
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (!location.isNullOrBlank()) {
                        val resolved = URL(urlObj, location)
                        if (!resolved.protocol.equals("https", ignoreCase = true)) {
                            throw IOException("تم رفض إعادة توجيه غير مشفرة لملف التحديث.")
                        }
                        currentUrl = resolved.toString()
                        redirects++
                        continue
                    }
                }

                if (code != HttpURLConnection.HTTP_OK) {
                    throw IOException("استجاب الخادم برمز خطأ ($code)")
                }

                break
            }

            val finalConn = connection
            val serverContentLength = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                finalConn.contentLengthLong
            } else {
                finalConn.contentLength.toLong()
            }
            val totalBytes = if (serverContentLength > 0L) serverContentLength else expectedSize

            val inputStream = finalConn.inputStream
            val outputStream = FileOutputStream(destinationFile)

            val buffer = ByteArray(16 * 1024)
            var bytesDownloaded = 0L
            var lastUpdateMs = System.currentTimeMillis()
            var bytesSinceLastUpdate = 0L

            inputStream.use { input ->
                outputStream.use { output ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        bytesDownloaded += read
                        bytesSinceLastUpdate += read

                        val now = System.currentTimeMillis()
                        if (now - lastUpdateMs >= 150L || bytesSinceLastUpdate >= 256 * 1024L) {
                            lastUpdateMs = now
                            bytesSinceLastUpdate = 0L
                            val percent = if (totalBytes > 0L) {
                                ((bytesDownloaded * 100) / totalBytes).toInt().coerceIn(0, 99)
                            } else {
                                0
                            }
                            onProgress(bytesDownloaded, totalBytes, percent)
                        }
                    }
                    output.flush()
                }
            }

            onProgress(bytesDownloaded, totalBytes, 100)
        } finally {
            connection?.disconnect()
        }
    }
}
