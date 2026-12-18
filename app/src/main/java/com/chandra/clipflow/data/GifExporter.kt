package com.chandra.clipflow.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Turns a piece of a recording into an animated GIF, saved to Pictures/ClipFlow. No library: frames are read with
 * MediaMetadataRetriever, reduced to a fixed 216-colour palette with a light ordered dither, and LZW-encoded here.
 * Kept short (12 s) and small (320 px wide, 10 fps) so the file is easy to share.
 */
object GifExporter {
    const val MAX_MS = 12_000L
    private const val FPS = 10
    private const val WIDTH = 320
    private val BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)

    /** Returns the saved GIF, or null on failure (the partial file is removed). */
    suspend fun export(ctx: Context, src: Uri, startMs: Long, endMs: Long): Uri? = withContext(Dispatchers.IO) {
        val mmr = MediaMetadataRetriever()
        var dst: Uri? = null
        try {
            mmr.setDataSource(ctx, src)
            val vw = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: return@withContext null
            val vh = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: return@withContext null
            val rot = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val (sw, sh) = if (rot == 90 || rot == 270) vh to vw else vw to vh
            val w = minOf(WIDTH, sw)
            val h = (sh.toLong() * w / sw).toInt().coerceAtLeast(2)
            val end = minOf(endMs, startMs + MAX_MS)

            val name = "ClipFlow_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".gif"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/gif")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ClipFlow")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = ctx.contentResolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values) ?: return@withContext null
            dst = uri
            val ok = ctx.contentResolver.openOutputStream(uri)?.buffered()?.use { out ->
                writeGif(out, mmr, w, h, startMs, end)
            } ?: false
            if (!ok) { ctx.contentResolver.delete(uri, null, null); return@withContext null }
            ctx.contentResolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            uri
        } catch (t: Throwable) {
            dst?.let { runCatching { ctx.contentResolver.delete(it, null, null) } }
            null
        } finally {
            runCatching { mmr.release() }
        }
    }

    private fun writeGif(out: OutputStream, mmr: MediaMetadataRetriever, w: Int, h: Int, startMs: Long, endMs: Long): Boolean {
        out.write("GIF89a".toByteArray())
        out.write(le(w)); out.write(le(h))
        out.write(byteArrayOf(0xF7.toByte(), 0, 0))                       // global palette of 256 colours
        out.write(palette())
        out.write(byteArrayOf(0x21, 0xFF.toByte(), 0x0B) + "NETSCAPE2.0".toByteArray() + byteArrayOf(3, 1, 0, 0, 0)) // loop forever

        val stepMs = 1000L / FPS
        var t = startMs
        var frames = 0
        while (t < endMs) {
            val bmp = mmr.getScaledFrameAtTime(t * 1000, MediaMetadataRetriever.OPTION_CLOSEST, w, h) ?: break
            val px = quantize(bmp, w, h)
            bmp.recycle()
            out.write(byteArrayOf(0x21, 0xF9.toByte(), 4, 0x04, (100 / FPS).toByte(), 0, 0, 0)) // delay in 1/100 s
            out.write(byteArrayOf(0x2C)); out.write(le(0)); out.write(le(0)); out.write(le(w)); out.write(le(h)); out.write(byteArrayOf(0))
            val lzw = ByteArrayOutputStream(); Lzw(lzw).encode(px)
            out.write(lzw.toByteArray())
            frames++; t += stepMs
        }
        out.write(byteArrayOf(0x3B))
        return frames > 0
    }

    private fun le(v: Int) = byteArrayOf((v and 0xFF).toByte(), (v shr 8 and 0xFF).toByte())

    private fun palette(): ByteArray {
        val p = ByteArray(768)
        for (r in 0..5) for (g in 0..5) for (b in 0..5) {
            val i = (r * 36 + g * 6 + b) * 3
            p[i] = (r * 51).toByte(); p[i + 1] = (g * 51).toByte(); p[i + 2] = (b * 51).toByte()
        }
        return p
    }

    private fun quantize(bmp: Bitmap, w: Int, h: Int): ByteArray {
        val src = if (bmp.width == w && bmp.height == h) bmp else Bitmap.createScaledBitmap(bmp, w, h, true)
        val px = IntArray(w * h); src.getPixels(px, 0, w, 0, 0, w, h)
        val out = ByteArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val c = px[y * w + x]
            val off = ((BAYER[(y and 3) * 4 + (x and 3)] + 0.5f) / 16f - 0.5f) * 51f
            val r = (((c shr 16 and 255) + off).coerceIn(0f, 255f) / 51f + 0.5f).toInt().coerceAtMost(5)
            val g = (((c shr 8 and 255) + off).coerceIn(0f, 255f) / 51f + 0.5f).toInt().coerceAtMost(5)
            val b = (((c and 255) + off).coerceIn(0f, 255f) / 51f + 0.5f).toInt().coerceAtMost(5)
            out[y * w + x] = (r * 36 + g * 6 + b).toByte()
        }
        if (src !== bmp) src.recycle()
        return out
    }

    /** GIF-flavoured LZW with 8-bit pixels, written as 255-byte sub-blocks. */
    private class Lzw(private val out: ByteArrayOutputStream) {
        private val clear = 256
        private val eof = 257
        private var nBits = 9
        private var maxCode = (1 shl 9) - 1
        private var free = 258
        private var cur = 0
        private var curBits = 0
        private val block = ByteArray(255)
        private var blockLen = 0
        private val dict = HashMap<Int, Int>()
        private var clearFlag = false

        fun encode(px: ByteArray) {
            out.write(8) // minimum code size
            var ent = px[0].toInt() and 0xFF
            output(clear)
            for (i in 1 until px.size) {
                val c = px[i].toInt() and 0xFF
                val key = (ent shl 8) or c
                val code = dict[key]
                if (code != null) { ent = code; continue }
                output(ent)
                ent = c
                if (free < 4096) { dict[key] = free++ }
                else { dict.clear(); free = clear + 2; clearFlag = true; output(clear) }
            }
            output(ent); output(eof)
            if (curBits > 0) writeByte(cur and 0xFF)
            if (blockLen > 0) { out.write(blockLen); out.write(block, 0, blockLen) }
            out.write(0)
        }

        private fun output(code: Int) {
            cur = cur or (code shl curBits); curBits += nBits
            while (curBits >= 8) { writeByte(cur and 0xFF); cur = cur ushr 8; curBits -= 8 }
            if (free > maxCode || clearFlag) {
                if (clearFlag) { nBits = 9; maxCode = (1 shl 9) - 1; clearFlag = false }
                else { nBits++; maxCode = if (nBits == 12) 4096 else (1 shl nBits) - 1 }
            }
        }

        private fun writeByte(b: Int) {
            block[blockLen++] = b.toByte()
            if (blockLen == 255) { out.write(255); out.write(block, 0, 255); blockLen = 0 }
        }
    }
}
