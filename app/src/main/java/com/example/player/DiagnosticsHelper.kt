package com.example.player

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaLibraryInfo
import com.example.BuildConfig
import com.example.VeloPlayApp
import java.security.MessageDigest

data class DiagnosticsSnapshot(
    val appVersionName: String,
    val appVersionCode: Int,
    val androidVersion: String,
    val apiLevel: Int,
    val deviceModel: String,
    val grantedMediaPermissions: String,
    val notificationPermissionState: String,
    val promotedNotificationsAllowed: String,
    val media3Version: String,
    val videoCount: Int,
    val audioCount: Int,
    val signingCertSha256: String,
    val safeModeEnabled: Boolean,
) {
    val totalLibraryItems: Int get() = videoCount + audioCount

    fun buildReportText(lastCrashText: String?): String = buildString {
        appendLine("=== VeloPlay Diagnostics ===")
        appendLine("App Version: $appVersionName (Code $appVersionCode)")
        appendLine("Android Version: $androidVersion (API $apiLevel)")
        appendLine("Device Model: $deviceModel")
        appendLine("Safe Mode: ${if (safeModeEnabled) "ON" else "OFF"}")
        appendLine("Media Permissions: $grantedMediaPermissions")
        appendLine("Notification Permission: $notificationPermissionState")
        appendLine("Promoted Notifications: $promotedNotificationsAllowed")
        appendLine("Media3 / ExoPlayer Version: $media3Version")
        appendLine("Library Items: $totalLibraryItems ($videoCount videos, $audioCount audio)")
        appendLine("Signing Cert SHA-256: $signingCertSha256")
        appendLine()
        appendLine("=== Last Crash Report ===")
        if (lastCrashText.isNullOrBlank()) {
            appendLine("None")
        } else {
            appendLine(lastCrashText.trim())
        }
    }
}

object DiagnosticsHelper {

    fun collectSnapshot(
        context: Context,
        videoCount: Int,
        audioCount: Int,
        safeModeEnabled: Boolean,
        canPostPromotedNotifications: Boolean,
    ): DiagnosticsSnapshot {
        val mediaPerms = buildGrantedMediaPermissionsSummary(context)
        val notifPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = runCatching {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)
            if (granted) "Granted" else "Denied"
        } else {
            "Not required (API < 33)"
        }
        val promotedStatus = when {
            Build.VERSION.SDK_INT < 36 -> "Unsupported (requires Android 16+ / API 36)"
            canPostPromotedNotifications -> "Allowed"
            else -> "Disabled by user/system"
        }
        val versionName = runCatching { BuildConfig.VERSION_NAME }.getOrDefault("unknown")
        val versionCode = runCatching { BuildConfig.VERSION_CODE }.getOrDefault(0)
        val media3Ver = runCatching { MediaLibraryInfo.VERSION }.getOrDefault("unknown")
        val certSha = readSigningCertSha256(context)

        return DiagnosticsSnapshot(
            appVersionName = versionName,
            appVersionCode = versionCode,
            androidVersion = Build.VERSION.RELEASE ?: "unknown",
            apiLevel = Build.VERSION.SDK_INT,
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            grantedMediaPermissions = mediaPerms,
            notificationPermissionState = notifPerm,
            promotedNotificationsAllowed = promotedStatus,
            media3Version = media3Ver,
            videoCount = videoCount,
            audioCount = audioCount,
            signingCertSha256 = certSha,
            safeModeEnabled = safeModeEnabled,
        )
    }

    fun readLastCrashText(context: Context): String? = VeloPlayApp.readLastCrash(context)

    private fun buildGrantedMediaPermissionsSummary(context: Context): String {
        val granted = mutableListOf<String>()
        fun check(perm: String, label: String) {
            val ok = runCatching {
                ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)
            if (ok) granted.add(label)
        }
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                check(Manifest.permission.READ_MEDIA_VIDEO, "READ_MEDIA_VIDEO")
                check(Manifest.permission.READ_MEDIA_AUDIO, "READ_MEDIA_AUDIO")
                check(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED, "READ_MEDIA_VISUAL_USER_SELECTED")
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                check(Manifest.permission.READ_MEDIA_VIDEO, "READ_MEDIA_VIDEO")
                check(Manifest.permission.READ_MEDIA_AUDIO, "READ_MEDIA_AUDIO")
            }
            else -> {
                @Suppress("DEPRECATION")
                check(Manifest.permission.READ_EXTERNAL_STORAGE, "READ_EXTERNAL_STORAGE")
            }
        }
        return if (granted.isEmpty()) "None granted" else granted.joinToString(", ")
    }

    fun readSigningCertSha256(context: Context): String {
        return runCatching {
            val pm = context.packageManager
            val pkgName = context.packageName
            val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val pkgInfo = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = pkgInfo.signingInfo
                val sigs = if (signingInfo != null) {
                    if (signingInfo.hasMultipleSigners()) {
                        signingInfo.apkContentsSigners
                    } else {
                        signingInfo.signingCertificateHistory
                    }
                } else null
                sigs?.firstOrNull()?.toByteArray()
            } else {
                @Suppress("DEPRECATION")
                val pkgInfo = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
                @Suppress("DEPRECATION")
                pkgInfo.signatures?.firstOrNull()?.toByteArray()
            }
            if (certBytes == null || certBytes.isEmpty()) {
                "Unavailable"
            } else {
                val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
                digest.joinToString(":") { b -> "%02X".format(b) }
            }
        }.getOrElse { err ->
            "Error: ${err.javaClass.simpleName}: ${err.localizedMessage ?: "unknown"}"
        }
    }
}
