package com.chandra.clipflow.ui.record

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chandra.clipflow.core.AudioMode
import com.chandra.clipflow.core.RecordingConfig
import com.chandra.clipflow.ui.theme.Rec
import com.chandra.clipflow.ui.theme.RecDeep

/**
 * Friendly sheet shown BEFORE Android's own "Share your screen?" prompt.
 * The system prompt itself can't be restyled (it is drawn by Android), so we prepare the user for it:
 * what will be recorded, how to stop, and where the video goes. Shown once, until the first recording.
 */
@Composable
fun ConsentIntro(config: RecordingConfig, onContinue: () -> Unit, onCancel: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable(onClick = onCancel),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            Modifier.fillMaxWidth().widthIn(max = 560.dp).clickable(enabled = false) {},
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(Modifier.navigationBarsPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(56.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Rec, RecDeep))), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.Icon(Icons.Rounded.FiberManualRecord, null, Modifier.size(30.dp), tint = Color.White)
                }
                Text("Ready to record?", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(
                        "${config.resolution.label} · ${config.fps.value} fps · ${if (config.audio == AudioMode.MIC) "Microphone" else "No audio"}",
                        Modifier.padding(horizontal = 14.dp, vertical = 6.dp), style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Tip(Icons.Rounded.Visibility, "Android will ask you to confirm. Everything on screen is recorded, including notifications, so consider Do Not Disturb.")
                    Tip(Icons.Rounded.NotificationsActive, "Pause or stop any time from the notification, the floating pill or the Quick Settings tile.")
                    Tip(Icons.Rounded.Lock, "Your video stays on this phone in Movies/ClipFlow. Nothing is uploaded.")
                }
                Button(onContinue, Modifier.fillMaxWidth().height(52.dp)) { Text("Continue", fontWeight = FontWeight.Bold) }
                TextButton(onCancel) { Text("Not now") }
            }
        }
    }
}

@Composable
private fun Tip(icon: ImageVector, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        androidx.compose.material3.Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
