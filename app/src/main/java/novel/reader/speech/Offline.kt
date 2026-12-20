package novel.reader.speech

import ai.onnxruntime.*
import android.content.Context
import android.media.*
import android.os.SystemClock
import android.widget.Toast
import com.k2fsa.sherpa.onnx.*
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private data class Pcm(val samples: FloatArray, val hz: Int)
private interface Synth : AutoCloseable {
    fun generate(text: String, voice: String, speed: Float): Pcm
}

private class Silero(folder: File, private val model: Model) : Synth {
    private val env = OrtEnvironment.getEnvironment()
    private val session = OrtSession.SessionOptions().use {
        it.setIntraOpNumThreads(2)
        env.createSession(File(folder, model.filename).path, it)
    }
    override fun generate(text: String, voice: String, speed: Float): Pcm {
        val speaker = model.voices.indexOf(voice).toLong()
        OnnxTensor.createTensor(env, arrayOf(sileroTokens(text))).use { tokens ->
            OnnxTensor.createTensor(env, longArrayOf(speaker)).use { id ->
                OnnxTensor.createTensor(env, floatArrayOf(speed)).use { rate ->
                    session.run(mapOf("tokens" to tokens, "speaker" to id, "rate" to rate)).use {
                        return Pcm(it[0].value as FloatArray, 24000)
                    }
                }
            }
        }
    }
    override fun close() = session.close()
}

private class Piper(folder: File, model: Model) : Synth {
    private val engine = OfflineTts(null, OfflineTtsConfig(model = OfflineTtsModelConfig(
        vits = OfflineTtsVitsModelConfig(
            model = File(folder, model.filename).path,
            tokens = File(folder, "tokens.txt").path,
            dataDir = File(folder, "espeak-ng-data").path
        ), numThreads = 2
    )))
    override fun generate(text: String, voice: String, speed: Float): Pcm {
        val audio = engine.generate(text, 0, speed)
        return Pcm(audio.samples, audio.sampleRate)
    }
    override fun close() = engine.release()
}

class OfflineEngine(
    private val context: Context,
    private val model: Model,
    private val highlight: (List<String>, Int) -> Unit
) : TtsEngine {
    private val scope = MainScope()
    private val fallback = AndroidSpeech(context, highlight)
    private var options = VoiceOptions(neural = model.voices.first())
    private var job: Job? = null
    private var output: AudioTrack? = null
    private val lock = Mutex()
    private var synth: Synth? = null
    private var closed = false

    override fun setRate(rate: Float) { options = options.copy(speed = rate) }
    override fun listVoices() = model.voices
    override fun setVoice(name: String) {
        require(name in model.voices)
        options = options.copy(neural = name)
    }
    override fun speak(text: String) = read(text, options)
    override fun isSpeaking() = job?.isActive == true || fallback.isSpeaking()

    override fun read(text: String, settings: VoiceOptions) {
        stop()
        options = settings
        val parts = sentences(text, settings)
        if (parts.isEmpty()) return
        highlight(parts, -1)
        job = scope.launch {
            try {
                prefetch(parts, { part ->
                    val spoken = russian(pronounce(part, settings.dictionary))
                    require(spoken.length <= 280 && spoken.any { it in 'а'..'я' || it == 'ё' })
                    lock.withLock {
                        ensureActive()
                        val folder = model.folder(context)
                        check(!closed && folder.isDirectory)
                        val backend = synth ?: (if (model.silero) Silero(folder, model) else Piper(folder, model))
                            .also { synth = it }
                        ensureActive()
                        val start = SystemClock.elapsedRealtimeNanos()
                        val pcm = backend.generate(spoken, settings.neural, settings.rate)
                        val elapsed = SystemClock.elapsedRealtimeNanos() - start
                        check(pcm.samples.isNotEmpty() && pcm.hz > 0)
                        val factor = elapsed / 1e9 * pcm.hz / pcm.samples.size
                        if (settings.benchmark) withContext(Dispatchers.Main) {
                            val msg = if (factor > 1) "Slower than real time. Try Android TTS." else "Faster than real time."
                            Toast.makeText(context, "RTF %.2f · $msg".format(factor), Toast.LENGTH_LONG).show()
                        }
                        pcm
                    }
                }) { index, audio ->
                    if (index > 0 && settings.split) delay(settings.gap)
                    highlight(parts, index)
                    play(audio)
                    highlight(parts, -1)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (e !is Exception && e !is LinkageError) throw e
                ensureActive()
                Toast.makeText(context, "Neural voice unavailable. Using offline Android speech.",
                    Toast.LENGTH_LONG).show()
                fallback.read(text, settings.copy(online = false, neural = ""))
            }
        }
    }

    // Nonblocking writes keep pause, Stop and replacement responsive. Only the main
    // dispatcher touches the track. Native inference is serialized on a worker.
    private suspend fun play(pcm: Pcm) {
        val channel = AudioFormat.CHANNEL_OUT_MONO
        val encoding = AudioFormat.ENCODING_PCM_FLOAT
        val size = AudioTrack.getMinBufferSize(pcm.hz, channel, encoding)
        check(size > 0)
        val track = AudioTrack.Builder().setTransferMode(AudioTrack.MODE_STREAM)
            .setAudioAttributes(AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .setUsage(AudioAttributes.USAGE_MEDIA).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(pcm.hz).setChannelMask(channel)
                .setEncoding(encoding).build()).setBufferSizeInBytes(maxOf(size, pcm.hz / 2)).build()
        output = track
        try {
            track.play()
            var offset = 0
            val deadline = SystemClock.elapsedRealtime() + pcm.samples.size * 1000L / pcm.hz + 5000
            while (offset < pcm.samples.size) {
                currentCoroutineContext().ensureActive()
                val count = track.write(pcm.samples, offset, pcm.samples.size - offset, AudioTrack.WRITE_NON_BLOCKING)
                check(count >= 0 && SystemClock.elapsedRealtime() < deadline)
                offset += count
                if (count == 0) delay(10)
            }
            while (track.playbackHeadPosition < offset && SystemClock.elapsedRealtime() < deadline) delay(10)
        } finally {
            if (output === track) output = null
            track.release()
        }
    }

    override fun stop() {
        job?.cancel()
        output?.run { pause(); flush() }
        fallback.stop()
    }

    override fun close() {
        stop()
        closed = true
        fallback.close()
        scope.cancel()
        CoroutineScope(Dispatchers.IO).launch {
            lock.withLock { synth?.close(); synth = null }
        }
    }
}
