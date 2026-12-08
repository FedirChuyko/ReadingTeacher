package com.example.readingteacher.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.readingteacher.alphabet.Alphabet
import com.example.readingteacher.alphabet.Alphabets
import com.example.readingteacher.alphabet.Letter
import com.example.readingteacher.alphabet.SoundKeys
import com.example.readingteacher.alphabet.Word

/** Something to say: [key] identifies a recording/asset, [text] is the text-to-speech fallback. */
data class SpeechItem(val key: String, val text: String)

fun Letter.speechItem() = SpeechItem(id, spokenName)
fun Word.speechItem() = SpeechItem("word_$id", text)
fun Alphabet.praiseItem() = SpeechItem(SoundKeys.PRAISE, praisePhrases.random())
fun Alphabet.tryAgainItem() = SpeechItem(SoundKeys.TRY_AGAIN, tryAgainPhrase)

/**
 * Plays letter names and phrases. For every item the first available source wins:
 * 1. the parent's own recording ([Recordings]),
 * 2. a bundled file in `assets/sounds/<alphabetId>/<key>.(mp3|ogg|m4a|wav)`,
 * 3. Android text-to-speech in the alphabet's language.
 *
 * Must be used from the main thread.
 */
class SpeechPlayer(context: Context) {
    enum class TtsStatus { INITIALIZING, READY, MISSING_DATA, UNAVAILABLE }

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    var ttsStatus by mutableStateOf(TtsStatus.INITIALIZING)
        private set

    var alphabet: Alphabet = Alphabets.default
        set(value) {
            if (field == value) return
            field = value
            applyTtsLanguage()
        }

    private var tts: TextToSpeech? = null
    private var ttsInitialized = false
    private var mediaPlayer: MediaPlayer? = null
    private val queue = ArrayDeque<SpeechItem>()
    private var onQueueDone: (() -> Unit)? = null
    private var waitingForTts = false
    private var generation = 0
    private var utteranceCounter = 0
    private val pendingUtterances = mutableMapOf<String, () -> Unit>()
    private val assetCache = mutableMapOf<String, Set<String>>()

    init {
        tts = TextToSpeech(appContext) { status -> mainHandler.post { onTtsInit(status) } }
    }

    /** Stops whatever is playing and plays [items] one after another, then calls [onDone]. */
    fun play(items: List<SpeechItem>, onDone: (() -> Unit)? = null) {
        stop()
        queue.addAll(items)
        onQueueDone = onDone
        playNext()
    }

    fun stop() {
        generation++
        queue.clear()
        onQueueDone = null
        waitingForTts = false
        pendingUtterances.clear()
        mediaPlayer?.release()
        mediaPlayer = null
        tts?.stop()
    }

    fun release() {
        stop()
        tts?.shutdown()
        tts = null
    }

    private fun onTtsInit(status: Int) {
        val engine = tts ?: return
        if (status != TextToSpeech.SUCCESS) {
            ttsStatus = TtsStatus.UNAVAILABLE
        } else {
            ttsInitialized = true
            engine.setSpeechRate(0.8f)
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String) = Unit
                override fun onDone(utteranceId: String) = finishUtterance(utteranceId)

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String) = finishUtterance(utteranceId)
                override fun onError(utteranceId: String, errorCode: Int) = finishUtterance(utteranceId)
            })
            applyTtsLanguage()
        }
        if (waitingForTts) {
            waitingForTts = false
            playNext()
        }
    }

    private fun applyTtsLanguage() {
        val engine = tts ?: return
        if (!ttsInitialized) return
        ttsStatus = when (engine.setLanguage(alphabet.locale)) {
            TextToSpeech.LANG_MISSING_DATA, TextToSpeech.LANG_NOT_SUPPORTED -> TtsStatus.MISSING_DATA
            else -> TtsStatus.READY
        }
    }

    private fun finishUtterance(utteranceId: String) {
        mainHandler.post { pendingUtterances.remove(utteranceId)?.invoke() }
    }

    private fun playNext() {
        val item = queue.removeFirstOrNull()
        if (item == null) {
            val callback = onQueueDone
            onQueueDone = null
            callback?.invoke()
            return
        }
        val gen = generation
        var finished = false
        val next = {
            if (!finished) {
                finished = true
                mainHandler.post { if (gen == generation) playNext() }
            }
        }
        if (playFile(item.key, next)) return
        when (ttsStatus) {
            TtsStatus.READY -> speakTts(item.text, next)
            TtsStatus.INITIALIZING -> {
                queue.addFirst(item)
                waitingForTts = true
            }
            TtsStatus.MISSING_DATA, TtsStatus.UNAVAILABLE -> next()
        }
    }

    private fun playFile(key: String, onDone: () -> Unit): Boolean {
        val recording = Recordings.file(appContext, alphabet.id, key)
        val asset = if (recording.exists()) null else findAsset(key) ?: return false
        val player = MediaPlayer()
        return try {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            if (asset == null) {
                player.setDataSource(recording.absolutePath)
            } else {
                appContext.assets.openFd(asset).use { player.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            }
            val finish = {
                if (mediaPlayer === player) mediaPlayer = null
                player.release()
                onDone()
            }
            player.setOnCompletionListener { finish() }
            player.setOnErrorListener { _, _, _ -> finish(); true }
            player.prepare()
            player.start()
            mediaPlayer = player
            true
        } catch (e: Exception) {
            player.release()
            false
        }
    }

    private fun findAsset(key: String): String? {
        val dir = "sounds/${alphabet.id}"
        val files = assetCache.getOrPut(dir) {
            runCatching { appContext.assets.list(dir)?.toSet() }.getOrNull().orEmpty()
        }
        return AUDIO_EXTENSIONS.map { "$key.$it" }.firstOrNull { it in files }?.let { "$dir/$it" }
    }

    private fun speakTts(text: String, onDone: () -> Unit) {
        val engine = tts ?: return onDone()
        val id = "utterance-${++utteranceCounter}"
        pendingUtterances[id] = onDone
        val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1f) }
        if (engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, id) == TextToSpeech.ERROR) {
            pendingUtterances.remove(id)
            onDone()
        }
    }

    private companion object {
        val AUDIO_EXTENSIONS = listOf("mp3", "ogg", "m4a", "wav")
    }
}
