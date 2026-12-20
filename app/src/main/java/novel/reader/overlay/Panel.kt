package novel.reader.overlay

import android.content.Context
import android.graphics.*
import android.text.*
import android.text.style.ForegroundColorSpan
import android.view.*
import android.widget.*

class Panel(context: Context) {
    private val manager = context.getSystemService(WindowManager::class.java)!!
    private val label = TextView(context).apply {
        setTextColor(Color.WHITE)
        setPadding(24, 12, 24, 12)
    }
    private val panel = ScrollView(context).apply {
        setBackgroundColor(Color.rgb(13, 14, 24))
        addView(label)
    }

    fun show(parts: List<String>, index: Int, font: Float, area: RectF) {
        if (parts.isEmpty()) return
        val content = SpannableStringBuilder()
        var start = 0
        parts.forEachIndexed { i, part ->
            if (i > 0) content.append(' ')
            if (i == index) {
                start = content.length
                content.append(part)
                content.setSpan(ForegroundColorSpan(Color.YELLOW), start, content.length,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            } else content.append(part)
        }
        label.textSize = font
        label.text = content
        if (panel.parent == null) {
            val size = Point()
            manager.defaultDisplay.getRealSize(size)
            val above = area.top >= 1 - area.bottom
            val space = if (above) area.top else 1 - area.bottom
            val height = (size.y * minOf(.30f, space - .08f)).toInt()
            if (height <= 0) return
            val params = WindowManager.LayoutParams(-1, height,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT)
            params.gravity = if (above) Gravity.TOP else Gravity.BOTTOM
            params.alpha = .8f
            manager.addView(panel, params)
        }
        label.post {
            val layout = label.layout ?: return@post
            if (index >= 0) panel.scrollTo(0, layout.getLineTop(layout.getLineForOffset(start)))
        }
    }

    fun hide() {
        if (panel.parent != null) manager.removeView(panel)
    }
}
