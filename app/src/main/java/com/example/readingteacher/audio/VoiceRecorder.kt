package com.example.readingteacher.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

/** Records short voice clips (AAC in .m4a). Stops automatically after [MAX_DURATION_MS]. */
class VoiceRecorder(private val context: Context, private val onAutoStopped: () -> Unit) {
    private var recorder: MediaRecorder? = null
    private var tempFile: File? = null
    private var targetFile: File? = null

    fun start(target: File): Boolean {
        stop(save = false)
        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, target.name + ".tmp")
        val newRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        return try {
            newRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioChannels(1)
                setAudioSamplingRate(44_100)
                setAudioEncodingBitRate(96_000)
                setMaxDuration(MAX_DURATION_MS)
                setOutputFile(temp.absolutePath)
                setOnInfoListener { _, what, _ ->
                    if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                        stop()
                        onAutoStopped()
                    }
                }
                prepare()
                start()
            }
            recorder = newRecorder
            tempFile = temp
            targetFile = target
            true
        } catch (e: Exception) {
            newRecorder.release()
            temp.delete()
            false
        }
    }

    /** Stops recording; when [save] is true the clip replaces the target file. Returns true if saved. */
    fun stop(save: Boolean = true): Boolean {
        val current = recorder ?: return false
        recorder = null
        val stopped = try {
            current.stop()
            true
        } catch (e: RuntimeException) {
            false // Thrown when the recording was too short.
        } finally {
            current.release()
        }
        val temp = tempFile ?: return false
        val target = targetFile ?: return false
        return if (stopped && save && temp.renameTo(target)) {
            true
        } else {
            temp.delete()
            false
        }
    }

    private companion object {
        const val MAX_DURATION_MS = 8_000
    }
}
