package com.chandra.clipflow.ui.record

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chandra.clipflow.R
import com.chandra.clipflow.ui.theme.Amber

/** Shown on the Record screen right after a recording is saved: one tap to WhatsApp, YouTube, Instagram or any app. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShareCard(uri: Uri, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val apps = listOf("WhatsApp" to "com.whatsapp", "YouTube" to "com.google.android.youtube", "Instagram" to "com.instagram.android")
        .filter { ctx.packageManager.getLaunchIntentForPackage(it.second) != null }
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, tint = Amber)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.share_saved), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                IconButton(onDismiss) { Icon(Icons.Rounded.Close, stringResource(R.string.dismiss)) }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton({ send(ctx, uri, null) }) { Text(stringResource(R.string.share_other)) }
                apps.forEach { (name, pkg) -> OutlinedButton({ send(ctx, uri, pkg) }) { Text(name) } }
            }
        }
    }
}

private fun send(ctx: Context, uri: Uri, pkg: String?) {
    val i = Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    if (pkg != null && runCatching { ctx.startActivity(Intent(i).setPackage(pkg)) }.isSuccess) return
    ctx.startActivity(Intent.createChooser(i, null))
}
