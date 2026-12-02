package com.ghostenglish.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.ghostenglish.app.MainActivity
import com.ghostenglish.app.R
import com.ghostenglish.app.audio.TtsSpeaker
import com.ghostenglish.app.data.PrefsManager
import com.ghostenglish.app.data.WordRepository
import com.ghostenglish.app.service.GhostOverlayService

class GhostWordWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, id)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_WIDGET_SPEAK -> {
                val word = WordRepository.getCurrentWord(context)
                TtsSpeaker.speakEnglish(context, word.en)
            }
            ACTION_WIDGET_NEXT -> {
                WordRepository.pickNextWord(context)
                updateAllWidgets(context)
                if (PrefsManager.isOverlayEnabled(context)) {
                    GhostOverlayService.sendCommand(context, GhostOverlayService.ACTION_REFRESH_STYLE)
                }
                context.sendBroadcast(Intent(GhostOverlayService.ACTION_STATE_UPDATED).setPackage(context.packageName))
            }
            ACTION_WIDGET_MASTER -> {
                val current = WordRepository.getCurrentWord(context)
                WordRepository.markMastered(context, current.id)
                updateAllWidgets(context)
                if (PrefsManager.isOverlayEnabled(context)) {
                    GhostOverlayService.sendCommand(context, GhostOverlayService.ACTION_REFRESH_STYLE)
                }
                context.sendBroadcast(Intent(GhostOverlayService.ACTION_STATE_UPDATED).setPackage(context.packageName))
            }
        }
    }

    companion object {
        const val ACTION_WIDGET_SPEAK = "com.ghostenglish.app.WIDGET_SPEAK"
        const val ACTION_WIDGET_NEXT = "com.ghostenglish.app.WIDGET_NEXT"
        const val ACTION_WIDGET_MASTER = "com.ghostenglish.app.WIDGET_MASTER"

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, GhostWordWidgetProvider::class.java))
            for (id in ids) {
                updateSingleWidget(context, manager, id)
            }
        }

        private fun updateSingleWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val word = WordRepository.getCurrentWord(context)
            val stats = WordRepository.getStats(context)
            val views = RemoteViews(context.packageName, R.layout.widget_ghost_word)

            views.setTextViewText(R.id.tvWidgetLevel, "${word.level} • ${stats.masteredTotal}/${stats.totalWords}")
            views.setTextViewText(R.id.tvWidgetEnglish, word.en)
            if (word.phonetic.isNotBlank()) {
                views.setViewVisibility(R.id.tvWidgetPhonetic, View.VISIBLE)
                views.setTextViewText(R.id.tvWidgetPhonetic, word.phonetic)
            } else {
                views.setViewVisibility(R.id.tvWidgetPhonetic, View.GONE)
            }
            views.setTextViewText(R.id.tvWidgetTranslation, word.pt)

            val openAppPi = PendingIntent.getActivity(
                context, 100,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            views.setOnClickPendingIntent(R.id.widgetRoot, openAppPi)
            views.setOnClickPendingIntent(R.id.btnWidgetSpeak, widgetBroadcast(context, 101, ACTION_WIDGET_SPEAK))
            views.setOnClickPendingIntent(R.id.btnWidgetMaster, widgetBroadcast(context, 102, ACTION_WIDGET_MASTER))
            views.setOnClickPendingIntent(R.id.btnWidgetNext, widgetBroadcast(context, 103, ACTION_WIDGET_NEXT))

            manager.updateAppWidget(widgetId, views)
        }

        private fun widgetBroadcast(context: Context, reqCode: Int, action: String): PendingIntent {
            val intent = Intent(context, GhostWordWidgetProvider::class.java).apply { this.action = action }
            return PendingIntent.getBroadcast(
                context, reqCode, intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        }
    }
}
