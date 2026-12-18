package com.chandra.clipflow.service

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.chandra.clipflow.ClipFlowApp
import com.chandra.clipflow.core.AudioMode
import com.chandra.clipflow.core.RecordingConfig
import com.chandra.clipflow.core.clampTo
import com.chandra.clipflow.ui.record.ConsentIntro
import com.chandra.clipflow.ui.theme.ClipFlowTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Invisible entry point for starting a recording from anywhere (app button, Quick Settings tile).
 * Flow: [first time only] friendly intro sheet -> runtime permissions -> Android's capture consent -> RecorderService.
 * The consent token is single-use on Android 14+, so it is forwarded immediately.
 */
class CaptureConsentActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(com.chandra.clipflow.core.AppLocale.wrap(newBase))

    private var config = RecordingConfig()

    private val capture = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val data = r.data
        if (r.resultCode == Activity.RESULT_OK && data != null) RecorderService.start(this, r.resultCode, data)
        finish()
    }

    private val perms = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        // Notifications and mic are best-effort: recording proceeds (silent) if mic is denied.
        askConsent()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return
        val container = (application as ClipFlowApp).container
        lifecycleScope.launch {
            config = container.settings.current().clampTo(container.entitlements.current())
            if (container.user.consentIntroSeen.first()) {
                requestPermissionsThenConsent()
            } else {
                setContent {
                    ClipFlowTheme(config.theme, config.font) {
                        ConsentIntro(
                            config,
                            onContinue = { lifecycleScope.launch { container.user.markConsentIntroSeen() }; requestPermissionsThenConsent() },
                            onCancel = { finish() },
                        )
                    }
                }
            }
        }
    }

    private fun requestPermissionsThenConsent() {
        val needed = buildList {
            if (config.audio != AudioMode.NONE && !granted(Manifest.permission.RECORD_AUDIO)) add(Manifest.permission.RECORD_AUDIO)
            if (config.faceCam && !granted(Manifest.permission.CAMERA)) add(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT >= 33 && !granted(Manifest.permission.POST_NOTIFICATIONS)) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (needed.isEmpty()) askConsent() else perms.launch(needed.toTypedArray())
    }

    private fun askConsent() {
        val mpm = getSystemService(MediaProjectionManager::class.java)
        // Android 14+: capture the whole default display, which removes the confusing "Share one app" dropdown.
        val intent = if (Build.VERSION.SDK_INT >= 34 && config.entireScreenOnly)
            mpm.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
        else mpm.createScreenCaptureIntent()
        capture.launch(intent)
    }

    private fun granted(p: String) = ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED

    companion object {
        fun intent(ctx: Context) = Intent(ctx, CaptureConsentActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
