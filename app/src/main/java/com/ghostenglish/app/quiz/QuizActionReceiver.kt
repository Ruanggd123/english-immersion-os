package com.ghostenglish.app.quiz

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.ghostenglish.app.R
import com.ghostenglish.app.audio.TtsSpeaker
import com.ghostenglish.app.data.PrefsManager
import com.ghostenglish.app.data.WordRepository
import com.ghostenglish.app.service.GhostOverlayService
import com.ghostenglish.app.widget.GhostWordWidgetProvider

class QuizActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_SPEAK_RESULT -> {
                val en = intent.getStringExtra(EXTRA_WORD_EN) ?: return
                TtsSpeaker.speakEnglish(context, en)
            }
            ACTION_ANSWER -> {
                val wordId = intent.getStringExtra(EXTRA_WORD_ID) ?: return
                val en = intent.getStringExtra(EXTRA_WORD_EN) ?: ""
                val correctPt = intent.getStringExtra(EXTRA_CORRECT_PT) ?: ""
                val isCorrect = intent.getBooleanExtra(EXTRA_IS_CORRECT, false)

                if (isCorrect) {
                    WordRepository.markMastered(context, wordId)
                } else {
                    WordRepository.markWrong(context, wordId)
                }

                GhostWordWidgetProvider.updateAllWidgets(context)
                if (PrefsManager.isOverlayEnabled(context)) {
                    GhostOverlayService.sendCommand(context, GhostOverlayService.ACTION_REFRESH_STYLE)
                }
                context.sendBroadcast(Intent(GhostOverlayService.ACTION_STATE_UPDATED).setPackage(context.packageName))

                val stats = WordRepository.getStats(context)
                val title = if (isCorrect) "✅ Acertou! (+10 XP)" else "❌ Quase! Resposta:"
                val body = "$en = $correctPt  •  Hoje: ${stats.todayCount} | Dominadas: ${stats.masteredTotal}"

                val speakIntent = Intent(context, QuizActionReceiver::class.java).apply {
                    action = ACTION_SPEAK_RESULT
                    putExtra(EXTRA_WORD_EN, en)
                }
                val speakPi = PendingIntent.getBroadcast(
                    context, 320, speakIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )

                val manager = context.getSystemService(NotificationManager::class.java)
                val notif = NotificationCompat.Builder(context, QuizWorker.CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_ghost_notif)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setAutoCancel(true)
                    .addAction(0, "🔊 Ouvir $en", speakPi)
                    .build()

                manager.notify(QuizWorker.QUIZ_NOTIF_ID, notif)
            }
        }
    }

    companion object {
        const val ACTION_ANSWER = "com.ghostenglish.app.QUIZ_ANSWER"
        const val ACTION_SPEAK_RESULT = "com.ghostenglish.app.QUIZ_SPEAK_RESULT"
        const val EXTRA_WORD_ID = "extra_word_id"
        const val EXTRA_WORD_EN = "extra_word_en"
        const val EXTRA_CORRECT_PT = "extra_correct_pt"
        const val EXTRA_IS_CORRECT = "extra_is_correct"
    }
}
