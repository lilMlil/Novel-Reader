package novel.reader

import android.os.Bundle
import android.content.Intent
import android.provider.Settings
import android.media.projection.MediaProjectionManager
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
    companion object { var selected = novel.reader.speech.VoiceOptions() }
    private val service get() = Intent(this, ReaderService::class.java)
    private val capture = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK && it.data != null)
            startForegroundService(service.putExtra("grant", it.data))
    }
    private fun share() {
        capture.launch(getSystemService(MediaProjectionManager::class.java)!!.createScreenCaptureIntent())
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
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        var language by remember { mutableStateOf("ru") }
                        var speed by remember { mutableFloatStateOf(1f) }
                        var pitch by remember { mutableFloatStateOf(1f) }
                        Text("Novel Reader", style = MaterialTheme.typography.headlineLarge)
                        Button(::toggle, Modifier.fillMaxWidth().heightIn(min = 68.dp)) { Text(if (ReaderService.active.value) "Stop" else "Start") }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for ((code, label) in listOf("ru" to "Русский", "en" to "English"))
                                FilterChip(language == code, { language = code; selected = selected.copy(language = code) }, { Text(label) }, Modifier.heightIn(min = 48.dp))
                        }
                        Scale("Speed", speed, .5f..2f) { speed = it; selected = selected.copy(speed = it) }
                        Scale("Pitch", pitch, .5f..2f) { pitch = it; selected = selected.copy(pitch = it) }
                        Text("Quick setup", style = MaterialTheme.typography.titleLarge)
                        Text("1. Install an offline voice in Android settings.\n2. Tap Start and share the whole screen.\n3. Open your game and use Area to outline the dialogue.")
                    }
                }
            }
        }
    }
}

@Composable
fun Scale(label: String, value: Float, range: ClosedFloatingPointRange<Float>, change: (Float) -> Unit) {
    Text("$label   ${"%.2f".format(value)}")
    Slider(value, change, valueRange = range)
}
