package com.ghostenglish.app.quiz

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.ghostenglish.app.data.PrefsManager
import java.util.concurrent.TimeUnit

object QuizScheduler {
    private const val PERIODIC_WORK_NAME = "ghost_english_hourly_quiz"

    fun schedule(context: Context) {
        if (!PrefsManager.isQuizEnabled(context)) {
            cancel(context)
            return
        }
        val hours = PrefsManager.getQuizIntervalHours(context).coerceAtLeast(1).toLong()
        val request = PeriodicWorkRequestBuilder<QuizWorker>(hours, TimeUnit.HOURS)
            .setInitialDelay(hours, TimeUnit.HOURS)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC_WORK_NAME)
    }

    fun triggerQuizNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<QuizWorker>()
            .setInputData(workDataOf("manual" to true))
            .build()
        WorkManager.getInstance(context).enqueue(request)
    }
}
