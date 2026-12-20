package novel.reader.settings

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import novel.reader.speech.*

@Composable
fun ModelsScreen() {
    val context = LocalContext.current
    val transfers by Downloads.state.collectAsState()
    Text("Voice models", style = MaterialTheme.typography.headlineMedium)
    Text("Personal use only. Keep the app open during installation. Models are stored privately on this phone.")
    for (model in models) {
        HorizontalDivider()
        Text("${model.title} · ${"%.1f".format(model.bytes / 1e6)} MB", style = MaterialTheme.typography.titleLarge)
        Text(model.voices.joinToString())
        val status = transfers[model.id]
        val progress = status?.progress
        if (progress != null) {
            LinearProgressIndicator(progress = { progress })
            Text(if (progress == 1f) "Checking and installing…" else "${(progress * 100).toInt()}%")
            OutlinedButton({ Downloads.cancel(model) }) { Text("Cancel") }
        } else if (model.folder(context).isDirectory) {
            OutlinedButton({ Downloads.run(context, model, delete = true) }) { Text("Delete") }
        } else {
            Button({ Downloads.run(context, model) }) { Text("Download") }
        }
        status?.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}
