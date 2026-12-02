package com.ghostenglish.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.ghostenglish.app.data.PrefsManager
import com.ghostenglish.app.quiz.QuizScheduler

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            if (PrefsManager.isOverlayEnabled(context) && Settings.canDrawOverlays(context)) {
                GhostOverlayService.sendCommand(context, GhostOverlayService.ACTION_START_OVERLAY)
            }
            if (PrefsManager.isQuizEnabled(context)) {
                QuizScheduler.schedule(context)
            }
        }
    }
}
