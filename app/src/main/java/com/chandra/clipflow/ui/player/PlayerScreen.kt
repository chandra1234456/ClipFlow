package com.chandra.clipflow.ui.player

import android.content.ContentUris
import android.content.Intent
import android.provider.MediaStore
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.chandra.clipflow.service.RecorderService
import kotlinx.coroutines.delay

/**
 * Full-screen player: black canvas, video centred and fitted, custom Compose controls
 * (back, share, play/pause, +/-10 s, seek bar). Tap the video to show/hide controls;
 * they auto-hide 3 s after playback starts.
 */
@Composable
fun PlayerScreen(id: Long, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val uri = remember(id) { ContentUris.withAppendedId(MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), id) }

    var video by remember { mutableStateOf<VideoView?>(null) }
    var playing by remember { mutableStateOf(false) }
    var position by remember { mutableIntStateOf(0) }
    var totalMs by remember { mutableIntStateOf(0) }
    var controls by remember { mutableStateOf(true) }
    var touchTick by remember { mutableIntStateOf(0) }       // restarts the auto-hide timer
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }

    // Poll playback state (VideoView has no progress callback).
    LaunchedEffect(video) {
        val v = video ?: return@LaunchedEffect
        while (true) {
            if (!dragging) position = v.currentPosition
            playing = v.isPlaying
            delay(250)
        }
    }
    LaunchedEffect(controls, playing, touchTick) {
        if (controls && playing) { delay(3000); controls = false }
    }
    LifecycleResumeEffect(video) { onPauseOrDispose { video?.pause() } }

    fun poke() { touchTick++ }

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { controls = !controls; poke() },
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { c ->
                FrameLayout(c).also { root ->
                    val v = VideoView(c).apply {
                        setVideoURI(uri)
                        setOnPreparedListener { mp -> totalMs = mp.duration; start() }
                        setOnCompletionListener { controls = true }
                    }
                    // Gravity.CENTER keeps the aspect-fitted video centred instead of stuck top-left.
                    root.addView(v, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER))
                    video = v
                }
            },
            onRelease = { video?.stopPlayback() },
        )

        AnimatedVisibility(controls, Modifier.align(Alignment.TopCenter), enter = fadeIn(), exit = fadeOut()) {
            Row(
                Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xB3000000), Color.Transparent)))
                    .statusBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White) }
                Spacer(Modifier.weight(1f))
                IconButton({
                    val send = Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM, uri)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    ctx.startActivity(Intent.createChooser(send, "Share recording"))
                }) { Icon(Icons.Rounded.Share, "Share", tint = Color.White) }
            }
        }

        AnimatedVisibility(controls, Modifier.align(Alignment.BottomCenter), enter = fadeIn(), exit = fadeOut()) {
            Column(
                Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                    .navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val max = totalMs.coerceAtLeast(1).toFloat()
                Slider(
                    value = (if (dragging) dragValue else position.toFloat()).coerceIn(0f, max),
                    onValueChange = { dragging = true; dragValue = it; poke() },
                    onValueChangeFinished = { video?.seekTo(dragValue.toInt()); position = dragValue.toInt(); dragging = false },
                    valueRange = 0f..max,
                )
                Row(Modifier.fillMaxWidth()) {
                    Text(RecorderService.formatTime((if (dragging) dragValue.toInt() else position).toLong()), color = Color.White, style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.weight(1f))
                    Text(RecorderService.formatTime(totalMs.toLong()), color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelMedium)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    IconButton({ video?.let { it.seekTo((it.currentPosition - 10_000).coerceAtLeast(0)) }; poke() }) {
                        Icon(Icons.Rounded.Replay10, "Back 10 seconds", tint = Color.White, modifier = Modifier.size(32.dp))
                    }
                    Box(
                        Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).clickable {
                            video?.let { if (it.isPlaying) it.pause() else it.start() }; poke()
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "Pause" else "Play", tint = Color.White, modifier = Modifier.size(36.dp))
                    }
                    IconButton({ video?.let { it.seekTo((it.currentPosition + 10_000).coerceAtMost(it.duration)) }; poke() }) {
                        Icon(Icons.Rounded.Forward10, "Forward 10 seconds", tint = Color.White, modifier = Modifier.size(32.dp))
                    }
                }
            }
        }
    }
}
