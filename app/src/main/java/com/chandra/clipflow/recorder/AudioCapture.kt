package com.chandra.clipflow.recorder

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import java.io.File
import java.nio.ByteOrder

/**
 * Records phone ("internal") audio and/or the microphone into an AAC .m4a file.
 *
 * MediaRecorder can only take the microphone, so internal audio needs this separate path: AudioRecord with an
 * [AudioPlaybackCaptureConfiguration] (Android 10+, bound to the MediaProjection), mixed with the mic if asked,
 * encoded by MediaCodec. The file is joined with the screen video afterwards by [Mp4Mux].
 *
 * Timestamps come from the number of samples written, so time spent paused is simply left out, matching
 * how MediaRecorder.pause() treats the video.
 */
class AudioCapture(
    private val projection: MediaProjection,
    private val useMic: Boolean,
    private val useInternal: Boolean,
    private val outFile: File,
) {
    @Volatile private var running = false
    @Volatile var paused = false
    private var thread: Thread? = null
    private var internal: AudioRecord? = null
    private var mic: AudioRecord? = null
    private var codec: MediaCodec? = null
    private var muxer: MediaMuxer? = null
    private var track = -1
    private var muxStarted = false
    private val info = MediaCodec.BufferInfo()

    /** True once at least one audio sample reached the file. */
    @Volatile var hasData = false
        private set

    /** Opens the sources and starts the worker thread. Throws if no source could be opened (caller then records silently). */
    @SuppressLint("MissingPermission")
    fun start() {
        try {
            if (useInternal) {
                val cfg = AudioPlaybackCaptureConfiguration.Builder(projection)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                    .build()
                val fmt = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE)
                    .setChannelMask(AudioFormat.CHANNEL_IN_STEREO).build()
                val size = maxOf(AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_STEREO, AudioFormat.ENCODING_PCM_16BIT), FRAMES * 4 * 4)
                internal = runCatching {
                    AudioRecord.Builder().setAudioPlaybackCaptureConfig(cfg).setAudioFormat(fmt).setBufferSizeInBytes(size).build()
                }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED }
            }
            if (useMic) {
                val size = maxOf(AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT), FRAMES * 2 * 4)
                mic = runCatching {
                    AudioRecord(MediaRecorder.AudioSource.MIC, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, size)
                }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED }
            }
            check(internal != null || mic != null) { "No audio source" }

            val f = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, RATE, 2).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, FRAMES * 4)
            }
            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).also {
                it.configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE); it.start()
            }
            muxer = MediaMuxer(outFile.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            internal?.startRecording(); mic?.startRecording()
            running = true
            thread = Thread(::loop, "clipflow-audio").also { it.start() }
        } catch (t: Throwable) {
            release()
            throw t
        }
    }

    private fun loop() {
        val pcm = ShortArray(FRAMES * 2)        // interleaved stereo
        val micBuf = ShortArray(FRAMES)         // mono
        var frames = 0L
        while (running) {
            // Source 1: phone audio (stereo). Source 2: microphone (mono, copied to both channels).
            val inN = internal?.read(pcm, 0, pcm.size) ?: 0
            if (internal == null || inN < pcm.size) java.util.Arrays.fill(pcm, maxOf(inN, 0), pcm.size, 0)
            mic?.let { m ->
                val n = m.read(micBuf, 0, micBuf.size)
                for (i in 0 until FRAMES) {
                    val s = if (i < n) micBuf[i].toInt() else 0
                    pcm[2 * i] = (pcm[2 * i] + s).coerceIn(-32768, 32767).toShort()
                    pcm[2 * i + 1] = (pcm[2 * i + 1] + s).coerceIn(-32768, 32767).toShort()
                }
            }
            if (paused) continue // keep draining the recorders so they don't overflow, but write nothing
            if (queue(pcm, frames * 1_000_000L / RATE)) frames += FRAMES
            drain(false)
        }
        endOfStream()
    }

    private fun queue(pcm: ShortArray, ptsUs: Long): Boolean {
        val c = codec ?: return false
        repeat(20) {
            val i = c.dequeueInputBuffer(10_000)
            if (i >= 0) {
                val buf = c.getInputBuffer(i) ?: return false
                buf.clear()
                buf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(pcm)
                c.queueInputBuffer(i, 0, pcm.size * 2, ptsUs, 0)
                return true
            }
            drain(false)
        }
        return false
    }

    private fun endOfStream() {
        val c = codec ?: return
        runCatching {
            repeat(20) {
                val i = c.dequeueInputBuffer(10_000)
                if (i >= 0) { c.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); return@runCatching }
                drain(false)
            }
        }
        drain(true)
    }

    private fun drain(eos: Boolean) {
        val c = codec ?: return
        var idle = 0
        while (true) {
            val i = c.dequeueOutputBuffer(info, if (eos) 10_000 else 0)
            when {
                i == MediaCodec.INFO_TRY_AGAIN_LATER -> { if (!eos || ++idle > 200) return }
                i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    if (!muxStarted) { track = muxer!!.addTrack(c.outputFormat); muxer!!.start(); muxStarted = true }
                }
                i >= 0 -> {
                    val buf = c.getOutputBuffer(i)
                    if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) info.size = 0
                    if (buf != null && info.size > 0 && muxStarted) {
                        buf.position(info.offset); buf.limit(info.offset + info.size)
                        muxer!!.writeSampleData(track, buf, info)
                        hasData = true
                    }
                    c.releaseOutputBuffer(i, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                }
            }
        }
    }

    /** Stops capture and closes the file. Safe to call more than once. */
    fun stop() {
        running = false
        runCatching { thread?.join(4000) }
        release()
    }

    private fun release() {
        running = false
        runCatching { internal?.stop() }; runCatching { internal?.release() }
        runCatching { mic?.stop() }; runCatching { mic?.release() }
        runCatching { codec?.stop() }; runCatching { codec?.release() }
        runCatching { if (muxStarted) muxer?.stop() }; runCatching { muxer?.release() }
        internal = null; mic = null; codec = null; muxer = null; muxStarted = false
    }

    private companion object {
        const val RATE = 44_100
        const val FRAMES = 1024
    }
}
