package com.chandra.clipflow.ui.howto

import android.net.Uri
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.chandra.clipflow.R
import com.chandra.clipflow.ui.components.SectionCard

private val steps = listOf(R.string.step1, R.string.step2, R.string.step3, R.string.step4, R.string.step5)
private val features = listOf(R.string.feat1, R.string.feat2, R.string.feat3, R.string.feat4, R.string.feat5, R.string.feat6, R.string.feat7, R.string.feat8, R.string.feat9, R.string.feat10, R.string.feat11, R.string.feat12, R.string.feat13)

/**
 * Settings > How to use: numbered quick-start steps, a bullet list of everything the app can do, and a short
 * sample tutorial video bundled in res/raw (so it plays offline and the app still needs no internet).
 */
@Composable
fun HowToScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) }
            Column {
                Text(stringResource(R.string.howto_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.howto_sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SectionCard(stringResource(R.string.howto_steps_title), icon = Icons.Rounded.Checklist) {
                steps.forEachIndexed { i, res ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                        Box(Modifier.size(26.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                            Text("${i + 1}", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelLarge)
                        }
                        Text(stringResource(res), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            SectionCard(stringResource(R.string.howto_video_title), icon = Icons.Rounded.PlayCircle) {
                Text(stringResource(R.string.howto_video_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TutorialVideo()
            }

            SectionCard(stringResource(R.string.howto_features_title), icon = Icons.Rounded.Stars) {
                features.forEach { res ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.CheckCircle, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(stringResource(res), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

/**
 * Bundled sample clip with our own play/pause + seek bar. (The platform MediaController draws in a separate window
 * and floated over the text below, so it is not used.)
 */
@Composable
private fun TutorialVideo() {
    val ctx = LocalContext.current
    val uri = remember { Uri.parse("android.resource://${ctx.packageName}/${R.raw.tutorial_sample}") }
    val video = remember { androidx.compose.runtime.mutableStateOf<VideoView?>(null) }
    var playing by remember { androidx.compose.runtime.mutableStateOf(false) }
    var pos by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var total by remember { androidx.compose.runtime.mutableIntStateOf(1) }
    var dragging by remember { androidx.compose.runtime.mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(video.value) {
        val v = video.value ?: return@LaunchedEffect
        while (true) {
            playing = v.isPlaying
            if (!dragging) pos = v.currentPosition
            kotlinx.coroutines.delay(250)
        }
    }
    LifecycleResumeEffect(Unit) { onPauseOrDispose { video.value?.pause() } }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
            AndroidView(
                modifier = Modifier.fillMaxWidth(0.62f).aspectRatio(540f / 1170f),
                factory = { c: android.content.Context ->
                    FrameLayout(c).also { root ->
                        val v = VideoView(c).apply {
                            setVideoURI(uri)
                            setOnPreparedListener { mp -> total = mp.duration.coerceAtLeast(1); seekTo(1) }
                            setOnCompletionListener { seekTo(1); playing = false }
                        }
                        root.addView(v, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER))
                        video.value = v
                    }
                },
            )
            // Big play button over the poster frame; tapping anywhere on the video toggles play/pause.
            val toggle = {
                video.value?.let { v -> if (v.isPlaying) v.pause() else v.start(); playing = v.isPlaying }
                Unit
            }
            Box(
                Modifier.fillMaxWidth(0.62f).aspectRatio(540f / 1170f)
                    .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { toggle() },
                contentAlignment = Alignment.Center,
            ) {
                if (!playing) Box(Modifier.size(64.dp).clip(CircleShape).background(Color(0x99000000)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size(40.dp), tint = Color.White)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton({
                val v = video.value ?: return@FilledTonalIconButton
                if (v.isPlaying) v.pause() else v.start()
                playing = v.isPlaying
            }) { Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null) }
            Slider(
                value = pos.toFloat().coerceIn(0f, total.toFloat()),
                onValueChange = { dragging = true; pos = it.toInt() },
                onValueChangeFinished = { video.value?.seekTo(pos); dragging = false },
                valueRange = 0f..total.toFloat(),
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            )
            Text(com.chandra.clipflow.service.RecorderService.formatTime(total.toLong()), style = MaterialTheme.typography.labelMedium)
        }
    }
}
