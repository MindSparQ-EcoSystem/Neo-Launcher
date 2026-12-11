package com.example.tools

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private const val AMBIENT_TAG = "NeoAmbientMedia"

data class AmbientTrack(
    val id: Int,
    val title: String,
    val subtitle: String,
    val category: String
)

val NEO_AMBIENT_TRACKS = listOf(
    AmbientTrack(0, "Deep Focus Flow", "40Hz Warm Drone • Study & Code", "Focus"),
    AmbientTrack(1, "Midnight Rain", "Soft Filtered Rain • Sleep & Calm", "Nature"),
    AmbientTrack(2, "Himalayan Breeze", "Calm Mountain Wind • Nepal Zen", "Nature"),
    AmbientTrack(3, "Zen Singing Bowl", "432Hz Tibetan Resonance • Meditate", "Meditation"),
    AmbientTrack(4, "Starlight Lo-Fi Chord", "Warm Ambient Synth • Chill Beats", "Lo-Fi"),
    AmbientTrack(5, "Ocean Surf Waves", "Rhythmic Coastal Swell • Relax", "Nature"),
    AmbientTrack(6, "Evening Hearth", "Soft Warm Crackle • Reading", "Cozy"),
    AmbientTrack(7, "Morning Flute Harmony", "Gentle Pentatonic Breeze • Wakeup", "Calm")
)

/**
 * Built-in real-time AudioTrack studio soundscape & music synthesizer with track search,
 * direct selection, and persistent minimizable mini-player state across all launcher screens.
 */
class AmbientMediaEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playJob: Job? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _miniPlayerVisible = MutableStateFlow(false)
    val miniPlayerVisible: StateFlow<Boolean> = _miniPlayerVisible.asStateFlow()

    private val _trackIndex = MutableStateFlow(0)
    val trackIndex: StateFlow<Int> = _trackIndex.asStateFlow()

    val currentTrack: AmbientTrack
        get() = NEO_AMBIENT_TRACKS[_trackIndex.value.coerceIn(NEO_AMBIENT_TRACKS.indices)]

    fun searchTracks(query: String): List<AmbientTrack> {
        val q = query.trim().lowercase()
        if (q.isBlank()) return NEO_AMBIENT_TRACKS
        return NEO_AMBIENT_TRACKS.filter {
            it.title.lowercase().contains(q) ||
                it.subtitle.lowercase().contains(q) ||
                it.category.lowercase().contains(q)
        }
    }

    fun togglePlayPause(): Boolean {
        return if (_isPlaying.value) {
            pauseKeepMini()
            false
        } else {
            playTrack(_trackIndex.value)
            true
        }
    }

    fun nextTrack() {
        val next = (_trackIndex.value + 1) % NEO_AMBIENT_TRACKS.size
        _trackIndex.value = next
        _miniPlayerVisible.value = true
        if (_isPlaying.value) playTrack(next)
    }

    fun previousTrack() {
        val prev = (_trackIndex.value - 1 + NEO_AMBIENT_TRACKS.size) % NEO_AMBIENT_TRACKS.size
        _trackIndex.value = prev
        _miniPlayerVisible.value = true
        if (_isPlaying.value) playTrack(prev)
    }

    fun playTrack(index: Int) {
        stopPlaybackOnly()
        val safeIdx = index.coerceIn(NEO_AMBIENT_TRACKS.indices)
        _trackIndex.value = safeIdx
        _isPlaying.value = true
        _miniPlayerVisible.value = true

        playJob = scope.launch {
            val sampleRate = 22050
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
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
            }.onFailure {
                Log.w(AMBIENT_TAG, "AudioTrack init failed", it)
                _isPlaying.value = false
            }.getOrNull() ?: return@launch

            val buffer = ShortArray(1024)
            var phase1 = 0.0
            var phase2 = 0.0
            var phase3 = 0.0
            var lfoPhase = 0.0
            var brownState = 0.0

            try {
                track.play()
                while (isActive && _isPlaying.value) {
                    for (i in buffer.indices) {
                        val sample = when (safeIdx) {
                            0 -> {
                                phase1 += 2.0 * PI * 174.0 / sampleRate
                                phase2 += 2.0 * PI * 214.0 / sampleRate
                                lfoPhase += 2.0 * PI * 0.25 / sampleRate
                                val env = 0.65 + 0.35 * sin(lfoPhase)
                                (sin(phase1) * 0.5 + sin(phase2) * 0.35) * env * 0.22
                            }
                            1 -> {
                                val white = Random.nextDouble(-1.0, 1.0)
                                brownState = (brownState + 0.04 * white) / 1.04
                                brownState * 0.45 + white * 0.03
                            }
                            2 -> {
                                val white = Random.nextDouble(-1.0, 1.0)
                                brownState = (brownState + 0.018 * white) / 1.018
                                lfoPhase += 2.0 * PI * 0.14 / sampleRate
                                phase1 += 2.0 * PI * 256.0 / sampleRate
                                val swell = 0.45 + 0.55 * sin(lfoPhase)
                                (brownState * 0.55 + sin(phase1) * 0.09) * swell
                            }
                            3 -> {
                                phase1 += 2.0 * PI * 432.0 / sampleRate
                                phase2 += 2.0 * PI * 216.0 / sampleRate
                                lfoPhase += 2.0 * PI * 0.18 / sampleRate
                                val pulse = 0.55 + 0.45 * sin(lfoPhase)
                                (sin(phase1) * 0.35 + sin(phase2) * 0.45) * pulse * 0.20
                            }
                            4 -> {
                                // Starlight Lo-Fi Major 7th chord pad (C4 + E4 + G4 + B4 soft)
                                phase1 += 2.0 * PI * 261.63 / sampleRate
                                phase2 += 2.0 * PI * 329.63 / sampleRate
                                phase3 += 2.0 * PI * 392.00 / sampleRate
                                lfoPhase += 2.0 * PI * 0.22 / sampleRate
                                val swell = 0.55 + 0.45 * sin(lfoPhase)
                                (sin(phase1) * 0.35 + sin(phase2) * 0.30 + sin(phase3) * 0.25) * swell * 0.18
                            }
                            5 -> {
                                // Ocean waves swell
                                val white = Random.nextDouble(-1.0, 1.0)
                                brownState = (brownState + 0.025 * white) / 1.025
                                lfoPhase += 2.0 * PI * 0.11 / sampleRate
                                val wave = 0.35 + 0.65 * ((sin(lfoPhase) + 1.0) / 2.0)
                                (brownState * 0.65 + white * 0.025) * wave
                            }
                            6 -> {
                                // Warm evening hearth crackle
                                val white = Random.nextDouble(-1.0, 1.0)
                                brownState = (brownState + 0.06 * white) / 1.06
                                val pop = if (Random.nextDouble() > 0.9985) Random.nextDouble(-0.35, 0.35) else 0.0
                                brownState * 0.38 + pop
                            }
                            else -> {
                                // Gentle pentatonic flute-like breath
                                lfoPhase += 2.0 * PI * 0.3 / sampleRate
                                val freq = if (sin(lfoPhase) > 0.2) 392.0 else if (sin(lfoPhase) < -0.2) 329.63 else 293.66
                                phase1 += 2.0 * PI * freq / sampleRate
                                phase2 += 2.0 * PI * (freq * 0.5) / sampleRate
                                (sin(phase1) * 0.35 + sin(phase2) * 0.3) * 0.17
                            }
                        }
                        buffer[i] = (sample.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
                    }
                    track.write(buffer, 0, buffer.size)
                }
            } catch (e: Exception) {
                Log.w(AMBIENT_TAG, "Ambient playback interrupted", e)
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }
    }

    fun pauseKeepMini() {
        stopPlaybackOnly()
    }

    fun stopAndDismissMini() {
        stopPlaybackOnly()
        _miniPlayerVisible.value = false
    }

    fun stop() {
        stopPlaybackOnly()
    }

    private fun stopPlaybackOnly() {
        _isPlaying.value = false
        playJob?.cancel()
        playJob = null
    }

    fun release() {
        stopAndDismissMini()
        scope.cancel()
    }
}
