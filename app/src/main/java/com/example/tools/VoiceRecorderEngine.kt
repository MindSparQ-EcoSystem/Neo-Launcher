package com.example.tools

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import java.io.File

private const val REC_TAG = "NeoVoiceRecorder"

class VoiceRecorderEngine(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var activeFile: File? = null
    private var startMillis: Long = 0L

    private fun recordingsDir(): File {
        val dir = File(context.filesDir, "neo_recordings")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun startRecording(): Result<File> = runCatching {
        stopPlayback()
        stopRecordingInternal(deleteFile = true)

        val outFile = File(recordingsDir(), "neo_rec_${System.currentTimeMillis()}.m4a")
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        mr.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioEncodingBitRate(128_000)
            setAudioSamplingRate(44_100)
            setOutputFile(outFile.absolutePath)
            prepare()
            start()
        }

        recorder = mr
        activeFile = outFile
        startMillis = System.currentTimeMillis()
        outFile
    }.onFailure {
        Log.e(REC_TAG, "Failed to start MediaRecorder", it)
        stopRecordingInternal(deleteFile = true)
    }

    fun pauseRecording(): Boolean {
        return runCatching {
            recorder?.pause()
            true
        }.getOrDefault(false)
    }

    fun resumeRecording(): Boolean {
        return runCatching {
            recorder?.resume()
            true
        }.getOrDefault(false)
    }

    fun currentAmplitudeFraction(): Float {
        val mr = recorder ?: return 0f
        return runCatching {
            (mr.maxAmplitude / 24000f).coerceIn(0f, 1f)
        }.getOrDefault(0f)
    }

    fun stopRecording(): Result<Pair<File, Long>> = runCatching {
        val file = activeFile ?: throw IllegalStateException("No active recording")
        val duration = (System.currentTimeMillis() - startMillis).coerceAtLeast(500L)
        stopRecordingInternal(deleteFile = false)
        file to duration
    }

    private fun stopRecordingInternal(deleteFile: Boolean) {
        try {
            recorder?.stop()
        } catch (_: Exception) {
            // Ignore stop failures on very short captures
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        if (deleteFile) {
            runCatching { activeFile?.delete() }
        }
        activeFile = null
    }

    fun playRecording(filePath: String, speed: Float = 1.0f, onCompleted: () -> Unit): Result<Unit> = runCatching {
        stopPlayback()
        val f = File(filePath)
        if (!f.exists()) throw IllegalArgumentException("Recording file missing.")
        val mp = MediaPlayer().apply {
            setDataSource(f.absolutePath)
            setOnCompletionListener {
                stopPlayback()
                onCompleted()
            }
            prepare()
            runCatching {
                playbackParams = playbackParams.setSpeed(speed.coerceIn(0.5f, 2.0f))
            }
            start()
        }
        player = mp
    }.onFailure {
        Log.e(REC_TAG, "Playback failed", it)
        stopPlayback()
    }

    fun stopPlayback() {
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
    }

    fun deleteFile(filePath: String) {
        runCatching { File(filePath).delete() }
    }

    fun releaseAll() {
        stopPlayback()
        stopRecordingInternal(deleteFile = false)
    }
}
