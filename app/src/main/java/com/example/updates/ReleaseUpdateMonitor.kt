package com.example.updates

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.BuildConfig
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val UPDATE_CHANNEL_ID = "app_updates"
private const val PERIODIC_WORK_NAME = "ramadan_quiz_release_update_check"
private const val IMMEDIATE_WORK_NAME = "ramadan_quiz_release_update_check_now"
private const val PREFS_NAME = "update_notifications"
private const val KEY_LAST_NOTIFIED_VERSION = "last_notified_version"
private const val KEY_LAST_NOTIFIED_FINGERPRINT = "last_notified_fingerprint"
private const val KEY_DISMISSED_FINGERPRINT = "dismissed_in_app_fingerprint"
private const val KEY_CACHED_VERSION = "cached_release_version"
private const val KEY_CACHED_TITLE = "cached_release_title"
private const val KEY_CACHED_NOTES = "cached_release_notes"
private const val KEY_CACHED_APK_URL = "cached_release_apk_url"
private const val KEY_CACHED_APK_SIZE = "cached_release_apk_size"
private const val KEY_CACHED_PAGE_URL = "cached_release_page_url"
private const val KEY_CACHED_UPDATED_AT = "cached_release_updated_at"
private const val KEY_CACHED_FINGERPRINT = "cached_release_fingerprint"
private const val FOREGROUND_CHECK_COOLDOWN_MS = 3 * 60 * 1000L

private const val GITHUB_RELEASES_API =
    "https://api.github.com/repos/azamfahd/Ramadan-competition20/releases/latest"
private const val GITHUB_RELEASES_PAGE =
    "https://github.com/azamfahd/Ramadan-competition20/releases/latest"

data class AvailableReleaseUpdate(
    val version: String,
    val title: String,
    val releaseNotes: String,
    val apkUrl: String,
    val apkSizeBytes: Long = 0L,
    val releasePageUrl: String,
    val updatedAt: String,
    val fingerprint: String
) {
    val downloadUrl: String
        get() = apkUrl.ifBlank { releasePageUrl.ifBlank { GITHUB_RELEASES_PAGE } }

    fun formattedSizeArabic(): String? = formatApkSizeArabic(apkSizeBytes)
}

internal fun formatApkSizeArabic(bytes: Long): String? {
    if (bytes <= 0L) return null
    return when {
        bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f ميجابايت", bytes / (1024.0 * 1024.0))
        bytes >= 1024L -> "${bytes / 1024L} كيلوبايت"
        else -> "$bytes بايت"
    }
}

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: AvailableReleaseUpdate) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data class Failed(val message: String) : UpdateCheckResult
}

object ReleaseUpdateMonitor {
    private val checkMutex = Mutex()
    private val _availableUpdateFlow = MutableStateFlow<AvailableReleaseUpdate?>(null)
    val availableUpdateFlow: StateFlow<AvailableReleaseUpdate?> = _availableUpdateFlow.asStateFlow()

    private val _dismissedFingerprintFlow = MutableStateFlow<String?>(null)
    val dismissedFingerprintFlow: StateFlow<String?> = _dismissedFingerprintFlow.asStateFlow()

    private val _isCheckingFlow = MutableStateFlow(false)
    val isCheckingFlow: StateFlow<Boolean> = _isCheckingFlow.asStateFlow()

    @Volatile
    private var lastForegroundCheckAtMs: Long = 0L

    fun schedule(context: Context) {
        val appContext = context.applicationContext
        restoreCachedRelease(appContext)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val periodicRequest = PeriodicWorkRequestBuilder<ReleaseUpdateWorker>(12, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            periodicRequest
        )
        enqueueImmediateCheck(appContext)
    }

    fun enqueueImmediateCheck(context: Context) {
        val appContext = context.applicationContext
        restoreCachedRelease(appContext)
        val request = OneTimeWorkRequestBuilder<ReleaseUpdateWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        WorkManager.getInstance(appContext).enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun restoreCachedRelease(context: Context) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _dismissedFingerprintFlow.value = prefs.getString(KEY_DISMISSED_FINGERPRINT, null)

        val cachedVersion = prefs.getString(KEY_CACHED_VERSION, null).orEmpty()
        val cachedApkUrl = prefs.getString(KEY_CACHED_APK_URL, null).orEmpty()
        val cachedApkSize = prefs.getLong(KEY_CACHED_APK_SIZE, 0L)
        val cachedPageUrl = prefs.getString(KEY_CACHED_PAGE_URL, null).orEmpty()
        val cachedFingerprint = prefs.getString(KEY_CACHED_FINGERPRINT, null).orEmpty()
        if (cachedVersion.isNotBlank() && isRemoteVersionNewer(cachedVersion, BuildConfig.VERSION_NAME)) {
            _availableUpdateFlow.value = AvailableReleaseUpdate(
                version = cachedVersion,
                title = prefs.getString(KEY_CACHED_TITLE, null).orEmpty()
                    .ifBlank { "الإصدار $cachedVersion" },
                releaseNotes = prefs.getString(KEY_CACHED_NOTES, null).orEmpty(),
                apkUrl = cachedApkUrl,
                apkSizeBytes = cachedApkSize,
                releasePageUrl = cachedPageUrl.ifBlank { GITHUB_RELEASES_PAGE },
                updatedAt = prefs.getString(KEY_CACHED_UPDATED_AT, null).orEmpty(),
                fingerprint = cachedFingerprint.ifBlank { cachedVersion }
            )
        } else {
            clearCachedRelease(appContext)
        }
    }

    suspend fun checkOnForegroundIfNeeded(context: Context) {
        val appContext = context.applicationContext
        restoreCachedRelease(appContext)
        val now = System.currentTimeMillis()
        if (now - lastForegroundCheckAtMs < FOREGROUND_CHECK_COOLDOWN_MS) {
            return
        }
        checkForUpdateNow(appContext, userInitiated = false)
    }

    suspend fun checkForUpdateNow(
        context: Context,
        userInitiated: Boolean = false
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        restoreCachedRelease(appContext)

        checkMutex.withLock {
            _isCheckingFlow.value = true
            try {
                lastForegroundCheckAtMs = System.currentTimeMillis()
                val latest = fetchLatestRelease()
                    ?: return@withLock UpdateCheckResult.UpToDate.also {
                        clearCachedRelease(appContext)
                    }

                if (!isRemoteVersionNewer(latest.version, BuildConfig.VERSION_NAME)) {
                    clearCachedRelease(appContext)
                    return@withLock UpdateCheckResult.UpToDate
                }

                persistCachedRelease(appContext, latest)
                _availableUpdateFlow.value = latest
                if (userInitiated) {
                    // Re-open the modal update dialog when the user manually requests a check.
                    val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    prefs.edit().remove(KEY_DISMISSED_FINGERPRINT).apply()
                    _dismissedFingerprintFlow.value = null
                }

                maybeShowSystemNotification(appContext, latest)
                UpdateCheckResult.UpdateAvailable(latest)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                UpdateCheckResult.Failed("تعذر الاتصال بخادم التحديثات. تحقق من اتصال الإنترنت وحاول لاحقاً.")
            } finally {
                _isCheckingFlow.value = false
            }
        }
    }

    fun dismissInAppPrompt(context: Context, fingerprint: String) {
        val appContext = context.applicationContext
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DISMISSED_FINGERPRINT, fingerprint)
            .apply()
        _dismissedFingerprintFlow.value = fingerprint
    }

    fun openUpdateDownload(context: Context, release: AvailableReleaseUpdate): Boolean {
        val candidateUrls = listOf(
            release.downloadUrl,
            release.releasePageUrl,
            GITHUB_RELEASES_PAGE
        ).distinct().filter { it.startsWith("https://") }

        for (url in candidateUrls) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(intent)
                return true
            } catch (_: ActivityNotFoundException) {
                // Try next fallback URL
            } catch (_: Exception) {
                // Try next fallback URL
            }
        }
        return false
    }

    internal fun maybeShowSystemNotification(
        appContext: Context,
        release: AvailableReleaseUpdate
    ) {
        val notificationManager = NotificationManagerCompat.from(appContext)
        if (!notificationManager.areNotificationsEnabled()) {
            return
        }

        val preferences = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastFingerprint = preferences.getString(KEY_LAST_NOTIFIED_FINGERPRINT, null)
        val lastVersion = preferences.getString(KEY_LAST_NOTIFIED_VERSION, null)
        if (lastFingerprint == release.fingerprint ||
            (lastFingerprint == null && lastVersion == release.version)
        ) {
            return
        }

        showUpdateNotification(appContext, release)
        preferences.edit()
            .putString(KEY_LAST_NOTIFIED_VERSION, release.version)
            .putString(KEY_LAST_NOTIFIED_FINGERPRINT, release.fingerprint)
            .apply()
    }

    private fun persistCachedRelease(context: Context, release: AvailableReleaseUpdate) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CACHED_VERSION, release.version)
            .putString(KEY_CACHED_TITLE, release.title)
            .putString(KEY_CACHED_NOTES, release.releaseNotes)
            .putString(KEY_CACHED_APK_URL, release.apkUrl)
            .putLong(KEY_CACHED_APK_SIZE, release.apkSizeBytes)
            .putString(KEY_CACHED_PAGE_URL, release.releasePageUrl)
            .putString(KEY_CACHED_UPDATED_AT, release.updatedAt)
            .putString(KEY_CACHED_FINGERPRINT, release.fingerprint)
            .apply()
    }

    private fun clearCachedRelease(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_CACHED_VERSION)
            .remove(KEY_CACHED_TITLE)
            .remove(KEY_CACHED_NOTES)
            .remove(KEY_CACHED_APK_URL)
            .remove(KEY_CACHED_APK_SIZE)
            .remove(KEY_CACHED_PAGE_URL)
            .remove(KEY_CACHED_UPDATED_AT)
            .remove(KEY_CACHED_FINGERPRINT)
            .apply()
        _availableUpdateFlow.value = null
    }

    private fun fetchLatestRelease(): AvailableReleaseUpdate? {
        val connection = (URL(GITHUB_RELEASES_API).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            useCaches = false
            setRequestProperty("Cache-Control", "no-cache")
            setRequestProperty("Pragma", "no-cache")
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "RamadanQuiz-Android-Updater")
        }

        return try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val response = connection.inputStream.bufferedReader().use { it.readText() }
            parseLatestReleaseJson(response)
        } finally {
            connection.disconnect()
        }
    }

    private fun showUpdateNotification(
        appContext: Context,
        release: AvailableReleaseUpdate
    ) {
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    UPDATE_CHANNEL_ID,
                    appContext.getString(R.string.update_notification_channel),
                    NotificationManager.IMPORTANCE_HIGH
                )
            )
        }

        val openAppIntent = PendingIntent.getActivity(
            appContext,
            release.fingerprint.hashCode(),
            Intent(appContext, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openApkDownload = PendingIntent.getActivity(
            appContext,
            release.downloadUrl.hashCode(),
            Intent(Intent.ACTION_VIEW, Uri.parse(release.downloadUrl))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val shortNotes = formatReleaseNotesForUi(release.releaseNotes)
            .lineSequence()
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
        val bigMessage = buildString {
            append(appContext.getString(R.string.update_notification_message, release.version))
            if (shortNotes.isNotBlank()) {
                append("\n")
                append(shortNotes)
            }
        }

        val notification = NotificationCompat.Builder(appContext, UPDATE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_update)
            .setContentTitle(appContext.getString(R.string.update_notification_title))
            .setContentText(appContext.getString(R.string.update_notification_message, release.version))
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigMessage))
            .setContentIntent(openAppIntent)
            .addAction(
                0,
                appContext.getString(R.string.update_notification_action),
                openApkDownload
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .build()

        NotificationManagerCompat.from(appContext).notify(
            release.version.hashCode(),
            notification
        )
    }
}

class ReleaseUpdateWorker(
    context: Context,
    parameters: WorkerParameters
) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        when (ReleaseUpdateMonitor.checkForUpdateNow(applicationContext, userInitiated = false)) {
            is UpdateCheckResult.UpdateAvailable,
            UpdateCheckResult.UpToDate -> Result.success()
            is UpdateCheckResult.Failed -> Result.retry()
        }
    }
}

internal fun parseLatestReleaseJson(json: String): AvailableReleaseUpdate? {
    val release = JSONObject(json)
    if (release.optBoolean("draft") || release.optBoolean("prerelease")) return null

    val version = release.optString("tag_name")
        .trim()
        .removePrefix("v")
        .removePrefix("V")
    if (version.isBlank()) return null

    val title = release.optString("name").trim().ifBlank { "الإصدار $version" }
    val rawNotes = release.optString("body").trim()
    val releasePageUrl = release.optString("html_url")
        .trim()
        .takeIf { it.startsWith("https://github.com/") }
        ?: GITHUB_RELEASES_PAGE
    val updatedAt = release.optString("updated_at").trim()
        .ifBlank { release.optString("published_at").trim() }

    val assets = release.optJSONArray("assets")
    var latestApkUrl = ""
    var latestApkSize = 0L
    var fallbackApkUrl = ""
    var fallbackApkSize = 0L
    if (assets != null) {
        for (index in 0 until assets.length()) {
            val asset = assets.optJSONObject(index) ?: continue
            val name = asset.optString("name")
            val url = asset.optString("browser_download_url")
            val size = asset.optLong("size", 0L).coerceAtLeast(0L)
            if (!url.startsWith("https://github.com/")) continue
            if (name == "ramadan-quiz-latest.apk") {
                latestApkUrl = url
                latestApkSize = size
                break
            }
            if (fallbackApkUrl.isBlank() && name.endsWith(".apk", ignoreCase = true)) {
                fallbackApkUrl = url
                fallbackApkSize = size
            }
        }
    }

    val resolvedApkUrl = latestApkUrl.ifBlank { fallbackApkUrl }
    val resolvedApkSize = if (latestApkUrl.isNotBlank()) latestApkSize else fallbackApkSize
    if (resolvedApkUrl.isBlank() && releasePageUrl.isBlank()) return null

    val fingerprint = buildString {
        append(version)
        append('|')
        append(updatedAt)
        append('|')
        append(rawNotes.hashCode())
        append('|')
        append(resolvedApkUrl.hashCode())
    }

    return AvailableReleaseUpdate(
        version = version,
        title = title,
        releaseNotes = rawNotes,
        apkUrl = resolvedApkUrl,
        apkSizeBytes = resolvedApkSize,
        releasePageUrl = releasePageUrl,
        updatedAt = updatedAt,
        fingerprint = fingerprint
    )
}

internal fun formatReleaseNotesForUi(rawNotes: String): String {
    if (rawNotes.isBlank()) return ""
    return rawNotes
        .lineSequence()
        .map { it.trim() }
        .filter { line ->
            line.isNotBlank() &&
                !line.startsWith("<!--") &&
                !line.contains("Full Changelog", ignoreCase = true)
        }
        .map { line ->
            when {
                line.startsWith("### ") -> "• ${line.removePrefix("### ").trim()}"
                line.startsWith("## ") -> line.removePrefix("## ").trim()
                line.startsWith("# ") -> line.removePrefix("# ").trim()
                line.startsWith("- ") -> "• ${line.removePrefix("- ").trim().replace("**", "")}"
                line.startsWith("* ") -> "• ${line.removePrefix("* ").trim().replace("**", "")}"
                else -> line.replace("**", "")
            }
        }
        .joinToString("\n")
        .trim()
}

internal fun isRemoteVersionNewer(remote: String, installed: String): Boolean {
    val remoteParts = Regex("\\d+").findAll(remote).map { it.value.toLongOrNull() ?: 0L }.toList()
    val installedParts = Regex("\\d+").findAll(installed).map { it.value.toLongOrNull() ?: 0L }.toList()
    if (remoteParts.isEmpty() || installedParts.isEmpty()) return false

    val partCount = maxOf(remoteParts.size, installedParts.size)
    for (index in 0 until partCount) {
        val remotePart = remoteParts.getOrElse(index) { 0L }
        val installedPart = installedParts.getOrElse(index) { 0L }
        if (remotePart != installedPart) return remotePart > installedPart
    }
    return false
}
