package novel.reader

import android.os.Bundle
import novel.reader.settings.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import android.content.Intent
import android.provider.Settings
import android.media.projection.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    private var refresh by mutableIntStateOf(0)
    override fun onResume() {
        super.onResume()
        refresh++
    }
    private val service get() = Intent(this, ReaderService::class.java)
    private val capture = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK && it.data != null)
            startForegroundService(service.putExtra("grant", it.data))
    }
    private fun share() {
        val manager = getSystemService(MediaProjectionManager::class.java)!!
        capture.launch(if (android.os.Build.VERSION.SDK_INT >= 34)
            manager.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
        else manager.createScreenCaptureIntent())
    }
    private val notifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { share() }
    private fun ask() {
        if (android.os.Build.VERSION.SDK_INT >= 33)
            notifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        else share()
    }
    private val overlay = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (Settings.canDrawOverlays(this)) ask()
    }
    private fun toggle() {
        if (ReaderService.active.value) stopService(service)
        else if (!Settings.canDrawOverlays(this))
            overlay.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:$packageName")))
        else ask()
    }
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        setContent {
            var loaded by remember { mutableStateOf<Options?>(null) }
            LaunchedEffect(Unit) { loaded = store.data.first().options() }
            val prefs = loaded ?: return@setContent
            val voice = prefs.voice
            val scope = rememberCoroutineScope()
            fun save(value: Options) {
                loaded = value
                scope.launch { value.save(applicationContext) }
            }
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * prefs.scale)) {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    Surface(Modifier.fillMaxSize()) {
                        Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Novel Reader", style = MaterialTheme.typography.headlineLarge)
                            val active = ReaderService.active.value
                            var page by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
                            if (page.isNotEmpty()) {
                                androidx.activity.compose.BackHandler { page = "" }
                                OutlinedButton({ page = "" }) { Text("Back to settings") }
                                if (page == "models") ModelsScreen() else Licenses()
                                return@Column
                            }
                            Button(::toggle, Modifier.fillMaxWidth().heightIn(min = 68.dp)) {
                                Text(if (active) "Stop" else "Start", style = MaterialTheme.typography.titleLarge)
                            }
                            OutlinedButton({ page = "models" }, enabled = !active) { Text("Voice models") }
                            TextButton({ page = "licenses" }) { Text("Licenses") }
                            OutlinedTextField(prefs.profile, { save(prefs.copy(profile = it)) },
                                enabled = !active, label = { Text("Game profile") }, singleLine = true)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for ((code, label) in listOf("ru" to "Русский", "en" to "English"))
                                    FilterChip(voice.language == code,
                                        { save(prefs.copy(voice = voice.copy(language = code))) },
                                        { Text(label) }, Modifier.heightIn(min = 48.dp))
                            }
                            Scale("Speed", voice.speed, .5f..2f) { save(prefs.copy(voice = voice.copy(speed = it))) }
                            if (voice.neural.isEmpty() || voice.language != "ru") Scale("Pitch", voice.pitch, .5f..2f) { save(prefs.copy(voice = voice.copy(pitch = it))) }
                            VoiceSettings(voice, refresh) { save(prefs.copy(voice = it)) }
                            Text("Quick setup", style = MaterialTheme.typography.titleLarge)
                            Text("1. Install an offline voice in Android settings.\n2. Name your game, tap Start and share the whole screen.\n3. Open the game. Tap Area and outline the dialogue once per orientation.")
                            HorizontalDivider()
                            Text("Reading", style = MaterialTheme.typography.titleLarge)
                            Toggle("Read speaker names", voice.speaker) { save(prefs.copy(voice = voice.copy(speaker = it))) }
                            Toggle("Pause between sentences", voice.split) { save(prefs.copy(voice = voice.copy(split = it))) }
                            if (voice.split) Scale("Pause (ms)", voice.gap.toFloat(), 0f..2000f) {
                                save(prefs.copy(voice = voice.copy(gap = it.toLong())))
                            }
                            Toggle("Reader panel", prefs.panel) { save(prefs.copy(panel = it)) }
                            if (prefs.panel) Scale("Panel font (sp)", prefs.font, 16f..44f) { save(prefs.copy(font = it)) }
                            Scale("Interface size", prefs.scale, 1f..1.6f) { save(prefs.copy(scale = it)) }
                            HorizontalDivider()
                            Dictionary(voice) { save(prefs.copy(voice = it)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun Toggle(label: String, value: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(value, change)
    }
}

@Composable
private fun Scale(label: String, value: Float, range: ClosedFloatingPointRange<Float>, change: (Float) -> Unit) {
    Text("$label   ${"%.2f".format(value)}")
    Slider(value, change, valueRange = range)
}
