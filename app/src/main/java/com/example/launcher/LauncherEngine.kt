package com.example.launcher

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import com.example.data.model.BatteryTelemetry
import com.example.data.model.CalendarAgendaItem
import com.example.data.model.InstalledApp
import com.example.data.model.PermissionState
import com.example.data.model.PermissionStatusItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

private const val LAUNCHER_TAG = "NeoLauncherEngine"

class LauncherEngine(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager
    private val launcherApps: LauncherApps? =
        context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps

    fun isDefaultHomeLauncher(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            roleManager?.isRoleHeld(RoleManager.ROLE_HOME) == true
        } else {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            resolved?.activityInfo?.packageName == context.packageName
        }
    }

    fun createDefaultHomeRoleIntent(): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                return roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)
            }
        }
        return Intent(Settings.ACTION_HOME_SETTINGS)
    }

    suspend fun discoverInstalledApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val results = mutableListOf<InstalledApp>()
        val seenPackages = mutableSetOf<String>()

        try {
            val userHandle: UserHandle = Process.myUserHandle()
            val activities = launcherApps?.getActivityList(null, userHandle).orEmpty()
            for (info in activities) {
                val pkg = info.applicationInfo.packageName
                if (pkg == context.packageName || !seenPackages.add(pkg)) continue
                val label = info.label?.toString()?.trim().orEmpty().ifBlank { pkg }
                val icon = runCatching { drawableToImageBitmap(info.getBadgedIcon(0)) }.getOrNull()
                val isSystem = (info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val category = resolveAppCategory(info.applicationInfo)
                results.add(
                    InstalledApp(
                        packageName = pkg,
                        activityName = info.componentName.className,
                        label = label,
                        category = category,
                        icon = icon,
                        isSystemApp = isSystem
                    )
                )
            }
        } catch (e: Exception) {
            Log.w(LAUNCHER_TAG, "LauncherApps discovery fallback", e)
        }

        if (results.isEmpty()) {
            val mainIntent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = packageManager.queryIntentActivities(mainIntent, 0)
            for (ri in resolved) {
                val pkg = ri.activityInfo.packageName
                if (pkg == context.packageName || !seenPackages.add(pkg)) continue
                val label = ri.loadLabel(packageManager)?.toString()?.trim().orEmpty().ifBlank { pkg }
                val icon = runCatching { drawableToImageBitmap(ri.loadIcon(packageManager)) }.getOrNull()
                val isSystem = (ri.activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val category = resolveAppCategory(ri.activityInfo.applicationInfo)
                results.add(
                    InstalledApp(
                        packageName = pkg,
                        activityName = ri.activityInfo.name,
                        label = label,
                        category = category,
                        icon = icon,
                        isSystemApp = isSystem
                    )
                )
            }
        }

        results.sortedBy { it.label.lowercase() }
    }

    fun searchAppsRanked(apps: List<InstalledApp>, query: String): List<InstalledApp> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return apps
        return apps.mapNotNull { app ->
            val name = app.label.lowercase()
            val score = when {
                name == q -> 100
                name.startsWith(q) -> 80
                name.split(" ", "-", "_").any { it.startsWith(q) } -> 60
                name.contains(q) -> 40
                app.category.lowercase().contains(q) -> 25
                isSubsequence(q, name) -> 15
                else -> 0
            }
            if (score > 0) score to app else null
        }.sortedWith(compareByDescending<Pair<Int, InstalledApp>> { it.first }.thenBy { it.second.label.lowercase() })
            .map { it.second }
    }

    private fun isSubsequence(needle: String, haystack: String): Boolean {
        var idx = 0
        for (c in haystack) {
            if (idx < needle.length && c == needle[idx]) idx++
        }
        return idx == needle.length
    }

    fun launchApp(packageName: String): Result<Unit> = runCatching {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
            ?: throw IllegalStateException("App cannot be launched.")
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun openAppDetails(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openDefaultBrowser(): Result<Unit> = runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openCameraApp(): Result<Unit> = runCatching {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openMusicApp(): Result<Unit> = runCatching {
        val intent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openSystemSettings() {
        val intent = Intent(Settings.ACTION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openWifiSettings() {
        val intent = Intent(Settings.ACTION_WIFI_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openCreateCalendarEvent(title: String = ""): Result<Unit> = runCatching {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            if (title.isNotBlank()) putExtra(CalendarContract.Events.TITLE, title)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun toggleTorch(enable: Boolean): Result<Boolean> = runCatching {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
            val chars = cameraManager.getCameraCharacteristics(id)
            chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: throw IllegalStateException("No flashlight available on this device.")
        cameraManager.setTorchMode(cameraId, enable)
        enable
    }

    fun dispatchMediaKey(keyCode: Int): Boolean {
        return try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            true
        } catch (e: Exception) {
            Log.w(LAUNCHER_TAG, "Media key dispatch failed", e)
            false
        }
    }

    fun isMusicActive(): Boolean {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        return audioManager?.isMusicActive == true
    }

    fun getMediaVolumeFraction(): Float {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 0.5f
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        return cur.toFloat() / max.toFloat()
    }

    fun setMediaVolumeFraction(fraction: Float) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = (fraction.coerceIn(0f, 1f) * max).toInt()
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
    }

    fun readBatteryTelemetry(): BatteryTelemetry {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 100
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) ?: 300
        return BatteryTelemetry(
            percent = pct,
            isCharging = charging,
            temperatureC = tempTenths / 10f
        )
    }

    suspend fun readUpcomingCalendarEvents(): List<CalendarAgendaItem> = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            return@withContext emptyList()
        }
        val items = mutableListOf<CalendarAgendaItem>()
        val now = System.currentTimeMillis()
        val end = Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, 7)
        }.timeInMillis

        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        android.content.ContentUris.appendId(builder, now)
        android.content.ContentUris.appendId(builder, end)

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.EVENT_LOCATION
        )

        runCatching {
            context.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                var count = 0
                while (cursor.moveToNext() && count < 6) {
                    items.add(
                        CalendarAgendaItem(
                            id = cursor.getLong(0),
                            title = cursor.getString(1)?.takeIf { it.isNotBlank() } ?: "Untitled Event",
                            startMillis = cursor.getLong(2),
                            endMillis = cursor.getLong(3),
                            location = cursor.getString(4).orEmpty()
                        )
                    )
                    count++
                }
            }
        }
        items
    }

    fun inspectPermissions(): List<PermissionStatusItem> {
        fun runtimeState(permission: String): PermissionState =
            if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
                PermissionState.GRANTED
            } else PermissionState.NOT_GRANTED

        val notifState = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runtimeState(Manifest.permission.POST_NOTIFICATIONS)
        } else PermissionState.GRANTED

        return listOf(
            PermissionStatusItem(
                id = "launcher_role",
                title = "Default Home Launcher",
                purpose = "Lets NEO act as your Android home screen when you tap Home.",
                state = if (isDefaultHomeLauncher()) PermissionState.GRANTED else PermissionState.NOT_GRANTED,
                isCore = true
            ),
            PermissionStatusItem(
                id = "microphone",
                title = "Microphone (Gemini Live & Voice)",
                purpose = "Powers Gemini Live voice conversations, commands, and Voice Recorder.",
                state = runtimeState(Manifest.permission.RECORD_AUDIO),
                isCore = true
            ),
            PermissionStatusItem(
                id = "camera",
                title = "Camera (Voice Click & Vision)",
                purpose = "Enables 'Open camera and click' voice photo capture.",
                state = runtimeState(Manifest.permission.CAMERA),
                isCore = false
            ),
            PermissionStatusItem(
                id = "contacts",
                title = "Contacts (Voice Call Lookup)",
                purpose = "Finds contacts like 'Mr. Sharma' when you ask NEO to place a call.",
                state = runtimeState(Manifest.permission.READ_CONTACTS),
                isCore = false
            ),
            PermissionStatusItem(
                id = "phone",
                title = "Phone Call (Direct Dial/Call)",
                purpose = "Starts calls directly after you confirm; otherwise opens the dialer safely.",
                state = runtimeState(Manifest.permission.CALL_PHONE),
                isCore = false
            ),
            PermissionStatusItem(
                id = "location",
                title = "Approximate Location",
                purpose = "Updates local weather conditions and sunrise/sunset schedule.",
                state = runtimeState(Manifest.permission.ACCESS_COARSE_LOCATION),
                isCore = false
            ),
            PermissionStatusItem(
                id = "calendar",
                title = "Calendar Events",
                purpose = "Displays your upcoming schedule on the NEO Dashboard.",
                state = runtimeState(Manifest.permission.READ_CALENDAR),
                isCore = false
            ),
            PermissionStatusItem(
                id = "notifications",
                title = "Notifications",
                purpose = "Sends hydration, timer, and countdown reminders.",
                state = notifState,
                isCore = false
            )
        )
    }

    private fun resolveAppCategory(appInfo: ApplicationInfo): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return when (appInfo.category) {
                ApplicationInfo.CATEGORY_GAME -> "Games"
                ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_IMAGE -> "Media"
                ApplicationInfo.CATEGORY_SOCIAL -> "Social"
                ApplicationInfo.CATEGORY_NEWS -> "News"
                ApplicationInfo.CATEGORY_MAPS -> "Maps"
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Productivity"
                else -> "Utilities"
            }
        }
        return "Apps"
    }

    private fun drawableToImageBitmap(drawable: Drawable): ImageBitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap.asImageBitmap()
        }
        val size = 96
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap.asImageBitmap()
    }
}
