package com.chandra.clipflow.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import com.chandra.clipflow.R

/** Optional "Made with ClipFlow" mark in the corner of the recording. Off by default; not touchable. */
class Watermark(private val ctx: Context) {
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var view: TextView? = null

    fun show() {
        if (view != null) return
        val d = ctx.resources.displayMetrics.density
        val tv = TextView(ctx).apply {
            text = ctx.getString(R.string.watermark_text)
            setTextColor(Color.WHITE); textSize = 12f; alpha = 0.75f
            setShadowLayer(3f * d, 0f, 0f, Color.BLACK)
        }
        val p = WindowManager.LayoutParams(
            -2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.BOTTOM or Gravity.END; x = (14 * d).toInt(); y = (80 * d).toInt() }
        wm.addView(tv, p)
        view = tv
    }

    fun dismiss() { view?.let { runCatching { wm.removeView(it) } }; view = null }
}
