package com.chandra.clipflow.recorder

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.io.FileDescriptor
import java.nio.ByteBuffer

/** Joins a video-only MP4 and an optional audio file into one MP4 without re-encoding (samples are copied). */
object Mp4Mux {
    private fun MediaExtractor.firstTrack(prefix: String): Int? =
        (0 until trackCount).firstOrNull { getTrackFormat(it).getString(MediaFormat.KEY_MIME).orEmpty().startsWith(prefix) }

    /** [out] must be opened read+write ("rw") because MediaMuxer seeks in it. */
    fun merge(video: File, audio: File?, out: FileDescriptor): Boolean {
        val ve = MediaExtractor()
        val ae = MediaExtractor()
        var muxer: MediaMuxer? = null
        var started = false
        return try {
            ve.setDataSource(video.path)
            val vi = ve.firstTrack("video/") ?: return false
            ve.selectTrack(vi)
            val vFormat = ve.getTrackFormat(vi)
            val videoUs = if (vFormat.containsKey(MediaFormat.KEY_DURATION)) vFormat.getLong(MediaFormat.KEY_DURATION) else Long.MAX_VALUE
            val m = MediaMuxer(out, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = m
            val vOut = m.addTrack(vFormat)

            var aOut = -1
            var haveAudio = false
            if (audio != null && audio.exists() && audio.length() > 0) {
                ae.setDataSource(audio.path)
                val ai = ae.firstTrack("audio/")
                if (ai != null) { ae.selectTrack(ai); aOut = m.addTrack(ae.getTrackFormat(ai)); haveAudio = true }
            }
            m.start(); started = true

            val buf = ByteBuffer.allocate(4 * 1024 * 1024)
            val info = MediaCodec.BufferInfo()
            while (true) {
                val vt = ve.sampleTime
                var at = if (haveAudio) ae.sampleTime else -1L
                if (at > videoUs) at = -1L // never let audio run past the end of the picture
                if (vt < 0 && at < 0) break
                val useVideo = vt >= 0 && (at < 0 || vt <= at)
                val ex = if (useVideo) ve else ae
                val size = ex.readSampleData(buf, 0)
                if (size < 0) { if (useVideo) break else { haveAudio = false; continue } }
                val flags = if (ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                info.set(0, size, ex.sampleTime, flags)
                m.writeSampleData(if (useVideo) vOut else aOut, buf, info)
                ex.advance()
            }
            true
        } catch (t: Throwable) {
            false
        } finally {
            runCatching { if (started) muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { ve.release() }
            runCatching { ae.release() }
        }
    }
}
