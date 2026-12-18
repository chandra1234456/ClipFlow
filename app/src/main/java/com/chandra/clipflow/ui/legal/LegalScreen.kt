package com.chandra.clipflow.ui.legal

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chandra.clipflow.ui.settings.AppLinks

enum class LegalDoc(val route: String, val title: String, val url: String) {
    Privacy("privacy", "Privacy Policy", "https://sites.google.com/view/chandradev-clipflow/home"),
    Terms("terms", "Terms & Conditions", "https://sites.google.com/view/clip-flow-terms-conditions/home");
    companion object { fun fromRoute(r: String?) = entries.firstOrNull { it.route == r } ?: Privacy }
}

private class Section(val heading: String, val body: String)

private val privacy = listOf(
    Section("Summary", "ClipFlow records your screen and, if you choose, your microphone. Recordings never leave your device. The app has no internet access, collects no personal data, and contains no ads or analytics."),
    Section("What the app accesses", "• Screen content, only after you approve Android's capture dialog, to create the video you asked for.\n• Microphone, only if you enable it, to add narration. \"Phone audio\" records sound your phone plays, using Android's audio capture.\n• Camera, only if you turn on the face camera. It is shown as a bubble on screen and recorded with the screen; no separate camera video or photo is saved.\n• Notifications, to show recording status with Pause and Stop.\n• Display over other apps (optional), to show floating controls.\n• Accessibility service (optional, off until you turn it on), used only when you tap the camera button on the recording pill, to take a screenshot. It does not read, store or send anything on your screen."),
    Section("Where your data is stored", "Recordings are saved on your device in Movies/ClipFlow, and screenshots in Pictures/ClipFlow. Trimmed and merged videos are new copies saved next to the originals. Settings (quality, theme, language, font) and favorites are stored privately inside the app. None of it is uploaded, sold or shared. Uninstalling the app removes its settings; your videos and screenshots stay until you delete them."),
    Section("Purchases", "ClipFlow is currently free with all features unlocked. If paid features are added later, Google Play will process the payment and ClipFlow will only learn whether a purchase is active. We will never see your payment details."),
    Section("Your responsibility", "Screen content can include other people's information, such as messages or faces. Make sure you have permission to record and share it, and follow your local laws."),
    Section("Children", "ClipFlow is not directed at children under 13."),
    Section("Contact", "Questions about privacy: ${AppLinks.FEEDBACK_EMAIL}"),
)

private val terms = listOf(
    Section("Acceptance", "By using ClipFlow you agree to these terms. If you do not agree, please do not use the app."),
    Section("License", "You get a personal, non-exclusive, non-transferable license to use ClipFlow on your devices."),
    Section("Acceptable use", "Do not use ClipFlow to record people without their consent where the law requires it, to infringe copyright, or to capture content you are not allowed to copy. You are responsible for what you record and share."),
    Section("Paid features", "All features are currently free. If paid features are introduced later, they will be sold through Google Play with the price and billing period shown before you buy. Subscriptions renew until cancelled in Google Play, and refunds follow Google Play's policies."),
    Section("Editing and your files", "Trim, merge, GIF export and compress create new files and never change your originals. Deleting a recording cannot be undone, so keep your own backup of anything important."),
    Section("Limitations of the app", "Some apps block screen capture and record as black. Recording quality and options depend on your device."),
    Section("No warranty", "ClipFlow is provided \"as is\" without warranties. To the extent allowed by law, the developer is not liable for lost recordings, data or other damages from using the app."),
    Section("Changes", "These terms may change. Continued use after an update means you accept the new terms."),
    Section("Contact", AppLinks.FEEDBACK_EMAIL),
)

/** Plain in-app reader for the legal texts. Keep in sync with docs/PRIVACY_POLICY.md and the Play Console URL. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegalScreen(doc: LegalDoc, onBack: () -> Unit) {
    val ctx = LocalContext.current
    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(doc.title) },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            (if (doc == LegalDoc.Privacy) privacy else terms).forEach { s ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(s.heading, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(s.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            // Full version lives on the website; opens in the browser so the app needs no INTERNET permission.
            OutlinedButton(
                onClick = {
                    runCatching {
                        ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(doc.url)).addCategory(android.content.Intent.CATEGORY_BROWSABLE))
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (doc == LegalDoc.Privacy) "Visit full Privacy Policy" else "Visit full Terms & Conditions") }
            Spacer(Modifier.height(24.dp))
        }
    }
}
