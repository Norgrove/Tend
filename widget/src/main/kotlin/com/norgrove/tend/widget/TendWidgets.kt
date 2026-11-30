package com.norgrove.tend.widget

import android.content.Context
import android.os.Build
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll

/** Keeps the widgets current. No polling: the app calls this when data changes, at anchor times and at midnight. */
object TendWidgets {
    suspend fun updateAll(context: Context) {
        runCatching { NextUpWidget().updateAll(context) }
        runCatching { CaptureWidget().updateAll(context) }
        runCatching { WeekWidget().updateAll(context) }
    }

    /** The widget picker shows the real next anchor and week (Android 15 and up). */
    suspend fun publishPreviews(context: Context) {
        if (Build.VERSION.SDK_INT < 35) return
        val manager = GlanceAppWidgetManager(context)
        runCatching { manager.setWidgetPreviews(NextUpWidgetReceiver::class) }
        runCatching { manager.setWidgetPreviews(CaptureWidgetReceiver::class) }
        runCatching { manager.setWidgetPreviews(WeekWidgetReceiver::class) }
    }
}
