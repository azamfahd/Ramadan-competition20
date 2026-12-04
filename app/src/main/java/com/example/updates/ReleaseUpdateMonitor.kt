package com.example.updates

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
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
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

private const val UPDATE_CHANNEL_ID = "app_updates"
private const val PERIODIC_WORK_NAME = "ramadan_quiz_release_update_check"
private const val IMMEDIATE_WORK_NAME = "ramadan_quiz_release_update_check_now"
private const val GITHUB_RELEASES_API =
    "https://api.github.com/repos/azamfahd/Ramadan-competition20/releases/latest"

object ReleaseUpdateMonitor {
    fun schedule(context: Context) {
        val appContext = context.applicationContext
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
        val request = OneTimeWorkRequestBuilder<ReleaseUpdateWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }
}

class ReleaseUpdateWorker(
    context: Context,
    parameters: WorkerParameters
) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val latest = fetchLatestRelease() ?: return@withContext Result.success()
            val installedVersion = BuildConfig.VERSION_NAME
            if (!isRemoteVersionNewer(latest.version, installedVersion)) {
                return@withContext Result.success()
            }

            val notificationManager = NotificationManagerCompat.from(applicationContext)
            if (!notificationManager.areNotificationsEnabled()) {
                return@withContext Result.success()
            }

            val preferences = applicationContext.getSharedPreferences(
                "update_notifications",
                Context.MODE_PRIVATE
            )
            if (preferences.getString("last_notified_version", null) == latest.version) {
                return@withContext Result.success()
            }

            showUpdateNotification(latest)
            preferences.edit().putString("last_notified_version", latest.version).apply()
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun fetchLatestRelease(): LatestRelease? {
        val connection = (URL(GITHUB_RELEASES_API).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "RamadanQuiz-Android-Updater")
        }

        return try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val response = connection.inputStream.bufferedReader().use { it.readText() }
            val release = JSONObject(response)
            if (release.optBoolean("draft") || release.optBoolean("prerelease")) return null

            val tag = release.optString("tag_name").removePrefix("v").removePrefix("V")
            val assets = release.optJSONArray("assets") ?: return null
            val apkUrl = (0 until assets.length())
                .asSequence()
                .map { assets.getJSONObject(it) }
                .firstOrNull { it.optString("name") == "ramadan-quiz-latest.apk" }
                ?.optString("browser_download_url")
                ?.takeIf { it.startsWith("https://github.com/") }
                ?: return null

            LatestRelease(version = tag, apkUrl = apkUrl)
        } finally {
            connection.disconnect()
        }
    }

    private fun showUpdateNotification(release: LatestRelease) {
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    UPDATE_CHANNEL_ID,
                    applicationContext.getString(R.string.update_notification_channel),
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }

        val openApkDownload = PendingIntent.getActivity(
            applicationContext,
            release.version.hashCode(),
            Intent(Intent.ACTION_VIEW, Uri.parse(release.apkUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(applicationContext, UPDATE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_update)
            .setContentTitle(applicationContext.getString(R.string.update_notification_title))
            .setContentText(applicationContext.getString(R.string.update_notification_message, release.version))
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    applicationContext.getString(R.string.update_notification_message, release.version)
                )
            )
            .setContentIntent(openApkDownload)
            .addAction(
                0,
                applicationContext.getString(R.string.update_notification_action),
                openApkDownload
            )
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .build()

        NotificationManagerCompat.from(applicationContext).notify(
            release.version.hashCode(),
            notification
        )
    }
}

internal data class LatestRelease(val version: String, val apkUrl: String)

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
