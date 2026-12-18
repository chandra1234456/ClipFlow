package com.chandra.clipflow.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume

/** Shrinks a video (re-encodes at a lower size and bitrate) so it is easy to send, for example on WhatsApp. */
@OptIn(UnstableApi::class)
object VideoCompressor {
    /** [shortSide] is the target for the shorter edge of the picture, in pixels. */
    enum class Level(val shortSide: Int, val bitrate: Int) { SMALL(480, 1_200_000), MEDIUM(720, 2_500_000) }

    /** Runs the conversion into [dst]. Returns true on success. Safe to call from any coroutine. */
    suspend fun run(ctx: Context, src: Uri, dst: File, level: Level): Boolean {
        val (w, h) = withContext(Dispatchers.IO) {
            val m = MediaMetadataRetriever()
            try {
                m.setDataSource(ctx, src)
                val vw = m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                val vh = m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                vw to vh
            } catch (t: Throwable) { 0 to 0 } finally { runCatching { m.release() } }
        }
        val videoEffects = buildList {
            val short = minOf(w, h)
            if (short > level.shortSide) {
                val f = level.shortSide.toFloat() / short
                add(Presentation.createForWidthAndHeight(even((w * f).toInt()), even((h * f).toInt()), Presentation.LAYOUT_SCALE_TO_FIT))
            }
        }
        // Transformer must be created and started on a thread with a Looper: the main thread.
        return withContext(Dispatchers.Main) {
            suspendCancellableCoroutine<Boolean> { cont ->
                val encoders = DefaultEncoderFactory.Builder(ctx)
                    .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(level.bitrate).build())
                    .build()
                val transformer = Transformer.Builder(ctx)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .setEncoderFactory(encoders)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) { if (cont.isActive) cont.resume(true) }
                        override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) { if (cont.isActive) cont.resume(false) }
                    })
                    .build()
                cont.invokeOnCancellation { runCatching { transformer.cancel() } }
                val item = EditedMediaItem.Builder(MediaItem.fromUri(src)).setEffects(Effects(emptyList(), videoEffects)).build()
                if (runCatching { transformer.start(item, dst.absolutePath) }.isFailure && cont.isActive) cont.resume(false)
            }
        }
    }

    private fun even(v: Int) = v - (v % 2)
}
