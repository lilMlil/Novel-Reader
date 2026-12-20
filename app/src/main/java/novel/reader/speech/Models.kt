package novel.reader.speech

import android.content.Context
import java.io.File
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream

data class Model(val id: String, val title: String, val bytes: Long, val sha: String, val voices: List<String>) {
    val silero get() = id == "silero"
    val filename get() = if (silero) "v4_ru.onnx" else "ru_RU-$id-medium.onnx"
    val url get() = if (silero)
        "https://raw.githubusercontent.com/lilMlil/Novel-Reader/27f6aa7652f9cee4045dd828ba82b85f8c9cd589/models/v4_ru.onnx"
    else "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-ru_RU-$id-medium.tar.bz2"
    fun folder(context: Context) = File(context.noBackupFilesDir, "voices/$id")
}

val models = listOf(
    Model("silero", "Silero v4_ru", 28020041,
        "e68faf5f7f378f0ef8cf4c205134e722a8210b6e825bdefe3fbb96f133005314",
        listOf("aidar","baya","kseniya","xenia","eugene")),
    Model("denis", "Piper · Denis", 67190991,
        "efa4c18e0b5e32b81d1b6df36b9d312831e5d545200e27848ef926a4cd930300", listOf("denis")),
    Model("dmitri", "Piper · Dmitri", 67188551,
        "c86d0803737de13d441923ff3b3f309482fab8d7af3ec85949942809eb9a3660", listOf("dmitri"))
)

data class Transfer(val progress: Float? = null, val error: String? = null)

object Downloads {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = mutableMapOf<String, Job>()
    val state = MutableStateFlow<Map<String, Transfer>>(emptyMap())

    fun cancel(model: Model) { jobs[model.id]?.cancel() }

    fun run(context: Context, model: Model, delete: Boolean = false) {
        val dest = model.folder(context.applicationContext)
        if (jobs[model.id]?.isCompleted == false) return
        fun publish(status: Transfer) = state.update { it + (model.id to status) }
        publish(Transfer(0f))
        jobs[model.id] = scope.launch {
            val archive = File(dest.parentFile, "${model.id}.part")
            val staging = File(dest.parentFile, "${model.id}.install")
            var error: String? = null
            try {
                if (delete) {
                    check(dest.deleteRecursively()) { "Could not delete model" }
                    return@launch
                }
                staging.deleteRecursively()
                check(staging.mkdirs())
                val digest = MessageDigest.getInstance("SHA-256")
                val connection = URL(model.url).openConnection() as HttpsURLConnection
                connection.connectTimeout = 15000
                connection.readTimeout = 15000
                try {
                    check(connection.responseCode == 200) { "HTTP ${connection.responseCode}" }
                    connection.inputStream.use { input ->
                        var received = 0L
                        var percent = -1
                        archive.outputStream().use { out ->
                            val buf = ByteArray(65536)
                            while (true) {
                                ensureActive()
                                val count = input.read(buf)
                                if (count < 0) break
                                received += count
                                check(received <= model.bytes) { "Unexpected model size" }
                                digest.update(buf, 0, count)
                                out.write(buf, 0, count)
                                val current = (100 * received / model.bytes).toInt()
                                if (current != percent) {
                                    percent = current
                                    publish(Transfer(current / 100f))
                                }
                            }
                        }
                        check(received == model.bytes && digest.digest().joinToString("") {
                            "%02x".format(it.toInt() and 255)
                        } == model.sha) { "Checksum mismatch. Download again." }
                    }
                } finally { connection.disconnect() }
                if (model.silero) check(archive.renameTo(File(staging, model.filename)))
                else unpack(archive, staging, model)
                ensureActive()
                check(staging.renameTo(dest)) { "Could not install voice" }
            } catch (_: CancellationException) {
                // Partial files are never promoted to an installed model.
            } catch (e: Exception) {
                error = e.message ?: "Transfer failed"
            } finally {
                archive.delete()
                staging.deleteRecursively()
                publish(Transfer(error = error))
            }
        }
    }

    private suspend fun unpack(archive: File, target: File, model: Model) {
        archive.inputStream().buffered().use { raw ->
            TarArchiveInputStream(BZip2CompressorInputStream(raw)).use { tar ->
                val buffer = ByteArray(65536)
                var remaining = 180_000_000L
                while (true) {
                    val entry = tar.nextEntry ?: break
                    val path = entry.name.substringAfter('/', "")
                    if (!entry.isFile || !(path == model.filename || path == "tokens.txt" ||
                            path.startsWith("espeak-ng-data/"))) continue
                    val file = File(target, path)
                    check(file.canonicalPath.startsWith(target.canonicalPath + "/"))
                    file.parentFile!!.mkdirs()
                    file.outputStream().use { output ->
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val n = tar.read(buffer)
                            if (n < 0) break
                            remaining -= n
                            check(remaining >= 0)
                            output.write(buffer, 0, n)
                        }
                    }
                }
            }
        }
        check(listOf(model.filename, "tokens.txt", "espeak-ng-data/phontab").all { File(target, it).isFile })
    }
}
