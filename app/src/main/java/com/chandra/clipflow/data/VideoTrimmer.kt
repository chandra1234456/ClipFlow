package com.chandra.clipflow.data

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import java.nio.ByteBuffer

/**
 * Cuts a clip to [startMs]..[endMs] WITHOUT re-encoding: samples are copied straight from the source into a new MP4.
 * Why: it is fast, lossless and uses almost no battery. Trade-off: video can only start on a keyframe, so the start
 * may be a fraction of a second earlier than requested (the UI says so). The original file is never modified.
 */
object VideoTrimmer {
    fun trim(ctx: Context, src: Uri, dst: Uri, startMs: Long, endMs: Long): Boolean {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var started = false
        try {
            ctx.contentResolver.openFileDescriptor(src, "r")?.use { extractor.setDataSource(it.fileDescriptor) } ?: return false
            val rotation = runCatching {
                MediaMetadataRetriever().run {
                    ctx.contentResolver.openFileDescriptor(src, "r")?.use { setDataSource(it.fileDescriptor) }
                    extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull().also { release() }
                }
            }.getOrNull() ?: 0

            ctx.contentResolver.openFileDescriptor(dst, "rw")?.use { out ->
                muxer = MediaMuxer(out.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                val m = muxer!!
                if (rotation != 0) m.setOrientationHint(rotation)

                // Map source track index -> muxer track index (video and audio only).
                val map = HashMap<Int, Int>()
                var maxInput = 256 * 1024
                for (i in 0 until extractor.trackCount) {
                    val f = extractor.getTrackFormat(i)
                    val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                    if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                        extractor.selectTrack(i)
                        map[i] = m.addTrack(f)
                        if (f.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) maxInput = maxOf(maxInput, f.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                    }
                }
                if (map.isEmpty()) return false

                val startUs = startMs * 1000
                val endUs = endMs * 1000
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                m.start(); started = true

                val buf = ByteBuffer.allocate(maxInput)
                val info = MediaCodec.BufferInfo()
                var baseUs = -1L
                while (true) {
                    val size = extractor.readSampleData(buf, 0)
                    if (size < 0) break
                    val t = extractor.sampleTime
                    if (t > endUs) break
                    if (baseUs < 0) baseUs = t
                    val track = map[extractor.sampleTrackIndex]
                    if (track != null) {
                        info.set(0, size, (t - baseUs).coerceAtLeast(0), extractor.sampleFlags)
                        m.writeSampleData(track, buf, info)
                    }
                    extractor.advance()
                }
            } ?: return false
            return true
        } catch (_: Exception) {
            return false
        } finally {
            runCatching { if (started) muxer?.stop() }
            runCatching { muxer?.release() }
            extractor.release()
        }
    }
}
