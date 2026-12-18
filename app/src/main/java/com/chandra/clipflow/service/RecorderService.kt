package com.chandra.clipflow.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.Manifest
import android.app.Service
import android.content.pm.PackageManager
import android.provider.Settings
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.chandra.clipflow.ClipFlowApp
import com.chandra.clipflow.MainActivity
import com.chandra.clipflow.R
import com.chandra.clipflow.core.AudioMode
import com.chandra.clipflow.core.RecorderState
import com.chandra.clipflow.core.RecordingConfig
import com.chandra.clipflow.core.clampTo
import com.chandra.clipflow.data.StorageMonitor
import com.chandra.clipflow.overlay.FaceCam
import com.chandra.clipflow.overlay.FloatingControls
import com.chandra.clipflow.overlay.Watermark
import com.chandra.clipflow.recorder.RecorderEngine
import com.chandra.clipflow.recorder.ScreenRecorder
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Owns one recording session: foreground notification, projection, engine, timer, overlay.
 * State is published to AppContainer so UI never talks to the service directly.
 */
class RecorderService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val container get() = (application as ClipFlowApp).container
    private lateinit var engine: RecorderEngine
    private var overlay: FloatingControls? = null
    private var faceCam: FaceCam? = null
    private var watermark: Watermark? = null
    private var shake: ShakeDetector? = null
    private var saving = false
    private var job: Job? = null
    private var outputUri: Uri? = null

    // Pause-aware clock
    private var accumulatedMs = 0L
    private var resumedAt = 0L
    private var paused = false

    override fun attachBaseContext(base: Context) = super.attachBaseContext(com.chandra.clipflow.core.AppLocale.wrap(base))

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        engine = ScreenRecorder(this)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW)
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> begin(intent)
            ACTION_PAUSE -> pause()
            ACTION_RESUME -> resume()
            ACTION_STOP -> finish()
        }
        return START_NOT_STICKY
    }

    private fun begin(intent: Intent) {
        if (job != null || saving) return
        val code = intent.getIntExtra(EXTRA_CODE, 0)
        val data: Intent? = intent.getParcelableExtra(EXTRA_DATA)
        if (data == null) { stopSelf(); return }

        job = scope.launch {
            // Enforce the plan again here: the UI clamps too, but the service is the last line of defence.
            var config = container.settings.current().clampTo(container.entitlements.current())
            // Never ask the system for something the user has not allowed: it would crash the foreground service.
            if (!granted(Manifest.permission.RECORD_AUDIO)) config = config.copy(audio = AudioMode.NONE)
            if (!granted(Manifest.permission.CAMERA)) config = config.copy(faceCam = false)
            // startForeground MUST precede getMediaProjection on Android 14+.
            goForeground(config, getString(R.string.get_ready), 0)

            for (i in config.countdownSeconds downTo 1) {
                container.publish(RecorderState.Countdown(i))
                updateNotification(getString(R.string.notif_starting, i), false)
                delay(1000)
            }

            val projection = getSystemService(MediaProjectionManager::class.java).getMediaProjection(code, data)
            if (projection == null) { fail("Screen capture permission was not granted"); return@launch }
            val name = "ClipFlow_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".mp4"
            val uri = container.recordings.createPending(name)
            val pfd = uri?.let { contentResolver.openFileDescriptor(it, "rw") }
            if (uri == null || pfd == null) { fail("Couldn't create output file"); return@launch }
            outputUri = uri

            try {
                // Collapse the countdown UI before capture starts so it isn't in the video.
                engine.start(projection, config, pfd)
            } catch (e: Exception) {
                container.recordings.discard(uri); fail(e.message ?: "Recording failed"); return@launch
            }

            accumulatedMs = 0; resumedAt = SystemClock.elapsedRealtime(); paused = false
            if (config.floatingControls) overlay = FloatingControls.showIfAllowed(this@RecorderService, container.recorderState)
            if (Settings.canDrawOverlays(this@RecorderService)) {
                if (config.faceCam) faceCam = FaceCam(this@RecorderService).also { it.show() }
                if (config.watermark) watermark = Watermark(this@RecorderService).also { it.show() }
            }
            if (config.shakeToStop) shake = ShakeDetector(this@RecorderService) { if (elapsed() > 3_000) finish() }.also { it.start() }
            tick(config)
        }
    }

    private suspend fun tick(config: RecordingConfig) {
        var n = 0
        while (true) {
            val elapsed = elapsed()
            // Guards: auto-stop timer, and low storage (checked every ~5 s; StatFs is cheap but not free).
            if (config.autoStopMinutes > 0 && elapsed >= config.autoStopMinutes * 60_000L) {
                finish("Stopped: reached ${config.autoStopMinutes}-minute auto-stop"); return
            }
            if (n++ % 10 == 0 && StorageMonitor.freeBytes() < StorageMonitor.LOW_SPACE_BYTES) {
                finish("Stopped: storage almost full. Your recording was saved."); return
            }
            container.publish(if (paused) RecorderState.Paused(elapsed) else RecorderState.Recording(elapsed))
            updateNotification(formatTime(elapsed) + if (paused) " · " + getString(R.string.notif_paused) else "", paused)
            delay(500)
        }
    }

    private fun granted(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    private fun elapsed() = accumulatedMs + if (paused) 0 else SystemClock.elapsedRealtime() - resumedAt

    private fun pause() {
        if (paused || container.recorderState.value !is RecorderState.Recording) return
        engine.pause(); accumulatedMs = elapsed(); paused = true
    }

    private fun resume() {
        if (!paused) return
        engine.resume(); resumedAt = SystemClock.elapsedRealtime(); paused = false
    }

    private fun dismissOverlays() {
        overlay?.dismiss(); overlay = null
        faceCam?.dismiss(); faceCam = null
        watermark?.dismiss(); watermark = null
        shake?.stop(); shake = null
    }

    /** Ends the session and saves the file. A non-null [reason] is shown to the user as a notice. */
    private fun finish(reason: String? = null) {
        job?.cancel(); job = null
        container.publish(RecorderState.Saving)
        dismissOverlays()
        val uri = outputUri; outputUri = null
        saving = true
        // Finishing can mean copying the whole video (when phone audio was recorded), so keep it off the main thread.
        scope.launch {
            if (uri != null) {
                val ok = withContext(Dispatchers.IO) { engine.stop() }
                if (ok) { container.recordings.publish(uri); container.announceSaved(uri) } else container.recordings.discard(uri)
            }
            saving = false
            container.publish(if (reason != null) RecorderState.Stopped(reason) else RecorderState.Idle)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun fail(msg: String) {
        job = null; outputUri = null
        dismissOverlays()
        container.publish(RecorderState.Failed(msg))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (outputUri != null) { engine.stop().also { ok -> outputUri?.let { if (ok) container.recordings.publish(it) else container.recordings.discard(it) } } }
        dismissOverlays()
        scope.cancel()
        super.onDestroy()
    }

    // ---- notification ----

    private fun goForeground(config: RecordingConfig, text: String, elapsed: Long) {
        var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        // Recording phone audio also goes through AudioRecord, which Android treats as microphone use.
        if (config.audio != AudioMode.NONE) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        if (config.faceCam) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
        androidx.core.app.ServiceCompat.startForeground(this, NOTIF_ID, buildNotification(text, false), type)
    }

    private fun updateNotification(text: String, isPaused: Boolean) {
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification(text, isPaused))
    }

    private fun buildNotification(text: String, isPaused: Boolean): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val b = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
        if (isPaused) b.addAction(0, getString(R.string.resume), action(ACTION_RESUME)) else b.addAction(0, getString(R.string.pause), action(ACTION_PAUSE))
        b.addAction(0, getString(R.string.stop), action(ACTION_STOP))
        return b.build()
    }

    private fun action(a: String) = PendingIntent.getService(
        this, a.hashCode(), Intent(this, RecorderService::class.java).setAction(a), PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        const val ACTION_START = "clipflow.START"
        const val ACTION_PAUSE = "clipflow.PAUSE"
        const val ACTION_RESUME = "clipflow.RESUME"
        const val ACTION_STOP = "clipflow.STOP"
        const val EXTRA_CODE = "code"
        const val EXTRA_DATA = "data"
        private const val CHANNEL = "recording"
        private const val NOTIF_ID = 42

        fun start(ctx: Context, resultCode: Int, data: Intent) = ContextCompat.startForegroundService(
            ctx, Intent(ctx, RecorderService::class.java).setAction(ACTION_START)
                .putExtra(EXTRA_CODE, resultCode).putExtra(EXTRA_DATA, data),
        )

        fun command(ctx: Context, action: String) =
            ctx.startService(Intent(ctx, RecorderService::class.java).setAction(action))

        fun formatTime(ms: Long): String {
            val s = ms / 1000
            return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)
        }
    }
}
