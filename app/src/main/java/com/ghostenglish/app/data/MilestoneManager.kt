package com.ghostenglish.app.data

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
import com.ghostenglish.app.MainActivity
import com.ghostenglish.app.R

object MilestoneManager {

    private const val CHANNEL_ID = "ghost_milestone_channel"
    private const val NOTIF_ID = 4481

    val STAGES: List<MilestoneStage> = listOf(
        MilestoneStage(
            stageNumber = 1,
            code = "FASE 1",
            title = "Radar Visual",
            subtitle = "Decolar no vocabulário base sem esforço",
            realWorldUnlock = "Entender menus, apps, frases curtas e 50% das legendas simples",
            recommendedModeTip = "Modo Fantasma direto (inglês + tradução)",
            targetWords = 300,
            startWords = 0,
            linkedLevel = "A1"
        ),
        MilestoneStage(
            stageNumber = 2,
            code = "FASE 2",
            title = "Legendas em Inglês",
            subtitle = "Pronto para assistir séries e YouTube legendado em inglês!",
            realWorldUnlock = "Assistir vídeos e séries com legenda em inglês (CC) sem pausar toda hora",
            recommendedModeTip = "Modo Mistério 5s ativado (treina o cérebro igual legenda)",
            targetWords = 650,
            startWords = 300,
            linkedLevel = "A2"
        ),
        MilestoneStage(
            stageNumber = 3,
            code = "FASE 3",
            title = "Ouvido Nativo",
            subtitle = "Treinar o som real das palavras sem depender da escrita",
            realWorldUnlock = "Entender conversas e vídeos em inglês pelo som, soltando a legenda",
            recommendedModeTip = "Modo Som às Cegas + Modo Fone no bolso",
            targetWords = 1000,
            startWords = 650,
            linkedLevel = "B1"
        ),
        MilestoneStage(
            stageNumber = 4,
            code = "FASE 4",
            title = "Fluência & Formatura 🎓",
            subtitle = "Formado no GhostEnglish + Inglês Tech!",
            realWorldUnlock = "Vocabulário completo para trabalho, entrevistas e imersão sem legenda",
            recommendedModeTip = "Revisão global + Quiz rápido de manutenção",
            targetWords = 1244,
            startWords = 1000,
            linkedLevel = "B2"
        )
    )

    fun getCurrentStage(masteredCount: Int): MilestoneStage {
        return STAGES.firstOrNull { masteredCount < it.targetWords } ?: STAGES.last()
    }

    fun getStageProgressPercent(masteredCount: Int, stage: MilestoneStage): Int {
        val span = (stage.targetWords - stage.startWords).coerceAtLeast(1)
        val done = (masteredCount - stage.startWords).coerceIn(0, span)
        return ((done * 100f) / span).toInt().coerceIn(0, 100)
    }

    fun applyRecommendedSettingsForStage(context: Context, stage: MilestoneStage) {
        PrefsManager.setActiveLevel(context, stage.linkedLevel)
        when (stage.stageNumber) {
            1 -> {
                PrefsManager.setMysteryMode(context, false)
                PrefsManager.setBlindAudioCardMode(context, false)
            }
            2 -> {
                PrefsManager.setMysteryMode(context, true)
                PrefsManager.setBlindAudioCardMode(context, false)
            }
            3 -> {
                PrefsManager.setMysteryMode(context, true)
                PrefsManager.setBlindAudioCardMode(context, true)
            }
            else -> {
                PrefsManager.setMysteryMode(context, true)
                PrefsManager.setBlindAudioCardMode(context, true)
            }
        }
    }

    fun checkAndNotifyMilestoneUnlock(context: Context, previousMastered: Int, newMastered: Int) {
        if (newMastered <= previousMastered) return

        val unlockedStage = STAGES.lastOrNull { newMastered >= it.targetWords && previousMastered < it.targetWords }
        val currentHighest = PrefsManager.getHighestNotifiedStage(context)

        val (title, body, stageNumToSave) = when {
            newMastered >= 1244 && currentHighest < 5 -> Triple(
                "🎓 PARABÉNS! VOCÊ SE FORMOU NO GHOSTENGLISH!",
                "1.244 palavras dominadas! Imersão completa em trabalho, vídeos e som sem legenda.",
                5
            )
            unlockedStage != null && currentHighest < unlockedStage.stageNumber -> {
                val nextStage = STAGES.getOrNull(unlockedStage.stageNumber) // stageNumber is 1-based, so index = stageNumber is next
                if (nextStage != null) {
                    Triple(
                        "🏆 ${unlockedStage.title} concluída!",
                        "Liberado: ${nextStage.title} — ${nextStage.realWorldUnlock}",
                        unlockedStage.stageNumber
                    )
                } else {
                    Triple(
                        "🏆 Meta de ${unlockedStage.targetWords} palavras batida!",
                        unlockedStage.realWorldUnlock,
                        unlockedStage.stageNumber
                    )
                }
            }
            else -> return
        }

        PrefsManager.setHighestNotifiedStage(context, stageNumToSave)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Metas & Conquistas GhostEnglish",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notifica quando você sobe de fase até a formatura"
        }
        manager.createNotificationChannel(channel)

        val openAppPi = PendingIntent.getActivity(
            context, 400,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_ghost_notif)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openAppPi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        manager.notify(NOTIF_ID, notif)
    }
}
