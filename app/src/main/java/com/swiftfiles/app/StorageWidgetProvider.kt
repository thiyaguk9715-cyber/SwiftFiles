package com.swiftfiles.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Environment
import android.os.StatFs
import android.widget.RemoteViews
import com.swiftfiles.app.data.Formatters

class StorageWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        const val EXTRA_SHORTCUT_ACTION = "shortcut_action"
        const val ACTION_ANALYZER = "analyzer"
        const val ACTION_DOWNLOADS = "downloads"
        const val ACTION_SEARCH = "search"
        const val ACTION_TRASH = "trash"

        fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_storage)
            try {
                val stat = StatFs(Environment.getExternalStorageDirectory().absolutePath)
                val total = stat.totalBytes.coerceAtLeast(1L)
                val free = stat.availableBytes.coerceAtLeast(0L)
                val used = (total - free).coerceAtLeast(0L)
                val percent = ((used.toDouble() / total.toDouble()) * 100.0).toInt().coerceIn(0, 100)

                views.setTextViewText(R.id.widget_percent, "$percent%")
                views.setTextViewText(R.id.widget_used, "${Formatters.formatSize(used)} used")
                views.setTextViewText(R.id.widget_free, "${Formatters.formatSize(free)} free")
                views.setProgressBar(R.id.widget_progress, 100, percent, false)
            } catch (_: Exception) {
                views.setTextViewText(R.id.widget_percent, "—")
                views.setTextViewText(R.id.widget_used, "SwiftFiles")
                views.setTextViewText(R.id.widget_free, "Tap to open")
                views.setProgressBar(R.id.widget_progress, 100, 0, false)
            }

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_SHORTCUT_ACTION, ACTION_ANALYZER)
            }
            val pi = PendingIntent.getActivity(
                context,
                appWidgetId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pi)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
