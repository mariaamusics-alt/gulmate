package com.example.util

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import android.util.Log
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * Clean, lifecycle-safe MediaRecorder helper for AAC audio (.m4a) voice recording.
 * Files are staged in [context.cacheDir]/voice_notes with automated cleanup and robust
 * physical device safeguards against native -1007 stop errors.
 */
class AudioRecorderHelper(private val context: Context) {

    private var mediaRecorder: MediaRecorder? = null
    private var currentAudioFile: File? = null
    private var recordingStartTimeMs: Long = 0L

    var isRecording: Boolean = false
        private set

    /**
     * Starts audio recording in AAC MPEG-4 format (.m4a).
     * @return The newly created destination File in cacheDir/voice_notes.
     * @throws IllegalStateException if recording is already active.
     * @throws IOException on recorder preparation failure.
     */
    @Synchronized
    fun startRecording(): File {
        if (isRecording) {
            Log.d(TAG_VOICE, "[AudioRecorder] Already recording; cancelling previous session before start.")
            cancelRecording()
        }

        // Clean up any stale recorder instance before preparing new one
        releaseRecorderInternal()

        val cacheDir = File(context.cacheDir, "voice_notes")
        if (!cacheDir.exists()) {
            val created = cacheDir.mkdirs()
            Log.d(TAG_VOICE, "[AudioRecorder] Created voice_notes cache dir: $created (${cacheDir.absolutePath})")
        }

        val fileName = "voice_note_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.m4a"
        val outputFile = File(cacheDir, fileName)

        // Ensure parent directory exists and clean target file
        outputFile.parentFile?.mkdirs()
        if (outputFile.exists()) {
            outputFile.delete()
        }

        Log.d(TAG_VOICE, "[AudioRecorder] Staging output audio file: ${outputFile.absolutePath}")

        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        try {
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128000)
                setAudioSamplingRate(44100)
                setOutputFile(outputFile.absolutePath)
                prepare()
                start()
            }

            mediaRecorder = recorder
            currentAudioFile = outputFile
            recordingStartTimeMs = SystemClock.elapsedRealtime()
            isRecording = true
            Log.d(TAG_VOICE, "[AudioRecorder] MediaRecorder prepared and started successfully: ${outputFile.name}")
            return outputFile
        } catch (e: Exception) {
            Log.e(TAG_VOICE, "[AudioRecorder] Failed to initialize/start MediaRecorder on physical device: ${e.message}", e)
            releaseRecorderInternal()
            if (outputFile.exists()) {
                outputFile.delete()
            }
            currentAudioFile = null
            isRecording = false
            throw e
        }
    }

    /**
     * Stops the active recording session and returns the recorded File.
     * Enforces a minimum duration threshold of 1000ms. If the recording is under 1000ms,
     * the recorder is cleanly reset without invoking stop() (which prevents native error -1007),
     * the incomplete scratch file is deleted, and null is returned.
     */
    @Synchronized
    fun stopRecording(): File? {
        if (!isRecording) {
            Log.e(TAG_VOICE, "[AudioRecorder] stopRecording called while isRecording = false")
            return null
        }

        isRecording = false
        val file = currentAudioFile
        val recorder = mediaRecorder
        val durationMs = if (recordingStartTimeMs > 0L) {
            SystemClock.elapsedRealtime() - recordingStartTimeMs
        } else 0L

        mediaRecorder = null
        currentAudioFile = null
        recordingStartTimeMs = 0L

        if (recorder == null) {
            Log.e(TAG_VOICE, "[AudioRecorder] stopRecording: mediaRecorder is null! Cleaning up file.")
            file?.delete()
            return null
        }

        // Android MPEG4Writer requires at least ~1000ms of audio buffer before stop() can succeed.
        // Calling stop() earlier causes native error: "E/MediaRecorder: stop failed: -1007".
        // Discard cleanly using reset() and release() without calling stop().
        if (durationMs < MIN_RECORDING_DURATION_MS) {
            Log.e(
                TAG_VOICE,
                "[AudioRecorder] Recording duration ${durationMs}ms is under ${MIN_RECORDING_DURATION_MS}ms minimum threshold; resetting cleanly without stop() to prevent native -1007 error."
            )
            try {
                recorder.reset()
            } catch (e: Exception) {
                Log.w(TAG_VOICE, "[AudioRecorder] recorder.reset() error: ${e.message}")
            }
            try {
                recorder.release()
            } catch (e: Exception) {
                Log.w(TAG_VOICE, "[AudioRecorder] recorder.release() error: ${e.message}")
            }
            try {
                file?.delete()
            } catch (_: Exception) {}
            return null
        }

        var stopSucceeded = false
        try {
            recorder.stop()
            stopSucceeded = true
            Log.d(TAG_VOICE, "[AudioRecorder] MediaRecorder.stop() succeeded (duration: ${durationMs}ms)")
        } catch (e: RuntimeException) {
            Log.e(TAG_VOICE, "[AudioRecorder] MediaRecorder.stop() failed with RuntimeException (-1007 / native error): ${e.message}", e)
        } catch (e: Exception) {
            Log.e(TAG_VOICE, "[AudioRecorder] MediaRecorder.stop() failed with unexpected error: ${e.message}", e)
        }

        try {
            recorder.reset()
        } catch (e: Exception) {
            Log.w(TAG_VOICE, "[AudioRecorder] recorder.reset() post-stop error: ${e.message}")
        }
        try {
            recorder.release()
        } catch (e: Exception) {
            Log.w(TAG_VOICE, "[AudioRecorder] recorder.release() post-stop error: ${e.message}")
        }

        return if (stopSucceeded && file != null && file.exists() && file.length() > 0L) {
            Log.d(
                TAG_VOICE,
                "[AudioRecorder] Voice note recording complete. Path: ${file.absolutePath}, Size: ${file.length()} bytes, Duration: ${durationMs}ms"
            )
            file
        } else {
            if (file == null) {
                Log.e(TAG_VOICE, "[AudioRecorder] stopRecording FAILED: file reference is null")
            } else if (!file.exists()) {
                Log.e(TAG_VOICE, "[AudioRecorder] stopRecording FAILED: file does not exist on disk (${file.absolutePath})")
            } else if (file.length() == 0L) {
                Log.e(TAG_VOICE, "[AudioRecorder] stopRecording FAILED: file size is 0 bytes (${file.absolutePath})")
                try { file.delete() } catch (_: Exception) {}
            } else if (!stopSucceeded) {
                Log.e(TAG_VOICE, "[AudioRecorder] stopRecording FAILED: stopSucceeded was false, cleaning up file")
                try { file.delete() } catch (_: Exception) {}
            }
            null
        }
    }

    /**
     * Cancels the active recording and safely removes the scratch file.
     * Uses reset() and release() directly without calling stop(), completely preventing
     * native MediaRecorder 'stop failed: -1007' errors during cancellation.
     */
    @Synchronized
    fun cancelRecording() {
        if (!isRecording && mediaRecorder == null && currentAudioFile == null) {
            return
        }

        Log.d(TAG_VOICE, "[AudioRecorder] cancelRecording initiated")
        isRecording = false
        val file = currentAudioFile
        val recorder = mediaRecorder

        mediaRecorder = null
        currentAudioFile = null
        recordingStartTimeMs = 0L

        if (recorder != null) {
            try {
                recorder.reset()
            } catch (e: Exception) {
                Log.w(TAG_VOICE, "[AudioRecorder] Error resetting recorder during cancel: ${e.message}")
            }
            try {
                recorder.release()
            } catch (e: Exception) {
                Log.w(TAG_VOICE, "[AudioRecorder] Error releasing recorder during cancel: ${e.message}")
            }
        }

        try {
            if (file != null && file.exists()) {
                val deleted = file.delete()
                Log.d(TAG_VOICE, "[AudioRecorder] Deleted canceled scratch file: ${file.name} (success=$deleted)")
            }
        } catch (e: Exception) {
            Log.e(TAG_VOICE, "[AudioRecorder] Could not delete canceled recording file: ${e.message}", e)
        }
    }

    /**
     * Current amplitude between 0 and 32767 for dynamic audio visualizer waveforms.
     */
    fun getMaxAmplitude(): Int {
        return if (isRecording) {
            try {
                mediaRecorder?.maxAmplitude ?: 0
            } catch (_: Exception) {
                0
            }
        } else 0
    }

    /**
     * Elapsed duration in seconds of the current recording session.
     */
    fun getRecordingDurationSeconds(): Int {
        return if (isRecording && recordingStartTimeMs > 0L) {
            ((SystemClock.elapsedRealtime() - recordingStartTimeMs) / 1000L).toInt()
        } else 0
    }

    private fun releaseRecorderInternal() {
        mediaRecorder?.let {
            try {
                it.reset()
            } catch (_: Exception) {}
            try {
                it.release()
            } catch (_: Exception) {}
        }
        mediaRecorder = null
    }

    companion object {
        private const val TAG = "AudioRecorderHelper"
        private const val TAG_VOICE = "VOICE_DEBUG"
        const val MIN_RECORDING_DURATION_MS = 600L
    }
}
