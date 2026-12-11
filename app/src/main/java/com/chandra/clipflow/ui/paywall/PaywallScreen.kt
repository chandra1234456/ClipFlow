package com.chandra.clipflow.ui.paywall

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chandra.clipflow.core.*
import com.chandra.clipflow.data.BillingResult
import com.chandra.clipflow.ui.AppViewModel
import com.chandra.clipflow.ui.legal.LegalDoc
import com.chandra.clipflow.ui.theme.Amber
import com.chandra.clipflow.ui.theme.Purple
import com.chandra.clipflow.ui.theme.Violet
import kotlinx.coroutines.launch

/** Darker amber: readable on white (plain [Amber] is too light for text on light cards). */
private val AmberText = Color(0xFFB45309)

/**
 * Upgrade screen. Layout: hero > highlighted benefits > Free-vs-Pro table > plan picker,
 * with a sticky Upgrade button so the price and the action are always visible.
 * The table is driven by [planComparison] (rows that are identical for both plans are hidden),
 * so it can't drift from the real limits.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaywallScreen(vm: AppViewModel, onBack: () -> Unit, onOpenLegal: (LegalDoc) -> Unit) {
    val plan by vm.plan.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf(vm.products.firstOrNull { it.badge != null }?.id ?: vm.products.first().id) }

    fun restore() = vm.restore { ok -> scope.launch { snackbar.showSnackbar(if (ok) "Premium restored" else "No purchase found") } }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("ClipFlow Pro", fontWeight = FontWeight.Bold)
                        Icon(Icons.Rounded.WorkspacePremium, null, Modifier.size(22.dp), tint = Amber)
                    }
                },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
                actions = { if (plan == Plan.FREE) TextButton(::restore) { Text("Restore") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        bottomBar = {
            if (plan == Plan.FREE) Surface(color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 8.dp) {
                Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Button(
                        onClick = {
                            vm.purchase(selected) { r ->
                                scope.launch {
                                    when (r) {
                                        BillingResult.Success -> snackbar.showSnackbar("Premium unlocked")
                                        BillingResult.Cancelled -> {}
                                        is BillingResult.Error -> snackbar.showSnackbar(r.message)
                                    }
                                }
                            }
                        },
                        Modifier.fillMaxWidth().height(54.dp),
                    ) {
                        Icon(Icons.Rounded.WorkspacePremium, null, tint = Amber)
                        Spacer(Modifier.width(8.dp))
                        Text("Upgrade to ClipFlow Pro", fontWeight = FontWeight.Bold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FooterLink("Terms of Service") { onOpenLegal(LegalDoc.Terms) }
                        Text("•", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FooterLink("Privacy Policy") { onOpenLegal(LegalDoc.Privacy) }
                        Text("•", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FooterLink("Restore Purchase", ::restore)
                    }
                }
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // ---- hero ----
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(Violet, Color(0xFFD81B60)))).padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.WorkspacePremium, null, Modifier.size(34.dp), tint = Amber)
                Text("Unlock ClipFlow Pro", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text("Record up to 4K at 60 fps* with higher bitrate. Everything you use today stays free.", color = Color.White.copy(alpha = 0.92f))
            }

            // ---- highlighted benefits ----
            Card("Highlighted Pro Benefits") {
                Benefit(Icons.Rounded.AutoAwesome, "2K and 4K Ultra HD", "Sharper, crisper video*")
                Benefit(Icons.Rounded.SportsEsports, "60 FPS", "Smooth motion for games and animations*")
                Benefit(Icons.Rounded.Bolt, "Up to ${Limits.PREMIUM_MAX_BITRATE_MBPS} Mbps bitrate", "Less blocking during fast screen motion")
            }

            // ---- Free vs Pro ----
            Card("Free vs. Pro") {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(10.dp)) {
                    Spacer(Modifier.weight(1.2f))
                    Text("Free", Modifier.weight(1f), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.WorkspacePremium, null, Modifier.size(16.dp), tint = Amber)
                        Text("Pro", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                    }
                }
                planComparison.filter { it.free != it.premium }.forEach { r ->
                    Row(Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(r.feature, Modifier.weight(1.2f), style = MaterialTheme.typography.bodySmall)
                        Text(r.free, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(r.premium, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    }
                }
                Text("Free forever: no watermark, no time limit, floating controls, Quick Settings tile, storage monitor and library tools.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                Text(PLAN_FOOTNOTE, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // ---- plans ----
            if (plan == Plan.PREMIUM) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = AmberText)
                    Text("You're on Premium. Thank you!", fontWeight = FontWeight.SemiBold)
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    vm.products.forEach { p ->
                        val on = selected == p.id
                        Box(Modifier.weight(1f).padding(top = 10.dp)) {
                            Surface(
                                onClick = { selected = p.id },
                                shape = RoundedCornerShape(18.dp),
                                color = if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(2.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                                shadowElevation = if (on) 3.dp else 0.dp,
                            ) {
                                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(p.title, style = MaterialTheme.typography.bodyMedium)
                                    Text(p.price, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                    Text(p.period, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(p.note ?: " ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            p.badge?.let {
                                Surface(Modifier.align(Alignment.TopCenter).offset(y = (-10).dp), shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary) {
                                    Text(it, Modifier.padding(horizontal = 10.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            if (vm.isDebugBuild) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Debug: Premium plan", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Switch(plan == Plan.PREMIUM, { vm.debugSetPlan(if (it) Plan.PREMIUM else Plan.FREE) })
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun Card(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 3.dp) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun Benefit(icon: ImageVector, title: String, subtitle: String) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, null, Modifier.size(26.dp), tint = AmberText)
            Column {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun FooterLink(text: String, onClick: () -> Unit) {
    Text(text, Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 8.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
