package novel.reader.ocr

import android.content.Context
import android.graphics.Bitmap
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File

interface Ocr : AutoCloseable {
    fun read(image: Bitmap): String
}

class Latin : Ocr {
    private val engine = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    override fun read(image: Bitmap) =
        Tasks.await(engine.process(InputImage.fromBitmap(image, 0))).text
    override fun close() = engine.close()
}

class Tesseract(private val context: Context, private val languages: String = "rus+eng") : Ocr {
    private val api = TessBaseAPI()
    init {
        val root = context.filesDir
        val directory = File(root, "tessdata").apply { mkdirs() }
        for (code in languages.split('+')) {
            val file = File(directory, "$code.traineddata")
            if (!file.exists()) {
                val temp = File(directory, "$code.tmp")
                context.assets.open(file.name).use { input ->
                    temp.outputStream().use { input.copyTo(it) }
                }
                check(temp.renameTo(file))
            }
        }
        check(api.init(root.absolutePath, languages))
        api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK)
    }
    override fun read(image: Bitmap): String {
        api.setImage(image)
        return api.getUTF8Text().orEmpty()
    }
    override fun close() = api.recycle()
}

// Serialize recognition and teardown so cancellation cannot free a running native engine.
class Recognizer(private val context: Context) {
    private var engine: Ocr? = null
    private var code = ""
    @Synchronized fun read(image: Bitmap, language: String): String {
        if (language != code) {
            engine?.close()
            engine = null
            code = ""
            engine = if (language == "en") Latin() else Tesseract(context)
            code = language
        }
        val clean = preprocess(image)
        return try { engine!!.read(clean).trim() } finally { clean.recycle() }
    }
    @Synchronized fun close() { engine?.close() }
}
