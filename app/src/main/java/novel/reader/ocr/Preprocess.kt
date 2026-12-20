package novel.reader.ocr

import android.graphics.Bitmap

// Integral image gives a constant-time local mean for each threshold.
fun preprocess(source: Bitmap): Bitmap {
    val w = source.width
    val h = source.height
    val pixels = IntArray(w * h)
    source.getPixels(pixels, 0, w, 0, 0, w, h)
    var total = 0L
    for (i in pixels.indices) {
        val rgb = pixels[i]
        val gray = (77 * (rgb shr 16 and 255) + 150 * (rgb shr 8 and 255) + 29 * (rgb and 255)) shr 8
        pixels[i] = gray
        total += gray
    }
    val mean = (total / pixels.size).toInt()
    val stride = w + 1
    val integral = IntArray(stride * (h + 1))
    for (y in 0 until h) {
        var sum = 0
        for (x in 0 until w) {
            val i = y * w + x
            val boosted = (128 + (pixels[i] - mean) * 3 / 2).coerceIn(0, 255)
            pixels[i] = if (mean < 128) 255 - boosted else boosted
            sum += pixels[i]
            integral[(y + 1) * stride + x + 1] = integral[y * stride + x + 1] + sum
        }
    }
    for (y in 0 until h) {
        val top = maxOf(0, y - 18)
        val bottom = minOf(h, y + 19)
        for (x in 0 until w) {
            val left = maxOf(0, x - 18)
            val right = minOf(w, x + 19)
            val sum = integral[bottom * stride + right] - integral[top * stride + right] -
                integral[bottom * stride + left] + integral[top * stride + left]
            val local = sum / ((right - left) * (bottom - top))
            val i = y * w + x
            pixels[i] = if (pixels[i] < local - 15) android.graphics.Color.BLACK else android.graphics.Color.WHITE
        }
    }
    return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
}
