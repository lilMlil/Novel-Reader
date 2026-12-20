package novel.reader.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

@Composable
fun Licenses() {
    Text("Licenses", style = MaterialTheme.typography.headlineMedium)
    Text("Novel Reader is for personal use only. Do not publish commercially.")
    val notices = listOf(
        "Silero v4_ru" to "Silero Team · CC BY-NC 4.0. Novel Reader’s 24 kHz ONNX conversion uses CC BY-NC-SA 4.0. Attribution, noncommercial use and share-alike apply to the adaptation. No endorsement implied. creativecommons.org/licenses/by-nc-sa/4.0/",
        "Piper Denis and Dmitri" to "ru_RU medium VITS weights from the Piper collection (MIT). Both voice cards list CC0 recordings and fine-tuning from Lessac. The cards give no separate weights license.",
        "Speech libraries" to "Microsoft ONNX Runtime · MIT. k2-fsa sherpa-onnx · Apache 2.0. eSpeak NG phonemizer and data · GPL v3 or later, with individual data notices. Android TTS engines and their voices are separately licensed by their providers.",
        "Text recognition" to "Google ML Kit and Latin recognition model · Google ML Kit terms. Tesseract4Android, Tesseract and tessdata_fast eng/rus · Apache 2.0. Leptonica · BSD 2-Clause.",
        "Application libraries" to "AndroidX Activity, Compose Material 3, DataStore, Kotlin, coroutines and Apache Commons Compress · Apache 2.0. JUnit 4 (tests only) · EPL 1.0.",
        "Sources and notices" to "github.com/lilMlil/Novel-Reader · README and models/README.md. Tesseract notices and Apache 2.0 text are packaged in assets."
    )
    for ((name, notice) in notices) {
        Text(name, style = MaterialTheme.typography.titleLarge)
        Text(notice)
    }
}
