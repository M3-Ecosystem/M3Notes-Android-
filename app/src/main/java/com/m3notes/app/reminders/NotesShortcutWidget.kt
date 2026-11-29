package com.m3notes.app.reminders

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.m3notes.app.MainActivity
import com.m3notes.app.R

/** Shortcut only: no account, note, or vault content leaves the app. */
class NotesShortcutWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_shortcut)
            views.setOnClickPendingIntent(R.id.widget_open, open)
            manager.updateAppWidget(id, views)
        }
    }
}
