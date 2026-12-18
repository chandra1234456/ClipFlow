package com.chandra.clipflow.ui.record

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.chandra.clipflow.R
import com.chandra.clipflow.ui.components.label
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chandra.clipflow.core.*
import com.chandra.clipflow.data.StorageMonitor
import com.chandra.clipflow.service.CaptureConsentActivity
import com.chandra.clipflow.service.RecorderService
import com.chandra.clipflow.ui.AppViewModel
import com.chandra.clipflow.ui.components.ChoiceRow
import com.chandra.clipflow.ui.components.ProBadge
import com.chandra.clipflow.ui.components.SectionCard
import com.chandra.clipflow.ui.components.SwitchRow
import com.chandra.clipflow.ui.theme.Amber
import com.chandra.clipflow.ui.theme.Purple
import com.chandra.clipflow.ui.theme.Rec
import com.chandra.clipflow.ui.theme.Violet
import com.chandra.clipflow.ui.theme.RecDeep

/**
 * Home screen. Idle: hero button + storage + quality + audio.
 * Active: hero shows countdown/timer with pause + stop, everything else hides to stay focused.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun RecordScreen(vm: AppViewModel, onOpenLibrary: () -> Unit, onUpgrade: () -> Unit) {
    val ctx = LocalContext.current
    val state by vm.state.collectAsStateWithLifecycle()
    val config by vm.config.collectAsStateWithLifecycle()
    val plan by vm.plan.collectAsStateWithLifecycle()
    val saved by vm.lastSaved.collectAsStateWithLifecycle()

    var canOverlay by remember { mutableStateOf(Settings.canDrawOverlays(ctx)) }
    var freeBytes by remember { mutableLongStateOf(StorageMonitor.freeBytes()) }
    LifecycleResumeEffect(Unit) {
        canOverlay = Settings.canDrawOverlays(ctx)
        freeBytes = StorageMonitor.freeBytes()
        onPauseOrDispose {}
    }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(Purple, Violet))),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.PlayArrow, null, Modifier.size(26.dp), tint = Color.White) }
            Spacer(Modifier.width(10.dp))
            Text("ClipFlow", fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (!Monetization.ENABLED) Unit
            else if (plan == Plan.FREE) ProBadge(onClick = onUpgrade)
            else Text(stringResource(R.string.premium_title), style = MaterialTheme.typography.labelLarge, color = Amber)
        }

        Hero(
            state,
            onStart = { ctx.startActivity(CaptureConsentActivity.intent(ctx)) },
            onPause = { RecorderService.command(ctx, RecorderService.ACTION_PAUSE) },
            onResume = { RecorderService.command(ctx, RecorderService.ACTION_RESUME) },
            onStop = { RecorderService.command(ctx, RecorderService.ACTION_STOP) },
        )

        (state as? RecorderState.Failed)?.let { Notice(it.message, error = true) }
        (state as? RecorderState.Stopped)?.let { Notice(it.reason, error = false) }

        if (!state.isActive) {
            saved?.let { ShareCard(it, onDismiss = { vm.dismissSaved() }) }
            TipsCard(vm)
            StorageCard(freeBytes, config)

            SectionCard(stringResource(R.string.card_quality), icon = Icons.Rounded.HighQuality) {
                ChoiceRow(Resolution.entries, config.resolution, { it.label }, locked = { !plan.allows(it) }, onLocked = onUpgrade) { r -> vm.update { it.copy(resolution = r) } }
                ChoiceRow(Fps.entries, config.fps, { "${it.value} fps" }, locked = { !plan.allows(it) }, onLocked = onUpgrade) { f -> vm.update { it.copy(fps = f) } }
            }
            SectionCard(stringResource(R.string.card_audio), icon = Icons.Rounded.Mic) {
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AudioMode.entries.forEach { m ->
                        FilterChip(selected = config.audio == m, onClick = { vm.update { it.copy(audio = m) } }, label = { Text(m.label()) })
                    }
                }
                Text(
                    stringResource(R.string.audio_note),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SectionCard(stringResource(R.string.extras_title), icon = Icons.Rounded.AutoAwesome) {
                SwitchRow(stringResource(R.string.extra_facecam), stringResource(R.string.extra_facecam_desc), config.faceCam) { v -> vm.update { it.copy(faceCam = v) } }
                SwitchRow(stringResource(R.string.extra_watermark), stringResource(R.string.extra_watermark_desc), config.watermark) { v -> vm.update { it.copy(watermark = v) } }
                SwitchRow(stringResource(R.string.extra_shake), stringResource(R.string.extra_shake_desc), config.shakeToStop) { v -> vm.update { it.copy(shakeToStop = v) } }
                TextButton(onClick = {
                    runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        .onFailure { android.widget.Toast.makeText(ctx, R.string.extra_taps_hint, android.widget.Toast.LENGTH_LONG).show() }
                }) { Text(stringResource(R.string.extra_taps)) }
                Text(stringResource(R.string.extra_taps_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if ((config.floatingControls || config.faceCam || config.watermark) && !canOverlay) {
                Surface(
                    Modifier.fillMaxWidth().clickable {
                        ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
                    },
                    shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Rounded.PictureInPictureAlt, null, tint = Amber)
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.overlay_title), fontWeight = FontWeight.SemiBold)
                            Text(stringResource(R.string.overlay_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Rounded.ChevronRight, null)
                    }
                }
            }
            FilledTonalButton(onClick = onOpenLibrary, Modifier.fillMaxWidth().height(52.dp)) {
                Text(stringResource(R.string.view_recordings), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Rounded.ArrowForward, null, Modifier.size(18.dp))
            }
        }
    }
}

/** Free space bar + estimated recording time at the current settings. Turns amber when space is tight. */
@Composable
private fun StorageCard(freeBytes: Long, config: RecordingConfig) {
    val total = StorageMonitor.totalBytes().coerceAtLeast(1)
    val used = 1f - freeBytes.toFloat() / total
    val low = freeBytes < 1L * 1024 * 1024 * 1024
    val mins = StorageMonitor.minutesLeft(freeBytes, config)
    SectionCard(stringResource(R.string.card_storage), icon = Icons.Rounded.Storage) {
        LinearProgressIndicator(progress = { used }, Modifier.fillMaxWidth().height(8.dp).clip(CircleShape), color = if (low) Amber else MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surfaceContainerHigh)
        Text(stringResource(R.string.storage_summary, freeBytes / 1e9, formatMinutes(mins), config.resolution.label, config.fps.value), style = MaterialTheme.typography.bodyMedium)
        if (low) Text(stringResource(R.string.storage_low), style = MaterialTheme.typography.bodySmall, color = Amber)
    }
}

@Composable
private fun formatMinutes(m: Long) = if (m >= 120) stringResource(R.string.time_hours, m / 60) else stringResource(R.string.time_minutes, m)

@Composable
private fun Notice(text: String, error: Boolean) {
    Surface(shape = RoundedCornerShape(16.dp), color = if (error) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh) {
        Text(text, Modifier.padding(14.dp), color = if (error) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun Hero(state: RecorderState, onStart: () -> Unit, onPause: () -> Unit, onResume: () -> Unit, onStop: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp)) {
        val pulse = rememberInfiniteTransition(label = "pulse")
        val ring by pulse.animateFloat(1f, 1.35f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "ring")
        val ringAlpha by pulse.animateFloat(0.45f, 0f, infiniteRepeatable(tween(1400), RepeatMode.Restart), label = "ringAlpha")
        val recording = state is RecorderState.Recording
        // Scale the hero with screen width: compact on small phones, capped on tablets.
        val hero = (LocalConfiguration.current.screenWidthDp * 0.4f).coerceIn(110f, 170f).dp

        Box(Modifier.size(hero * 1.33f), contentAlignment = Alignment.Center) {
            Box(Modifier.size(hero * 1.25f).clip(CircleShape).background(Rec.copy(alpha = 0.12f)))
            if (recording) Box(Modifier.size(hero).scale(ring).clip(CircleShape).background(Rec.copy(alpha = ringAlpha)))
            Box(
                Modifier.size(hero).clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Rec, RecDeep)))
                    .clickable(enabled = !state.isActive && state !is RecorderState.Saving, onClick = onStart),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(state::class, label = "hero") {
                    when (state) {
                        is RecorderState.Countdown -> Text("${state.remaining}", fontSize = 64.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        is RecorderState.Recording, is RecorderState.Paused -> Icon(Icons.Rounded.Videocam, null, Modifier.size(56.dp), tint = Color.White)
                        is RecorderState.Saving -> CircularProgressIndicator(color = Color.White)
                        else -> Icon(Icons.Rounded.FiberManualRecord, null, Modifier.size(72.dp), tint = Color.White)
                    }
                }
            }
        }

        val elapsed = (state as? RecorderState.Recording)?.elapsedMs ?: (state as? RecorderState.Paused)?.elapsedMs
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            when {
                elapsed != null -> RecorderService.formatTime(elapsed)
                state is RecorderState.Countdown -> stringResource(R.string.get_ready)
                state is RecorderState.Saving -> stringResource(R.string.saving)
                else -> stringResource(R.string.tap_to_record)
            },
            fontSize = if (elapsed != null) 44.sp else 18.sp, fontWeight = FontWeight.SemiBold,
            color = if (state is RecorderState.Paused) Amber else MaterialTheme.colorScheme.onBackground,
        )
        if (elapsed == null && (state is RecorderState.Idle || state is RecorderState.Failed || state is RecorderState.Stopped)) {
            Text(stringResource(R.string.app_tagline), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        }

        AnimatedVisibility(state is RecorderState.Recording || state is RecorderState.Paused) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                val paused = state is RecorderState.Paused
                FilledTonalButton(onClick = if (paused) onResume else onPause, contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp)) {
                    Icon(if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, null); Spacer(Modifier.width(8.dp)); Text(stringResource(if (paused) R.string.resume else R.string.pause))
                }
                Button(onClick = onStop, colors = ButtonDefaults.buttonColors(containerColor = Rec), contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp)) {
                    Icon(Icons.Rounded.Stop, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.stop))
                }
            }
        }
    }
}
