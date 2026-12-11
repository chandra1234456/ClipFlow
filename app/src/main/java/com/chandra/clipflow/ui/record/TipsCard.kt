package com.chandra.clipflow.ui.record

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chandra.clipflow.R
import com.chandra.clipflow.ui.AppViewModel
import com.chandra.clipflow.ui.components.SectionCard
import com.chandra.clipflow.ui.theme.Amber

/**
 * "Before you record" checklist for first-time users. Shows live permission status with an Allow button,
 * plus the two things that most often surprise people: protected apps recording black, and private
 * notifications appearing in the video. Stays until dismissed with "Got it".
 */
@Composable
fun TipsCard(vm: AppViewModel) {
    val dismissed by vm.tipsDismissed.collectAsStateWithLifecycle()
    if (dismissed) return
    val ctx = LocalContext.current

    fun has(p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED
    var mic by remember { mutableStateOf(has(Manifest.permission.RECORD_AUDIO)) }
    var notif by remember { mutableStateOf(Build.VERSION.SDK_INT < 33 || has(Manifest.permission.POST_NOTIFICATIONS)) }
    var overlay by remember { mutableStateOf(Settings.canDrawOverlays(ctx)) }
    LifecycleResumeEffect(Unit) {
        mic = has(Manifest.permission.RECORD_AUDIO)
        notif = Build.VERSION.SDK_INT < 33 || has(Manifest.permission.POST_NOTIFICATIONS)
        overlay = Settings.canDrawOverlays(ctx)
        onPauseOrDispose {}
    }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { mic = it }
    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notif = it }

    SectionCard(stringResource(R.string.tips_title), icon = Icons.Rounded.Checklist) {
        CheckRow(stringResource(R.string.tip_mic), mic) { askMic.launch(Manifest.permission.RECORD_AUDIO) }
        CheckRow(stringResource(R.string.tip_notif), notif) { if (Build.VERSION.SDK_INT >= 33) askNotif.launch(Manifest.permission.POST_NOTIFICATIONS) }
        CheckRow(stringResource(R.string.tip_overlay), overlay) {
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
        }
        NoteRow(Icons.Rounded.Block, stringResource(R.string.tip_protected))
        NoteRow(Icons.Rounded.DoNotDisturbOn, stringResource(R.string.tip_dnd))
        TextButton({ vm.dismissTips() }, Modifier.align(Alignment.End)) { Text(stringResource(R.string.tip_dismiss)) }
    }
}

@Composable
private fun CheckRow(label: String, done: Boolean, onAllow: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(
            if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
            tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        if (!done) FilledTonalButton(onAllow, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) { Text(stringResource(R.string.tip_allow)) }
    }
}

@Composable
private fun NoteRow(icon: ImageVector, text: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, null, tint = Amber)
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
