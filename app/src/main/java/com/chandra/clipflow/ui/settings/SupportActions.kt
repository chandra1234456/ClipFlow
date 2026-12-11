package com.chandra.clipflow.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast

/** Contact details and store links in one place, so they're easy to change. */
object AppLinks {
    const val FEEDBACK_EMAIL = "chandradev3660@gmail.com"
    const val FEEDBACK_SUBJECT = "Clip flow Feedback"

    fun playStoreWebUrl(pkg: String) = "https://play.google.com/store/apps/details?id=$pkg"
}

fun appVersion(ctx: Context): String =
    runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "1.0"

/**
 * Opens the Play Store listing. Works once the app is published; before that Play says "not found",
 * so we show a friendly note if nothing can handle the link.
 */
fun rateApp(ctx: Context) {
    val pkg = ctx.packageName
    val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val web = Intent(Intent.ACTION_VIEW, Uri.parse(AppLinks.playStoreWebUrl(pkg))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try { ctx.startActivity(market) } catch (_: ActivityNotFoundException) {
        try { ctx.startActivity(web) } catch (_: ActivityNotFoundException) {
            Toast.makeText(ctx, "Rating will be available once ClipFlow is on Google Play", Toast.LENGTH_LONG).show()
        }
    }
}

/** Shares the Play Store link through the system share sheet. */
fun shareApp(ctx: Context) {
    val text = "Try ClipFlow, a simple screen recorder with no watermark: ${AppLinks.playStoreWebUrl(ctx.packageName)}"
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    ctx.startActivity(Intent.createChooser(send, "Share ClipFlow").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** Opens the user's email app with the address and subject filled in (mailto: so only email apps respond). */
fun sendFeedback(ctx: Context) {
    val body = "\n\n---\nApp: ClipFlow ${appVersion(ctx)}\nAndroid: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\nDevice: ${Build.MANUFACTURER} ${Build.MODEL}"
    val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
        putExtra(Intent.EXTRA_EMAIL, arrayOf(AppLinks.FEEDBACK_EMAIL))
        putExtra(Intent.EXTRA_SUBJECT, AppLinks.FEEDBACK_SUBJECT)
        putExtra(Intent.EXTRA_TEXT, body)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try { ctx.startActivity(mail) } catch (_: ActivityNotFoundException) {
        Toast.makeText(ctx, "No email app found. Write to ${AppLinks.FEEDBACK_EMAIL}", Toast.LENGTH_LONG).show()
    }
}
