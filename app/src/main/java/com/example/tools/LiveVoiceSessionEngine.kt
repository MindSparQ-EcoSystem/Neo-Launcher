package com.example.tools

import android.content.Context
import android.content.Intent
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.ai.GeminiNeuralVoiceEngine
import com.example.ai.GeminiVoicePersona
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.UUID

private const val LIVE_VOICE_TAG = "NeoLiveVoice"

enum class LiveVoicePhase {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    ERROR
}

enum class VoiceLocaleOption(
    val label: String,
    val languageTag: String?,
    val promptHint: String
) {
    AUTO("Auto • All", null, "Auto (Match the exact language the user speaks: Nepali, Hindi, English, or any language)"),
    NEPALI("नेपाली", "ne-NP", "Nepali (नेपाली in natural, warm conversational Devanagari)"),
    HINDI("हिन्दी", "hi-IN", "Hindi (हिन्दी in natural, warm conversational Devanagari)"),
    ENGLISH("English", "en-US", "English (natural, warm conversational)")
}

enum class VoiceInputMode(val label: String) {
    GEMINI_NATIVE_AUDIO("Gemini Audio (All Lang)"),
    DEVICE_SPEECH("Fast Device Mic")
}

/**
 * Full-duplex multilingual live voice conversation engine for NEO Live Voice OS.
 * - OUTPUT: Uses Gemini Neural Human Voice (`GeminiNeuralVoiceEngine`) as primary speaker so Nepali,
 *   Hindi, English, and 100+ languages sound warm, expressive, and genuinely human — with automatic
 *   local Android TTS fallback if offline.
 * - INPUT: Supports Direct Gemini Native Audio capture (with live mic RMS metering + automatic
 *   end-of-speech silence detection so Nepali/Hindi/any language works hands-free on ANY device!)
 *   AND Fast Device SpeechRecognizer with seamless automatic failover.
 */
class LiveVoiceSessionEngine(
    private val context: Context,
    private val neuralVoice: GeminiNeuralVoiceEngine
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _phase = MutableStateFlow(LiveVoicePhase.IDLE)
    val phase: StateFlow<LiveVoicePhase> = _phase.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _liveTranscript = MutableStateFlow("")
    val liveTranscript: StateFlow<String> = _liveTranscript.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _voiceLocale = MutableStateFlow(VoiceLocaleOption.AUTO)
    val voiceLocale: StateFlow<VoiceLocaleOption> = _voiceLocale.asStateFlow()

    private val _voicePersona = MutableStateFlow(GeminiVoicePersona.AOEDE)
    val voicePersona: StateFlow<GeminiVoicePersona> = _voicePersona.asStateFlow()

    private val _voiceInputMode = MutableStateFlow(VoiceInputMode.GEMINI_NATIVE_AUDIO)
    val voiceInputMode: StateFlow<VoiceInputMode> = _voiceInputMode.asStateFlow()

    private val _speakingEngineLabel = MutableStateFlow("Gemini Human Voice • Aoede")
    val speakingEngineLabel: StateFlow<String> = _speakingEngineLabel.asStateFlow()

    private val _handsFreeLoop = MutableStateFlow(true)
    val handsFreeLoop: StateFlow<Boolean> = _handsFreeLoop.asStateFlow()

    private val _isNativeRecording = MutableStateFlow(false)
    val isNativeRecording: StateFlow<Boolean> = _isNativeRecording.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var sessionActive = false
    private var activeTextCallback: ((String) -> Unit)? = null
    private var activeAudioCallback: ((ByteArray, String) -> Unit)? = null
    private var pendingResumeRunnable: Runnable? = null

    private var activeSpeakJob: Job? = null
    private var nativeRecorder: MediaRecorder? = null
    private var nativeAudioFile: File? = null
    private var nativeMeterJob: Job? = null
    private var nativeRecordingStartedAt = 0L

    val isRecognitionAvailable: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(context)

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                runCatching {
                    tts?.language = Locale.getDefault()
                    tts?.setPitch(1.04f)
                    tts?.setSpeechRate(0.96f)
                }
            }
        }.apply {
            setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _phase.value = LiveVoicePhase.SPEAKING
                    _rmsLevel.value = 0.55f
                }

                override fun onDone(utteranceId: String?) {
                    _rmsLevel.value = 0f
                    if (sessionActive && _handsFreeLoop.value) {
                        scheduleAutoListen(delayMs = 380L)
                    } else {
                        _phase.value = LiveVoicePhase.IDLE
                    }
                }

                @Deprecated("Deprecated in Android API")
                override fun onError(utteranceId: String?) {
                    _rmsLevel.value = 0f
                    if (sessionActive && _handsFreeLoop.value) {
                        scheduleAutoListen(delayMs = 500L)
                    } else {
                        _phase.value = LiveVoicePhase.IDLE
                    }
                }
            })
        }
    }

    fun setVoiceLocale(option: VoiceLocaleOption) {
        _voiceLocale.value = option
        // Nepali & Hindi work dramatically better with Gemini Native Audio directly
        if (option == VoiceLocaleOption.NEPALI || option == VoiceLocaleOption.HINDI) {
            _voiceInputMode.value = VoiceInputMode.GEMINI_NATIVE_AUDIO
        }
        if (sessionActive && _phase.value == LiveVoicePhase.LISTENING) {
            interruptAndListen()
        }
    }

    fun setVoicePersona(persona: GeminiVoicePersona) {
        _voicePersona.value = persona
        _speakingEngineLabel.value = "Gemini Human Voice • ${persona.displayName}"
    }

    fun toggleVoiceInputMode() {
        val next = if (_voiceInputMode.value == VoiceInputMode.GEMINI_NATIVE_AUDIO) {
            if (isRecognitionAvailable) VoiceInputMode.DEVICE_SPEECH else VoiceInputMode.GEMINI_NATIVE_AUDIO
        } else {
            VoiceInputMode.GEMINI_NATIVE_AUDIO
        }
        _voiceInputMode.value = next
        if (sessionActive && _phase.value == LiveVoicePhase.LISTENING) {
            interruptAndListen()
        }
    }

    fun toggleHandsFreeLoop() {
        _handsFreeLoop.value = !_handsFreeLoop.value
    }

    fun updateLiveTranscript(text: String) {
        _liveTranscript.value = text
    }

    fun startSession(
        onFinalSpeech: (String) -> Unit,
        onAudioCaptured: (ByteArray, String) -> Unit
    ) {
        activeTextCallback = onFinalSpeech
        activeAudioCallback = onAudioCaptured
        sessionActive = true
        _errorMessage.value = null
        _liveTranscript.value = ""
        startListeningInternal()
    }

    /**
     * Tapping the orb:
     * - If currently recording native Gemini audio -> immediately finishes recording & sends to Gemini!
     * - If speaking / thinking / idle / error -> interrupts speech (barge-in) and starts listening!
     */
    fun onOrbPrimaryAction() {
        if (_isNativeRecording.value) {
            finishAndSubmitNativeAudio()
        } else {
            interruptAndListen()
        }
    }

    fun interruptAndListen() {
        cancelScheduledListen()
        cancelOngoingSpeech()
        cancelNativeAudioRecording(discard = true)
        if (sessionActive) {
            _errorMessage.value = null
            _liveTranscript.value = ""
            startListeningInternal()
        }
    }

    fun setThinking(transcriptPreview: String? = null) {
        cancelScheduledListen()
        cancelNativeAudioRecording(discard = true)
        if (!transcriptPreview.isNullOrBlank()) {
            _liveTranscript.value = transcriptPreview
        }
        _phase.value = LiveVoicePhase.THINKING
        _rmsLevel.value = 0.28f
    }

    /**
     * Speaks a reply aloud in the active Live Voice session using Gemini Human Neural Voice first,
     * with automatic offline Android TTS fallback.
     */
    fun speakReply(rawText: String, resumeListeningAfter: Boolean = true) {
        val clean = sanitizeForSpeech(rawText)
        if (clean.isBlank()) {
            if (sessionActive && resumeListeningAfter && _handsFreeLoop.value) {
                scheduleAutoListen(delayMs = 400L)
            } else {
                _phase.value = LiveVoicePhase.IDLE
            }
            return
        }

        cancelScheduledListen()
        cancelNativeAudioRecording(discard = true)
        cancelOngoingSpeech()
        mainHandler.post { runCatching { speechRecognizer?.cancel() } }

        val persona = _voicePersona.value
        val langHint = _voiceLocale.value.promptHint

        activeSpeakJob = engineScope.launch {
            _phase.value = LiveVoicePhase.SPEAKING
            _speakingEngineLabel.value = "Preparing Human Voice • ${persona.displayName}…"
            _rmsLevel.value = 0.22f

            val neuralResult = neuralVoice.synthesizeAndPlay(
                text = clean,
                persona = persona,
                languageHint = langHint,
                onPlaybackStart = { label ->
                    _speakingEngineLabel.value = label
                    _phase.value = LiveVoicePhase.SPEAKING
                },
                onAmplitude = { amp ->
                    _rmsLevel.value = amp
                }
            )

            if (neuralResult.isSuccess) {
                _rmsLevel.value = 0f
                if (sessionActive && resumeListeningAfter && _handsFreeLoop.value) {
                    scheduleAutoListen(delayMs = 360L)
                } else {
                    _phase.value = LiveVoicePhase.IDLE
                }
                return@launch
            }

            // Graceful fallback to local Android TTS if Gemini TTS is offline or failed
            val errMsg = neuralResult.exceptionOrNull()?.localizedMessage
            Log.w(LIVE_VOICE_TAG, "Gemini Neural Voice fallback to local TTS: $errMsg")
            speakWithLocalTtsFallback(clean, resumeListeningAfter)
        }
    }

    /**
     * One-shot human neural speech for AI Chat bubbles (outside the Live Voice overlay).
     */
    fun speakOneShot(rawText: String) {
        val clean = sanitizeForSpeech(rawText)
        if (clean.isBlank()) return
        cancelOngoingSpeech()
        val persona = _voicePersona.value
        val langHint = _voiceLocale.value.promptHint
        activeSpeakJob = engineScope.launch {
            val res = neuralVoice.synthesizeAndPlay(
                text = clean,
                persona = persona,
                languageHint = langHint,
                onPlaybackStart = { label -> _speakingEngineLabel.value = label },
                onAmplitude = { /* one-shot outside orb */ }
            )
            if (res.isFailure) {
                speakWithLocalTtsFallback(clean, resumeListeningAfter = false)
            }
        }
    }

    fun stopSession() {
        sessionActive = false
        cancelScheduledListen()
        cancelOngoingSpeech()
        cancelNativeAudioRecording(discard = true)
        mainHandler.post {
            runCatching { speechRecognizer?.cancel() }
            _rmsLevel.value = 0f
            _liveTranscript.value = ""
            _phase.value = LiveVoicePhase.IDLE
        }
    }

    fun destroy() {
        stopSession()
        engineScope.cancel()
        mainHandler.post {
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
            runCatching { tts?.shutdown() }
            tts = null
        }
    }

    private fun cancelOngoingSpeech() {
        activeSpeakJob?.cancel()
        activeSpeakJob = null
        neuralVoice.stopPlayback()
        runCatching { tts?.stop() }
    }

    private fun speakWithLocalTtsFallback(clean: String, resumeListeningAfter: Boolean) {
        mainHandler.post {
            if (ttsReady && tts != null) {
                _speakingEngineLabel.value = "System Voice Fallback"
                selectBestTtsLocale(clean)
                _phase.value = LiveVoicePhase.SPEAKING
                val utteranceId = "neo_live_${UUID.randomUUID()}"
                val params = Bundle().apply {
                    putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
                }
                val result = tts?.speak(clean.take(750), TextToSpeech.QUEUE_FLUSH, params, utteranceId)
                if (result != TextToSpeech.SUCCESS) {
                    if (sessionActive && resumeListeningAfter && _handsFreeLoop.value) scheduleAutoListen(500L)
                    else _phase.value = LiveVoicePhase.IDLE
                }
            } else {
                _rmsLevel.value = 0f
                if (sessionActive && resumeListeningAfter && _handsFreeLoop.value) {
                    scheduleAutoListen(delayMs = 900L)
                } else {
                    _phase.value = LiveVoicePhase.IDLE
                }
            }
        }
    }

    private fun selectBestTtsLocale(text: String) {
        val engine = tts ?: return
        val hasDevanagari = text.any { it in '\u0900'..'\u097F' }
        val candidates = when {
            hasDevanagari && _voiceLocale.value == VoiceLocaleOption.HINDI ->
                listOf(Locale("hi", "IN"), Locale("ne", "NP"), Locale.getDefault())
            hasDevanagari ->
                listOf(Locale("ne", "NP"), Locale("hi", "IN"), Locale.getDefault())
            _voiceLocale.value == VoiceLocaleOption.ENGLISH ->
                listOf(Locale.US, Locale.getDefault())
            _voiceLocale.value == VoiceLocaleOption.NEPALI ->
                listOf(Locale("ne", "NP"), Locale("hi", "IN"), Locale.getDefault())
            _voiceLocale.value == VoiceLocaleOption.HINDI ->
                listOf(Locale("hi", "IN"), Locale.getDefault())
            else -> listOf(Locale.getDefault(), Locale.US)
        }
        for (loc in candidates) {
            val avail = runCatching { engine.isLanguageAvailable(loc) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (avail >= TextToSpeech.LANG_AVAILABLE) {
                runCatching { engine.language = loc }
                return
            }
        }
    }

    private fun scheduleAutoListen(delayMs: Long) {
        cancelScheduledListen()
        val task = Runnable {
            if (sessionActive) {
                startListeningInternal()
            }
        }
        pendingResumeRunnable = task
        mainHandler.postDelayed(task, delayMs)
    }

    private fun cancelScheduledListen() {
        pendingResumeRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingResumeRunnable = null
    }

    private fun startListeningInternal() {
        mainHandler.post {
            if (!sessionActive) return@post
            val preferNativeAudio = _voiceInputMode.value == VoiceInputMode.GEMINI_NATIVE_AUDIO || !isRecognitionAvailable
            if (preferNativeAudio) {
                startNativeAudioCapture()
            } else {
                startDeviceSpeechRecognizer()
            }
        }
    }

    /**
     * Direct Gemini Native Audio microphone capture (AAC/M4A 16kHz mono).
     * Automatically detects when the user finishes speaking (~1.5s quiet after speech) OR lets them
     * tap the orb anytime to send immediately. Works for Nepali, Hindi, English, and ANY language!
     */
    private fun startNativeAudioCapture() {
        cancelNativeAudioRecording(discard = true)
        runCatching {
            val outFile = File(context.cacheDir, "neo_live_turn_${System.currentTimeMillis()}.m4a")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(16000)
                setAudioChannels(1)
                setAudioEncodingBitRate(32000)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            nativeRecorder = recorder
            nativeAudioFile = outFile
            nativeRecordingStartedAt = System.currentTimeMillis()
            _isNativeRecording.value = true
            _errorMessage.value = null
            _phase.value = LiveVoicePhase.LISTENING

            // Live RMS metering + smart hands-free end-of-speech detection
            nativeMeterJob = engineScope.launch {
                var speechDetected = false
                var speechFrames = 0
                var quietSinceMs = 0L
                val maxDurationMs = 15_000L

                while (isActive && _isNativeRecording.value) {
                    delay(100L)
                    val ampRaw = runCatching { nativeRecorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                    val norm = (ampRaw / 14000f).coerceIn(0f, 1f)
                    _rmsLevel.value = norm

                    val now = System.currentTimeMillis()
                    val elapsed = now - nativeRecordingStartedAt

                    if (norm > 0.14f) {
                        speechFrames++
                        if (speechFrames >= 2) speechDetected = true
                        quietSinceMs = 0L
                    } else if (speechDetected) {
                        if (quietSinceMs == 0L) quietSinceMs = now
                        // Auto-submit after ~1.55 seconds of natural silence once speech occurred
                        if (_handsFreeLoop.value && (now - quietSinceMs) >= 1550L && elapsed >= 1200L) {
                            finishAndSubmitNativeAudio()
                            break
                        }
                    }

                    if (elapsed >= maxDurationMs) {
                        if (speechDetected) {
                            finishAndSubmitNativeAudio()
                        } else {
                            // Silence timeout: restart cleanly if hands-free is on
                            cancelNativeAudioRecording(discard = true)
                            if (sessionActive && _handsFreeLoop.value) {
                                scheduleAutoListen(400L)
                            } else {
                                _phase.value = LiveVoicePhase.IDLE
                            }
                        }
                        break
                    }
                }
            }
        }.onFailure { err ->
            Log.w(LIVE_VOICE_TAG, "Native audio capture failed, trying SpeechRecognizer", err)
            cancelNativeAudioRecording(discard = true)
            if (isRecognitionAvailable) {
                _voiceInputMode.value = VoiceInputMode.DEVICE_SPEECH
                startDeviceSpeechRecognizer()
            } else {
                _errorMessage.value = "Microphone busy or unavailable. Tap orb to retry or type below."
                _phase.value = LiveVoicePhase.ERROR
            }
        }
    }

    private fun finishAndSubmitNativeAudio() {
        val file = nativeAudioFile
        val elapsedMs = System.currentTimeMillis() - nativeRecordingStartedAt
        nativeMeterJob?.cancel()
        nativeMeterJob = null
        _isNativeRecording.value = false
        _rmsLevel.value = 0f

        val recorder = nativeRecorder
        nativeRecorder = null
        nativeAudioFile = null

        val stoppedCleanly = runCatching {
            recorder?.stop()
            recorder?.reset()
            recorder?.release()
            true
        }.getOrElse {
            runCatching { recorder?.release() }
            false
        }

        if (!stoppedCleanly || file == null || !file.exists() || elapsedMs < 350L) {
            runCatching { file?.delete() }
            if (sessionActive && _handsFreeLoop.value) {
                scheduleAutoListen(450L)
            } else {
                _phase.value = LiveVoicePhase.IDLE
            }
            return
        }

        val audioBytes = runCatching { file.readBytes() }.getOrDefault(ByteArray(0))
        runCatching { file.delete() }

        if (audioBytes.size < 300) {
            if (sessionActive && _handsFreeLoop.value) {
                scheduleAutoListen(450L)
            } else {
                _phase.value = LiveVoicePhase.IDLE
            }
            return
        }

        _liveTranscript.value = when (_voiceLocale.value) {
            VoiceLocaleOption.NEPALI -> "सुन्दै र बुझ्दैछु…"
            VoiceLocaleOption.HINDI -> "सुनकर समझ रहा हूँ…"
            else -> "Understanding your voice…"
        }
        _phase.value = LiveVoicePhase.THINKING
        _rmsLevel.value = 0.25f
        activeAudioCallback?.invoke(audioBytes, "audio/mp4")
    }

    private fun cancelNativeAudioRecording(discard: Boolean) {
        nativeMeterJob?.cancel()
        nativeMeterJob = null
        _isNativeRecording.value = false
        val rec = nativeRecorder
        nativeRecorder = null
        if (rec != null) {
            runCatching { rec.stop() }
            runCatching { rec.reset() }
            runCatching { rec.release() }
        }
        if (discard) {
            runCatching { nativeAudioFile?.delete() }
            nativeAudioFile = null
        }
    }

    private fun startDeviceSpeechRecognizer() {
        runCatching {
            if (speechRecognizer == null) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(createListener())
                }
            }
            val langTag = _voiceLocale.value.languageTag ?: Locale.getDefault().toLanguageTag()
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, langTag)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1600L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
            }
            _errorMessage.value = null
            _phase.value = LiveVoicePhase.LISTENING
            speechRecognizer?.startListening(intent)
        }.onFailure { err ->
            Log.w(LIVE_VOICE_TAG, "SpeechRecognizer failed; switching to Gemini Native Audio", err)
            _voiceInputMode.value = VoiceInputMode.GEMINI_NATIVE_AUDIO
            startNativeAudioCapture()
        }
    }

    private fun createListener(): RecognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _phase.value = LiveVoicePhase.LISTENING
            _errorMessage.value = null
        }

        override fun onBeginningOfSpeech() {
            _phase.value = LiveVoicePhase.LISTENING
        }

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            _rmsLevel.value = normalized
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            _rmsLevel.value = 0.1f
        }

        override fun onError(error: Int) {
            _rmsLevel.value = 0f
            if (!sessionActive) return
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    if (_handsFreeLoop.value) scheduleAutoListen(delayMs = 550L)
                    else _phase.value = LiveVoicePhase.IDLE
                }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                    runCatching { speechRecognizer?.cancel() }
                    scheduleAutoListen(delayMs = 600L)
                }
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    _errorMessage.value = "Microphone permission required for Live Voice."
                    _phase.value = LiveVoicePhase.ERROR
                    sessionActive = false
                }
                SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> {
                    // Auto-switch to Gemini Native Audio so Nepali/Hindi NEVER fail!
                    _voiceInputMode.value = VoiceInputMode.GEMINI_NATIVE_AUDIO
                    scheduleAutoListen(delayMs = 250L)
                }
                else -> {
                    _voiceInputMode.value = VoiceInputMode.GEMINI_NATIVE_AUDIO
                    scheduleAutoListen(delayMs = 450L)
                }
            }
        }

        override fun onResults(results: Bundle?) {
            _rmsLevel.value = 0f
            val spoken = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()

            if (spoken.isNotBlank()) {
                _liveTranscript.value = spoken
                _phase.value = LiveVoicePhase.THINKING
                activeTextCallback?.invoke(spoken)
            } else if (sessionActive && _handsFreeLoop.value) {
                scheduleAutoListen(delayMs = 450L)
            } else {
                _phase.value = LiveVoicePhase.IDLE
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (partial.isNotBlank()) {
                _liveTranscript.value = partial
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun sanitizeForSpeech(text: String): String {
        return text
            .replace(Regex("```[\\s\\S]*?```"), " ")
            .replace(Regex("[*_#`~>]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
