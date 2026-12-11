package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AiMemory
import com.example.data.model.AiMessage
import com.example.tools.SystemSettingSector
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val AI_TAG = "NeoIntelligence"
private const val FAST_PRIMARY_TIMEOUT_MS = 14_000L
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private val COMPLEX_QUERY_HINTS = listOf(
    "analyze", "architecture", "algorithm", "compare", "debug", "explain in detail",
    "step by step", "essay", "strategy", "code", "kotlin", "python", "sql", "proof"
)

enum class NeoAiMode(val label: String, val badge: String) {
    FAST("Smart Fast", "Instant Flash-Lite"),
    BALANCED("Balanced", "Gemini 4 Hydrogen"),
    DEEP_THINKING("Deep Thinking", "High Reasoning"),
    LIVE_SEARCH("Web & Places", "Search Grounded")
}

sealed interface LocalToolCommand {
    data class SwitchTheme(val modeName: String) : LocalToolCommand
    data class OpenAppQuery(val appName: String) : LocalToolCommand
    data class LogWater(val amountMl: Long) : LocalToolCommand
    data class ToggleTorch(val enable: Boolean) : LocalToolCommand
    data class StartTimer(val minutes: Int) : LocalToolCommand
    data class SaveMemory(val key: String, val value: String) : LocalToolCommand
    data class OpenInternalTool(val toolKey: String) : LocalToolCommand
    data class OpenCameraAndClick(val autoShutter: Boolean) : LocalToolCommand
    data class CallContact(val query: String) : LocalToolCommand
    data class AdjustVolume(val action: String, val targetPercent: Int? = null) : LocalToolCommand
    data class RunSmartScene(val sceneKey: String) : LocalToolCommand
    data class OpenSystemSetting(val sector: SystemSettingSector) : LocalToolCommand
    data class SetRingerMode(val mode: String) : LocalToolCommand
    data class SetAlarm(val hour: Int, val minute: Int, val label: String = "") : LocalToolCommand
    data class SendSms(val recipientQuery: String, val message: String) : LocalToolCommand
    data class SendWhatsApp(val recipientQuery: String, val message: String) : LocalToolCommand
    data class ComposeEmail(val recipient: String, val subject: String, val body: String) : LocalToolCommand
    data class SearchWeb(val query: String) : LocalToolCommand
    data class SearchYouTube(val query: String) : LocalToolCommand
    data class NavigateMaps(val destination: String) : LocalToolCommand
    data class MediaControl(val action: String) : LocalToolCommand
    data object CleanCacheAndBoost : LocalToolCommand
    data object RunSecurityScan : LocalToolCommand
    data object CheckDeviceStatus : LocalToolCommand
    data class TakeQuickNote(val title: String, val body: String) : LocalToolCommand
    data class SwitchHomeLayout(val clean3D: Boolean) : LocalToolCommand
    data class NavigateDestination(val destination: String) : LocalToolCommand
    data class EnableZenFocusMode(val minutes: Int = 25) : LocalToolCommand
}

data class VoiceIntentResolution(
    val command: LocalToolCommand?,
    val spokenReply: String
)

private val VOICE_COMMAND_ROUTER_SCHEMA = Schema.obj(
    properties = mapOf(
        "action" to Schema.enumeration(
            values = listOf(
                "CONVERSATION",
                "OPEN_APP",
                "OPEN_SETTING",
                "OPEN_CAMERA",
                "CALL_CONTACT",
                "SEND_SMS",
                "SEND_WHATSAPP",
                "COMPOSE_EMAIL",
                "SET_ALARM",
                "START_TIMER",
                "SET_RINGER",
                "ADJUST_VOLUME",
                "TOGGLE_TORCH",
                "MEDIA_CONTROL",
                "SEARCH_WEB",
                "SEARCH_YOUTUBE",
                "NAVIGATE_MAPS",
                "CLEAN_CACHE",
                "SECURITY_SCAN",
                "DEVICE_STATUS",
                "TAKE_NOTE",
                "LOG_WATER",
                "SWITCH_THEME",
                "SWITCH_HOME_LAYOUT",
                "RUN_SCENE",
                "OPEN_TOOL",
                "NAVIGATE_TAB",
                "ZEN_FOCUS_MODE",
                "SAVE_MEMORY"
            ),
            description = "Device control action to execute, or CONVERSATION if the user is just chatting or asking a question."
        ),
        "target" to Schema.string(
            description = "Primary target: app name, contact name, setting sector (WIFI/BLUETOOTH/DISPLAY_BRIGHTNESS/SOUND_VOLUME/BATTERY/LOCATION/NOTIFICATIONS/AIRPLANE_MODE/HOTSPOT/SECURITY/STORAGE/APPS/ACCESSIBILITY/DATE_TIME/ALL_SETTINGS), theme (OBSIDIAN_DARK/SOFT_LIGHT/AUTO_SCHEDULE), ringer (SILENT/VIBRATE/NORMAL), volume (UP/DOWN/MUTE/MAX), media (PLAY_PAUSE/NEXT/PREVIOUS), scene (MORNING/FOCUS/CINEMA/AWAY), tool (HYDRATION/COUNTDOWNS/HABITS_FOCUS/NOTES/VOICE_RECORDER/CALCULATOR/COMPASS/CLEANER_GUARD/SMART_HOME), tab (HOME/APPS/AI/PRODUCTIVITY/SETTINGS), destination, or search query.",
            nullable = true
        ),
        "message" to Schema.string(
            description = "Optional message body, note text, alarm label, email body, or memory value.",
            nullable = true
        ),
        "number1" to Schema.integer(
            description = "Optional integer: hour (0-23) for alarm, minutes for timer/focus, ml for water, volume percent (0-100), or 1/0 boolean flag (autoShutter, torch on/off, clean3D).",
            nullable = true
        ),
        "number2" to Schema.integer(
            description = "Optional second integer: minute (0-59) for alarm.",
            nullable = true
        ),
        "spokenReply" to Schema.string(
            description = "Warm, genuinely human, empathetic, conversational 1-2 sentence spoken reply in the EXACT SAME language the user spoke (natural Nepali Devanagari for Nepali, natural Hindi Devanagari for Hindi, English for English, or any other language they used)."
        )
    ),
    optionalProperties = listOf("target", "message", "number1", "number2")
)

class NeoIntelligenceEngine {

    private val fastSystemPrompt: Content = content {
        text(
            "You are NEO, a warm, human-like, friendly Android Launcher AI voice companion. " +
                "Speak naturally with genuine human warmth, empathy, and concise clarity (1-3 crisp sentences unless detail is requested). " +
                "Fluently support Nepali (नेपाली), Hindi (हिन्दी), English, and any language the user speaks — always reply naturally in the exact same language they used. " +
                "Never sound robotic, and never claim an Android action succeeded unless confirmed by a tool message."
        )
    }

    private val richSystemPrompt: Content = content {
        text(
            "You are NEO, a warm, intelligent, human-like Android Launcher & Personal Productivity AI companion. " +
                "Help manage apps, Android settings, alarms, calls, messages, hydration, countdowns, habits, weather, smart home scenes, cleaner, and everyday conversations with genuine warmth and friendliness. " +
                "Fluently support Nepali (नेपाली), Hindi (हिन्दी), English, and any world language — always reply naturally in the exact language the user speaks. " +
                "Never claim an Android action succeeded unless confirmed by a tool message."
        )
    }

    private val voiceRouterSystemPrompt: Content = content {
        text(
            "You are NEO, a warm, expressive, genuinely human-like Live Voice OS companion & full Android Phone Controller. " +
                "Understand ANY language the user speaks — especially Nepali (नेपाली), Hindi (हिन्दी), English, or mixed Nenglish/Hinglish. " +
                "Decide if the user wants to control the phone/settings/apps OR have a warm human conversation. " +
                "Always return valid JSON matching the schema. Make `spokenReply` sound like a caring, lively human friend speaking aloud " +
                "(1-2 natural sentences, e.g., warm Nepali 'हजुर, पक्कै! मैले वाइफाइ सेटिङ खोलिदिएँ है।' or friendly Hindi 'बिल्कुल! मैंने वाई-फाई सेटिंग खोल दी है।'), " +
                "strictly matching the user's spoken language or selected language preference."
        )
    }

    private fun buildModel(
        modelName: String,
        level: ThinkingLevel,
        enableSearch: Boolean = false,
        compactPrompt: Boolean = false
    ): GenerativeModel {
        val toolsList = if (enableSearch) listOf(Tool.googleSearch()) else null
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            tools = toolsList,
            systemInstruction = if (compactPrompt) fastSystemPrompt else richSystemPrompt
        )
    }

    // Lazy initialization per Firebase AI Logic contract
    private val fastLiteModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, compactPrompt = true)
    }
    private val balancedPrimary by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, compactPrompt = false)
    }
    private val deepThinkingPrimary by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.HIGH, compactPrompt = false)
    }
    private val deepThinkingFallback by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.HIGH, compactPrompt = false)
    }
    private val searchGroundedPrimary by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, enableSearch = true, compactPrompt = false)
    }
    private val voiceRouterPrimary by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = VOICE_COMMAND_ROUTER_SCHEMA
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = voiceRouterSystemPrompt
        )
    }
    private val voiceRouterFallback by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = VOICE_COMMAND_ROUTER_SCHEMA
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = voiceRouterSystemPrompt
        )
    }

    fun isSimpleQuery(prompt: String, hasImage: Boolean): Boolean {
        if (hasImage) return false
        val trimmed = prompt.trim()
        if (trimmed.length > 220) return false
        val lower = trimmed.lowercase()
        return COMPLEX_QUERY_HINTS.none { lower.contains(it) }
    }

    /**
     * Tier 1: Ultra-fast 0ms on-device matcher for crisp English & Nepali phone control commands.
     */
    fun detectLocalToolCommand(prompt: String): LocalToolCommand? {
        val trimmed = prompt.trim()
        val lower = trimmed.lowercase()
        return when {
            // Camera + auto-click photo (English, Nepali & Hindi)
            (lower.contains("camera") && (lower.contains("click") || lower.contains("photo") || lower.contains("snap") || lower.contains("capture") || lower.contains("picture"))) ||
                lower.contains("take a photo") || lower.contains("take photo") || lower.contains("click photo") ||
                lower.contains("selfie") || lower.contains("फोटो खिच") || lower.contains("फोटो खींच") ||
                lower.contains("क्यामेरा खोलेर") || lower.contains("कैमरा खोलकर") ->
                LocalToolCommand.OpenCameraAndClick(autoShutter = true)
            lower == "open camera" || lower == "launch camera" || lower.contains("क्यामेरा खोल") || lower.contains("कैमरा खोल") ->
                LocalToolCommand.OpenCameraAndClick(autoShutter = false)

            // Call contact or phone number (English, Nepali & Hindi)
            lower.startsWith("call ") && lower.length > 5 ->
                LocalToolCommand.CallContact(trimmed.substring(5).trim())
            lower.startsWith("dial ") && lower.length > 5 ->
                LocalToolCommand.CallContact(trimmed.substring(5).trim())
            lower.startsWith("phone ") && lower.length > 6 ->
                LocalToolCommand.CallContact(trimmed.substring(6).trim())
            lower.contains("कल गर") || lower.contains("कल ") || lower.contains("कॉल कर") || lower.contains("कॉल ") -> {
                val marker = when {
                    trimmed.contains("कल ") -> "कल "
                    trimmed.contains("कॉल ") -> "कॉल "
                    else -> "कल"
                }
                val target = trimmed.substringAfter(marker)
                    .replace("गर", "")
                    .replace("करो", "")
                    .replace("कर", "")
                    .trim()
                if (target.isNotBlank()) LocalToolCommand.CallContact(target) else null
            }

            // SMS & WhatsApp quick match
            lower.startsWith("whatsapp ") || lower.startsWith("send whatsapp ") -> {
                val rest = trimmed.replaceFirst(Regex("^(send\\s+)?whatsapp\\s+(to\\s+)?", RegexOption.IGNORE_CASE), "")
                val parts = rest.split(Regex("\\s+(saying|message|text|:)\\s+", RegexOption.IGNORE_CASE), limit = 2)
                LocalToolCommand.SendWhatsApp(parts.first().trim(), parts.getOrNull(1)?.trim().orEmpty())
            }
            lower.startsWith("send sms ") || lower.startsWith("text ") || lower.startsWith("sms ") -> {
                val rest = trimmed.replaceFirst(Regex("^(send\\s+)?(sms|text)\\s+(to\\s+)?", RegexOption.IGNORE_CASE), "")
                val parts = rest.split(Regex("\\s+(saying|message|:)\\s+", RegexOption.IGNORE_CASE), limit = 2)
                LocalToolCommand.SendSms(parts.first().trim(), parts.getOrNull(1)?.trim().orEmpty())
            }

            // System Alarm quick match
            (lower.contains("alarm") || lower.contains("अलार्म")) && Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?").containsMatchIn(lower) -> {
                val m = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?").find(lower)
                var h = m?.groupValues?.get(1)?.toIntOrNull() ?: 7
                val min = m?.groupValues?.get(2)?.toIntOrNull() ?: 0
                val ampm = m?.groupValues?.get(3).orEmpty()
                if (ampm == "pm" && h in 1..11) h += 12
                if (ampm == "am" && h == 12) h = 0
                LocalToolCommand.SetAlarm(h.coerceIn(0, 23), min.coerceIn(0, 59), "NEO Voice Alarm")
            }

            // System Settings Sectors (Wi-Fi, Bluetooth, Brightness, Battery, Location, Hotspot, Airplane, Notifications, Storage, Security)
            lower.contains("wi-fi") || lower.contains("wifi") || lower.contains("internet panel") || lower.contains("वाइफाइ") || lower.contains("वाईफाई") || lower.contains("वाई-फाई") ->
                LocalToolCommand.OpenSystemSetting(SystemSettingSector.WIFI)
            lower.contains("bluetooth") || lower.contains("ब्लुटुथ") || lower.contains("ब्लूटूथ") ->
                LocalToolCommand.OpenSystemSetting(SystemSettingSector.BLUETOOTH)
            lower.contains("brightness") || lower.contains("display setting") || lower.contains("ब्राइटनेस") ->
                LocalToolCommand.OpenSystemSetting(SystemSettingSector.DISPLAY_BRIGHTNESS)
            lower.contains("hotspot") || lower.contains("tethering") || lower.contains("हटस्पट") || lower.contains("हॉटस्पॉट") ->
                LocalToolCommand.OpenSystemSetting(SystemSettingSector.HOTSPOT)
            lower.contains("airplane mode") || lower.contains("flight mode") ->
                LocalToolCommand.OpenSystemSetting(SystemSettingSector.AIRPLANE_MODE)
            lower.contains("location setting") || lower.contains("gps setting") ->
                LocalToolCommand.OpenSystemSetting(SystemSettingSector.LOCATION)
            lower.contains("battery setting") || lower.contains("battery saver") ->
                LocalToolCommand.OpenSystemSetting(SystemSettingSector.BATTERY)
            lower.contains("sound setting") || lower.contains("volume panel") ->
                LocalToolCommand.OpenSystemSetting(SystemSettingSector.SOUND_VOLUME)
            lower.contains("notification setting") ->
                LocalToolCommand.OpenSystemSetting(SystemSettingSector.NOTIFICATIONS)
            lower.contains("storage setting") ->
                LocalToolCommand.OpenSystemSetting(SystemSettingSector.STORAGE)
            lower.contains("security setting") ->
                LocalToolCommand.OpenSystemSetting(SystemSettingSector.SECURITY)
            lower.contains("accessibility setting") ->
                LocalToolCommand.OpenSystemSetting(SystemSettingSector.ACCESSIBILITY)
            lower == "open settings" || lower == "android settings" || lower == "system settings" || lower.contains("सेटिङ खोल") || lower.contains("सेटिंग खोल") ->
                LocalToolCommand.OpenSystemSetting(SystemSettingSector.ALL_SETTINGS)

            // Ringer modes
            lower.contains("silent mode") || lower.contains("put phone on silent") || lower.contains("साइलेन्ट") || lower.contains("साइलेंट") ->
                LocalToolCommand.SetRingerMode("SILENT")
            lower.contains("vibrate mode") || lower.contains("put phone on vibrate") || lower.contains("भाइब्रेट") || lower.contains("वाइब्रेट") ->
                LocalToolCommand.SetRingerMode("VIBRATE")
            lower.contains("normal mode") || lower.contains("ringer on") || lower.contains("unmute ringer") ->
                LocalToolCommand.SetRingerMode("NORMAL")

            // Volume controls (including exact %)
            lower.contains("volume") && Regex("(\\d{1,3})\\s*%").containsMatchIn(lower) -> {
                val pct = Regex("(\\d{1,3})\\s*%").find(lower)?.groupValues?.get(1)?.toIntOrNull() ?: 50
                LocalToolCommand.AdjustVolume("SET", pct.coerceIn(0, 100))
            }
            lower.contains("volume up") || lower.contains("increase volume") || lower.contains("आवाज बढा") || lower.contains("आवाज बढ़ा") ->
                LocalToolCommand.AdjustVolume("UP")
            lower.contains("volume down") || lower.contains("decrease volume") || lower.contains("आवाज घटा") || lower.contains("आवाज कम") ->
                LocalToolCommand.AdjustVolume("DOWN")
            lower.contains("max volume") || lower.contains("full volume") ->
                LocalToolCommand.AdjustVolume("MAX")
            lower.contains("mute volume") || lower == "mute" ->
                LocalToolCommand.AdjustVolume("MUTE")

            // Cleaner, Antivirus & Device Telemetry
            lower.contains("clean cache") || lower.contains("boost ram") || lower.contains("clear junk") || lower.contains("क्यास सफा") ->
                LocalToolCommand.CleanCacheAndBoost
            lower.contains("security scan") || lower.contains("virus scan") || lower.contains("antivirus") || lower.contains("स्क्यान गर") ->
                LocalToolCommand.RunSecurityScan
            lower.contains("battery status") || lower.contains("ram status") || lower.contains("device status") || lower.contains("check battery") ->
                LocalToolCommand.CheckDeviceStatus

            // Media Playback
            lower == "play music" || lower == "pause music" || lower == "play audio" || lower == "stop music" || lower.contains("म्युजिक बजा") ->
                LocalToolCommand.MediaControl("PLAY_PAUSE")
            lower == "next song" || lower == "next track" || lower == "skip track" ->
                LocalToolCommand.MediaControl("NEXT")
            lower == "previous song" || lower == "previous track" ->
                LocalToolCommand.MediaControl("PREVIOUS")

            // Web / YouTube / Maps
            lower.startsWith("search youtube for ") || lower.startsWith("youtube ") -> {
                val q = trimmed.replaceFirst(Regex("^(search\\s+)?youtube\\s+(for\\s+)?", RegexOption.IGNORE_CASE), "").trim()
                if (q.isNotBlank()) LocalToolCommand.SearchYouTube(q) else null
            }
            lower.startsWith("navigate to ") || lower.startsWith("directions to ") || lower.startsWith("maps ") -> {
                val q = trimmed.replaceFirst(Regex("^(navigate\\s+to|directions\\s+to|maps)\\s+", RegexOption.IGNORE_CASE), "").trim()
                if (q.isNotBlank()) LocalToolCommand.NavigateMaps(q) else null
            }
            lower.startsWith("search google for ") || lower.startsWith("google ") || lower.startsWith("search web for ") -> {
                val q = trimmed.replaceFirst(Regex("^(search\\s+google\\s+for|search\\s+web\\s+for|google)\\s+", RegexOption.IGNORE_CASE), "").trim()
                if (q.isNotBlank()) LocalToolCommand.SearchWeb(q) else null
            }

            // Zen Focus Mode & Home Layout Mode
            lower.contains("zen mode") || lower.contains("zen focus") || lower.contains("focus mode") ->
                LocalToolCommand.EnableZenFocusMode(25)
            lower.contains("clean 3d") || lower.contains("minimal home") || lower.contains("3d wallpaper mode") ->
                LocalToolCommand.SwitchHomeLayout(clean3D = true)
            lower.contains("full dashboard") || lower.contains("dashboard home") ->
                LocalToolCommand.SwitchHomeLayout(clean3D = false)

            // Smart Home Scenes
            lower.contains("morning scene") || lower.contains("morning wakeup") ->
                LocalToolCommand.RunSmartScene("MORNING")
            lower.contains("deep focus scene") || lower.contains("focus scene") ->
                LocalToolCommand.RunSmartScene("FOCUS")
            lower.contains("cinema scene") || lower.contains("cinema night") ->
                LocalToolCommand.RunSmartScene("CINEMA")
            lower.contains("away scene") || lower.contains("away guard") ->
                LocalToolCommand.RunSmartScene("AWAY")

            // Theme engine
            lower.contains("dark mode") || lower.contains("night mode") || lower.contains("obsidian") ->
                LocalToolCommand.SwitchTheme("OBSIDIAN_DARK")
            lower.contains("light mode") || lower.contains("day mode") || lower.contains("soft light") ->
                LocalToolCommand.SwitchTheme("SOFT_LIGHT")
            lower.contains("auto theme") || lower.contains("schedule theme") ->
                LocalToolCommand.SwitchTheme("AUTO_SCHEDULE")

            // Internal NEO Tools
            lower.contains("open compass") || lower == "compass" ->
                LocalToolCommand.OpenInternalTool("COMPASS")
            lower.contains("open calculator") || lower == "calculator" ->
                LocalToolCommand.OpenInternalTool("CALCULATOR")
            lower.contains("voice recorder") || lower.contains("record audio") || lower.contains("record voice") ->
                LocalToolCommand.OpenInternalTool("VOICE_RECORDER")
            lower.startsWith("take a note ") || lower.startsWith("note that ") -> {
                val body = trimmed.replaceFirst(Regex("^(take a note|note that)\\s+", RegexOption.IGNORE_CASE), "").trim()
                if (body.isNotBlank()) LocalToolCommand.TakeQuickNote("Voice Note", body) else LocalToolCommand.OpenInternalTool("NOTES")
            }
            lower.contains("open notes") || lower == "take a note" ->
                LocalToolCommand.OpenInternalTool("NOTES")
            lower.contains("open cleaner") || lower.contains("cleaner guard") ->
                LocalToolCommand.OpenInternalTool("CLEANER_GUARD")
            lower.contains("smart home") || lower.contains("open devices") ->
                LocalToolCommand.OpenInternalTool("SMART_HOME")

            // App launcher
            lower.startsWith("open ") && lower.length > 5 ->
                LocalToolCommand.OpenAppQuery(trimmed.substring(5).trim())
            lower.startsWith("launch ") && lower.length > 7 ->
                LocalToolCommand.OpenAppQuery(trimmed.substring(7).trim())

            // Flashlight (English, Nepali & Hindi)
            (lower.contains("flashlight") || lower.contains("torch") || lower.contains("टर्च") || lower.contains("टॉर्च")) &&
                (lower.contains("on") || lower.contains("enable") || lower.contains("बाल") || lower.contains("जला") || lower.contains("ऑन")) ->
                LocalToolCommand.ToggleTorch(true)
            (lower.contains("flashlight") || lower.contains("torch") || lower.contains("टर्च") || lower.contains("टॉर्च")) &&
                (lower.contains("off") || lower.contains("disable") || lower.contains("निभा") || lower.contains("बंद") || lower.contains("ऑफ")) ->
                LocalToolCommand.ToggleTorch(false)

            // Hydration & Timer & Memory
            lower.contains("drink water") || lower.contains("log water") || lower.contains("add water") || lower.contains("drank water") -> {
                val mlMatch = Regex("(\\d{2,4})\\s*ml").find(lower)
                val ml = mlMatch?.groupValues?.get(1)?.toLongOrNull() ?: 250L
                LocalToolCommand.LogWater(ml.coerceIn(50L, 2000L))
            }
            lower.contains("timer") && Regex("(\\d+)\\s*(min|minute)").containsMatchIn(lower) -> {
                val mins = Regex("(\\d+)\\s*(min|minute)").find(lower)?.groupValues?.get(1)?.toIntOrNull() ?: 5
                LocalToolCommand.StartTimer(mins.coerceIn(1, 180))
            }
            lower.startsWith("remember that ") || lower.startsWith("remember ") -> {
                val cleaned = trimmed
                    .replaceFirst(Regex("^remember\\s+(that\\s+)?", RegexOption.IGNORE_CASE), "")
                    .trim()
                if (cleaned.isNotBlank()) LocalToolCommand.SaveMemory("user_preference", cleaned) else null
            }
            else -> null
        }
    }

    /**
     * Tier 2: Universal Gemini AI Natural-Language Voice Command Router.
     * Understands freeform Nepali, Hindi, English, or any language voice requests and maps them into real
     * Android device/setting/app commands OR warm, human-sounding spoken conversational replies.
     */
    suspend fun interpretVoiceCommandWithGemini(
        utterance: String,
        installedAppNames: List<String>,
        contextSummary: String,
        preferredLanguageHint: String = "Auto (Match User Language)"
    ): VoiceIntentResolution {
        val sampleApps = installedAppNames.take(45).joinToString(", ")
        val routerPrompt = buildString {
            appendLine("Live Context: $contextSummary")
            appendLine("Preferred Language: $preferredLanguageHint")
            if (sampleApps.isNotBlank()) appendLine("Installed Apps: $sampleApps")
            appendLine("User said: \"$utterance\"")
            append(
                "Classify into a device action or CONVERSATION and write a warm, genuinely human, natural 1-2 sentence spokenReply " +
                    "strictly matching the language the user spoke (or Preferred Language if specified)."
            )
        }

        val jsonStr = runWithFallback(voiceRouterPrimary, voiceRouterFallback, FAST_PRIMARY_TIMEOUT_MS) { model ->
            val buf = StringBuilder()
            model.generateContentStream(routerPrompt).collect { chunk ->
                if (!chunk.text.isNullOrEmpty()) buf.append(chunk.text)
            }
            buf.toString().trim()
        }

        if (jsonStr.isBlank()) {
            val fallback = when {
                preferredLanguageHint.contains("Nepali", ignoreCase = true) ->
                    "माफ गर्नुहोस्, मैले राम्ररी बुझ्न सकिनँ। फेरि भन्नुहोस् न!"
                preferredLanguageHint.contains("Hindi", ignoreCase = true) ->
                    "माफ़ कीजिए, मैं ठीक से समझ नहीं पाया। एक बार फिर बोलिए!"
                else -> "I didn't quite catch that — could you say it once more?"
            }
            return VoiceIntentResolution(null, fallback)
        }

        return parseVoiceCommandJson(jsonStr, utterance)
    }

    companion object {
        fun parseVoiceCommandJson(jsonStr: String, fallbackUtterance: String): VoiceIntentResolution {
            val obj = JSONObject(jsonStr)
            val action = obj.optString("action", "CONVERSATION").uppercase()
            val target = obj.optString("target", "").trim()
            val msg = obj.optString("message", "").trim()
            val num1 = if (obj.has("number1") && !obj.isNull("number1")) obj.optInt("number1") else null
            val num2 = if (obj.has("number2") && !obj.isNull("number2")) obj.optInt("number2") else null
            val reply = obj.optString("spokenReply", "").trim()

            val cmd: LocalToolCommand? = when (action) {
                "OPEN_APP" -> target.takeIf { it.isNotBlank() }?.let { LocalToolCommand.OpenAppQuery(it) }
                "OPEN_SETTING" -> {
                    val sector = SystemSettingSector.entries.firstOrNull { it.name.equals(target, ignoreCase = true) }
                        ?: SystemSettingSector.ALL_SETTINGS
                    LocalToolCommand.OpenSystemSetting(sector)
                }
                "OPEN_CAMERA" -> LocalToolCommand.OpenCameraAndClick(autoShutter = (num1 ?: 1) != 0)
                "CALL_CONTACT" -> target.takeIf { it.isNotBlank() }?.let { LocalToolCommand.CallContact(it) }
                "SEND_SMS" -> LocalToolCommand.SendSms(target, msg)
                "SEND_WHATSAPP" -> LocalToolCommand.SendWhatsApp(target, msg)
                "COMPOSE_EMAIL" -> LocalToolCommand.ComposeEmail(target, "Message from NEO", msg)
                "SET_ALARM" -> LocalToolCommand.SetAlarm(
                    hour = (num1 ?: 7).coerceIn(0, 23),
                    minute = (num2 ?: 0).coerceIn(0, 59),
                    label = msg.ifBlank { target }
                )
                "START_TIMER" -> LocalToolCommand.StartTimer((num1 ?: 10).coerceIn(1, 180))
                "SET_RINGER" -> LocalToolCommand.SetRingerMode(target.ifBlank { "VIBRATE" })
                "ADJUST_VOLUME" -> {
                    if (num1 != null && num1 in 0..100 && target.uppercase() !in listOf("UP", "DOWN", "MUTE", "MAX")) {
                        LocalToolCommand.AdjustVolume("SET", num1)
                    } else {
                        LocalToolCommand.AdjustVolume(target.ifBlank { "UP" }, num1)
                    }
                }
                "TOGGLE_TORCH" -> LocalToolCommand.ToggleTorch((num1 ?: 1) != 0)
                "MEDIA_CONTROL" -> LocalToolCommand.MediaControl(target.ifBlank { "PLAY_PAUSE" })
                "SEARCH_WEB" -> target.ifBlank { fallbackUtterance }.let { LocalToolCommand.SearchWeb(it) }
                "SEARCH_YOUTUBE" -> target.ifBlank { fallbackUtterance }.let { LocalToolCommand.SearchYouTube(it) }
                "NAVIGATE_MAPS" -> target.ifBlank { fallbackUtterance }.let { LocalToolCommand.NavigateMaps(it) }
                "CLEAN_CACHE" -> LocalToolCommand.CleanCacheAndBoost
                "SECURITY_SCAN" -> LocalToolCommand.RunSecurityScan
                "DEVICE_STATUS" -> LocalToolCommand.CheckDeviceStatus
                "TAKE_NOTE" -> LocalToolCommand.TakeQuickNote(target.ifBlank { "Voice Note" }, msg.ifBlank { fallbackUtterance })
                "LOG_WATER" -> LocalToolCommand.LogWater((num1 ?: 250).toLong().coerceIn(50L, 2000L))
                "SWITCH_THEME" -> LocalToolCommand.SwitchTheme(target.ifBlank { "OBSIDIAN_DARK" })
                "SWITCH_HOME_LAYOUT" -> LocalToolCommand.SwitchHomeLayout((num1 ?: 1) != 0)
                "RUN_SCENE" -> LocalToolCommand.RunSmartScene(target.ifBlank { "FOCUS" })
                "OPEN_TOOL" -> LocalToolCommand.OpenInternalTool(target.ifBlank { "CLEANER_GUARD" })
                "NAVIGATE_TAB" -> LocalToolCommand.NavigateDestination(target.ifBlank { "HOME" })
                "ZEN_FOCUS_MODE" -> LocalToolCommand.EnableZenFocusMode((num1 ?: 25).coerceIn(5, 120))
                "SAVE_MEMORY" -> LocalToolCommand.SaveMemory(target.ifBlank { "preference" }, msg.ifBlank { fallbackUtterance })
                else -> null
            }

            return VoiceIntentResolution(
                command = cmd,
                spokenReply = reply.ifBlank { if (cmd != null) "Done!" else "How else can I help you today?" }
            )
        }
    }

    suspend fun streamChatReply(
        userPrompt: String,
        history: List<AiMessage>,
        memories: List<AiMemory>,
        contextSummary: String,
        mode: NeoAiMode,
        attachedImage: Bitmap? = null,
        onPartialText: (String) -> Unit
    ): Pair<String, String> {
        val simple = isSimpleQuery(userPrompt, attachedImage != null)
        val useFastPath = when (mode) {
            NeoAiMode.FAST -> attachedImage == null
            NeoAiMode.BALANCED -> simple
            else -> false
        }

        val enrichedPrompt = buildString {
            if (memories.isNotEmpty()) {
                val limit = if (useFastPath) 4 else 10
                append("Memories: ")
                append(memories.take(limit).joinToString("; ") { "${it.key}=${it.value}" })
                append("\n")
            }
            if (contextSummary.isNotBlank()) {
                append("Context: ")
                append(contextSummary)
                append("\n")
            }
            append(userPrompt)
        }

        val historyLimit = if (useFastPath) 6 else 10
        val chatHistory: List<Content> = history
            .filter { it.role == "USER" || it.role == "MODEL" }
            .takeLast(historyLimit)
            .map { msg ->
                val roleName = if (msg.role == "USER") "user" else "model"
                content(roleName) { text(msg.content) }
            }

        val (primary, fallback, modelLabel, primaryTimeout) = when {
            mode == NeoAiMode.DEEP_THINKING ->
                Quad(deepThinkingPrimary, deepThinkingFallback, "gemini-4-hydrogen (High Thinking)", PRIMARY_TIMEOUT_MS)
            mode == NeoAiMode.LIVE_SEARCH ->
                Quad(searchGroundedPrimary, fastLiteModel, "gemini-4-hydrogen (Google Search)", PRIMARY_TIMEOUT_MS)
            useFastPath ->
                Quad(fastLiteModel, balancedPrimary, "gemini-3.5-flash-lite (Fast)", FAST_PRIMARY_TIMEOUT_MS)
            else ->
                Quad(balancedPrimary, fastLiteModel, "gemini-4-hydrogen", PRIMARY_TIMEOUT_MS)
        }

        val text = runWithFallback(primary, fallback, primaryTimeout) { model ->
            val accumulated = StringBuilder()
            if (attachedImage != null) {
                val multimodalInput = content {
                    image(attachedImage)
                    text(enrichedPrompt)
                }
                model.generateContentStream(multimodalInput).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onPartialText(accumulated.toString())
                    }
                }
            } else if (chatHistory.isEmpty()) {
                model.generateContentStream(enrichedPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onPartialText(accumulated.toString())
                    }
                }
            } else {
                val chat = model.startChat(history = chatHistory)
                chat.sendMessageStream(enrichedPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onPartialText(accumulated.toString())
                    }
                }
            }
            accumulated.toString()
        }

        return text to modelLabel
    }

    suspend fun generateQuickBriefing(contextSummary: String): String {
        val prompt = "In 2 crisp sentences, give a friendly daily summary from: $contextSummary. Mention one actionable next step."
        return runWithFallback(fastLiteModel, balancedPrimary, FAST_PRIMARY_TIMEOUT_MS) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                if (!chunk.text.isNullOrEmpty()) buf.append(chunk.text)
            }
            buf.toString().trim()
        }
    }

    /**
     * Converts Romanized Nepali (e.g., "ma kathmandu ma chhu") or English text into clean, natural
     * Nepali Devanagari Unicode (नेपाली युनिकोड). Returns ONLY the converted Nepali text.
     */
    suspend fun convertToNepaliUnicode(input: String): String {
        val clean = input.trim()
        if (clean.isBlank()) return ""
        val prompt =
            "Convert the following text (Romanized Nepali, mixed Nenglish, or English) into natural, accurate Nepali Devanagari Unicode (नेपाली युनिकोड). " +
                "Preserve punctuation, names, and intent faithfully. Output ONLY the converted Nepali Devanagari text with zero quotes, labels, or explanations:\n$clean"
        return runWithFallback(fastLiteModel, balancedPrimary, FAST_PRIMARY_TIMEOUT_MS) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                if (!chunk.text.isNullOrEmpty()) buf.append(chunk.text)
            }
            buf.toString().trim().trim('"')
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryTimeoutMs: Long = PRIMARY_TIMEOUT_MS,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(primaryTimeoutMs) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model timed out after ${primaryTimeoutMs}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(AI_TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
