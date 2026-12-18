package com.chandra.clipflow.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.*
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.chandra.clipflow.core.RecorderState
import com.chandra.clipflow.service.RecorderService
import com.chandra.clipflow.service.ScreenshotService
import kotlinx.coroutines.flow.StateFlow

/** Draggable pill drawn over other apps via WindowManager. Needs SYSTEM_ALERT_WINDOW. */
class FloatingControls private constructor(
    private val ctx: Context,
    private val state: StateFlow<RecorderState>,
) : LifecycleOwner, SavedStateRegistryOwner {

    private val registry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply { gravity = Gravity.TOP or Gravity.START; x = 24; y = 240 }

    private val view = ComposeView(ctx)
    private val draw = DrawTools(ctx)

    init {
        savedState.performAttach(); savedState.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
        view.setViewTreeLifecycleOwner(this)
        view.setViewTreeSavedStateRegistryOwner(this)
        view.setContent { Pill() }
        wm.addView(view, params)
    }

    @Composable
    private fun Pill() {
        val s by state.collectAsState()
        var collapsed by remember { mutableStateOf(false) }
        val paused = s is RecorderState.Paused
        val ms = (s as? RecorderState.Recording)?.elapsedMs ?: (s as? RecorderState.Paused)?.elapsedMs ?: 0L

        Row(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(Color(0xE6161821))
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        params.x += drag.x.toInt(); params.y += drag.y.toInt()
                        wm.updateViewLayout(view, params)
                    }
                }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier.size(10.dp).clip(CircleShape)
                    .background(if (paused) Color(0xFFFFB020) else Color(0xFFFF3B4E))
                    .clickable { collapsed = !collapsed }
            )
            Text(RecorderService.formatTime(ms), color = Color.White, fontSize = 13.sp)
            if (!collapsed) {
                CircleButton(if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause) {
                    RecorderService.command(ctx, if (paused) RecorderService.ACTION_RESUME else RecorderService.ACTION_PAUSE)
                }
                CircleButton(Icons.Rounded.PhotoCamera) { screenshot() }
                CircleButton(Icons.Rounded.Edit) { draw.toggle() }
                CircleButton(Icons.Rounded.Stop, Color(0xFFFF3B4E)) {
                    RecorderService.command(ctx, RecorderService.ACTION_STOP)
                }
            }
        }
    }

    @Composable
    private fun CircleButton(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color = Color.White, onClick: () -> Unit) {
        Box(Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        }
    }

    /** Hides the pill for a moment so it is not in the screenshot, then asks the accessibility service to capture. */
    private fun screenshot() {
        view.visibility = android.view.View.INVISIBLE
        view.postDelayed({ ScreenshotService.requestCapture(ctx) }, 250)
        view.postDelayed({ view.visibility = android.view.View.VISIBLE }, 900)
    }

    fun dismiss() {
        draw.dismiss()
        registry.currentState = Lifecycle.State.DESTROYED
        runCatching { wm.removeView(view) }
    }

    companion object {
        fun showIfAllowed(ctx: Context, state: StateFlow<RecorderState>): FloatingControls? =
            if (Settings.canDrawOverlays(ctx)) FloatingControls(ctx, state) else null
    }
}
