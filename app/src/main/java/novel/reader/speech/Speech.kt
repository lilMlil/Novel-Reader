package novel.reader.speech

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.*
import android.widget.Toast
import java.text.BreakIterator
import java.util.Locale

interface SpeechProvider : AutoCloseable {
    fun read(text: String, settings: VoiceOptions)
    fun stop()
}

interface TtsEngine : SpeechProvider {
    fun speak(text: String)
    fun isSpeaking(): Boolean
    fun setRate(rate: Float)
    fun listVoices(): List<String>
    fun setVoice(name: String)
}

fun interface ProviderFactory {
    fun create(context: Context, highlight: (List<String>, Int) -> Unit): SpeechProvider
}

// A provider may own its own transport and playback. Switching always cancels the old line.
class Speech(private val context: Context,
             private val online: ProviderFactory = ProviderFactory { c, h -> AndroidSpeech(c, h) },
             private val highlight: (List<String>, Int) -> Unit) : SpeechProvider {
    private var provider: SpeechProvider? = null
    private var network = false
    private var current: Model? = null
    override fun read(text: String, settings: VoiceOptions) {
        val next = models.find { settings.language == "ru" && !settings.online && settings.neural in it.voices }
        if (provider == null || network != settings.online || current != next) {
            provider?.close()
            network = settings.online
            current = next
            provider = when {
                next != null -> OfflineEngine(context, next, highlight)
                network -> online.create(context, highlight)
                else -> AndroidSpeech(context, highlight)
            }
        }
        provider!!.read(text, settings)
    }
    override fun stop() { provider?.stop() }
    override fun close() { provider?.close() }
}

fun Collection<Voice>.available(language: String, online: Boolean) = filter {
    it.locale.language == language && it.isNetworkConnectionRequired == online &&
        TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty()
}.sortedWith(compareByDescending<Voice> { it.quality }.thenBy { it.name })

class AndroidSpeech(private val context: Context,
                    private val highlight: (List<String>, Int) -> Unit) : TtsEngine {
    override fun speak(text: String) = read(text, options)
    override fun isSpeaking() = queue.isNotEmpty()
    override fun setRate(rate: Float) { options = options.copy(speed = rate) }
    override fun listVoices() = tts?.voices.orEmpty().available(options.language, options.online).map { it.name }
    override fun setVoice(name: String) {
        options = options.copy(choices = options.choices + (options.key to name))
    }
    private val main = Handler(Looper.getMainLooper())
    private var generation = 0
    private var binding = 0
    private var ready = false
    private var engineId = ""
    private var parts = emptyList<String>()
    private var named = false
    private var options = VoiceOptions()
    private var tts: TextToSpeech? = null
    private var queue = emptyList<Step>()
    private data class Step(val part: Int, val text: String = "", val silence: Long = 0)

    private fun connect() {
        val token = ++binding
        ready = false
        tts?.shutdown()
        engineId = options.engine
        tts = TextToSpeech(context, { status ->
            main.post {
                if (token != binding) return@post
                val engine = tts ?: return@post
                if (status != TextToSpeech.SUCCESS ||
                    (engineId.isNotEmpty() && engine.engines.none { it.name == engineId })) {
                    engine.shutdown()
                    tts = null
                    errorMessage()
                } else {
                    ready = true
                    engine.setOnUtteranceProgressListener(listener)
                    if (queue.isNotEmpty()) begin()
                }
            }
        }, engineId.ifEmpty { null })
    }

    private val listener = object : UtteranceProgressListener() {
        override fun onStart(id: String) = dispatch(id) { i ->
            val step = queue[i]
            if (step.silence == 0L) highlight(parts, step.part)
        }
        override fun onError(id: String) = dispatch(id) { errorMessage() }
        override fun onDone(id: String) = dispatch(id) { i ->
            if (i == queue.lastIndex) {
                highlight(parts, -1)
                queue = emptyList()
                generation++
            } else play(i + 1)
        }
    }

    private fun dispatch(id: String, action: (Int) -> Unit) {
        main.post {
            if (id.substringBefore('/') == generation.toString()) action(id.substringAfter('/').toInt())
        }
    }

    override fun read(text: String, settings: VoiceOptions) {
        stop()
        options = settings
        val clean = cleanDialogue(text)
        val label = Regex("""^([\p{L}][\p{L} .'-]{0,28}):\s+""").find(clean)
        named = label != null && settings.speaker
        val body = clean.drop(label?.value?.length ?: 0)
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
        }.filter { it.any(Char::isLetterOrDigit) }
        queue = buildList {
            parts.forEachIndexed { index, sentence ->
                val spoken = pronounce(sentence, settings.dictionary)
                for (chunk in chunks(spoken, settings.clearRussian)) {
                    chunk.text.chunked(TextToSpeech.getMaxSpeechInputLength()).forEach {
                        add(Step(index, it))
                    }
                    if (chunk.pause > 0) add(Step(index, silence = chunk.pause))
                }
                if (settings.split && index < parts.lastIndex && settings.gap > 0)
                    add(Step(index, silence = settings.gap))
            }
        }
        if (queue.isEmpty()) return
        highlight(parts, -1)
        if (tts == null || engineId != settings.engine) connect()
        else if (ready) begin()
    }

    private fun begin() {
        val engine = tts ?: return
        val available = engine.voices.orEmpty().available(options.language, options.online)
        val voice = available.find { it.name == options.selected } ?:
            available.firstOrNull()?.takeIf { !options.online }
        if (voice == null || engine.setVoice(voice) != TextToSpeech.SUCCESS) {
            errorMessage()
            return
        }
        engine.setSpeechRate(options.rate)
        play(0)
    }

    private fun play(index: Int) {
        val engine = tts ?: return
        val step = queue[index]
        val id = "$generation/$index"
        val status = if (step.silence > 0) {
            engine.playSilentUtterance(step.silence, TextToSpeech.QUEUE_ADD, id)
        } else {
            engine.setPitch(options.pitch * if (step.part == 0 && named) 1.12f else 1f)
            engine.speak(step.text, TextToSpeech.QUEUE_ADD, null, id)
        }
        if (status == TextToSpeech.ERROR) errorMessage()
    }

    private fun errorMessage() {
        queue = emptyList()
        generation++
        highlight(parts, -1)
        Toast.makeText(context, "Check the selected TTS engine and ${options.language} voice",
            Toast.LENGTH_LONG).show()
    }

    override fun stop() {
        generation++
        tts?.stop()
        parts = emptyList()
        queue = emptyList()
    }

    override fun close() {
        binding++
        stop()
        tts?.shutdown()
        tts = null
    }
}
