package com.example.security

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import java.security.MessageDigest

data class DeviceSignatureInfo(
    val deviceSignatureKey: String,
    val appSignatureSha256: String,
    val deviceModel: String
)

object DeviceSignatureHelper {

    @SuppressLint("HardwareIds")
    fun readDeviceSignatureInfo(context: Context): DeviceSignatureInfo {
        val appContext = context.applicationContext
        val packageName = appContext.packageName.ifBlank { "com.aistudio.ramadanquiz.rmdnqz" }
        val androidId = runCatching {
            Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty()

        val signingHex = readAppSigningSha256(appContext)
        val key = buildDeviceSignatureKey(
            packageName = packageName,
            signingCertSha256 = signingHex,
            androidId = androidId,
            hardwareFallback = "${Build.BOARD}|${Build.BRAND}|${Build.DEVICE}|${Build.MODEL}"
        )
        return DeviceSignatureInfo(
            deviceSignatureKey = key,
            appSignatureSha256 = signingHex,
            deviceModel = buildDeviceModelLabel()
        )
    }

    fun buildDeviceSignatureKey(
        packageName: String,
        signingCertSha256: String,
        androidId: String,
        hardwareFallback: String = ""
    ): String {
        val normalizedId = androidId.trim().ifBlank { hardwareFallback.trim().ifBlank { "UNKNOWN_DEVICE" } }
        val normalizedCert = signingCertSha256.trim().uppercase().ifBlank { "NO_CERT" }
        val rawInput = "RQ20|${packageName.trim()}|$normalizedCert|$normalizedId"
        val digestHex = sha256Hex(rawInput.toByteArray(Charsets.UTF_8))
        val compact = digestHex.take(24).uppercase()
        val groups = compact.chunked(4).joinToString("-")
        return "RQ-$groups"
    }

    fun buildDeviceModelLabel(): String {
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        val combined = when {
            manufacturer.isBlank() -> model
            model.startsWith(manufacturer, ignoreCase = true) -> model
            else -> "$manufacturer $model"
        }.trim()
        return combined.ifBlank { "Android Device" }.take(60)
    }

    @Suppress("DEPRECATION")
    fun readAppSigningSha256(context: Context): String {
        return runCatching {
            val pm = context.packageManager
            val pkgName = context.packageName
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                PackageManager.GET_SIGNATURES
            }
            val pkgInfo = pm.getPackageInfo(pkgName, flags)
            extractPackageSigningSha256(pkgInfo)
        }.getOrDefault("")
    }

    @Suppress("DEPRECATION")
    fun readApkArchiveSigningSha256(context: Context, apkPath: String): String {
        return runCatching {
            val pm = context.packageManager
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                PackageManager.GET_SIGNATURES
            }
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(apkPath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                pm.getPackageArchiveInfo(apkPath, flags)
            } ?: return@runCatching ""
            extractPackageSigningSha256(pkgInfo)
        }.getOrDefault("")
    }

    @Suppress("DEPRECATION")
    private fun extractPackageSigningSha256(pkgInfo: android.content.pm.PackageInfo): String {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = pkgInfo.signingInfo
            if (signingInfo == null) {
                emptyArray()
            } else if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
        } else {
            pkgInfo.signatures ?: emptyArray()
        }
        val firstCert = signatures.firstOrNull()?.toByteArray() ?: return ""
        return sha256Hex(firstCert).uppercase()
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val sb = StringBuilder(digest.size * 2)
        for (byte in digest) {
            sb.append("%02x".format(byte))
        }
        return sb.toString()
    }
}
