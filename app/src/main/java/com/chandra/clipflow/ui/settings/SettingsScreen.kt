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
import androidx.compose.ui.res.stringResource
import com.chandra.clipflow.R
import com.chandra.clipflow.ui.components.label
import com.chandra.clipflow.ui.theme.family
import com.chandra.clipflow.service.ScreenshotService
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
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: AppViewModel, onUpgrade: () -> Unit, onOpenLegal: (LegalDoc) -> Unit, onHowTo: () -> Unit) {
    val ctx = LocalContext.current
    val config by vm.config.collectAsStateWithLifecycle()
    val plan by vm.plan.collectAsStateWithLifecycle()
    var freeBytes by remember { mutableLongStateOf(StorageMonitor.freeBytes()) }
    var shotEnabled by remember { mutableStateOf(ScreenshotService.isEnabled(ctx)) }
    var showShotDisclosure by remember { mutableStateOf(false) }
    var areaMode by remember { mutableStateOf(ScreenshotService.isAreaMode(ctx)) }
    if (showShotDisclosure) AlertDialog(
        onDismissRequest = { showShotDisclosure = false },
        title = { Text(stringResource(R.string.shot_disc_title)) },
        text = { Text(stringResource(R.string.shot_disc_body)) },
        confirmButton = { TextButton({ showShotDisclosure = false; ScreenshotService.openSettings(ctx) }) { Text(stringResource(R.string.shot_disc_ok)) } },
        dismissButton = { TextButton({ showShotDisclosure = false }) { Text(stringResource(R.string.shot_disc_no)) } },
    )
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { shotEnabled = ScreenshotService.isEnabled(ctx); onPauseOrDispose {} }
    val thumbsCleared = stringResource(R.string.thumbs_cleared)
    val offLabel = stringResource(R.string.off)

    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Rounded.Settings, null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
            Column {
                Text(stringResource(R.string.settings_title), fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.settings_sub), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        if (Monetization.ENABLED && plan == Plan.PREMIUM) {
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = Amber.copy(alpha = 0.14f)) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Icon(Icons.Rounded.WorkspacePremium, null, tint = Amber, modifier = Modifier.size(32.dp))
                    Column {
                        Text(stringResource(R.string.premium_title), fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.premium_sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // ---- Recording preferences ----
        val maxBitrate = plan.maxBitrateMbps()
        SectionCard(stringResource(R.string.bitrate_title), icon = Icons.Rounded.Speed) {
            Text("${config.bitrateMbps} Mbps", style = MaterialTheme.typography.titleMedium)
            var draft by remember(config.bitrateMbps) { mutableFloatStateOf(config.bitrateMbps.toFloat()) }
            Slider(draft, { draft = it }, valueRange = 2f..maxBitrate.toFloat(), onValueChangeFinished = { vm.update { it.copy(bitrateMbps = draft.toInt()) } })
            Text(
                if (plan == Plan.PREMIUM) stringResource(R.string.bitrate_help_premium)
                else stringResource(R.string.bitrate_help_free, maxBitrate, Limits.PREMIUM_MAX_BITRATE_MBPS),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SectionCard(stringResource(R.string.countdown_title), icon = Icons.Rounded.Timer) {
            ChoiceRow(listOf(0, 3, 5, 10), config.countdownSeconds, { if (it == 0) offLabel else "${it}s" }) { s -> vm.update { it.copy(countdownSeconds = s) } }
        }
        SectionCard(stringResource(R.string.autostop_title), icon = Icons.Rounded.HourglassBottom) {
            ChoiceRow(listOf(0, 5, 15, 30, 60), config.autoStopMinutes, { if (it == 0) offLabel else "${it}m" }) { m -> vm.update { it.copy(autoStopMinutes = m) } }
            Text(stringResource(R.string.autostop_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SectionCard(stringResource(R.string.controls_title), icon = Icons.Rounded.PictureInPictureAlt) {
            SwitchRow(stringResource(R.string.floating_title), stringResource(R.string.floating_sub), config.floatingControls) { v -> vm.update { it.copy(floatingControls = v) } }
            SwitchRow(stringResource(R.string.entire_title), stringResource(R.string.entire_sub), config.entireScreenOnly) { v -> vm.update { it.copy(entireScreenOnly = v) } }
        }
        // ---- Storage management ----
        SectionCard(stringResource(R.string.storage_mgmt), icon = Icons.Rounded.Storage) {
            val total = StorageMonitor.totalBytes().coerceAtLeast(1)
            val used = total - freeBytes
            Row {
                Text(stringResource(R.string.used_space), Modifier.weight(1f))
                Text("%.1f GB / %.0f GB".format(used / 1e9, total / 1e9), fontWeight = FontWeight.Medium)
            }
            LinearProgressIndicator(progress = { used.toFloat() / total }, Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)), trackColor = MaterialTheme.colorScheme.surfaceContainerHigh)
            FilledTonalButton(
                onClick = { clearThumbnailCache(); freeBytes = StorageMonitor.freeBytes(); Toast.makeText(ctx, thumbsCleared, Toast.LENGTH_SHORT).show() },
                Modifier.fillMaxWidth(),
            ) { Icon(Icons.Rounded.DeleteOutline, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.clear_thumbs)) }
        }

        SectionCard(stringResource(R.string.appearance_title), icon = Icons.Rounded.Palette) {
            ChoiceRow(ThemeMode.entries, config.theme, { it.label() }) { t -> vm.update { it.copy(theme = t) } }
        }

        SectionCard(stringResource(R.string.font_title), icon = Icons.Rounded.TextFields) {
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppFont.entries.forEach { f ->
                    FilterChip(
                        config.font == f, { vm.update { it.copy(font = f) } },
                        {
                            // Each chip is drawn in its own font so users can compare at a glance.
                            Text(if (f == AppFont.SYSTEM) stringResource(R.string.theme_system) else f.displayName, fontFamily = f.family())
                        },
                    )
                }
            }
            Text(
                stringResource(R.string.font_sample), style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(14.dp),
            )
            Text(stringResource(R.string.font_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        SectionCard(stringResource(R.string.reliability_title), icon = Icons.Rounded.BatteryChargingFull) {
            Text(stringResource(R.string.reliability_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton({ ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }) { Text(stringResource(R.string.battery_btn)) }
        }

        // ---- Language ----
        SectionCard(stringResource(R.string.language_title), icon = Icons.Rounded.Language) {
            val current = remember { AppLocale.saved(ctx) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(current.isEmpty(), { setLanguage(ctx, "") }, { Text(stringResource(R.string.language_system)) })
                    AppLocale.options.forEach { o -> FilterChip(current == o.tag, { setLanguage(ctx, o.tag) }, { Text(o.nativeName) }) }
                }
            }
        }

        // ---- Screenshot while recording ----
        SectionCard(stringResource(R.string.shot_title), icon = Icons.Rounded.PhotoCamera) {
            Text(stringResource(R.string.shot_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                stringResource(if (shotEnabled) R.string.shot_on else R.string.shot_off),
                fontWeight = FontWeight.SemiBold, color = if (shotEnabled) MaterialTheme.colorScheme.primary else Amber,
            )
            if (!shotEnabled) FilledTonalButton({ showShotDisclosure = true }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.shot_enable)) }
            if (shotEnabled && android.os.Build.VERSION.SDK_INT >= 30) {
                SwitchRow(stringResource(R.string.shot_area_title), stringResource(R.string.shot_area_desc), areaMode) {
                    areaMode = it; ScreenshotService.setAreaMode(ctx, it)
                }
            }
        }

        // ---- Support ----
        SectionCard(stringResource(R.string.support_title), icon = Icons.Rounded.SupportAgent) {
            LinkRow(Icons.Rounded.MenuBook, stringResource(R.string.howto_title)) { onHowTo() }
            LinkRow(Icons.Rounded.Star, stringResource(R.string.rate_app)) { rateApp(ctx) }
            LinkRow(Icons.Rounded.Share, stringResource(R.string.share_app)) { shareApp(ctx) }
            LinkRow(Icons.Rounded.Email, stringResource(R.string.send_feedback)) { sendFeedback(ctx) }
        }

        // ---- Legal ----
        SectionCard(stringResource(R.string.legal_title), icon = Icons.Rounded.Shield) {
            LinkRow(Icons.Rounded.PrivacyTip, stringResource(R.string.privacy)) { onOpenLegal(LegalDoc.Privacy) }
            LinkRow(Icons.Rounded.Description, stringResource(R.string.terms)) { onOpenLegal(LegalDoc.Terms) }
        }

        // ---- About ----
        SectionCard(stringResource(R.string.about_title), icon = Icons.Rounded.Info) {
            Text("ClipFlow", fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.version, appVersion(ctx)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.dev_contact, AppLinks.FEEDBACK_EMAIL), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                stringResource(R.string.about_notes),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (Monetization.ENABLED && plan == Plan.FREE) {
            Box(
                Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(Color(0xFFFFD6E0), Color(0xFFFFC2D1))))
                    .clickable(onClick = onUpgrade),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.WorkspacePremium, null, tint = Color(0xFFB45309))
                    Text(stringResource(R.string.upgrade_pro), fontWeight = FontWeight.Bold, color = Color(0xFF8A1B3D))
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

/** Saves the language and recreates the Activity so every string (and the system bars) re-resolves. */
private fun setLanguage(ctx: android.content.Context, tag: String) {
    AppLocale.save(ctx, tag)
    var c = ctx
    while (c is android.content.ContextWrapper) { if (c is android.app.Activity) { c.recreate(); return }; c = c.baseContext }
}
