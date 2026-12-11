package com.chandra.clipflow.service

import android.app.PendingIntent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.chandra.clipflow.ClipFlowApp
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest

/** Quick Settings tile: tap to start (goes through the consent flow) or stop. */
class RecorderTileService : TileService() {
    private var scope: CoroutineScope? = null

    override fun onStartListening() {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main).also { scope = it }
        s.launch {
            (application as ClipFlowApp).container.recorderState.collectLatest { st ->
                qsTile?.apply {
                    state = if (st.isActive) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                    label = if (st.isActive) "Stop recording" else "Record screen"
                    updateTile()
                }
            }
        }
    }

    override fun onStopListening() { scope?.cancel(); scope = null }

    override fun onClick() {
        val active = (application as ClipFlowApp).container.recorderState.value.isActive
        if (active) { RecorderService.command(this, RecorderService.ACTION_STOP); return }
        val intent = CaptureConsentActivity.intent(this)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            @Suppress("DEPRECATION") startActivityAndCollapse(intent)
        }
    }
}
