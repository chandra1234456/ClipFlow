package com.chandra.clipflow.data

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import java.nio.ByteBuffer

enum class MergeResult { OK, MISMATCH, FAILED }

/**
 * Joins clips end to end, in the order given, WITHOUT re-encoding (same technique as [VideoTrimmer]).
 * Clips must share codec and frame size, which is true for recordings made with the same quality settings.
 * If they differ we stop early and say so instead of producing a broken file.
 */
object VideoMerger {
    fun merge(ctx: Context, sources: List<Uri>, dst: Uri): MergeResult {
        if (sources.size < 2) return MergeResult.FAILED
        var muxer: MediaMuxer? = null
        var started = false
        try {
            // Pass 1: every clip must match the first one's video format.
            var first: Triple<String, Int, Int>? = null
            for (u in sources) {
                val ex = MediaExtractor()
                try {
                    ctx.contentResolver.openFileDescriptor(u, "r")?.use { ex.setDataSource(it.fileDescriptor) } ?: return MergeResult.FAILED
                    val f = (0 until ex.trackCount).map { ex.getTrackFormat(it) }.firstOrNull { it.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true } ?: return MergeResult.FAILED
                    val sig = Triple(f.getString(MediaFormat.KEY_MIME)!!, f.getInteger(MediaFormat.KEY_WIDTH), f.getInteger(MediaFormat.KEY_HEIGHT))
                    if (first == null) first = sig else if (first != sig) return MergeResult.MISMATCH
                } finally { ex.release() }
            }

            val rotation = runCatching {
                MediaMetadataRetriever().run {
                    ctx.contentResolver.openFileDescriptor(sources[0], "r")?.use { setDataSource(it.fileDescriptor) }
                    extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull().also { release() }
                }
            }.getOrNull() ?: 0

            ctx.contentResolver.openFileDescriptor(dst, "rw")?.use { out ->
                val m = MediaMuxer(out.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4).also { muxer = it }
                if (rotation != 0) m.setOrientationHint(rotation)

                // Output tracks come from the first clip: one video, plus audio if the first clip has it.
                var vOut = -1; var aOut = -1
                val head = MediaExtractor()
                ctx.contentResolver.openFileDescriptor(sources[0], "r")?.use { head.setDataSource(it.fileDescriptor) }
                for (i in 0 until head.trackCount) {
                    val f = head.getTrackFormat(i); val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                    if (mime.startsWith("video/") && vOut < 0) vOut = m.addTrack(f)
                    else if (mime.startsWith("audio/") && aOut < 0) aOut = m.addTrack(f)
                }
                head.release()
                m.start(); started = true

                val buf = ByteBuffer.allocate(4 * 1024 * 1024)
                val info = MediaCodec.BufferInfo()
                var offsetUs = 0L
                for (u in sources) {
                    val ex = MediaExtractor()
                    ctx.contentResolver.openFileDescriptor(u, "r")?.use { ex.setDataSource(it.fileDescriptor) }
                    val map = HashMap<Int, Int>()
                    var gotV = false; var gotA = false
                    for (i in 0 until ex.trackCount) {
                        val mime = ex.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: continue
                        if (mime.startsWith("video/") && !gotV) { gotV = true; ex.selectTrack(i); map[i] = vOut }
                        else if (mime.startsWith("audio/") && !gotA && aOut >= 0) { gotA = true; ex.selectTrack(i); map[i] = aOut }
                    }
                    var lastUs = 0L
                    while (true) {
                        val size = ex.readSampleData(buf, 0)
                        if (size < 0) break
                        val t = ex.sampleTime
                        val track = map[ex.sampleTrackIndex]
                        if (track != null) {
                            info.set(0, size, offsetUs + t, ex.sampleFlags)
                            m.writeSampleData(track, buf, info)
                            if (t > lastUs) lastUs = t
                        }
                        ex.advance()
                    }
                    ex.release()
                    offsetUs += lastUs + 33_333   // one frame of gap so the next clip starts after this one ends
                }
            } ?: return MergeResult.FAILED
            return MergeResult.OK
        } catch (_: Exception) {
            return MergeResult.FAILED
        } finally {
            runCatching { if (started) muxer?.stop() }
            runCatching { muxer?.release() }
        }
    }
}
