package com.chandra.clipflow.service

import android.accessibilityservice.AccessibilityService
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import com.chandra.clipflow.overlay.AreaScreenshot
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import com.chandra.clipflow.R
import com.chandra.clipflow.core.AppLocale
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Takes a screenshot on request. Android offers no other way for a normal app to capture a still while a
 * MediaProjection recording is running, so this is an opt-in Accessibility service the user turns on once.
 * It subscribes to no events and reads no screen content (see accessibility_service_config.xml).
 * API 30+: saves a PNG to Pictures/ClipFlow. API 29: falls back to the system screenshot action.
 */
class ScreenshotService : AccessibilityService() {
    private var area: AreaScreenshot? = null

    override fun onServiceConnected() { instance = this; applyAreaMode() }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
    override fun onUnbind(intent: Intent?): Boolean {
        if (instance === this) instance = null
        area?.dismiss(); area = null
        return super.onUnbind(intent)
    }

    /** Shows or removes the floating "area screenshot" button to match the saved switch. Needs API 30 (takeScreenshot). */
    private fun applyAreaMode() {
        val want = Build.VERSION.SDK_INT >= 30 && isAreaMode(this)
        if (want && area == null) area = AreaScreenshot(this, ::captureArea).also { it.show() }
        else if (!want) { area?.dismiss(); area = null }
    }

    private fun captureArea(rect: Rect, done: () -> Unit) {
        val ctx = AppLocale.wrap(this)
        takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
            override fun onSuccess(result: ScreenshotResult) {
                val full = Bitmap.wrapHardwareBuffer(result.hardwareBuffer, result.colorSpace)?.copy(Bitmap.Config.ARGB_8888, false)
                result.hardwareBuffer.close()
                val cropped = full?.let { crop(it, rect) }
                val ok = cropped?.let { save(it) } == true
                Toast.makeText(ctx, if (ok) R.string.shot_saved else R.string.shot_failed, Toast.LENGTH_SHORT).show()
                done()
            }
            override fun onFailure(errorCode: Int) { Toast.makeText(ctx, R.string.shot_failed, Toast.LENGTH_SHORT).show(); done() }
        })
    }

    private fun crop(src: Bitmap, r: Rect): Bitmap? = runCatching {
        val l = r.left.coerceIn(0, src.width - 1); val t = r.top.coerceIn(0, src.height - 1)
        val w = (r.right.coerceIn(l + 1, src.width)) - l; val h = (r.bottom.coerceIn(t + 1, src.height)) - t
        Bitmap.createBitmap(src, l, t, w, h)
    }.getOrNull()

    private fun capture() {
        val ctx = AppLocale.wrap(this)
        if (Build.VERSION.SDK_INT < 30) { performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT); return }
        takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
            override fun onSuccess(result: ScreenshotResult) {
                val hw = Bitmap.wrapHardwareBuffer(result.hardwareBuffer, result.colorSpace)
                val ok = hw?.let { save(it.copy(Bitmap.Config.ARGB_8888, false)) } == true
                result.hardwareBuffer.close()
                Toast.makeText(ctx, if (ok) R.string.shot_saved else R.string.shot_failed, Toast.LENGTH_SHORT).show()
            }
            override fun onFailure(errorCode: Int) { Toast.makeText(ctx, R.string.shot_failed, Toast.LENGTH_SHORT).show() }
        })
    }

    private fun save(bmp: Bitmap): Boolean = runCatching {
        val name = "ClipFlow_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ClipFlow")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = contentResolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)!!
        contentResolver.openOutputStream(uri)!!.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        contentResolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        true
    }.getOrDefault(false)

    companion object {
        @Volatile private var instance: ScreenshotService? = null

        /** True while the user has the service switched on in Accessibility settings. */
        fun isEnabled(ctx: Context): Boolean {
            val enabled = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            val me = "${ctx.packageName}/${ScreenshotService::class.java.name}"
            return enabled.split(':').any { it.equals(me, ignoreCase = true) }
        }

        private const val PREFS = "clipflow_shot"
        private const val KEY_AREA = "area_mode"
        fun isAreaMode(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_AREA, false)

        /** Turns the floating area-screenshot button on or off (remembered; shown while the service is enabled). */
        fun setAreaMode(ctx: Context, on: Boolean) {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_AREA, on).apply()
            instance?.applyAreaMode()
        }

        fun openSettings(ctx: Context) {
            ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

        /** Called from the floating pill. If the service is off, guides the user to turn it on instead of failing silently. */
        fun requestCapture(ctx: Context) {
            val svc = instance
            if (svc == null) {
                // No auto-jump to Accessibility settings: the in-app disclosure must come first (Settings screen).
                Toast.makeText(AppLocale.wrap(ctx), R.string.shot_enable_toast, Toast.LENGTH_LONG).show()
            } else svc.capture()
        }
    }
}
