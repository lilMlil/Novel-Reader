package novel.reader.capture

import android.content.Context
import android.graphics.*
import android.hardware.display.*
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.view.WindowManager
import kotlinx.coroutines.*

class Screen(private val context: Context, private val projection: MediaProjection,
             private val consume: suspend (Bitmap) -> Boolean) {
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var job: Job? = null
    private var width = 0
    private var height = 0

    // A grant can create only one virtual display. Replace its surface on rotation.
    fun start(scope: CoroutineScope, box: RectF) {
        pause()
        val size = Point()
        context.getSystemService(WindowManager::class.java)!!.defaultDisplay.getRealSize(size)
        width = size.x
        height = size.y
        val density = context.resources.displayMetrics.densityDpi
        val source = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 3)
        reader = source
        if (display == null) {
            display = projection.createVirtualDisplay("Dialogue", width, height, density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, source.surface, null, null)
        } else {
            display!!.resize(width, height, density)
            display!!.surface = source.surface
        }
        val crop = Rect((box.left * width).toInt(), (box.top * height).toInt(),
            (box.right * width).toInt(), (box.bottom * height).toInt())
        job = scope.launch {
            var quiet = 0
            val rowBytes = crop.width() * 4
            val region = java.nio.ByteBuffer.allocate(rowBytes * crop.height())
            var needConfirmation = false
            while (isActive) {
                val started = android.os.SystemClock.elapsedRealtime()
                val frame = source.acquireLatestImage()?.use { image ->
                    val plane = image.planes[0]
                    val pixels = plane.buffer
                    region.clear()
                    for (y in crop.top until crop.bottom) {
                        val offset = y * plane.rowStride + crop.left * plane.pixelStride
                        pixels.limit(offset + rowBytes)
                        pixels.position(offset)
                        region.put(pixels)
                    }
                    region.rewind()
                    Bitmap.createBitmap(crop.width(), crop.height(), Bitmap.Config.ARGB_8888)
                        .apply { copyPixelsFromBuffer(region) }
                }
                if (frame != null) {
                    try {
                        needConfirmation = consume(frame)
                        quiet = if (needConfirmation) 0 else quiet + 1
                    }
                    finally { frame.recycle() }
                } else if (needConfirmation) {
                    // Static games can stop submitting buffers. Ask for a fresh draw.
                    display?.surface = null
                    display?.surface = source.surface
                    needConfirmation = false
                }
                val elapsed = android.os.SystemClock.elapsedRealtime() - started
                delay(maxOf(30L, (if (quiet > 12) 850L else 320L) - elapsed))
            }
        }
    }

    fun pause() {
        job?.cancel()
        runCatching { display?.surface = null }
        reader?.close()
        reader = null
    }

    fun close() {
        pause()
        display?.release()
    }
}
