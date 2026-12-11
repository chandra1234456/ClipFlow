package com.chandra.clipflow.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import com.chandra.clipflow.R
import com.chandra.clipflow.core.AppLocale
import com.chandra.clipflow.service.CaptureConsentActivity

/** Home-screen widget: one tap starts the same capture flow as the in-app button and the Quick Settings tile. */
class RecordWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val ctx = AppLocale.wrap(context)
        val open = PendingIntent.getActivity(ctx, 0, CaptureConsentActivity.intent(ctx), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        ids.forEach { id ->
            val views = RemoteViews(ctx.packageName, R.layout.widget_record).apply { setOnClickPendingIntent(R.id.widget_root, open) }
            manager.updateAppWidget(id, views)
        }
    }
}
