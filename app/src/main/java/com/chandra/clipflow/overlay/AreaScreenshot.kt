package com.chandra.clipflow.overlay

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import com.chandra.clipflow.R
import com.chandra.clipflow.core.AppLocale
import kotlin.math.abs

/**
 * "Screenshot mode": a small draggable button over other apps. Tapping it dims the screen and shows a box
 * the user moves and resizes; Capture hands that rectangle (in screen pixels) to [onCapture].
 *
 * Windows are TYPE_ACCESSIBILITY_OVERLAY, added from the accessibility service itself, so no overlay
 * permission is needed. Plain views (no Compose) keep this free of lifecycle plumbing.
 */
class AreaScreenshot(
    private val svc: AccessibilityService,
    /** Called ~300 ms after the overlay is gone. Call `done` when the capture finished so the button returns. */
    private val onCapture: (rect: Rect, done: () -> Unit) -> Unit,
) {
    private val wm = svc.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val ctx: Context = AppLocale.wrap(svc)
    private val handler = Handler(Looper.getMainLooper())
    private val density = svc.resources.displayMetrics.density
    private fun dp(v: Int) = (v * density).toInt()

    private var button: ImageView? = null
    private var buttonParams: WindowManager.LayoutParams? = null
    private var selector: FrameLayout? = null
    private var selectView: SelectView? = null

    fun show() { if (button == null) addButton() }

    fun dismiss() {
        handler.removeCallbacksAndMessages(null)
        removeSelector()
        button?.let { runCatching { wm.removeView(it) } }
        button = null
    }

    // ---- Floating button ------------------------------------------------------------------------------------

    @SuppressLint("ClickableViewAccessibility")
    private fun addButton() {
        val size = dp(48)
        val b = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_area_shot)
            setColorFilter(Color.WHITE)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xE6161821.toInt()) }
            contentDescription = ctx.getString(R.string.shot_area_title)
        }
        val p = WindowManager.LayoutParams(
            size, size, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START; x = dp(8); y = dp(240) }

        val slop = ViewConfiguration.get(ctx).scaledTouchSlop
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var moved = false
        b.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; startX = p.x; startY = p.y; moved = false }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX; val dy = e.rawY - downY
                    if (moved || abs(dx) > slop || abs(dy) > slop) {
                        moved = true
                        p.x = startX + dx.toInt(); p.y = startY + dy.toInt()
                        runCatching { wm.updateViewLayout(v, p) }
                    }
                }
                MotionEvent.ACTION_UP -> if (!moved) showSelector()
            }
            true
        }
        wm.addView(b, p)
        button = b; buttonParams = p
    }

    private fun setButtonVisible(visible: Boolean) { button?.visibility = if (visible) View.VISIBLE else View.GONE }

    // ---- Selection overlay ----------------------------------------------------------------------------------

    private fun showSelector() {
        if (selector != null) return
        setButtonVisible(false)
        val sv = SelectView(ctx, density)
        val root = FrameLayout(ctx)
        root.addView(sv, FrameLayout.LayoutParams(-1, -1))

        fun pill(text: String, fill: Int, onClick: () -> Unit) = Button(ctx).apply {
            this.text = text; isAllCaps = false; setTextColor(Color.WHITE); textSize = 15f
            background = GradientDrawable().apply { cornerRadius = dp(28).toFloat(); setColor(fill) }
            setPadding(dp(24), 0, dp(24), 0); minHeight = dp(48); minimumHeight = dp(48)
            setOnClickListener { onClick() }
        }
        val bar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(pill(ctx.getString(R.string.shot_area_cancel), 0xFF3A3D4D.toInt()) { cancelSelection() })
            addView(View(ctx), LinearLayout.LayoutParams(dp(16), 1))
            addView(pill(ctx.getString(R.string.shot_area_capture), 0xFF7C5CFF.toInt()) { confirmSelection() })
        }
        root.addView(bar, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(96) })

        val lp = WindowManager.LayoutParams(
            -1, -1, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
        wm.addView(root, lp)
        selector = root; selectView = sv
    }

    private fun removeSelector() {
        selector?.let { runCatching { wm.removeView(it) } }
        selector = null; selectView = null
    }

    private fun cancelSelection() { removeSelector(); setButtonVisible(true) }

    private fun confirmSelection() {
        val sv = selectView ?: return
        val loc = IntArray(2); sv.getLocationOnScreen(loc)
        val r = sv.selection()
        val screenRect = Rect(r.left + loc[0], r.top + loc[1], r.right + loc[0], r.bottom + loc[1])
        removeSelector()
        // Give the system a moment to redraw without our overlay before the screenshot is taken.
        handler.postDelayed({ onCapture(screenRect) { setButtonVisible(true) } }, 300)
    }

    // ---- The draggable box ----------------------------------------------------------------------------------

    private class SelectView(context: Context, private val d: Float) : View(context) {
        private val dim = Paint().apply { color = 0x99000000.toInt() }
        private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 2 * d }
        private val handle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 16 * d; textAlign = Paint.Align.CENTER }
        private val rect = RectF()
        private val minSize = 56 * d
        private val grab = 32 * d
        private var mode = Mode.NONE
        private var lastX = 0f; private var lastY = 0f
        private var corner = 0 // 0 TL, 1 TR, 2 BL, 3 BR
        private enum class Mode { NONE, MOVE, RESIZE, NEW }
        private val hint = context.getString(R.string.shot_area_hint)

        override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
            if (rect.isEmpty) rect.set(w * 0.15f, h * 0.3f, w * 0.85f, h * 0.6f)
        }

        fun selection() = Rect(rect.left.toInt(), rect.top.toInt(), rect.right.toInt(), rect.bottom.toInt())

        override fun onDraw(c: Canvas) {
            c.drawRect(0f, 0f, width.toFloat(), rect.top, dim)
            c.drawRect(0f, rect.bottom, width.toFloat(), height.toFloat(), dim)
            c.drawRect(0f, rect.top, rect.left, rect.bottom, dim)
            c.drawRect(rect.right, rect.top, width.toFloat(), rect.bottom, dim)
            c.drawRect(rect, border)
            for ((x, y) in corners()) c.drawCircle(x, y, 7 * d, handle)
            c.drawText(hint, width / 2f, 120 * d, text)
        }

        private fun corners() = listOf(rect.left to rect.top, rect.right to rect.top, rect.left to rect.bottom, rect.right to rect.bottom)

        override fun onTouchEvent(e: MotionEvent): Boolean {
            val x = e.x.coerceIn(0f, width.toFloat()); val y = e.y.coerceIn(0f, height.toFloat())
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastX = x; lastY = y
                    val hit = corners().indexOfFirst { (cx, cy) -> abs(cx - x) < grab && abs(cy - y) < grab }
                    mode = when {
                        hit >= 0 -> { corner = hit; Mode.RESIZE }
                        rect.contains(x, y) -> Mode.MOVE
                        else -> { rect.set(x, y, x, y); corner = 3; Mode.NEW }
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = x - lastX; val dy = y - lastY
                    when (mode) {
                        Mode.MOVE -> {
                            val nx = dx.coerceIn(-rect.left, width - rect.right)
                            val ny = dy.coerceIn(-rect.top, height - rect.bottom)
                            rect.offset(nx, ny)
                        }
                        Mode.RESIZE, Mode.NEW -> {
                            when (corner) {
                                0 -> { rect.left = x; rect.top = y }
                                1 -> { rect.right = x; rect.top = y }
                                2 -> { rect.left = x; rect.bottom = y }
                                else -> { rect.right = x; rect.bottom = y }
                            }
                        }
                        Mode.NONE -> Unit
                    }
                    lastX = x; lastY = y
                    invalidate()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    // normalise (the user may have dragged a corner past the opposite one) and enforce a minimum size
                    val l = minOf(rect.left, rect.right); val r = maxOf(rect.left, rect.right)
                    val t = minOf(rect.top, rect.bottom); val b = maxOf(rect.top, rect.bottom)
                    rect.set(l, t, maxOf(r, l + minSize).coerceAtMost(width.toFloat()), maxOf(b, t + minSize).coerceAtMost(height.toFloat()))
                    if (rect.width() < minSize) rect.left = rect.right - minSize
                    if (rect.height() < minSize) rect.top = rect.bottom - minSize
                    mode = Mode.NONE
                    invalidate()
                }
            }
            return true
        }
    }
}
