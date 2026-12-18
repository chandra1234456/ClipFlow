package com.chandra.clipflow.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Pen and highlighter drawn over whatever is on screen while recording (tutorials, teaching).
 * Two overlay windows: a full-screen canvas and a small toolbar. Both are part of the screen, so the strokes end up in
 * the video. The hand button makes the canvas touch-through so the user can use the app underneath while the drawing stays.
 * Needs the same "display over other apps" permission as the floating pill.
 */
class DrawTools(private val ctx: Context) {
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val d = ctx.resources.displayMetrics.density
    private fun dp(v: Int) = (v * d).toInt()

    private var canvas: StrokeView? = null
    private var canvasParams: WindowManager.LayoutParams? = null
    private var bar: LinearLayout? = null

    val isOpen get() = canvas != null

    fun toggle() { if (isOpen) dismiss() else show() }

    private fun show() {
        val cv = StrokeView(ctx)
        val cp = WindowManager.LayoutParams(
            -1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        )
        wm.addView(cv, cp)
        canvas = cv; canvasParams = cp

        val b = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = GradientDrawable().apply { cornerRadius = dp(28).toFloat(); setColor(0xF2161821.toInt()) }
        }
        for (c in listOf(0xFFFF3B4E.toInt(), 0xFFFFD60A.toInt(), 0xFFFFFFFF.toInt(), 0xFF3B82F6.toInt(), 0xFF22C55E.toInt())) {
            b.addView(View(ctx).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(c); setStroke(dp(2), 0x66FFFFFF) }
                setOnClickListener { cv.color = c; cv.drawing = true; setHand(false) }
            }, LinearLayout.LayoutParams(dp(26), dp(26)).apply { marginEnd = dp(8); marginStart = dp(2) })
        }
        b.addView(tool("H") { cv.highlighter = !cv.highlighter; (it as TextView).alpha = if (cv.highlighter) 1f else 0.55f }.apply { alpha = 0.55f })
        b.addView(tool("↶") { cv.undo() })
        b.addView(tool("⌫") { cv.clear() })
        b.addView(tool("✋") { setHand(cv.drawing) })
        b.addView(tool("✕") { dismiss() })

        val bp = WindowManager.LayoutParams(
            -2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = dp(96) }
        wm.addView(b, bp)
        bar = b
    }

    private fun tool(label: String, onClick: (View) -> Unit) = TextView(ctx).apply {
        text = label; setTextColor(Color.WHITE); textSize = 18f; gravity = Gravity.CENTER
        minWidth = dp(34); minHeight = dp(34); setPadding(dp(4), 0, dp(4), 0)
        setOnClickListener { onClick(this) }
    }

    /** true = touches pass through to the app underneath (drawing stays visible); false = draw again. */
    private fun setHand(passThrough: Boolean) {
        val cv = canvas ?: return; val cp = canvasParams ?: return
        cv.drawing = !passThrough
        cp.flags = if (passThrough) cp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        else cp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        runCatching { wm.updateViewLayout(cv, cp) }
    }

    fun dismiss() {
        canvas?.let { runCatching { wm.removeView(it) } }
        bar?.let { runCatching { wm.removeView(it) } }
        canvas = null; bar = null; canvasParams = null
    }

    private class Stroke(val path: Path, val paint: Paint)

    private class StrokeView(context: Context) : View(context) {
        var color = 0xFFFF3B4E.toInt()
        var highlighter = false
        var drawing = true
        private val strokes = ArrayList<Stroke>()
        private var current: Stroke? = null
        private var lx = 0f; private var ly = 0f
        private val w = context.resources.displayMetrics.density

        fun undo() { if (strokes.isNotEmpty()) { strokes.removeAt(strokes.size - 1); invalidate() } }
        fun clear() { strokes.clear(); invalidate() }

        private fun newPaint() = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
            if (highlighter) { color = this@StrokeView.color; alpha = 90; strokeWidth = 22 * w; strokeCap = Paint.Cap.SQUARE }
            else { color = this@StrokeView.color; strokeWidth = 5 * w }
        }

        override fun onDraw(c: Canvas) { for (s in strokes) c.drawPath(s.path, s.paint) }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent): Boolean {
            if (!drawing) return false
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val s = Stroke(Path().apply { moveTo(e.x, e.y); lineTo(e.x + 0.1f, e.y + 0.1f) }, newPaint())
                    strokes.add(s); current = s; lx = e.x; ly = e.y
                }
                MotionEvent.ACTION_MOVE -> current?.let {
                    it.path.quadTo(lx, ly, (e.x + lx) / 2, (e.y + ly) / 2); lx = e.x; ly = e.y
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> current = null
            }
            invalidate()
            return true
        }
    }
}
