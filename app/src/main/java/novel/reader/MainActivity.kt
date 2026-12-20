package novel.reader

import android.os.Bundle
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
                        Button({}, Modifier.fillMaxWidth().heightIn(min = 68.dp)) { Text("Start") }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for ((code, label) in listOf("ru" to "Русский", "en" to "English"))
                                FilterChip(language == code, { language = code }, { Text(label) }, Modifier.heightIn(min = 48.dp))
                        }
                        Scale("Speed", speed, .5f..2f) { speed = it }
                        Scale("Pitch", pitch, .5f..2f) { pitch = it }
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
