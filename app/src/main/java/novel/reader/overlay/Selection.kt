package novel.reader.overlay

import android.content.Context
import android.graphics.*
import android.view.*

class Selection(context: Context, val finish: (RectF?) -> Unit) : View(context) {
    private val manager = context.getSystemService(WindowManager::class.java)!!
    private val paint = Paint().apply {
        color = Color.CYAN
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }
    private val box = RectF()
    init {
        manager.addView(this, WindowManager.LayoutParams(-1, -1,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT))
    }
    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(0x55000000)
        canvas.drawRect(box, paint)
    }
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> box.set(event.x, event.y, event.x, event.y)
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                box.right = event.x
                box.bottom = event.y
                invalidate()
                if (event.actionMasked == MotionEvent.ACTION_UP) {
                    box.sort()
                    val origin = IntArray(2)
                    getLocationOnScreen(origin)
                    box.offset(origin[0].toFloat(), origin[1].toFloat())
                    val size = Point()
                    manager.defaultDisplay.getRealSize(size)
                    val valid = box.intersect(0f, 0f, size.x.toFloat(), size.y.toFloat()) &&
                        box.width() >= 32 && box.height() >= 20
                    finish(if (valid) RectF(box.left / size.x, box.top / size.y,
                        box.right / size.x, box.bottom / size.y) else null)
                }
            }
            MotionEvent.ACTION_CANCEL -> finish(null)
        }
        return true
    }
    fun close() = manager.removeView(this)
}
