package com.equal.ui

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.equal.MainActivity
import com.equal.R
import com.equal.audio.EqualAudioControl

/** Small home-screen widget for the same local switch, adapted from Amla (MIT, see THIRD_PARTY_NOTICES.md). */
class EqualWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        EqualAudioControl.init(context)
        ids.forEach { updateView(context, manager, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        EqualAudioControl.init(context)
        when (intent.action) {
            ACTION_TOGGLE -> EqualAudioControl.toggle()
            ACTION_NEXT -> EqualAudioControl.cyclePreset(1)
        }
        update(context)
    }

    companion object {
        private const val ACTION_TOGGLE = "com.equal.WIDGET_TOGGLE"
        private const val ACTION_NEXT = "com.equal.WIDGET_NEXT"

        fun update(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, EqualWidget::class.java))
                ids.forEach { updateView(context, manager, it) }
            }
        }

        private fun updateView(context: Context, manager: AppWidgetManager, id: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_equal)
            fun broadcast(action: String, requestCode: Int) = PendingIntent.getBroadcast(
                context, requestCode, Intent(context, EqualWidget::class.java).setAction(action),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(R.id.widget_toggle, broadcast(ACTION_TOGGLE, 1))
            views.setOnClickPendingIntent(R.id.widget_next, broadcast(ACTION_NEXT, 2))
            views.setOnClickPendingIntent(
                R.id.widget_preset,
                PendingIntent.getActivity(context, 3, Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
            )
            views.setTextViewText(R.id.widget_toggle, if (EqualAudioControl.enabled) "EQ ON" else "EQ OFF")
            views.setTextViewText(R.id.widget_preset, EqualAudioControl.preset)
            manager.updateAppWidget(id, views)
        }
    }
}
