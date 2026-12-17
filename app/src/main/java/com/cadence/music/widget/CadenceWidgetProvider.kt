package com.cadence.music.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.cadence.music.MainActivity
import com.cadence.music.R
import com.cadence.music.playback.CadencePlaybackBridge

class CadenceWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val snap = CadencePlaybackBridge.snapshot.value
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, buildViews(context, snap.track?.title, snap.track?.artist, snap.isPlaying))
        }
    }

    // Transport actions are handled by non-exported CadenceWidgetActionReceiver to prevent broadcast spoofing.

    companion object {
        const val ACTION_PLAY_PAUSE = "com.cadence.music.widget.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT = "com.cadence.music.widget.ACTION_NEXT"
        const val ACTION_PREV = "com.cadence.music.widget.ACTION_PREV"

        fun updateAll(context: Context, title: String?, artist: String?, isPlaying: Boolean) {
            runCatching {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, CadenceWidgetProvider::class.java))
                if (ids.isEmpty()) return
                val views = buildViews(context, title, artist, isPlaying)
                for (id in ids) mgr.updateAppWidget(id, views)
            }
        }

        private fun buildViews(context: Context, title: String?, artist: String?, isPlaying: Boolean): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_cadence_m3e)
            views.setTextViewText(R.id.widget_title, title?.takeIf { it.isNotBlank() } ?: "Cadence M3E")
            views.setTextViewText(R.id.widget_artist, artist?.takeIf { it.isNotBlank() } ?: "Tap to play music")
            views.setTextViewText(R.id.widget_btn_play, if (isPlaying) "⏸" else "▶")

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val openPi = PendingIntent.getActivity(
                context, 0, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPi)
            views.setOnClickPendingIntent(R.id.widget_btn_play, actionPi(context, ACTION_PLAY_PAUSE, 1))
            views.setOnClickPendingIntent(R.id.widget_btn_next, actionPi(context, ACTION_NEXT, 2))
            views.setOnClickPendingIntent(R.id.widget_btn_prev, actionPi(context, ACTION_PREV, 3))
            return views
        }

        private fun actionPi(context: Context, action: String, reqCode: Int): PendingIntent {
            val intent = Intent(context, CadenceWidgetActionReceiver::class.java).apply { this.action = action }
            return PendingIntent.getBroadcast(
                context, reqCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}

class CadenceWidgetActionReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            CadenceWidgetProvider.ACTION_PLAY_PAUSE -> CadencePlaybackBridge.onTogglePlayPause?.invoke()
            CadenceWidgetProvider.ACTION_NEXT -> CadencePlaybackBridge.onSkipNext?.invoke()
            CadenceWidgetProvider.ACTION_PREV -> CadencePlaybackBridge.onSkipPrevious?.invoke()
        }
    }
}
