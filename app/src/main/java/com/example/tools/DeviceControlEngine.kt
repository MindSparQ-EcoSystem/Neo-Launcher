package com.example.tools

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URLEncoder

private const val DEV_CTRL_TAG = "NeoDeviceControl"

data class ContactMatch(
    val displayName: String,
    val phoneNumber: String
)

enum class SystemSettingSector(val label: String) {
    WIFI("Wi-Fi & Internet"),
    BLUETOOTH("Bluetooth"),
    DISPLAY_BRIGHTNESS("Display & Brightness"),
    SOUND_VOLUME("Sound & Volume"),
    BATTERY("Battery"),
    LOCATION("Location"),
    NOTIFICATIONS("Notifications"),
    AIRPLANE_MODE("Airplane & Network"),
    HOTSPOT("Hotspot & Tethering"),
    SECURITY("Security & Privacy"),
    STORAGE("Storage"),
    APPS("Installed Apps"),
    ACCESSIBILITY("Accessibility"),
    DATE_TIME("Date & Time"),
    DEVELOPER("System Settings"),
    ALL_SETTINGS("Android Settings")
}

class DeviceControlEngine(private val context: Context) {

    fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    suspend fun findContactByName(rawQuery: String): ContactMatch? = withContext(Dispatchers.IO) {
        if (!hasPermission(Manifest.permission.READ_CONTACTS)) return@withContext null

        val cleaned = rawQuery.trim()
            .replace(Regex("^(mr\\.?|mrs\\.?|ms\\.?|dr\\.?)\\s+", RegexOption.IGNORE_CASE), "")
            .trim()
        val searchTerms = listOf(rawQuery.trim(), cleaned).filter { it.isNotBlank() }.distinct()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )

        for (term in searchTerms) {
            val match = runCatching {
                context.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    projection,
                    "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
                    arrayOf("%$term%"),
                    "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val name = cursor.getString(0).orEmpty().ifBlank { term }
                        val num = cursor.getString(1).orEmpty().trim()
                        if (num.isNotBlank()) ContactMatch(name, num) else null
                    } else null
                }
            }.getOrNull()
            if (match != null) return@withContext match
        }
        null
    }

    @SuppressLint("MissingPermission")
    fun dialOrCallNumber(phoneNumber: String, preferDirectCall: Boolean): Result<String> = runCatching {
        val cleanNum = phoneNumber.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (cleanNum.isBlank()) throw IllegalArgumentException("Invalid phone number")

        val canDirectCall = preferDirectCall && hasPermission(Manifest.permission.CALL_PHONE)
        val action = if (canDirectCall) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action, Uri.parse("tel:$cleanNum")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        if (canDirectCall) "Calling $cleanNum" else "Opened Phone Dialer for $cleanNum"
    }.onFailure {
        Log.w(DEV_CTRL_TAG, "Dial/Call failed", it)
    }

    /**
     * Play-Policy compliant SMS composer (no restricted SEND_SMS permission required).
     */
    fun composeSms(phoneNumber: String, messageBody: String): Result<String> = runCatching {
        val cleanNum = phoneNumber.filter { it.isDigit() || it == '+' }
        val uri = if (cleanNum.isNotBlank()) Uri.parse("smsto:$cleanNum") else Uri.parse("smsto:")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            if (messageBody.isNotBlank()) putExtra("sms_body", messageBody)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        if (cleanNum.isNotBlank()) "Opened SMS composer for $cleanNum." else "Opened SMS composer."
    }

    /**
     * Play-Policy compliant WhatsApp deep-link composer.
     */
    fun composeWhatsApp(phoneNumber: String, messageBody: String): Result<String> = runCatching {
        val digits = phoneNumber.filter { it.isDigit() }
        val encodedText = URLEncoder.encode(messageBody, "UTF-8")
        val url = if (digits.isNotBlank()) {
            "https://wa.me/$digits?text=$encodedText"
        } else {
            "https://wa.me/?text=$encodedText"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        "Opened WhatsApp message composer."
    }

    fun composeEmail(recipient: String, subject: String, body: String): Result<String> = runCatching {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$recipient")).apply {
            if (subject.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, subject)
            if (body.isNotBlank()) putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        "Opened Email composer."
    }

    fun setSystemAlarm(hour: Int, minute: Int, label: String): Result<String> = runCatching {
        val safeH = hour.coerceIn(0, 23)
        val safeM = minute.coerceIn(0, 59)
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, safeH)
            putExtra(AlarmClock.EXTRA_MINUTES, safeM)
            if (label.isNotBlank()) putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        String.format("Prepared alarm for %02d:%02d%s.", safeH, safeM, if (label.isNotBlank()) " ($label)" else "")
    }

    fun openSystemSettings(sector: SystemSettingSector): Result<String> = runCatching {
        val intent = when (sector) {
            SystemSettingSector.WIFI -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                } else {
                    Intent(Settings.ACTION_WIFI_SETTINGS)
                }
            }
            SystemSettingSector.BLUETOOTH -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            SystemSettingSector.DISPLAY_BRIGHTNESS -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
            SystemSettingSector.SOUND_VOLUME -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_VOLUME)
                } else {
                    Intent(Settings.ACTION_SOUND_SETTINGS)
                }
            }
            SystemSettingSector.BATTERY -> Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
            SystemSettingSector.LOCATION -> Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            SystemSettingSector.NOTIFICATIONS -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).let {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
            }
            SystemSettingSector.AIRPLANE_MODE -> Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
            SystemSettingSector.HOTSPOT -> Intent(Settings.ACTION_WIRELESS_SETTINGS)
            SystemSettingSector.SECURITY -> Intent(Settings.ACTION_SECURITY_SETTINGS)
            SystemSettingSector.STORAGE -> Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
            SystemSettingSector.APPS -> Intent(Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS)
            SystemSettingSector.ACCESSIBILITY -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            SystemSettingSector.DATE_TIME -> Intent(Settings.ACTION_DATE_SETTINGS)
            SystemSettingSector.DEVELOPER,
            SystemSettingSector.ALL_SETTINGS -> Intent(Settings.ACTION_SETTINGS)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val launched = runCatching { context.startActivity(intent) }.isSuccess
        if (!launched) {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        "Opened ${sector.label} panel."
    }

    fun setRingerMode(mode: String): String {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return "Audio service unavailable."
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        return when (mode.uppercase()) {
            "SILENT" -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && nm != null && !nm.isNotificationPolicyAccessGranted) {
                    // Gently switch to Vibrate or open DND policy settings without crashing
                    runCatching { audio.ringerMode = AudioManager.RINGER_MODE_VIBRATE }
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                    "Set phone to Vibrate and opened Do Not Disturb access so you can allow Silent mode."
                } else {
                    runCatching { audio.ringerMode = AudioManager.RINGER_MODE_SILENT }
                    "Phone set to Silent mode."
                }
            }
            "VIBRATE" -> {
                runCatching { audio.ringerMode = AudioManager.RINGER_MODE_VIBRATE }
                "Phone set to Vibrate mode."
            }
            "NORMAL", "RING" -> {
                runCatching { audio.ringerMode = AudioManager.RINGER_MODE_NORMAL }
                "Phone ringer restored to Normal mode."
            }
            else -> "Ringer mode unchanged."
        }
    }

    fun adjustMediaVolume(action: String, targetPercent: Int? = null): String {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return "Audio unavailable"
        if (targetPercent != null) {
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val pct = targetPercent.coerceIn(0, 100)
            val idx = ((pct / 100f) * max).toInt().coerceIn(0, max)
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, idx, AudioManager.FLAG_SHOW_UI)
            return "Set media volume to $pct%."
        }
        return when (action.uppercase()) {
            "UP" -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                "Raised media volume."
            }
            "DOWN" -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                "Lowered media volume."
            }
            "MAX" -> {
                val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, max, AudioManager.FLAG_SHOW_UI)
                "Set media volume to maximum."
            }
            "MUTE" -> {
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, 0, AudioManager.FLAG_SHOW_UI)
                "Muted media volume."
            }
            else -> "Adjusted volume."
        }
    }

    fun searchWeb(query: String): Result<String> = runCatching {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        "Searching web for \"$query\"."
    }

    fun searchYouTube(query: String): Result<String> = runCatching {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        "Searching YouTube for \"$query\"."
    }

    fun navigateMaps(destination: String): Result<String> = runCatching {
        val encoded = URLEncoder.encode(destination.trim(), "UTF-8")
        val geoUri = Uri.parse("geo:0,0?q=$encoded")
        val intent = Intent(Intent.ACTION_VIEW, geoUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val ok = runCatching { context.startActivity(intent) }.isSuccess
        if (!ok) {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=$encoded"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        "Opened Maps for \"$destination\"."
    }

    suspend fun saveJpegToPhotos(jpegBytes: ByteArray): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val filename = "NEO_${System.currentTimeMillis()}.jpg"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/NEO Launcher")
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("MediaStore insert failed")
                context.contentResolver.openOutputStream(uri)?.use { it.write(jpegBytes) }
                "Saved to Pictures/NEO Launcher/$filename"
            } else {
                val dir = File(context.filesDir, "neo_photos").apply { if (!exists()) mkdirs() }
                val out = File(dir, filename)
                out.writeBytes(jpegBytes)
                "Saved to ${out.name}"
            }
        }
    }
}
