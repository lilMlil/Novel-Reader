package novel.reader.speech

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.*
import android.widget.Toast
import java.text.BreakIterator
import java.util.Locale

data class VoiceOptions(val language: String = "ru", val speed: Float = 1f, val pitch: Float = 1f,
                        val split: Boolean = true, val gap: Long = 300, val speaker: Boolean = true)

class Speech(private val context: Context, private val highlight: (List<String>, Int) -> Unit) {
    private val main = Handler(Looper.getMainLooper())
    private var generation = 0
    private var ready = false
    private var closed = false
    private var parts = emptyList<String>()
    private var named = false
    private var options = VoiceOptions()
    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(context) { status ->
            main.post {
                if (!closed) {
                    ready = status == TextToSpeech.SUCCESS
                    if (!ready) errorMessage()
                    else {
                        tts?.setOnUtteranceProgressListener(listener)
                        if (parts.isNotEmpty()) begin()
                    }
                }
            }
        }
    }

    private val listener = object : UtteranceProgressListener() {
        override fun onStart(id: String) = dispatch(id) { highlight(parts, it) }
        override fun onError(id: String) = dispatch(id) { errorMessage() }
        override fun onDone(id: String) = dispatch(id) { index ->
            highlight(parts, -1)
            if (index < parts.lastIndex) {
                val current = generation
                main.postDelayed({ if (current == generation) play(index + 1) }, if (options.split) options.gap else 0L)
            }
        }
    }

    private fun dispatch(id: String, action: (Int) -> Unit) {
        main.post {
            if (id.substringBefore('/') == generation.toString()) action(id.substringAfter('/').toInt())
        }
    }

    fun read(text: String, settings: VoiceOptions) {
        stop()
        options = settings
        val label = Regex("""^([\p{L}][\p{L} .'-]{0,28}):\s+""").find(text)
        named = label != null && settings.speaker
        val body = text.drop(label?.value?.length ?: 0)
        val sentences = BreakIterator.getSentenceInstance(Locale(settings.language))
        sentences.setText(body)
        parts = buildList {
            if (named) add(label!!.groupValues[1])
            if (!settings.split) {
                add(body)
                return@buildList
            }
            var start = sentences.first()
            var end = sentences.next()
            while (end != BreakIterator.DONE) {
                add(body.substring(start, end).trim())
                start = end
                end = sentences.next()
            }
        }.filter { it.isNotBlank() }.flatMap { it.chunked(TextToSpeech.getMaxSpeechInputLength()) }
        highlight(parts, -1)
        if (ready && parts.isNotEmpty()) begin()
    }

    private fun begin() {
        val engine = tts ?: return
        val voice = engine.voices.orEmpty().firstOrNull {
            it.locale.language == options.language && !it.isNetworkConnectionRequired &&
                TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty()
        }
        if (voice == null || engine.setVoice(voice) != TextToSpeech.SUCCESS) {
            errorMessage()
            return
        }
        engine.setSpeechRate(options.speed)
        play(0)
    }

    private fun play(index: Int) {
        val engine = tts ?: return
        engine.setPitch(options.pitch * if (index == 0 && named) 1.12f else 1f)
        if (engine.speak(parts[index], TextToSpeech.QUEUE_FLUSH, null, "$generation/$index") ==
            TextToSpeech.ERROR) errorMessage()
    }

    private fun errorMessage() {
        highlight(parts, -1)
        Toast.makeText(context, "Check the offline ${options.language} voice in Android TTS settings",
            Toast.LENGTH_LONG).show()
    }

    fun stop() {
        generation++
        tts?.stop()
        parts = emptyList()
    }

    fun close() {
        closed = true
        stop()
        tts?.shutdown()
    }
}
