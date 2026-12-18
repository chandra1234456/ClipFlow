package com.chandra.clipflow.recorder

import android.content.Context
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.view.WindowManager
import com.chandra.clipflow.core.AudioMode
import com.chandra.clipflow.core.RecordingConfig
import java.io.File

/**
 * Capture engine. Everything service-agnostic lives here so it can be swapped for a
 * MediaCodec/MediaMuxer pipeline (needed for internal-audio mixing) without touching the service.
 */
interface RecorderEngine {
    fun start(projection: MediaProjection, config: RecordingConfig, output: ParcelFileDescriptor)
    fun pause()
    fun resume()
    /** Finalizes the file. Returns false if the muxer produced an unusable file (e.g. stopped too early). */
    fun stop(): Boolean
}

class ScreenRecorder(private val context: Context) : RecorderEngine {
    private var recorder: MediaRecorder? = null
    private var display: VirtualDisplay? = null
    private var projection: MediaProjection? = null
    private var output: ParcelFileDescriptor? = null

    // Phone-audio path: video-only file + separate AAC file, joined by Mp4Mux when recording stops.
    private var audio: AudioCapture? = null
    private var tmpVideo: File? = null
    private var tmpAudio: File? = null

    override fun start(projection: MediaProjection, config: RecordingConfig, output: ParcelFileDescriptor) {
        this.projection = projection
        this.output = output
        val (w, h, dpi) = captureSize(config)

        @Suppress("DEPRECATION")
        val r = (if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()).apply {
            if (config.audio == AudioMode.MIC) setAudioSource(MediaRecorder.AudioSource.MIC)
            setVideoSource(MediaRecorder.VideoSource.SURFACE)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            if (config.audio.usesInternal) {
                val stamp = System.nanoTime()
                tmpVideo = File(context.cacheDir, "cf_video_$stamp.mp4")
                tmpAudio = File(context.cacheDir, "cf_audio_$stamp.m4a")
                setOutputFile(tmpVideo!!.absolutePath)
            } else setOutputFile(output.fileDescriptor)
            setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            if (config.audio == AudioMode.MIC) {
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128_000)
                setAudioSamplingRate(44_100)
            }
            setVideoSize(w, h)
            setVideoFrameRate(config.fps.value)
            setVideoEncodingBitRate(config.bitrateMbps * 1_000_000)
            prepare()
        }
        recorder = r

        // Android 14+: a callback must be registered before creating the VirtualDisplay.
        projection.registerCallback(object : MediaProjection.Callback() {}, Handler(Looper.getMainLooper()))
        display = projection.createVirtualDisplay(
            "ClipFlow", w, h, dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, null,
        )
        if (config.audio.usesInternal) {
            // If audio can't be opened the recording still works, just without sound.
            val a = AudioCapture(projection, config.audio.usesMic, true, tmpAudio!!)
            audio = if (runCatching { a.start() }.isSuccess) a else null
        }
        r.start()
    }

    override fun pause() { recorder?.pause(); audio?.paused = true }
    override fun resume() { recorder?.resume(); audio?.paused = false }

    override fun stop(): Boolean {
        var ok = runCatching { recorder?.stop() }.isSuccess
        runCatching { recorder?.release() }
        audio?.stop()
        runCatching { display?.release() }
        runCatching { projection?.stop() }
        val video = tmpVideo
        if (video != null) {
            // Join picture and sound into the real output file.
            ok = ok && output?.let { Mp4Mux.merge(video, tmpAudio?.takeIf { audio?.hasData == true }, it.fileDescriptor) } == true
            video.delete(); tmpAudio?.delete()
        }
        runCatching { output?.close() }
        recorder = null; display = null; projection = null; output = null
        audio = null; tmpVideo = null; tmpAudio = null
        return ok
    }

    private data class Size3(val w: Int, val h: Int, val dpi: Int)

    @Suppress("DEPRECATION")
    private fun captureSize(config: RecordingConfig): Size3 {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val (rw, rh) = if (Build.VERSION.SDK_INT >= 30) {
            wm.maximumWindowMetrics.bounds.let { it.width() to it.height() }
        } else {
            android.util.DisplayMetrics().also { wm.defaultDisplay.getRealMetrics(it) }.let { it.widthPixels to it.heightPixels }
        }
        val currentPortrait = context.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT
        val short = minOf(rw, rh)
        val long = maxOf(rw, rh)
        val targetShort = minOf(short, config.resolution.height)
        val targetLong = even((long.toFloat() * targetShort / short).toInt())
        val ts = even(targetShort)
        val (w, h) = if (currentPortrait) ts to targetLong else targetLong to ts
        return Size3(w, h, context.resources.displayMetrics.densityDpi)
    }

    private fun even(v: Int) = v - (v % 2)
}
