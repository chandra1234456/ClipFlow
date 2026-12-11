package com.chandra.clipflow.ui.settings

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chandra.clipflow.core.*
import com.chandra.clipflow.data.StorageMonitor
import com.chandra.clipflow.ui.AppViewModel
import com.chandra.clipflow.ui.components.ChoiceRow
import com.chandra.clipflow.ui.components.SectionCard
import com.chandra.clipflow.ui.components.SwitchRow
import com.chandra.clipflow.ui.legal.LegalDoc
import com.chandra.clipflow.ui.library.clearThumbnailCache
import com.chandra.clipflow.ui.theme.Amber

/**
 * All user-tunable behaviour, grouped into icon-headed cards (matches the app design).
 * Premium-limited controls (bitrate cap) explain themselves inline.
 */
@Composable
fun SettingsScreen(vm: AppViewModel, onUpgrade: () -> Unit, onOpenLegal: (LegalDoc) -> Unit) {
    val ctx = LocalContext.current
    val config by vm.config.collectAsStateWithLifecycle()
    val plan by vm.plan.collectAsStateWithLifecycle()
    var freeBytes by remember { mutableLongStateOf(StorageMonitor.freeBytes()) }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Rounded.Settings, null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
            Column {
                Text("Settings", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text("Customize your experience", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        if (plan == Plan.PREMIUM) {
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = Amber.copy(alpha = 0.14f)) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Icon(Icons.Rounded.WorkspacePremium, null, tint = Amber, modifier = Modifier.size(32.dp))
                    Column {
                        Text("Premium", fontWeight = FontWeight.Bold)
                        Text("All features unlocked", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // ---- Recording preferences ----
        val maxBitrate = plan.maxBitrateMbps()
        SectionCard("Video Bitrate", icon = Icons.Rounded.Speed) {
            Text("${config.bitrateMbps} Mbps", style = MaterialTheme.typography.titleMedium)
            var draft by remember(config.bitrateMbps) { mutableFloatStateOf(config.bitrateMbps.toFloat()) }
            Slider(draft, { draft = it }, valueRange = 2f..maxBitrate.toFloat(), onValueChangeFinished = { vm.update { it.copy(bitrateMbps = draft.toInt()) } })
            Text(
                if (plan == Plan.PREMIUM) "Higher means sharper video and larger files. 8 Mbps suits 1080p/30."
                else "Free plan goes up to $maxBitrate Mbps. Premium raises this to ${Limits.PREMIUM_MAX_BITRATE_MBPS}.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SectionCard("Countdown", icon = Icons.Rounded.Timer) {
            ChoiceRow(listOf(0, 3, 5, 10), config.countdownSeconds, { if (it == 0) "Off" else "${it}s" }) { s -> vm.update { it.copy(countdownSeconds = s) } }
        }
        SectionCard("Auto-stop Timer", icon = Icons.Rounded.HourglassBottom) {
            ChoiceRow(listOf(0, 5, 15, 30, 60), config.autoStopMinutes, { if (it == 0) "Off" else "${it}m" }) { m -> vm.update { it.copy(autoStopMinutes = m) } }
            Text("Ends and saves the recording automatically. It also stops by itself if storage runs low.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SectionCard("Controls", icon = Icons.Rounded.PictureInPictureAlt) {
            SwitchRow("Floating controls", "Pause and stop from over any app", config.floatingControls) { v -> vm.update { it.copy(floatingControls = v) } }
            SwitchRow("Record entire screen", "Skips Android's app picker (Android 14+). Turn off to record just one app.", config.entireScreenOnly) { v -> vm.update { it.copy(entireScreenOnly = v) } }
        }
        // ---- Storage management ----
        SectionCard("Storage Management", icon = Icons.Rounded.Storage) {
            val total = StorageMonitor.totalBytes().coerceAtLeast(1)
            val used = total - freeBytes
            Row {
                Text("Used Space", Modifier.weight(1f))
                Text("%.1f GB / %.0f GB".format(used / 1e9, total / 1e9), fontWeight = FontWeight.Medium)
            }
            LinearProgressIndicator(progress = { used.toFloat() / total }, Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)), trackColor = MaterialTheme.colorScheme.surfaceContainerHigh)
            FilledTonalButton(
                onClick = { clearThumbnailCache(); freeBytes = StorageMonitor.freeBytes(); Toast.makeText(ctx, "Thumbnails cleared", Toast.LENGTH_SHORT).show() },
                Modifier.fillMaxWidth(),
            ) { Icon(Icons.Rounded.DeleteOutline, null); Spacer(Modifier.width(8.dp)); Text("Clear Thumbnails") }
        }

        SectionCard("Appearance", icon = Icons.Rounded.Palette) {
            ChoiceRow(ThemeMode.entries, config.theme, { it.name.lowercase().replaceFirstChar(Char::uppercase) }) { t -> vm.update { it.copy(theme = t) } }
        }

        SectionCard("Reliability", icon = Icons.Rounded.BatteryChargingFull) {
            Text("Some phones kill long recordings in the background. Set ClipFlow to “Unrestricted” if that happens.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton({ ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }) { Text("Open battery settings") }
        }

        // ---- Support ----
        SectionCard("Support", icon = Icons.Rounded.SupportAgent) {
            LinkRow(Icons.Rounded.Star, "Rate App") { rateApp(ctx) }
            LinkRow(Icons.Rounded.Share, "Share App") { shareApp(ctx) }
            LinkRow(Icons.Rounded.Email, "Send Feedback") { sendFeedback(ctx) }
        }

        // ---- Legal ----
        SectionCard("Legal", icon = Icons.Rounded.Shield) {
            LinkRow(Icons.Rounded.PrivacyTip, "Privacy Policy") { onOpenLegal(LegalDoc.Privacy) }
            LinkRow(Icons.Rounded.Description, "Terms & Conditions") { onOpenLegal(LegalDoc.Terms) }
        }

        // ---- About ----
        SectionCard("About", icon = Icons.Rounded.Info) {
            Text("ClipFlow", fontWeight = FontWeight.SemiBold)
            Text("Version ${appVersion(ctx)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Developer contact: ${AppLinks.FEEDBACK_EMAIL}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "• Apps that block capture (banking, DRM video) record as black.\n" +
                "• Screen-off recording isn't supported by Android.\n" +
                "• The floating pill appears in the video; tap its dot to collapse it.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (plan == Plan.FREE) {
            Box(
                Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(Color(0xFFFFD6E0), Color(0xFFFFC2D1))))
                    .clickable(onClick = onUpgrade),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.WorkspacePremium, null, tint = Color(0xFFB45309))
                    Text("Upgrade to Pro", fontWeight = FontWeight.Bold, color = Color(0xFF8A1B3D))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun LinkRow(icon: ImageVector, title: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
