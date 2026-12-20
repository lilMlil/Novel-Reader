package novel.reader.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.view.*
import android.widget.*

class Controls(private val context: Context, pause: (Boolean) -> Unit, stop: () -> Unit,
               repeat: () -> Unit, select: () -> Unit) {
    private val wm = context.getSystemService(WindowManager::class.java)!!
    private val bar = LinearLayout(context)
    private val params = WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply {
        gravity = Gravity.TOP or Gravity.LEFT
        y = 100
    }
    private fun button(label: String, click: Button.() -> Unit) = Button(context).apply {
        text = label
        isAllCaps = false
        minimumWidth = (48 * resources.displayMetrics.density).toInt()
        minWidth = minimumWidth
        setOnClickListener { click() }
        bar.addView(this)
    }
    init {
        var downX = 0f
        var downY = 0f
        var moved = false
        val handle = button("☰") {
            for (i in 1 until bar.childCount) bar.getChildAt(i).visibility =
                if (bar.getChildAt(i).visibility == View.GONE) View.VISIBLE else View.GONE
        }
        handle.contentDescription = "Drag or toggle controls"
        handle.setOnTouchListener { view, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX - params.x
                    downY = e.rawY - params.y
                    moved = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val x = (e.rawX - downX).toInt()
                    val y = (e.rawY - downY).toInt()
                    if (moved || kotlin.math.abs(x - params.x) + kotlin.math.abs(y - params.y) > 12) {
                        moved = true
                        params.x = x
                        params.y = y
                        wm.updateViewLayout(bar, params)
                    }
                }
                MotionEvent.ACTION_UP -> if (!moved) view.performClick()
            }
            true
        }
        var paused = false
        button("Ⅱ") {
            paused = !paused
            text = if (paused) "▶" else "Ⅱ"
            pause(paused)
        }.contentDescription = "Pause or resume"
        button("↻") { repeat() }.contentDescription = "Repeat line"
        button("Area") { select() }
        button("Stop") { stop() }
        wm.addView(bar, params)
    }
    fun close() = wm.removeView(bar)
}
