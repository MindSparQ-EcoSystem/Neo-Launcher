package com.example.tools

import android.app.ActivityManager
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

data class MemoryStorageSnapshot(
    val totalRamBytes: Long = 0L,
    val usedRamBytes: Long = 0L,
    val availRamBytes: Long = 0L,
    val ramUsedFraction: Float = 0f,
    val isLowMemory: Boolean = false,
    val totalStorageBytes: Long = 0L,
    val usedStorageBytes: Long = 0L,
    val availStorageBytes: Long = 0L,
    val storageUsedFraction: Float = 0f,
    val appCacheBytes: Long = 0L,
    val appCacheFileCount: Int = 0,
    val hasUsageAccess: Boolean = false
)

enum class AppRiskLevel(val label: String) {
    SAFE("Safe"),
    REVIEW("Review"),
    HIGH_RISK("High Risk")
}

data class ScannedAppAudit(
    val packageName: String,
    val label: String,
    val riskLevel: AppRiskLevel,
    val installerSource: String,
    val isSystemApp: Boolean,
    val reasons: List<String>
)

data class SecurityScanReport(
    val totalScanned: Int = 0,
    val safeCount: Int = 0,
    val reviewCount: Int = 0,
    val highRiskCount: Int = 0,
    val securityScore: Int = 100,
    val findings: List<ScannedAppAudit> = emptyList(),
    val scannedAtMillis: Long = 0L
)

data class CacheCleanResult(
    val freedBytes: Long,
    val filesRemoved: Int,
    val ramBeforeBytes: Long,
    val ramAfterBytes: Long
)

private val HIGH_SENSITIVITY_PERMS = mapOf(
    "android.permission.SYSTEM_ALERT_WINDOW" to "Draw over other apps",
    "android.permission.REQUEST_INSTALL_PACKAGES" to "Install unknown APKs",
    "android.permission.BIND_ACCESSIBILITY_SERVICE" to "Accessibility control",
    "android.permission.READ_SMS" to "Read SMS messages",
    "android.permission.RECEIVE_SMS" to "Intercept incoming SMS",
    "android.permission.PROCESS_OUTGOING_CALLS" to "Monitor outgoing calls"
)

private val PRIVACY_PERMS = setOf(
    "android.permission.CAMERA",
    "android.permission.RECORD_AUDIO",
    "android.permission.ACCESS_FINE_LOCATION",
    "android.permission.READ_CONTACTS",
    "android.permission.CALL_PHONE"
)

private val TRUSTED_INSTALLERS = setOf(
    "com.android.vending",
    "com.google.android.feedback",
    "com.sec.android.app.samsungapps",
    "com.amazon.venezia"
)

class DeviceHealthEngine(private val context: Context) {

    fun inspectMemoryAndStorage(): MemoryStorageSnapshot {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)

        val totalRam = memInfo.totalMem.coerceAtLeast(1L)
        val availRam = memInfo.availMem.coerceIn(0L, totalRam)
        val usedRam = (totalRam - availRam).coerceAtLeast(0L)

        val stat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val totalStorage = stat?.totalBytes?.coerceAtLeast(1L) ?: 1L
        val availStorage = stat?.availableBytes?.coerceIn(0L, totalStorage) ?: 0L
        val usedStorage = (totalStorage - availStorage).coerceAtLeast(0L)

        val (cacheBytes, cacheCount) = measureCacheDirectories()

        return MemoryStorageSnapshot(
            totalRamBytes = totalRam,
            usedRamBytes = usedRam,
            availRamBytes = availRam,
            ramUsedFraction = (usedRam.toFloat() / totalRam.toFloat()).coerceIn(0f, 1f),
            isLowMemory = memInfo.lowMemory,
            totalStorageBytes = totalStorage,
            usedStorageBytes = usedStorage,
            availStorageBytes = availStorage,
            storageUsedFraction = (usedStorage.toFloat() / totalStorage.toFloat()).coerceIn(0f, 1f),
            appCacheBytes = cacheBytes,
            appCacheFileCount = cacheCount,
            hasUsageAccess = hasUsageStatsPermission()
        )
    }

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun openUsageAccessSettings(): Result<Unit> = runCatching {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openSystemStorageSettings(): Result<Unit> = runCatching {
        val intent = Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    suspend fun cleanCachesAndOptimizeMemory(): CacheCleanResult = withContext(Dispatchers.IO) {
        val before = inspectMemoryAndStorage()
        var freedBytes = 0L
        var removedCount = 0

        val dirs = listOfNotNull(
            context.cacheDir,
            context.externalCacheDir,
            context.codeCacheDir
        )
        dirs.forEach { dir ->
            val (bytes, count) = deleteChildrenSafely(dir)
            freedBytes += bytes
            removedCount += count
        }

        // Request JVM garbage collection for NEO's own process memory
        System.gc()
        delay(220L)

        val after = inspectMemoryAndStorage()
        CacheCleanResult(
            freedBytes = freedBytes,
            filesRemoved = removedCount,
            ramBeforeBytes = before.usedRamBytes,
            ramAfterBytes = after.usedRamBytes
        )
    }

    suspend fun runFullSecurityScan(
        onProgress: (scanned: Int, total: Int, currentAppLabel: String) -> Unit
    ): SecurityScanReport = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities = pm.queryIntentActivities(launchIntent, 0)
            .distinctBy { it.activityInfo.packageName }

        val total = activities.size.coerceAtLeast(1)
        val findings = mutableListOf<ScannedAppAudit>()
        var safeCount = 0
        var reviewCount = 0
        var highRiskCount = 0

        activities.forEachIndexed { idx, info ->
            val pkg = info.activityInfo.packageName
            val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
            onProgress(idx + 1, total, label)

            // Subtle pacing so user can follow live scanning progress cleanly
            if (activities.size <= 60) delay(28L) else delay(10L)

            val pkgInfo = runCatching {
                pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS)
            }.getOrNull()

            val appInfo = pkgInfo?.applicationInfo
            val isSystem = appInfo != null && ((appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0)
            val isDebuggable = appInfo != null && ((appInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0)
            val requestedPerms = pkgInfo?.requestedPermissions?.toSet().orEmpty()

            val installer = resolveInstallerPackage(pm, pkg)
            val installerLabel = when {
                isSystem -> "System Image"
                installer == "com.android.vending" -> "Google Play"
                installer.isNullOrBlank() -> "Sideloaded / Unknown"
                else -> installer
            }

            val reasons = mutableListOf<String>()
            var scorePenalty = 0

            if (!isSystem && isDebuggable && pkg != context.packageName) {
                reasons.add("Debuggable release build detected")
                scorePenalty += 25
            }

            if (!isSystem && installer !in TRUSTED_INSTALLERS && pkg != context.packageName) {
                reasons.add("Installed outside Play Store ($installerLabel)")
                scorePenalty += 12
            }

            val highRiskHits = HIGH_SENSITIVITY_PERMS.filterKeys { it in requestedPerms }
            if (!isSystem && highRiskHits.isNotEmpty()) {
                reasons.add("Elevated access: ${highRiskHits.values.joinToString(", ")}")
                scorePenalty += 18 * highRiskHits.size
            }

            val privacyHits = requestedPerms.count { it in PRIVACY_PERMS }
            if (!isSystem && privacyHits >= 4 && pkg != context.packageName) {
                reasons.add("Requests $privacyHits sensitive hardware/data permissions")
                scorePenalty += 10
            }

            val level = when {
                scorePenalty >= 30 -> {
                    highRiskCount++
                    AppRiskLevel.HIGH_RISK
                }
                scorePenalty >= 12 -> {
                    reviewCount++
                    AppRiskLevel.REVIEW
                }
                else -> {
                    safeCount++
                    AppRiskLevel.SAFE
                }
            }

            if (level != AppRiskLevel.SAFE) {
                findings.add(
                    ScannedAppAudit(
                        packageName = pkg,
                        label = label,
                        riskLevel = level,
                        installerSource = installerLabel,
                        isSystemApp = isSystem,
                        reasons = reasons
                    )
                )
            }
        }

        val sortedFindings = findings.sortedByDescending { it.riskLevel.ordinal }
        val securityScore = (100 - highRiskCount * 15 - reviewCount * 4).coerceIn(35, 100)

        SecurityScanReport(
            totalScanned = activities.size,
            safeCount = safeCount,
            reviewCount = reviewCount,
            highRiskCount = highRiskCount,
            securityScore = securityScore,
            findings = sortedFindings,
            scannedAtMillis = System.currentTimeMillis()
        )
    }

    fun openUninstallPrompt(packageName: String): Result<Unit> = runCatching {
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openAppDetails(packageName: String): Result<Unit> = runCatching {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun resolveInstallerPackage(pm: PackageManager, pkg: String): String? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(pkg).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(pkg)
            }
        }.getOrNull()
    }

    private fun measureCacheDirectories(): Pair<Long, Int> {
        var totalBytes = 0L
        var fileCount = 0
        val dirs = listOfNotNull(context.cacheDir, context.externalCacheDir, context.codeCacheDir)
        dirs.forEach { root ->
            root.walkTopDown().forEach { f ->
                if (f.isFile) {
                    totalBytes += f.length()
                    fileCount++
                }
            }
        }
        return totalBytes to fileCount
    }

    private fun deleteChildrenSafely(dir: File): Pair<Long, Int> {
        var bytes = 0L
        var count = 0
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) {
                val (subB, subC) = deleteChildrenSafely(child)
                bytes += subB
                count += subC
                runCatching { child.delete() }
            } else if (child.isFile) {
                val len = child.length()
                if (runCatching { child.delete() }.getOrDefault(false)) {
                    bytes += len
                    count++
                }
            }
        }
        return bytes to count
    }

    companion object {
        fun formatBytes(bytes: Long): String {
            if (bytes < 1024L) return "$bytes B"
            val kb = bytes / 1024.0
            if (kb < 1024.0) return String.format("%.1f KB", kb)
            val mb = kb / 1024.0
            if (mb < 1024.0) return String.format("%.1f MB", mb)
            val gb = mb / 1024.0
            return String.format("%.2f GB", gb)
        }
    }
}
