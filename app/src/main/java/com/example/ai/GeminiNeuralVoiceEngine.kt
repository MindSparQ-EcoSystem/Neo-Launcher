package com.example.ai

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.math.sqrt

private const val NEURAL_VOICE_TAG = "NeoGeminiVoice"
private const val TTS_TIMEOUT_MS = 22_000L
private const val AUDIO_UNDERSTAND_PRIMARY_TIMEOUT_MS = 22_000L
private const val AUDIO_UNDERSTAND_FALLBACK_TIMEOUT_MS = 32_000L

enum class GeminiVoicePersona(
    val apiName: String,
    val displayName: String,
    val vibe: String
) {
    AOEDE("Aoede", "Aoede", "Warm"),
    KORE("Kore", "Kore", "Calm"),
    PUCK("Puck", "Puck", "Upbeat"),
    CHARON("Charon", "Charon", "Deep"),
    FENRIR("Fenrir", "Fenrir", "Clear")
}

data class AudioVoiceTurnResult(
    val userTranscript: String,
    val detectedLanguage: String,
    val command: LocalToolCommand?,
    val spokenReply: String
)

private val AUDIO_VOICE_TURN_SCHEMA = Schema.obj(
    properties = mapOf(
        "userTranscript" to Schema.string(
            description = "Accurate verbatim transcription of what the user spoke in their original language/script (Devanagari for Nepali/Hindi, Latin for English, etc.)."
        ),
        "detectedLanguage" to Schema.string(
            description = "Detected spoken language name (e.g., Nepali, Hindi, English, Mixed Nepali-English)."
        ),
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
            description = "Android device control action if the user asked to control the phone/settings/apps, or CONVERSATION for chatting/questions."
        ),
        "target" to Schema.string(
            description = "Primary target: app name, contact name, setting sector (WIFI/BLUETOOTH/DISPLAY_BRIGHTNESS/SOUND_VOLUME/BATTERY/LOCATION/NOTIFICATIONS/AIRPLANE_MODE/HOTSPOT/SECURITY/STORAGE/APPS/ACCESSIBILITY/DATE_TIME/ALL_SETTINGS), theme, ringer, volume, media, scene, tool, tab, destination, or search query.",
            nullable = true
        ),
        "message" to Schema.string(
            description = "Optional message body, note text, alarm label, email body, or memory value.",
            nullable = true
        ),
        "number1" to Schema.integer(
            description = "Optional integer: hour (0-23) for alarm, minutes for timer/focus, ml for water, volume percent (0-100), or 1/0 boolean flag.",
            nullable = true
        ),
        "number2" to Schema.integer(
            description = "Optional second integer: minute (0-59) for alarm.",
            nullable = true
        ),
        "spokenReply" to Schema.string(
            description = "Warm, genuinely human, empathetic, conversational 1-2 sentence reply STRICTLY in the same language the user spoke (natural Nepali Devanagari for Nepali, Hindi Devanagari for Hindi, English for English, etc.)."
        )
    ),
    optionalProperties = listOf("target", "message", "number1", "number2")
)

/**
 * Gemini Neural Voice & Native Multilingual Audio Engine via Firebase AI Logic.
 * 1) Speaks replies aloud with expressive, human-like neural voices (`gemini-3.1-flash-tts-preview`
 *    with automatic failover to `gemini-3.8-flash-tts`) supporting Nepali, Hindi, English, and 100+ languages
 *    natively without needing Android system TTS language packs.
 * 2) Directly listens to & understands raw microphone audio in Nepali, Hindi, English, or any language
 *    via multimodal Gemini (`gemini-3.5-flash-lite` -> `gemini-4-hydrogen`) for live voice conversation + phone control.
 */
class GeminiNeuralVoiceEngine(private val context: Context) {

    private val playbackCancelled = AtomicBoolean(false)
    @Volatile
    private var activeAudioTrack: AudioTrack? = null
    @Volatile
    private var activeMediaPlayer: MediaPlayer? = null

    private val ttsModelCache = mutableMapOf<String, GenerativeModel>()

    private val audioRouterSystemPrompt = content {
        text(
            "You are NEO, a warm, caring, human-like AI voice companion and full Android Phone Controller. " +
                "Listen carefully to the user's audio in ANY language — especially Nepali (नेपाली), Hindi (हिन्दी), " +
                "English, or mixed Hinglish/Nenglish. Transcribe accurately in the user's native script. " +
                "If they want to control the phone, settings, camera, calls, alarms, apps, or tools, select the exact action. " +
                "Write `spokenReply` like a warm, polite, natural human friend speaking aloud (1-2 expressive sentences, " +
                "e.g. using natural Nepali like 'हजुर, पक्कै! मैले वाइफाइ सेटिङ खोलिदिएँ है।' or natural Hindi like 'बिल्कुल! मैंने वाई-फाई सेटिंग खोल दी है।'). " +
                "Always reply in the SAME language the user spoke unless they explicitly asked for another language."
        )
    }

    private val audioRouterPrimary by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = AUDIO_VOICE_TURN_SCHEMA
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = audioRouterSystemPrompt
        )
    }

    private val audioRouterFallback by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = AUDIO_VOICE_TURN_SCHEMA
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = audioRouterSystemPrompt
        )
    }

    @OptIn(PublicPreviewAPI::class)
    private fun getTtsModel(modelName: String, persona: GeminiVoicePersona): GenerativeModel {
        val key = "$modelName:${persona.apiName}"
        return synchronized(ttsModelCache) {
            ttsModelCache.getOrPut(key) {
                Firebase.ai.generativeModel(
                    modelName = modelName,
                    generationConfig = generationConfig {
                        responseModalities = listOf(ResponseModality.AUDIO)
                        speechConfig = SpeechConfig(
                            voice = Voice(persona.apiName)
                        )
                    }
                )
            }
        }
    }

    fun stopPlayback() {
        playbackCancelled.set(true)
        runCatching {
            activeAudioTrack?.pause()
            activeAudioTrack?.flush()
            activeAudioTrack?.stop()
            activeAudioTrack?.release()
        }
        activeAudioTrack = null
        runCatching {
            activeMediaPlayer?.stop()
            activeMediaPlayer?.release()
        }
        activeMediaPlayer = null
    }

    /**
     * Synthesizes human-like neural speech using Gemini TTS and plays it immediately via AudioTrack / MediaPlayer.
     * Emits real-time audio energy [0f..1f] via [onAmplitude] so the UI orb pulses with Gemini's voice.
     * Returns Result.success(engineLabel) if audio played, or Result.failure on network/API error so caller can fall back.
     */
    suspend fun synthesizeAndPlay(
        text: String,
        persona: GeminiVoicePersona,
        languageHint: String,
        onPlaybackStart: (engineLabel: String) -> Unit,
        onAmplitude: (Float) -> Unit
    ): Result<String> {
        val trimmed = text.trim().take(650)
        if (trimmed.isBlank()) return Result.success("Empty")

        stopPlayback()
        playbackCancelled.set(false)

        val ttsPrompt = buildExpressiveTtsPrompt(trimmed, languageHint)
        val audioPartResult = requestNeuralAudioPart(ttsPrompt, persona)
        val audioPart = audioPartResult.getOrElse { return Result.failure(it) }

        if (playbackCancelled.get()) return Result.success("Cancelled")

        val engineLabel = "Gemini Human Voice • ${persona.displayName}"
        withContext(Dispatchers.Main) {
            onPlaybackStart(engineLabel)
        }

        val mime = audioPart.mimeType.lowercase()
        val audioBytes = audioPart.inlineData

        if (audioBytes.isEmpty()) {
            return Result.failure(IllegalStateException("Gemini TTS returned empty audio bytes"))
        }

        return try {
            if (mime.contains("pcm") || mime.contains("l16") || mime.contains("raw")) {
                val sampleRate = parseSampleRateFromMime(mime)
                playRawPcm16Mono(audioBytes, sampleRate, onAmplitude)
            } else {
                playEncodedAudio(audioBytes, mime, onAmplitude)
            }
            Result.success(engineLabel)
        } catch (e: CancellationException) {
            stopPlayback()
            throw e
        } catch (e: Exception) {
            Log.e(NEURAL_VOICE_TAG, "Neural audio playback failed (mime=$mime)", e)
            stopPlayback()
            Result.failure(e)
        }
    }

    /**
     * Sends raw recorded microphone audio directly to Gemini so Nepali, Hindi, English, and ANY language
     * are natively understood, transcribed, routed to Android phone controls, and answered warmly!
     */
    suspend fun transcribeAndRouteAudioWithGemini(
        audioBytes: ByteArray,
        mimeType: String,
        preferredLanguageHint: String,
        installedAppNames: List<String>,
        contextSummary: String
    ): AudioVoiceTurnResult {
        val sampleApps = installedAppNames.take(45).joinToString(", ")
        val instruction = buildString {
            appendLine("Live Phone Context: $contextSummary")
            if (sampleApps.isNotBlank()) appendLine("Installed Apps: $sampleApps")
            appendLine("Preferred Language Hint: $preferredLanguageHint")
            append(
                "Listen to the attached user voice recording carefully. Transcribe exactly what the user said " +
                    "in its native script (Nepali Devanagari for Nepali, Hindi Devanagari for Hindi, English for English, etc.). " +
                    "Determine if they want a phone/settings/app action or a friendly conversation, and craft a warm, " +
                    "natural human-sounding spokenReply in the exact same language."
            )
        }

        val multimodalPrompt = content {
            inlineData(audioBytes, mimeType)
            text(instruction)
        }

        val jsonStr = runAudioRouterWithFallback(multimodalPrompt)
        if (jsonStr.isBlank()) {
            return AudioVoiceTurnResult(
                userTranscript = "",
                detectedLanguage = preferredLanguageHint,
                command = null,
                spokenReply = fallbackWarmRetry(preferredLanguageHint)
            )
        }

        val obj = JSONObject(jsonStr)
        val transcript = obj.optString("userTranscript", "").trim()
        val detectedLang = obj.optString("detectedLanguage", preferredLanguageHint).trim()
        val parsed = NeoIntelligenceEngine.parseVoiceCommandJson(jsonStr, transcript)

        return AudioVoiceTurnResult(
            userTranscript = transcript,
            detectedLanguage = detectedLang,
            command = parsed.command,
            spokenReply = parsed.spokenReply
        )
    }

    private suspend fun requestNeuralAudioPart(
        ttsPrompt: String,
        persona: GeminiVoicePersona
    ): Result<InlineDataPart> {
        val candidateModels = listOf("gemini-3.1-flash-tts-preview", "gemini-3.8-flash-tts")
        var lastError: Throwable? = null

        for (modelName in candidateModels) {
            currentCoroutineContext().ensureActive()
            try {
                val model = getTtsModel(modelName, persona)
                val response = withTimeout(TTS_TIMEOUT_MS) {
                    model.generateContent(ttsPrompt)
                }
                val part = response.candidates
                    .asSequence()
                    .flatMap { it.content.parts.asSequence() }
                    .filterIsInstance<InlineDataPart>()
                    .firstOrNull { it.mimeType.startsWith("audio/", ignoreCase = true) && it.inlineData.isNotEmpty() }

                if (part != null) {
                    return Result.success(part)
                }
                lastError = IllegalStateException("No audio InlineDataPart returned by $modelName")
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(NEURAL_VOICE_TAG, "TTS model $modelName timed out", e)
                lastError = e
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.message.orEmpty().lowercase()
                Log.w(NEURAL_VOICE_TAG, "TTS model $modelName failed: ${e.message}")
                lastError = e
                // Fail over to next candidate unless it's an App Check / auth rejection
                if ("app check" in msg || "403" in msg || "401" in msg) {
                    break
                }
            }
        }
        return Result.failure(lastError ?: IllegalStateException("Gemini TTS unavailable"))
    }

    private suspend fun runAudioRouterWithFallback(prompt: com.google.firebase.ai.type.Content): String {
        try {
            return withTimeout(AUDIO_UNDERSTAND_PRIMARY_TIMEOUT_MS) {
                val buf = StringBuilder()
                audioRouterPrimary.generateContentStream(prompt).collect { chunk ->
                    if (!chunk.text.isNullOrEmpty()) buf.append(chunk.text)
                }
                buf.toString().trim()
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(NEURAL_VOICE_TAG, "Primary audio router timed out; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransient(e)) throw e
            Log.w(NEURAL_VOICE_TAG, "Primary audio router transient error; failing over", e)
        }

        return withTimeout(AUDIO_UNDERSTAND_FALLBACK_TIMEOUT_MS) {
            val buf = StringBuilder()
            audioRouterFallback.generateContentStream(prompt).collect { chunk ->
                if (!chunk.text.isNullOrEmpty()) buf.append(chunk.text)
            }
            buf.toString().trim()
        }
    }

    private suspend fun playRawPcm16Mono(
        pcmBytes: ByteArray,
        sampleRate: Int,
        onAmplitude: (Float) -> Unit
    ) = withContext(Dispatchers.IO) {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4800)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        activeAudioTrack = track
        try {
            track.play()
            // ~50ms chunks for responsive barge-in & smooth voice-reactive orb animation
            val chunkBytes = ((sampleRate / 20) * 2).coerceAtLeast(1600) and -2
            var offset = 0
            while (offset < pcmBytes.size && isActive && !playbackCancelled.get()) {
                val len = minOf(chunkBytes, pcmBytes.size - offset)
                val rms = computePcm16Rms(pcmBytes, offset, len)
                onAmplitude(rms)
                val written = track.write(pcmBytes, offset, len, AudioTrack.WRITE_BLOCKING)
                if (written < 0) break
                offset += len
            }
            if (!playbackCancelled.get() && isActive) {
                // Allow hardware buffer tail to finish cleanly
                delay(180L)
            }
        } finally {
            onAmplitude(0f)
            runCatching {
                track.stop()
                track.release()
            }
            if (activeAudioTrack === track) activeAudioTrack = null
        }
    }

    private suspend fun playEncodedAudio(
        audioBytes: ByteArray,
        mimeType: String,
        onAmplitude: (Float) -> Unit
    ) = withContext(Dispatchers.IO) {
        val ext = when {
            mimeType.contains("wav") -> "wav"
            mimeType.contains("ogg") -> "ogg"
            mimeType.contains("mp4") || mimeType.contains("aac") -> "m4a"
            else -> "mp3"
        }
        val tempFile = File(context.cacheDir, "neo_tts_${System.currentTimeMillis()}.$ext")
        try {
            tempFile.writeBytes(audioBytes)
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(tempFile.absolutePath)
                prepare()
            }
            activeMediaPlayer = player

            suspendCancellableCoroutine { cont ->
                player.setOnCompletionListener {
                    if (cont.isActive) cont.resume(Unit)
                }
                player.setOnErrorListener { _, _, _ ->
                    if (cont.isActive) cont.resume(Unit)
                    true
                }
                cont.invokeOnCancellation {
                    runCatching {
                        player.stop()
                        player.release()
                    }
                }
                onAmplitude(0.55f)
                player.start()
            }
        } finally {
            onAmplitude(0f)
            runCatching { activeMediaPlayer?.release() }
            activeMediaPlayer = null
            runCatching { tempFile.delete() }
        }
    }

    private fun computePcm16Rms(data: ByteArray, offset: Int, length: Int): Float {
        var sumSq = 0.0
        var count = 0
        var i = offset
        val end = (offset + length - 1).coerceAtMost(data.size - 1)
        while (i < end) {
            val sample = ((data[i + 1].toInt() shl 8) or (data[i].toInt() and 0xFF)).toShort().toDouble()
            val norm = sample / 32768.0
            sumSq += norm * norm
            count++
            i += 2
        }
        if (count == 0) return 0f
        val rms = sqrt(sumSq / count).toFloat()
        return (rms * 3.8f).coerceIn(0.08f, 1f)
    }

    private fun parseSampleRateFromMime(mime: String): Int {
        val match = Regex("rate=(\\d{4,6})").find(mime)
        return match?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(8000, 48000) ?: 24000
    }

    private fun buildExpressiveTtsPrompt(text: String, languageHint: String): String {
        val hasDevanagari = text.any { it in '\u0900'..'\u097F' }
        val deliveryStyle = when {
            languageHint.contains("Nepali", ignoreCase = true) || (hasDevanagari && looksNepali(text)) ->
                "Speak naturally and warmly in authentic, fluent Nepali with gentle human emotion, friendly cadence, and natural pauses. Read ONLY the exact message below:"
            languageHint.contains("Hindi", ignoreCase = true) || hasDevanagari ->
                "Speak naturally and warmly in authentic, fluent Hindi with genuine human warmth, friendly tone, and smooth pacing. Read ONLY the exact message below:"
            else ->
                "Speak warmly, naturally, and expressively like a helpful human companion in the exact language of the text, with natural breath and rhythm. Read ONLY the exact message below:"
        }
        return "$deliveryStyle\n\n$text"
    }

    private fun looksNepali(text: String): Boolean {
        val nepaliMarkers = listOf("छ", "छु", "छन्", "गर्नु", "हो", "हजुर", "तपाईं", "मैले", "गरें", "गरेँ", "है", "लागि", "नमस्ते", "कस्तो", "खोलिदिएँ")
        return nepaliMarkers.any { text.contains(it) }
    }

    private fun fallbackWarmRetry(languageHint: String): String = when {
        languageHint.contains("Nepali", ignoreCase = true) ->
            "माफ गर्नुहोस्, मैले राम्ररी सुन्न सकिनँ। फेरि एकपटक भन्नुहोस् न!"
        languageHint.contains("Hindi", ignoreCase = true) ->
            "माफ़ कीजिए, मैं ठीक से सुन नहीं पाया। एक बार फिर से बोलिए ना!"
        else ->
            "Sorry, I didn't quite catch that — could you say it once more?"
    }

    private fun isTransient(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || Regex("\\b(?:400|401|403)\\b").containsMatchIn(msg)) return false
            return Regex("\\b(?:429|503|504)\\b").containsMatchIn(msg) ||
                listOf("unavailable", "overloaded", "high demand", "quota", "rate limit", "deadline exceeded")
                    .any { it in msg }
        }
        return false
    }
}
