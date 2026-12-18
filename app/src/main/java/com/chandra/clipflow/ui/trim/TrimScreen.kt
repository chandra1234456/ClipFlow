package com.chandra.clipflow.ui.trim

import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Gif
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chandra.clipflow.R
import com.chandra.clipflow.service.RecorderService
import com.chandra.clipflow.ui.LibraryViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Trim editor: a preview, a two-handle range slider, and "Save trimmed copy".
 * The preview plays only the selected range. Saving never touches the original file.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrimScreen(id: Long, vm: LibraryViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refresh() }
    val rec = ui.items.firstOrNull { it.id == id }

    val doneMsg = stringResource(R.string.trim_done)
    val failMsg = stringResource(R.string.trim_fail)

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) }
            Text(stringResource(R.string.trim_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        if (rec == null) {
            Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }

        val total = rec.durationMs.coerceAtLeast(1000L).toFloat()
        var range by remember(rec.id) { mutableStateOf(0f..total) }
        var video by remember { mutableStateOf<VideoView?>(null) }
        var playing by remember { mutableStateOf(false) }
        var saving by remember { mutableStateOf(false) }
        var name by remember(rec.id) { mutableStateOf(rec.name.removeSuffix(".mp4") + "_trim") }
        val lengthMs = (range.endInclusive - range.start).toLong()

        // Preview: seek to the start, play, and stop at the end handle.
        LaunchedEffect(playing, range) {
            val v = video ?: return@LaunchedEffect
            if (!playing) { v.pause(); return@LaunchedEffect }
            if (v.currentPosition < range.start || v.currentPosition >= range.endInclusive) v.seekTo(range.start.toInt())
            v.start()
            while (v.isPlaying && v.currentPosition < range.endInclusive) delay(100)
            v.pause(); playing = false
        }
        LifecycleResumeEffect(video) { onPauseOrDispose { playing = false; video?.pause() } }

        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(20.dp)).background(Color.Black)) {
            AndroidView(modifier = Modifier.fillMaxSize(), factory = { c: android.content.Context ->
                FrameLayout(c).also { root ->
                    val v = VideoView(c).apply {
                        setVideoURI(rec.uri)
                        setOnPreparedListener { seekTo(1) }   // show the first frame
                    }
                    root.addView(v, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER))
                    video = v
                }
            })
        }

        // Readouts
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text(stringResource(R.string.trim_start), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(RecorderService.formatTime(range.start.toLong()), fontWeight = FontWeight.SemiBold)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(stringResource(R.string.trim_end), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(RecorderService.formatTime(range.endInclusive.toLong()), fontWeight = FontWeight.SemiBold)
            }
        }
        RangeSlider(
            value = range, onValueChange = { v -> playing = false; range = v; video?.seekTo(v.start.toInt()) },
            valueRange = 0f..total,
        )
        Text(
            stringResource(R.string.trim_length, RecorderService.formatTime(lengthMs)),
            Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
        )
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.name_label)) }, enabled = !saving)
        Text(stringResource(R.string.gif_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.trim_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        val gifDone = stringResource(R.string.gif_done); val gifFail = stringResource(R.string.gif_fail)
        OutlinedButton(
            onClick = {
                playing = false; saving = true
                scope.launch {
                    val out = vm.gif(rec, range.start.toLong(), range.endInclusive.toLong())
                    saving = false
                    Toast.makeText(ctx, if (out != null) gifDone else gifFail, Toast.LENGTH_SHORT).show()
                    if (out != null) {
                        val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("image/gif")
                            .putExtra(android.content.Intent.EXTRA_STREAM, out).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        ctx.startActivity(android.content.Intent.createChooser(send, null))
                    }
                }
            },
            Modifier.fillMaxWidth().height(48.dp), enabled = !saving && lengthMs >= 500,
        ) { Icon(Icons.Rounded.Gif, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.gif_save)) }
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton({ playing = !playing }, Modifier.weight(1f).height(52.dp), enabled = !saving) {
                Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null)
                Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.trim_preview))
            }
            Button(
                onClick = {
                    playing = false; saving = true
                    scope.launch {
                        val ok = vm.trim(rec, range.start.toLong(), range.endInclusive.toLong(), name)
                        saving = false
                        Toast.makeText(ctx, if (ok) doneMsg else failMsg, Toast.LENGTH_SHORT).show()
                        if (ok) onBack()
                    }
                },
                Modifier.weight(1.6f).height(52.dp),
                enabled = !saving && lengthMs >= 500,
            ) {
                if (saving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                else Icon(Icons.Rounded.ContentCut, null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(if (saving) R.string.trim_saving else R.string.trim_save), fontWeight = FontWeight.Bold)
            }
        }
    }
}
