package com.ghostenglish.app.quiz

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.ghostenglish.app.MainActivity
import com.ghostenglish.app.R
import com.ghostenglish.app.data.WordRepository
import java.util.Calendar

class QuizWorker(
    appContext: Context,
    params: WorkerParameters
) : Worker(appContext, params) {

    override fun doWork(): Result {
        val isManual = inputData.getBoolean("manual", false)
        if (!isManual) {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            if (hour < 8 || hour > 22) {
                return Result.success()
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return Result.success()
        }

        val word = WordRepository.pickQuizWord(applicationContext)
        val distractors = word.distractors.take(2)
        if (distractors.size < 2) return Result.success()

        val options = listOf(
            QuizOption(word.pt, true),
            QuizOption(distractors[0], false),
            QuizOption(distractors[1], false)
        ).shuffled()

        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Quiz Rápido na Notificação",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Envia 1 palavra com 3 botões para responder sem abrir o app"
        }
        manager.createNotificationChannel(channel)

        val openAppPi = PendingIntent.getActivity(
            applicationContext, 300,
            Intent(applicationContext, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val phoneticText = if (word.phonetic.isNotBlank()) " (${word.phonetic})" else ""
        val builder = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_ghost_notif)
            .setContentTitle("🇺🇸 ${word.en}$phoneticText")
            .setContentText("Qual é a tradução? Toque abaixo (sem abrir o app)")
            .setContentIntent(openAppPi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)

        options.forEachIndexed { idx, opt ->
            val intent = Intent(applicationContext, QuizActionReceiver::class.java).apply {
                action = QuizActionReceiver.ACTION_ANSWER
                putExtra(QuizActionReceiver.EXTRA_WORD_ID, word.id)
                putExtra(QuizActionReceiver.EXTRA_WORD_EN, word.en)
                putExtra(QuizActionReceiver.EXTRA_CORRECT_PT, word.pt)
                putExtra(QuizActionReceiver.EXTRA_IS_CORRECT, opt.isCorrect)
            }
            val pi = PendingIntent.getBroadcast(
                applicationContext,
                310 + idx,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            builder.addAction(0, opt.label, pi)
        }

        manager.notify(QUIZ_NOTIF_ID, builder.build())
        return Result.success()
    }

    private data class QuizOption(val label: String, val isCorrect: Boolean)

    companion object {
        const val CHANNEL_ID = "ghost_quiz_channel"
        const val QUIZ_NOTIF_ID = 4480
    }
}
