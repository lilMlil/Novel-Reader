package novel.reader.settings

import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import novel.reader.speech.*

@Composable
private fun Picker(label: String, current: String, entries: List<Pair<String, String>>, select: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton({ expanded = true }, Modifier.fillMaxWidth().heightIn(min = 48.dp),
            enabled = entries.isNotEmpty()) { Text("$label · $current") }
        DropdownMenu(expanded, { expanded = false }, Modifier.heightIn(max = 360.dp)) {
            entries.forEach { (id, name) ->
                DropdownMenuItem(text = { Text(name) }, onClick = {
                    expanded = false
                    select(id)
                })
            }
        }
    }
}

@Composable
fun VoiceSettings(settings: VoiceOptions, refresh: Int, save: (VoiceOptions) -> Unit) {
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    var defaultId by remember { mutableStateOf("") }
    var engines by remember { mutableStateOf(emptyList<TextToSpeech.EngineInfo>()) }
    var voices by remember(settings.engine, refresh) { mutableStateOf<List<Voice>?>(null) }
    val preview = remember { Speech(context) { _, _ -> } }
    DisposableEffect(settings.engine, refresh) {
        var disposed = false
        val main = Handler(Looper.getMainLooper())
        lateinit var catalog: TextToSpeech
        catalog = TextToSpeech(context, { status ->
            main.post {
                if (!disposed) {
                    defaultId = catalog.defaultEngine.orEmpty()
                    engines = catalog.engines.orEmpty().sortedBy { it.label }
                    voices = if (status == TextToSpeech.SUCCESS &&
                        (settings.engine.isBlank() || engines.any { it.name == settings.engine }))
                        catalog.voices.orEmpty().toList() else emptyList()
                }
            }
        }, settings.engine.ifBlank { null })
        onDispose {
            disposed = true
            catalog.shutdown()
            preview.stop()
        }
    }
    DisposableEffect(preview) { onDispose { preview.close() } }
    LaunchedEffect(settings) { preview.stop() }

    Text("Speech engine and voice", style = MaterialTheme.typography.titleLarge)
    if (settings.language == "ru") {
        val selectedModel = models.find { settings.neural in it.voices }
        val choices = listOf("" to "Android system TTS") + models.flatMap { model ->
            model.voices.map { it to "${model.title} · $it" }
        }
        Picker("Speech", choices.firstOrNull { it.first == settings.neural }?.second ?: "Android system TTS", choices) {
            save(settings.copy(neural = it, online = false))
        }
        if (selectedModel != null) {
            val transfers by Downloads.state.collectAsState()
            val installed = transfers[selectedModel.id]?.progress == null && selectedModel.folder(context).isDirectory
            if (!installed) Text("Download ${selectedModel.title} in Voice models. Until then Android TTS will read your dialogue.")
            novel.reader.Toggle("Clarity mode · 85% speed", settings.clarity) { save(settings.copy(clarity = it)) }
            OutlinedButton({
                preview.read("Привет, Анна, сегодня в нашем городе прекрасная погода.",
                    settings.copy(benchmark = true))
            }, enabled = installed) { Text("Test voice · ${settings.neural}") }
            return
        }
    }
    val system = engines.find { it.name == defaultId }?.let { "System default · ${it.label}" } ?: "System default"
    Picker("Engine", if (settings.engine.isEmpty()) system else
        engines.find { it.name == settings.engine }?.label ?: "Unavailable",
        listOf("" to system) + engines.map { it.name to it.label }) {
        save(settings.copy(engine = it, online = false))
    }
    if (voices != null && engines.size <= 1) {
        Text("For more Russian voices, try another engine from Google Play.")
        for ((name, id) in listOf("Google Speech Services" to "com.google.android.tts",
            "RHVoice" to "com.github.olga_yakovleva.rhvoice.android")) {
            TextButton({
                runCatching { uri.openUri("https://play.google.com/store/apps/details?id=$id") }
                    .onFailure { Toast.makeText(context, "No browser available", Toast.LENGTH_SHORT).show() }
            }) { Text(name) }
        }
    }
    novel.reader.Toggle("Online neural voice (requires internet)", settings.online) {
        save(settings.copy(online = it))
    }
    Text("Online engines may send dialogue and pronunciations to their servers. Android cannot verify which network voices are neural.")
    val matches = voices.orEmpty().available(settings.language, settings.online)
    val items = matches.map { it.name to "${it.locale.toLanguageTag()} · ${it.name}" }
    val selected = items.find { it.first == settings.selected }
    val title = when {
        voices == null -> "Loading…"
        items.isEmpty() -> "No compatible voices"
        selected != null -> selected.second
        settings.online -> "Choose a network voice"
        else -> "Auto · ${matches.first().name}"
    }
    Picker("Voice", title, if (settings.online || items.isEmpty()) items else
        listOf("" to "Auto · highest rated offline voice") + items) {
        val choices = if (it.isEmpty()) settings.choices - settings.key else settings.choices + (settings.key to it)
        save(settings.copy(choices = choices))
    }
    if (voices != null && matches.isEmpty()) {
        Text(if (settings.online) "Try another engine or turn off online speech."
            else "Install voice data for this language in Android speech settings.")
    }
    if (settings.language == "ru") {
        novel.reader.Toggle("Clarity mode · Russian", settings.clarity) { save(settings.copy(clarity = it)) }
        if (settings.clarity) Text("Effective speed %.2f× with short pauses at commas, dashes and ellipses.".format(settings.rate))
    }
    OutlinedButton({
        preview.read(if (settings.language == "ru") "Привет, Анна! Послушай… кажется, за окном — весна."
            else "Hello, Anna! Listen… I think spring is here.", settings)
    }, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = matches.isNotEmpty() &&
        (!settings.online || selected != null)) { Text("Test voice") }
}

@Composable
fun Dictionary(settings: VoiceOptions, save: (VoiceOptions) -> Unit) {
    var word by remember { mutableStateOf("") }
    var spelling by remember { mutableStateOf("") }
    val key = word.trim().lowercase()
    Text("Pronunciation dictionary", style = MaterialTheme.typography.titleLarge)
    Text("Replace a whole word in speech only. Example: Анна → А́нна")
    OutlinedTextField(word, { word = it }, Modifier.fillMaxWidth(), label = { Text("Word") }, singleLine = true)
    OutlinedTextField(spelling, { spelling = it }, Modifier.fillMaxWidth(),
        label = { Text("Pronounce as") }, singleLine = true)
    Button({
        save(settings.copy(dictionary = settings.dictionary + (key to spelling.trim())))
        word = ""
        spelling = ""
    }, enabled = key.matches(dictionaryWord) &&
        spelling.any(Char::isLetterOrDigit)) { Text(if (key in settings.dictionary) "Update" else "Add word") }
    for ((original, replacement) in settings.dictionary.toSortedMap()) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            TextButton({ word = original; spelling = replacement }, Modifier.weight(1f)) {
                Text("$original → $replacement")
            }
            TextButton({ save(settings.copy(dictionary = settings.dictionary - original)) }) { Text("Remove") }
        }
    }
}
